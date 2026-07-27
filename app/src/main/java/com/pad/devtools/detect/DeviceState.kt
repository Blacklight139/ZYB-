package com.pad.devtools.detect

enum class BootloaderState { UNLOCKED, LOCKED, UNKNOWN }
enum class FirmwareType { USER, USERDEBUG, UNKNOWN }
enum class ProbeStatus { KNOWN, UNKNOWN, UNSUPPORTED }

data class DeviceState(
    val androidVersion: String,        // Build.VERSION.RELEASE
    val sdkInt: Int,                   // Build.VERSION.SDK_INT
    val model: String,                 // Build.MODEL
    val manufacturer: String,          // Build.MANUFACTURER
    val fingerprint: String,           // Build.FINGERPRINT
    val bootloaderState: BootloaderState,
    val firmwareType: FirmwareType,
    val adbEnabled: ProbeStatus,       // 来自 Settings.Global.ADB_ENABLED
    val adbEnabledValue: Boolean,      // 实际值（若 KNOWN）
    val wirelessDebuggingSupported: Boolean,  // SDK >= 30
    val wirelessDebuggingEnabled: ProbeStatus,
    val wirelessDebuggingEnabledValue: Boolean,
    val hasWriteSecureSettings: Boolean,
    val probedAt: Long                 // System.currentTimeMillis()
)
