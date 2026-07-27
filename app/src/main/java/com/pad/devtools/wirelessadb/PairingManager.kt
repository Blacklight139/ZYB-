package com.pad.devtools.wirelessadb

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

data class PairedDevice(
    val name: String,
    val address: String    // "192.168.1.5:37123"
)

data class PairingInfo(
    val code: String,      // 6 位配对码
    val port: Int          // 配对端口
)

/**
 * 配对码与已配对设备管理。
 * - SDK >= 30：反射 IAdbManager 读取配对码 / 端口 / 已配对设备
 * - 配对码是一次性的，系统通常不允许应用直接读取；反射失败返回 null
 */
class PairingManager(private val context: Context) {

    /**
     * 打开系统「Pair device with pairing code」Activity。返回是否成功。
     * SDK >= 30 时尝试 ADB_PAIRING_ACTIVITY；SDK < 30 返回 false。
     */
    fun openPairingActivity(): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        return try {
            val intent = Intent("com.android.settings.ADB_PAIRING_ACTIVITY")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "ADB_PAIRING_ACTIVITY not found", e)
            false
        }
    }

    /**
     * 反射读取当前配对码与配对端口。无则返回 null。
     * 配对码是一次性的，系统通常不允许应用直接读取；
     * 反射失败时返回 null，UI 提示「请在系统弹窗中查看配对码」。
     */
    fun getPairingInfo(): PairingInfo? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val manager = AdbServiceReflection.getAdbManager() ?: return null
            val managerClass = manager.javaClass

            // 端口：优先 getAdbWirelessPort，回退 getAdbWifiPort
            val port = readInt(managerClass, manager, "getAdbWirelessPort")
                ?: readInt(managerClass, manager, "getAdbWifiPort")
                ?: return null

            // 配对码：尝试 getPairingCode 或类似方法；不存在则返回 null
            val code = readPairingCode(managerClass, manager) ?: return null

            PairingInfo(code = code, port = port)
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to reflect pairing info", e)
            null
        }
    }

    /**
     * 反射读取已配对设备列表。失败返回空列表。
     * getPairedDevices() 可能返回 List 或 Map，均做兼容处理。
     */
    fun getPairedDevices(): List<PairedDevice> {
        if (Build.VERSION.SDK_INT < 30) return emptyList()
        return try {
            val manager = AdbServiceReflection.getAdbManager() ?: return emptyList()
            val method = manager.javaClass.getMethod("getPairedDevices")
            val result = method.invoke(manager) ?: return emptyList()

            val items: List<Any> = when (result) {
                is List<*> -> result.filterNotNull()
                is Map<*, *> -> result.values.filterNotNull()
                else -> return emptyList()
            }

            items.mapNotNull { toPairedDevice(it) }
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to reflect paired devices", e)
            emptyList()
        }
    }

    /** 反射调用无参 int 方法，<= 0 视为无效返回 null。 */
    private fun readInt(clazz: Class<*>, instance: Any, methodName: String): Int? {
        return try {
            val method = clazz.getMethod(methodName)
            val value = method.invoke(instance) as? Int ?: return null
            if (value > 0) value else null
        } catch (e: Throwable) {
            null
        }
    }

    /** 尝试多个候选方法名读取配对码。 */
    private fun readPairingCode(clazz: Class<*>, instance: Any): String? {
        for (name in PAIRING_CODE_METHODS) {
            try {
                val method = clazz.getMethod(name)
                val code = method.invoke(instance) as? String
                if (!code.isNullOrEmpty()) return code
            } catch (e: Throwable) {
                // 尝试下一个候选方法名
            }
        }
        return null
    }

    /** 将单个已配对设备对象转换为 [PairedDevice]。 */
    private fun toPairedDevice(item: Any): PairedDevice? {
        val clazz = item.javaClass
        val name = readStringMethod(clazz, item, "getName")
            ?: readStringField(clazz, item, "name")
            ?: "Unknown"
        val address = readStringMethod(clazz, item, "getAddress")
            ?: readStringField(clazz, item, "address")
            ?: return null
        return PairedDevice(name = name, address = address)
    }

    private fun readStringMethod(clazz: Class<*>, instance: Any, name: String): String? {
        return try {
            clazz.getMethod(name).invoke(instance) as? String
        } catch (e: Throwable) {
            null
        }
    }

    private fun readStringField(clazz: Class<*>, instance: Any, name: String): String? {
        return try {
            val field = clazz.getDeclaredField(name)
            field.isAccessible = true
            field.get(instance) as? String
        } catch (e: Throwable) {
            null
        }
    }

    companion object {
        private const val TAG = "PairingManager"
        private val PAIRING_CODE_METHODS = arrayOf("getPairingCode", "getPairingCodeString")
    }
}
