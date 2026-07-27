package com.pad.devtools.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pad.devtools.detect.DeviceProbe
import com.pad.devtools.detect.DeviceState
import com.pad.devtools.usbdebug.UsbDebugController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 主界面 ViewModel：
 * - 持有 [DeviceProbe] 与 [UsbDebugController]（均以 applicationContext 初始化）
 * - 暴露设备探测结果、加载状态、USB 调试开关状态
 * - 协程在 [viewModelScope] 中执行，配置变更后自动取消
 */
class MainViewModel : ViewModel() {

    private lateinit var deviceProbe: DeviceProbe
    private lateinit var usbController: UsbDebugController

    private val _deviceState = MutableStateFlow<DeviceState?>(null)
    val deviceState: StateFlow<DeviceState?> = _deviceState.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _usbEnabled = MutableStateFlow<Boolean?>(null)
    val usbEnabled: StateFlow<Boolean?> = _usbEnabled.asStateFlow()

    /**
     * 用 applicationContext 初始化 probe/controller，并触发首次探测。
     * 必须在 Activity onCreate 中调用一次。
     */
    fun init(context: Context) {
        if (::deviceProbe.isInitialized && ::usbController.isInitialized) return
        val appContext = context.applicationContext
        deviceProbe = DeviceProbe(appContext)
        usbController = UsbDebugController(appContext)
        // 初次同步读取 USB 调试状态（null 表示缺权限）
        _usbEnabled.value = usbController.isEnabled()
        refresh()
    }

    /** 重新探测设备状态。 */
    fun refresh() {
        if (!::deviceProbe.isInitialized) return
        _loading.value = true
        viewModelScope.launch {
            val state = deviceProbe.probe()
            _deviceState.value = state
            _loading.value = false
            // 同步刷新 USB 调试状态（可能与系统设置页同步变化）
            _usbEnabled.value = usbController.isEnabled()
        }
    }

    /**
     * 切换 USB 调试开关。结果写入 [_usbEnabled]：
     * - true/false：切换成功后的新值
     * - null：缺权限或失败，UI 据此提示「需权限」
     */
    fun toggleUsbDebug() {
        if (!::usbController.isInitialized) return
        viewModelScope.launch {
            val result = usbController.toggle()
            _usbEnabled.value = result
        }
    }

    /**
     * 注册 ADB_ENABLED ContentObserver。
     * 回调由 controller 内部 Handler 投递到主线程，可直接 setValue。
     */
    fun registerUsbObserver() {
        if (!::usbController.isInitialized) return
        usbController.registerObserver {
            _usbEnabled.value = usbController.isEnabled()
        }
    }

    /** 注销 observer，避免泄露。 */
    fun unregisterUsbObserver() {
        if (!::usbController.isInitialized) return
        usbController.unregisterObserver()
    }
}
