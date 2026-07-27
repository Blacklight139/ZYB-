package com.pad.devtools.wirelessadb

import android.os.IBinder
import android.util.Log

/**
 * 公共反射工具：获取 [android.debug.IAdbManager] 实例。
 *
 * 反射链：
 *  1. [android.os.ServiceManager.getService] 拿到 "adb" 服务的 [IBinder]
 *  2. `IAdbManager.Stub.asInterface(binder)` 转换为 IAdbManager 代理
 *
 * 任何异常返回 null，调用方需自行处理。
 */
internal object AdbServiceReflection {
    private const val TAG = "AdbServiceReflection"

    /** 拿到 IAdbManager 实例，失败返回 null。 */
    fun getAdbManager(): Any? {
        return try {
            // 1. ServiceManager.getService("adb") -> IBinder
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getService = serviceManagerClass.getMethod("getService", String::class.java)
            val binder = getService.invoke(null, "adb") as? IBinder ?: return null

            // 2. IAdbManager.Stub.asInterface(binder) -> IAdbManager
            val stubClass = Class.forName("android.debug.IAdbManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            asInterface.invoke(null, binder)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to reflect IAdbManager instance", e)
            null
        }
    }
}
