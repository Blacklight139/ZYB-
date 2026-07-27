package com.pad.devtools.temproot

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class FastbootStatus(
    val inFastboot: Boolean,
    val detail: String
)

data class TempBootResult(
    val success: Boolean,
    val output: String
)

class MagiskTempBootStrategy(private val context: Context) {

    /**
     * 检测设备是否处于 fastboot 模式。
     *
     * 读取 `getprop ro.bootmode` 与 `getprop ro.boot.mode`，任一为 "fastboot" 视为已进入。
     * getprop 命令 1.5s 超时。
     */
    suspend fun detectFastbootMode(): FastbootStatus = withContext(Dispatchers.IO) {
        val mode1 = getprop("ro.bootmode")
        val mode2 = getprop("ro.boot.mode")
        val mode = listOfNotNull(mode1, mode2).firstOrNull { it.isNotBlank() } ?: ""

        val inFastboot = mode1 == "fastboot" || mode2 == "fastboot"
        val detail = if (inFastboot) {
            "设备处于 fastboot 模式"
        } else {
            "当前模式: $mode，请重启到 fastboot（电源+音量减）"
        }

        FastbootStatus(inFastboot = inFastboot, detail = detail)
    }

    /**
     * 执行 `fastboot boot <imgPath>` 临时引导。
     *
     * - imgPath 非空且文件存在才执行，否则返回失败
     * - 30s 超时（fastboot boot 较慢）
     * - exit code == 0 视为成功
     * - 失败由 UI 提示用户在 PC 上执行
     */
    suspend fun tempBoot(imgPath: String): TempBootResult = withContext(Dispatchers.IO) {
        if (imgPath.isBlank() || !File(imgPath).exists()) {
            return@withContext TempBootResult(success = false, output = "镜像文件不存在")
        }

        var process: Process? = null
        try {
            process = Runtime.getRuntime().exec(arrayOf("sh", "-c", "fastboot boot '$imgPath'"))

            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            val stderr = process.errorStream.bufferedReader().use { it.readText() }

            val finished = process.waitFor(BOOT_TIMEOUT_S, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@withContext TempBootResult(
                    success = false,
                    output = (stdout + stderr).trim().ifEmpty { "fastboot boot 执行超时" }
                )
            }

            val exitCode = process.exitValue()
            val combined = (stdout + stderr).trim()
            TempBootResult(
                success = exitCode == 0,
                output = combined.ifEmpty { if (exitCode == 0) "fastboot boot 已发出" else "fastboot 失败，exit=$exitCode" }
            )
        } catch (e: Throwable) {
            process?.destroyForcibly()
            TempBootResult(
                success = false,
                output = e.message ?: e::class.java.simpleName
            )
        }
    }

    /**
     * 提供给 UI 的操作步骤文案。
     */
    fun getInstructions(): List<String> = listOf(
        "1. 确保设备 Bootloader 已解锁",
        "2. 准备 Magisk patched boot.img（可用 Magisk APP 对当前 boot.img 进行 patch）",
        "3. 重启设备进入 fastboot 模式（关机后按 电源 + 音量减）",
        "4. 选择 patched boot.img 文件",
        "5. 点击「执行临时引导」，等待设备重启进入临时 root 系统",
        "注意：此操作不写系统分区，重启后失效，不会变砖"
    )

    /**
     * 执行 `getprop $name`，返回 stdout trim 后的字符串；空串或失败返回 null。
     * 复用 DeviceProbe 同款超时与流处理风格。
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
            process?.destroyForcibly()
            null
        }
    }

    companion object {
        private const val TIMEOUT_MS = 1500L
        private const val BOOT_TIMEOUT_S = 30L
    }
}
