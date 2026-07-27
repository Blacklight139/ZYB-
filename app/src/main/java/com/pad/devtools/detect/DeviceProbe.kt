package com.pad.devtools.detect

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class DeviceProbe(private val context: Context) {

    /**
     * 探测设备关键状态，返回不可变的 [DeviceState]。
     * 全部同步读取逻辑都在 [Dispatchers.IO] 上执行。
     */
    suspend fun probe(): DeviceState = withContext(Dispatchers.IO) {
        // 1. 基础信息：Build.*
        val androidVersion = Build.VERSION.RELEASE ?: "unknown"
        val sdkInt = Build.VERSION.SDK_INT
        val model = Build.MODEL ?: "unknown"
        val manufacturer = Build.MANUFACTURER ?: "unknown"
        val fingerprint = Build.FINGERPRINT ?: "unknown"

        // 2. Bootloader 解锁状态
        val bootloaderState = probeBootloaderState()

        // 3. 固件类型 user / userdebug
        val firmwareType = probeFirmwareType()

        // 4. ADB 开关状态
        val (adbStatus, adbValue) = probeAdbEnabled()

        // 5. 无线调试可用性：SDK >= 30 (Android 11+)
        val wirelessSupported = sdkInt >= 30

        // 6. 无线调试开关
        val (wirelessStatus, wirelessValue) = probeWirelessDebuggingEnabled(wirelessSupported)

        // 7. WRITE_SECURE_SETTINGS 权限持有状态
        val hasWriteSecure = context.checkSelfPermission(
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

        DeviceState(
            androidVersion = androidVersion,
            sdkInt = sdkInt,
            model = model,
            manufacturer = manufacturer,
            fingerprint = fingerprint,
            bootloaderState = bootloaderState,
            firmwareType = firmwareType,
            adbEnabled = adbStatus,
            adbEnabledValue = adbValue,
            wirelessDebuggingSupported = wirelessSupported,
            wirelessDebuggingEnabled = wirelessStatus,
            wirelessDebuggingEnabledValue = wirelessValue,
            hasWriteSecureSettings = hasWriteSecure,
            probedAt = System.currentTimeMillis()
        )
    }

    /**
     * Bootloader 解锁状态：
     * - ro.boot.verifiedbootstate: green → LOCKED, orange/yellow → UNLOCKED
     * - ro.boot.flash.locked: 0 → UNLOCKED, 1 → LOCKED
     * 两者综合判断，矛盾时取 UNKNOWN。
     */
    private fun probeBootloaderState(): BootloaderState {
        val verifiedState = getprop("ro.boot.verifiedbootstate")
        val stateFromVerified: BootloaderState = when (verifiedState?.lowercase()) {
            "green" -> BootloaderState.LOCKED
            "orange", "yellow" -> BootloaderState.UNLOCKED
            else -> BootloaderState.UNKNOWN
        }

        val flashLocked = getprop("ro.boot.flash.locked")
        val stateFromFlash: BootloaderState = when (flashLocked) {
            "0" -> BootloaderState.UNLOCKED
            "1" -> BootloaderState.LOCKED
            else -> BootloaderState.UNKNOWN
        }

        return when {
            // 两者都未知
            stateFromVerified == BootloaderState.UNKNOWN &&
                stateFromFlash == BootloaderState.UNKNOWN -> BootloaderState.UNKNOWN
            // 只有一者已知，取已知项
            stateFromVerified == BootloaderState.UNKNOWN -> stateFromFlash
            stateFromFlash == BootloaderState.UNKNOWN -> stateFromVerified
            // 两者都已知，一致则取，矛盾取 UNKNOWN
            stateFromVerified == stateFromFlash -> stateFromVerified
            else -> BootloaderState.UNKNOWN
        }
    }

    /**
     * 固件类型：ro.build.type，userdebug → USERDEBUG，user → USER，否则 UNKNOWN。
     */
    private fun probeFirmwareType(): FirmwareType {
        return when (getprop("ro.build.type")?.lowercase()) {
            "userdebug" -> FirmwareType.USERDEBUG
            "user" -> FirmwareType.USER
            else -> FirmwareType.UNKNOWN
        }
    }

    /**
     * ADB 开关状态：Settings.Global.ADB_ENABLED。
     * 缺权限（SecurityException）→ UNKNOWN + false；否则 KNOWN + 实际值。
     */
    private fun probeAdbEnabled(): Pair<ProbeStatus, Boolean> {
        return try {
            val value = Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                0
            )
            ProbeStatus.KNOWN to (value != 0)
        } catch (e: SecurityException) {
            Log.w(TAG, "No permission to read ADB_ENABLED", e)
            ProbeStatus.UNKNOWN to false
        }
    }

    /**
     * 无线调试开关：SDK >= 30 时反射 android.debug.IAdbManager#isWirelessDebuggingEnabled。
     * 失败标 UNKNOWN；SDK < 30 标 UNSUPPORTED。
     */
    private fun probeWirelessDebuggingEnabled(supported: Boolean): Pair<ProbeStatus, Boolean> {
        if (!supported) return ProbeStatus.UNSUPPORTED to false

        return try {
            // 1. 通过 ServiceManager.getService("adb") 获取 IBinder
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getService = serviceManagerClass.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, "adb") as? IBinder
                ?: return ProbeStatus.UNKNOWN to false

            // 2. 通过 IAdbManager.Stub.asInterface 拿到代理对象
            val iAdbManagerClass = Class.forName("android.debug.IAdbManager")
            val stubClass = iAdbManagerClass.declaredClasses
                .firstOrNull { it.simpleName == "Stub" }
                ?: return ProbeStatus.UNKNOWN to false
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val manager = asInterface.invoke(null, binder)
                ?: return ProbeStatus.UNKNOWN to false

            // 3. 调用 isWirelessDebuggingEnabled()
            val isEnabledMethod = iAdbManagerClass.getMethod("isWirelessDebuggingEnabled")
            val enabled = isEnabledMethod.invoke(manager) as? Boolean ?: false
            ProbeStatus.KNOWN to enabled
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to reflect IAdbManager.isWirelessDebuggingEnabled", e)
            ProbeStatus.UNKNOWN to false
        }
    }

    /**
     * 执行 `getprop $name`，返回 stdout trim 后的字符串；空串或失败返回 null。
     * 使用 [Process.waitFor] 设置 1.5s 超时，并用 [BufferedReader.use] 关闭流。
     */
    private fun getprop(name: String): String? {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec("getprop $name")
            val text = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readText().trim()
            }
            if (!process.waitFor(TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return null
            }
            text.ifEmpty { null }
        } catch (e: Throwable) {
            Log.w(TAG, "getprop $name failed", e)
            process?.destroyForcibly()
            null
        }
    }

    companion object {
        private const val TAG = "DeviceProbe"
        private const val TIMEOUT_MS = 1500L
    }
}
