package com.pad.devtools.temproot

import android.content.Context
import com.pad.devtools.detect.DeviceState
import com.pad.devtools.detect.BootloaderState
import com.pad.devtools.detect.FirmwareType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

enum class TempRootStrategy {
    DISABLED,              // 设备不支持，入口置灰
    MAGISK_TEMP_BOOT,      // 已解锁 BL，走 fastboot boot
    ADB_ROOT               // userdebug 固件，走 adb root
}

data class TempRootStatus(
    val strategy: TempRootStrategy,
    val reason: String,         // 文案：为何可用 / 为何禁用
    val canProceed: Boolean
)

data class AdbRootResult(
    val success: Boolean,
    val output: String,
    val uid: String          // `id` 命令输出
)

class TempRootController(private val context: Context) {

    /**
     * 根据 [DeviceState] 选择临时 root 策略。
     *
     * 优先级：
     * 1. userdebug 固件 → ADB_ROOT
     * 2. 已解锁 BL → MAGISK_TEMP_BOOT
     * 3. 未解锁 BL → DISABLED
     * 4. BL 状态未知 → DISABLED（保守）
     */
    fun resolveStrategy(state: DeviceState): TempRootStatus {
        val strategy: TempRootStrategy
        val reason: String

        when {
            state.firmwareType == FirmwareType.USERDEBUG -> {
                strategy = TempRootStrategy.ADB_ROOT
                reason = "userdebug 固件，可使用 adb root 直接提权"
            }
            state.bootloaderState == BootloaderState.UNLOCKED -> {
                strategy = TempRootStrategy.MAGISK_TEMP_BOOT
                reason = "Bootloader 已解锁，可临时引导 Magisk"
            }
            state.bootloaderState == BootloaderState.LOCKED -> {
                strategy = TempRootStrategy.DISABLED
                reason = "此设备未解锁 BL，无法安全获取临时 root"
            }
            else -> {
                strategy = TempRootStrategy.DISABLED
                reason = "Bootloader 状态未知，为安全起见禁用临时 root"
            }
        }

        return TempRootStatus(
            strategy = strategy,
            reason = reason,
            canProceed = strategy != TempRootStrategy.DISABLED
        )
    }

    /**
     * userdebug 路径：执行 `adb root && id`，返回执行结果与当前 uid。
     * 5s 超时；exit code == 0 视为成功；任何异常视为失败。
     */
    suspend fun executeAdbRoot(): AdbRootResult = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            process = Runtime.getRuntime().exec(arrayOf("sh", "-c", "adb root && id"))

            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            val stderr = process.errorStream.bufferedReader().use { it.readText() }

            val finished = process.waitFor(ROOT_TIMEOUT_S, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@withContext AdbRootResult(
                    success = false,
                    output = (stdout + stderr).trim().ifEmpty { "adb root 执行超时" },
                    uid = ""
                )
            }

            val exitCode = process.exitValue()
            val combined = (stdout + stderr).trim()
            val success = exitCode == 0

            // 简化做法：直接把整个 output 当 uid 字段返回
            AdbRootResult(
                success = success,
                output = combined,
                uid = combined
            )
        } catch (e: Throwable) {
            process?.destroyForcibly()
            AdbRootResult(
                success = false,
                output = e.message ?: e::class.java.simpleName,
                uid = ""
            )
        }
    }

    companion object {
        private const val ROOT_TIMEOUT_S = 5L
    }
}
