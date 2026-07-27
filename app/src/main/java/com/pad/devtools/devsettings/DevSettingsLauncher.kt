package com.pad.devtools.devsettings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast

class DevSettingsLauncher(private val context: Context) {

    /**
     * 打开开发者选项。若 development_settings_enabled == 0，先尝试启用。
     * @return true 表示成功发起跳转
     */
    fun open(): Boolean {
        // 1. 读取 development_settings_enabled
        val enabled = try {
            Settings.Global.getInt(
                context.contentResolver,
                DEVELOPMENT_SETTINGS_ENABLED,
                0
            )
        } catch (e: SecurityException) {
            0
        }

        // 2. 若为 0 且有 WRITE_SECURE_SETTINGS 权限，尝试启用；写入失败不阻断流程
        if (enabled == 0 && hasWriteSecureSettings()) {
            try {
                Settings.Global.putInt(
                    context.contentResolver,
                    DEVELOPMENT_SETTINGS_ENABLED,
                    1
                )
            } catch (_: SecurityException) {
                // 写入失败不阻断流程
            }
        }

        // 3. 发起开发者选项跳转
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return true
        } catch (e: ActivityNotFoundException) {
            // 4. 回退到「关于设备」页面并 Toast 提示
            val fallbackIntent = Intent(Settings.ACTION_DEVICE_INFORMATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(fallbackIntent)
                Toast.makeText(
                    context,
                    "无法打开开发者选项，已跳转到关于设备页面",
                    Toast.LENGTH_LONG
                ).show()
                return true
            } catch (_: ActivityNotFoundException) {
                // 5. 回退也失败
                Toast.makeText(
                    context,
                    "无法打开开发者设置",
                    Toast.LENGTH_LONG
                ).show()
                return false
            }
        }
    }

    private fun hasWriteSecureSettings(): Boolean {
        return context.checkSelfPermission(
            android.Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val DEVELOPMENT_SETTINGS_ENABLED = "development_settings_enabled"
    }
}
