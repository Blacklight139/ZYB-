package com.pad.devtools.usbdebug

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class UsbDebugController(private val context: Context) {

    private var observer: ContentObserver? = null

    /** 读取当前 ADB_ENABLED。缺权限返回 null。 */
    fun isEnabled(): Boolean? {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                0
            ) == 1
        } catch (e: SecurityException) {
            null
        }
    }

    /** 切换 ADB_ENABLED。返回是否成功。 */
    fun setEnabled(enabled: Boolean): Boolean {
        return try {
            Settings.Global.putInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                if (enabled) 1 else 0
            )
        } catch (e: SecurityException) {
            false
        }
    }

    /** 切换为相反状态。返回切换后的新值，失败返回 null。 */
    fun toggle(): Boolean? {
        val current = isEnabled() ?: return null
        val target = !current
        val ok = setEnabled(target)
        return if (ok) target else null
    }

    /** 注册 ContentObserver 监听 ADB_ENABLED 变化。 */
    fun registerObserver(callback: () -> Unit) {
        // 若已存在先注销，避免重复注册
        unregisterObserver()
        val handler = Handler(Looper.getMainLooper())
        val newObserver = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                callback()
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
            false,
            newObserver
        )
        observer = newObserver
    }

    /** 注销 observer。 */
    fun unregisterObserver() {
        observer?.let {
            context.contentResolver.unregisterContentObserver(it)
        }
        observer = null
    }
}
