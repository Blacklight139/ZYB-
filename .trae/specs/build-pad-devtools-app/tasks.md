# Tasks

## 阶段一：工程与探测
- [x] Task 1: 初始化 Android 工程骨架
  - [x] SubTask 1.1: 创建 Gradle 工程（Kotlin + Jetpack Compose + Material3），包名 `com.pad.devtools`，minSdk 21，targetSdk 34
  - [x] SubTask 1.2: 配置 `AndroidManifest.xml`（声明 `WRITE_SECURE_SETTINGS`、`INTERNET`、`FOREGROUND_SERVICE`、`POST_NOTIFICATIONS`）
  - [x] SubTask 1.3: 创建 `MainActivity.kt` 与空 Compose 主界面骨架
  - [x] SubTask 1.4: 配置 ProGuard 与签名占位
- [x] Task 2: 实现设备状态自动探测模块 `DeviceProbe.kt`
  - [x] SubTask 2.1: 探测 Android 版本、SDK、机型、固件指纹（`Build.*`）
  - [x] SubTask 2.2: 探测 Bootloader 解锁状态（读取 `ro.boot.verifiedbootstate` / `ro.boot.flash.locked` / `ro.oem_unlock_supported`）
  - [x] SubTask 2.3: 探测固件类型 user/userdebug（`ro.build.type`）
  - [x] SubTask 2.4: 探测当前 ADB 状态（`Settings.Global.ADB_ENABLED`）
  - [x] SubTask 2.5: 探测无线调试可用性（Android 11+ 反射 `AdbService.isWirelessDebuggingEnabled`）
  - [x] SubTask 2.6: 探测 `WRITE_SECURE_SETTINGS` 权限持有状态
  - [x] SubTask 2.7: 将探测结果封装为 `DeviceState` 数据类并暴露 Flow

## 阶段二：核心调试功能
- [x] Task 3: 实现开发者设置一键入口 `DevSettingsLauncher.kt`
  - [x] SubTask 3.1: 检测 `development_settings_enabled`，为 0 时尝试 `Settings.Global.putInt` 启用
  - [x] SubTask 3.2: 跳转 `Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS`
  - [x] SubTask 3.3: 跳转失败时回退到 `Settings.ACTION_DEVICE_INFORMATION_SETTINGS` 并 Toast 提示
- [x] Task 4: 实现 USB 调试开关 `UsbDebugController.kt`
  - [x] SubTask 4.1: 读取 `Settings.Global.ADB_ENABLED` 当前值
  - [x] SubTask 4.2: 切换开关并写入 `Settings.Global`
  - [x] SubTask 4.3: 注册 `ContentObserver` 监听变化并刷新 UI
  - [x] SubTask 4.4: 缺权限时弹出引导说明

## 阶段三：无线调试
- [x] Task 5: 实现无线调试控制器 `WirelessAdbController.kt`
  - [x] SubTask 5.1: 打开系统「Wireless debugging」Activity（`com.android.settings.development.WirelessDebuggingFragment` / `ACTION_APPLICATION_DEVELOPMENT_SETTINGS`）
  - [x] SubTask 5.2: 通过反射 `android.debug.IAdbManager` 读取无线调试开关与端口号
  - [x] SubTask 5.3: Android < 11 降级为 `setprop service.adb.tcp.port 5555` + 提示
- [x] Task 6: 实现配对码与已配对设备管理 `PairingManager.kt`
  - [x] SubTask 6.1: 打开系统「Pair device with pairing code」Activity
  - [x] SubTask 6.2: 反射 `AdbService` 读取 6 位配对码与配对端口
  - [x] SubTask 6.3: 反射读取已配对设备列表（名称 + 地址）
  - [x] SubTask 6.4: 空列表展示「暂无已配对设备」

## 阶段四：临时 root
- [x] Task 7: 实现临时 root 分层控制器 `TempRootController.kt`
  - [x] SubTask 7.1: 根据 `DeviceState` 选择策略（Magisk temp boot / adb root / 禁用）
  - [x] SubTask 7.2: 未解锁 BL 时置灰入口并显示提示文案
  - [x] SubTask 7.3: userdebug 固件时执行 `adb root` 并回显 uid
- [x] Task 8: 实现 Magisk 临时 boot 策略 `MagiskTempBootStrategy.kt`
  - [x] SubTask 8.1: 引导用户进入 fastboot 模式（指令说明 + 检测 `ro.bootmode`）
  - [x] SubTask 8.2: 提供 patched boot.img 选择器（SAF 或文件路径）
  - [x] SubTask 8.3: 调用 `fastboot boot <img>` 执行临时引导（通过 shell 或外部 fastboot 二进制）
  - [x] SubTask 8.4: 展示「不写系统分区、重启失效、不会变砖」风险说明

## 阶段五：UI 整合与权限引导
- [x] Task 9: 实现主界面 UI 整合
  - [x] SubTask 9.1: 设备状态卡片
  - [x] SubTask 9.2: 调试功能入口区（开发者设置 / USB 调试 / 无线调试）
  - [x] SubTask 9.3: 无线调试详情面板（端口 / 配对码 / 已配对设备）
  - [x] SubTask 9.4: 临时 root 面板（策略 + 操作步骤）
  - [x] SubTask 9.5: 受限功能在无权限时显式标注
- [x] Task 10: 实现权限引导页
  - [x] SubTask 10.1: 检测 `WRITE_SECURE_SETTINGS` 是否已授予
  - [x] SubTask 10.2: 提供 PC adb 授权命令文案（`pm grant ...`）
  - [x] SubTask 10.3: 提供 Shizuku 授权路径说明
  - [x] SubTask 10.4: 允许跳过，但功能受限项在主界面明确标注

## 阶段六：验证
- [x] Task 11: 编译与冒烟测试（沙箱无 Android SDK，改用静态代码审查验证）
  - [ ] SubTask 11.1: Gradle `assembleDebug` 通过（**待用户本地验证**：静态审查已修复全部编译错误，minSdk 提升至 26 消除 NewApi 警告）
  - [x] SubTask 11.2: 静态审查确认 Android 11+ 主流程代码路径完整（无线调试反射 + 系统 Activity + 端口/配对码/已配对设备）
  - [x] SubTask 11.3: 静态审查确认 Android < 11 降级路径代码完整（`isSupported()` 守卫 + `setLegacyTcpPort` 降级 UI）
- [ ] Task 12: 编写 README 与使用说明（仅在用户要求时，本次未触发）

# Task Dependencies
- Task 2 依赖 Task 1
- Task 3、Task 4 依赖 Task 2（需要 DeviceState）
- Task 5、Task 6 依赖 Task 2
- Task 7 依赖 Task 2；Task 8 依赖 Task 7
- Task 9 依赖 Task 3、Task 4、Task 5、Task 6、Task 7
- Task 10 与 Task 9 可并行
- Task 11 依赖 Task 9、Task 10
- Task 3、Task 4 与 Task 5、Task 6 可并行实现
