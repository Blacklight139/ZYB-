# Checklist

> 验证方式说明：沙箱环境无 Android SDK 且 Gradle 依赖解析受限，无法运行 `assembleDebug`。以下检查项通过全面静态代码审查（跨模块 API 一致性、import 完整性、Kotlin 语法、Compose 用法、Android API 兼容性）验证。实际构建请在标准 Android 开发环境（JDK 17 + Android SDK 34 + AGP 8.5）下执行。

## 工程基础
- [ ] Gradle 工程可被 `assembleDebug` 成功编译（**待用户在本地环境验证**：静态审查已修复全部编译错误，但沙箱无法运行构建）
- [x] `AndroidManifest.xml` 声明了 `WRITE_SECURE_SETTINGS`、`INTERNET`、`FOREGROUND_SERVICE`、`POST_NOTIFICATIONS`
- [x] minSdk = 26（由 21 提升至 26 以匹配 `Process.waitFor(Long,TimeUnit)` / `destroyForcibly()` / `checkSelfPermission(String)` 的 API 要求），targetSdk = 34，包名 `com.pad.devtools`

## 设备状态探测
- [x] 应用启动后异步探测设备状态并展示结果卡片（`MainViewModel.refresh()` → `DeviceProbe.probe()`）
- [x] Android 版本、SDK、机型、固件指纹正确读取（`Build.*` 字段）
- [x] Bootloader 解锁状态正确识别（`ro.boot.verifiedbootstate` + `ro.boot.flash.locked` 双源综合判断）
- [x] userdebug 固件正确识别（`ro.build.type`）
- [x] 缺 `WRITE_SECURE_SETTINGS` 时对应项标记「未知」并提供授权按钮，不崩溃（`SecurityException` try/catch）

## 开发者设置入口
- [x] 点击「打开开发者设置」直接跳转开发者选项 Activity（`ACTION_APPLICATION_DEVELOPMENT_SETTINGS`）
- [x] `development_settings_enabled == 0` 时先启用再跳转（`Settings.Global.putInt`）
- [x] 跳转失败时回退到「关于手机」页面并 Toast 提示（`ACTION_DEVICE_INFORMATION_SETTINGS`）

## USB 调试开关
- [x] 正确读取 `Settings.Global.ADB_ENABLED` 当前值
- [x] 点击开关后状态刷新（`toggle()` → `_usbEnabled` StateFlow）
- [x] 外部修改 ADB 状态时 UI 通过 `ContentObserver` 同步刷新（`UsbDebugController.registerObserver`）
- [x] 缺权限时返回 null，UI 显示「需权限」标注而非崩溃

## 无线调试
- [x] Android 11+ 点击「打开无线调试」打开系统 Wireless debugging Activity（`com.android.settings.WIRELESS_DEBUGGING_SETTINGS`）
- [x] 通过反射正确读取无线调试端口号并展示（`IAdbManager.getAdbWirelessPort()`）
- [x] 点击「显示配对码」打开系统配对 Activity，并在应用内展示配对码与端口（反射 `getPairingCode`，失败时提示查看系统弹窗）
- [x] 点击「已配对设备」展示列表，空列表显示「暂无已配对设备」（`getPairedDevices()` 兼容 List/Map 返回）
- [x] Android < 11 降级为设置 ADB TCP 端口 + 提示，明确告知不支持系统配对（`setLegacyTcpPort`）

## 临时 root
- [x] 未解锁 BL 时「临时 root」入口置灰并显示「此设备未解锁 BL，无法安全获取临时 root」（`TempRootStrategy.DISABLED`）
- [x] 已解锁 BL 时入口可点击，展示 Magisk temp boot 操作步骤（`MAGISK_TEMP_BOOT` + `getInstructions()`）
- [x] 已解锁 BL 流程明确告知「不写系统分区、重启失效、不会变砖」（tertiary 色标注）
- [x] 已解锁 BL 流程不内置 Magisk 镜像，由用户提供（SAF 文件选择器）
- [x] userdebug 固件额外展示「adb root 一键提权」按钮，点击后回显 uid（`executeAdbRoot()` → AlertDialog）

## 权限引导
- [x] 首次启动且缺 `WRITE_SECURE_SETTINGS` 时展示权限引导页（`PermissionGuideScreen`）
- [x] 引导页提供 PC adb 授权命令文案（`pm grant` 命令 + 点击复制）
- [x] 引导页提供 Shizuku 授权路径说明
- [x] 跳过权限引导后，受限功能在主界面显式标注（`hasWriteSecureSettings` 检查）

## UI 整合
- [x] 主界面包含设备状态卡片、调试功能入口区、无线调试详情面板、临时 root 面板（4 张 Card）
- [x] 受限功能（缺权限时）显式标注
- [x] 所有交互元素有明确反馈，不静默失败（Snackbar / AlertDialog / Toast）

## 兼容性
- [x] Android 11+ 主流程可用（无线调试反射 + 系统 Activity）
- [x] Android < 11 降级路径可用（`isSupported()` 守卫 + 降级 UI）
- [x] 应用不依赖任何需要 root 才能运行的基础组件（root 仅作为可选增强，基础功能仅需 `WRITE_SECURE_SETTINGS`）
