package com.pad.devtools.wirelessadb

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import java.util.concurrent.TimeUnit

/**
 * 无线调试控制器：
 * - Android 11+：打开系统「Wireless debugging」设置 + 反射读取端口
 * - Android < 11：降级为 setprop service.adb.tcp.port
 */
class WirelessAdbController(private val context: Context) {

    /** 是否支持系统级无线调试（Android 11+）。 */
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 30

    /**
     * 打开系统「Wireless debugging」设置 Activity。返回是否成功。
     * SDK >= 30 优先 WIRELESS_DEBUGGING_SETTINGS，回退 ACTION_APPLICATION_DEVELOPMENT_SETTINGS；
     * SDK < 30 直接返回 false。
     */
    fun openWirelessDebuggingSettings(): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        return try {
            val intent = Intent("com.android.settings.WIRELESS_DEBUGGING_SETTINGS")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            // 回退到开发者选项页
            try {
                val fallback = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                true
            } catch (e2: ActivityNotFoundException) {
                Log.w(TAG, "Wireless debugging settings Activity not found", e2)
                false
            }
        }
    }

    /**
     * 读取当前无线调试端口。无则返回 null。
     * SDK >= 30 时反射 IAdbManager#getAdbWirelessPort；
     * 返回值 <= 0 视为未开启。
     */
    fun getPort(): Int? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val manager = AdbServiceReflection.getAdbManager() ?: return null
            val method = manager.javaClass.getMethod("getAdbWirelessPort")
            val port = method.invoke(manager) as? Int ?: return null
            if (port > 0) port else null
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to reflect getAdbWirelessPort", e)
            null
        }
    }

    /**
     * Android < 11 降级路径：设置 ADB TCP 端口（需要 root 或 WRITE_SECURE_SETTINGS）。
     * - setprop service.adb.tcp.port <port>（通常需 root，user 版本会失败）
     * - Settings.Global.putInt("adb_port", port)（需 WRITE_SECURE_SETTINGS，失败不阻断）
     * 返回 setprop 是否 exit code 0。
     */
    fun setLegacyTcpPort(port: Int): Boolean {
        var process: Process? = null
        val setpropOk = try {
            process = Runtime.getRuntime()
                .exec(arrayOf("setprop", "service.adb.tcp.port", port.toString()))
            val exited = process.waitFor(LEGACY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            if (!exited) {
                process.destroyForcibly()
                false
            } else {
                process.exitValue() == 0
            }
        } catch (e: Throwable) {
            Log.w(TAG, "setprop service.adb.tcp.port failed", e)
            process?.destroyForcibly()
            false
        }

        // 同时尝试写入 Settings.Global adb_port（失败不阻断）
        try {
            Settings.Global.putInt(context.contentResolver, "adb_port", port)
        } catch (e: Throwable) {
            Log.w(TAG, "Settings.Global.putInt adb_port failed (expected without WRITE_SECURE_SETTINGS)", e)
        }

        return setpropOk
    }

    companion object {
        private const val TAG = "WirelessAdbController"
        private const val LEGACY_TIMEOUT_MS = 1500L
    }
}
