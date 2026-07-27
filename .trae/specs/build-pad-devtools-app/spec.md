# Pad 开发者设置工具箱 Spec

## Why
用户的 pad 在一次系统更新后无法进入「开发者选项」界面，导致无法使用 USB 调试与无线调试等关键能力。需要一个安装在 pad 上的 Android 应用，能够一键直达开发者设置、切换 USB 调试、管理无线调试（端口/配对码/已配对设备），并提供在条件允许时的临时 root 能力，规避系统更新后入口丢失的问题。

## What Changes
- 新建 Android 原生应用工程（Kotlin + Jetpack Compose）
- 新增「设备状态自动探测」模块：检测 Android 版本、Bootloader 解锁状态、调试可用性、是否 userdebug 固件
- 新增「开发者设置入口」：一键跳转 `Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS`，并支持回到桌面后自动重开
- 新增「USB 调试开关」：读取与切换 `Settings.Global.ADB_ENABLED`，并在状态变化时刷新
- 新增「无线调试（ADB over Wi-Fi）」模块：
  - 打开/关闭无线调试（Android 11+ 走 `adb tcpip`/系统 Wireless debugging；低版本走 `setprop service.adb.tcp.port`）
  - 读取端口号（解析 `adb get-state` + `ServiceManager` 或反射 `AdbService`）
  - 展示配对码与配对界面入口（Android 11+ Wireless debugging 配对 Activity）
  - 列出已配对设备
- 新增「临时 root」模块（推荐分层方案）：
  - 已解锁 BL：通过 `fastboot boot` 临时引导 Magisk patched boot.img，不写系统分区，重启失效
  - 未解锁 BL：禁用 root 入口并提示风险，不执行任何危险操作
  - userdebug 固件：提供 `adb root` 一键提权入口
- 新增统一的 UI 主界面与权限申请流程（WRITE_SECURE_SETTINGS / 通知 / 前台服务）
- **BREAKING**：无（全新项目）

## Impact
- Affected specs: 无（首次立项）
- Affected code: 全新工程 `/workspace/app/`，包含以下模块
  - `app/src/main/java/com/pad/devtools/MainActivity.kt`
  - `app/src/main/java/com/pad/devtools/detect/DeviceProbe.kt`
  - `app/src/main/java/com/pad/devtools/devsettings/DevSettingsLauncher.kt`
  - `app/src/main/java/com/pad/devtools/usbdebug/UsbDebugController.kt`
  - `app/src/main/java/com/pad/devtools/wirelessadb/WirelessAdbController.kt`
  - `app/src/main/java/com/pad/devtools/wirelessadb/PairingManager.kt`
  - `app/src/main/java/com/pad/devtools/temproot/TempRootController.kt`
  - `app/src/main/java/com/pad/devtools/temproot/MagiskTempBootStrategy.kt`
  - `app/src/main/res/` 布局与字符串资源
  - `app/src/main/AndroidManifest.xml`

## ADDED Requirements

### Requirement: 设备状态自动探测
系统 SHALL 在应用启动时自动探测 pad 的关键状态，包括 Android 版本、SDK、Bootloader 解锁状态、固件类型（user/userdebug）、当前 ADB 状态、无线调试可用性，并以卡片形式展示给用户。

#### Scenario: 正常启动
- **WHEN** 用户首次打开应用
- **THEN** 应用在 2 秒内完成设备探测并展示结果卡片
- **AND** 每项状态以「已知 / 未知 / 不支持」三种显式状态呈现，不静默失败

#### Scenario: 缺少权限
- **WHEN** 应用缺少 `WRITE_SECURE_SETTINGS` 权限
- **THEN** 探测结果中对应项标记为「未知」并显示「授予权限」按钮，不崩溃

### Requirement: 开发者设置一键入口
系统 SHALL 提供一个按钮，点击后直接打开系统「开发者选项」Activity，绕过「设置 → 系统 → 关于手机 → 连续点击版本号 7 次」的复杂路径。

#### Scenario: 系统更新后入口丢失
- **WHEN** pad 系统更新导致开发者选项被重置为关闭
- **THEN** 应用点击「打开开发者设置」时，若检测到 `development_settings_enabled == 0`，先通过 `Settings.Global.putInt` 启用，再跳转 Activity
- **AND** 跳转失败时回退到「关于手机」页面并提示用户

### Requirement: USB 调试开关
系统 SHALL 提供读取与切换 USB 调试状态的能力，并实时反映开关变化。

#### Scenario: 切换 USB 调试
- **WHEN** 用户点击「USB 调试」开关
- **THEN** 应用通过 `Settings.Global.putInt(ADB_ENABLED, ...)` 切换状态
- **AND** 在 1 秒内刷新 UI 显示新状态
- **AND** 若无 `WRITE_SECURE_SETTINGS` 权限，弹出引导授权说明

### Requirement: 无线调试（ADB over Wi-Fi）
系统 SHALL 提供无线调试的完整管理能力，包括开关、端口号读取、配对码展示、已配对设备列表。

#### Scenario: Android 11+ 打开无线调试
- **WHEN** 用户在 Android 11+ 设备上点击「打开无线调试」
- **THEN** 应用打开系统「Wireless debugging」设置 Activity，让用户在系统中开启
- **AND** 同时通过反射读取 `AdbService` 获取当前端口号并展示

#### Scenario: 读取配对码
- **WHEN** 用户点击「显示配对码」
- **THEN** 应用打开系统「Pair device with pairing code」Activity
- **AND** 在应用内展示从 `AdbService` 反射读取到的 6 位配对码与端口号

#### Scenario: 列出已配对设备
- **WHEN** 用户点击「已配对设备」
- **THEN** 应用展示从 `AdbService` 反射读取到的已配对设备列表（名称 + 地址）
- **AND** 列表为空时显示「暂无已配对设备」

#### Scenario: 低版本 Android 降级
- **WHEN** 设备 Android 版本 < 11
- **THEN** 无线调试模块降级为「设置 ADB TCP 端口 + 提示用户执行 adb connect」
- **AND** 明确告知不支持系统级无线调试配对

### Requirement: 临时 root（分层方案）
系统 SHALL 根据设备 Bootloader 解锁状态自动选择临时 root 策略，并在不支持时禁用入口。

#### Scenario: 已解锁 BL 的临时 root
- **WHEN** 设备探测结果显示 Bootloader 已解锁
- **THEN** 「临时 root」入口可点击，点击后展示操作步骤
- **AND** 应用引导用户进入 fastboot 模式，通过 `fastboot boot magisk_patched.img` 临时引导
- **AND** 明确告知：不写系统分区、重启后失效、不会变砖
- **AND** 应用不内置 Magisk 镜像，由用户提供或从设备当前 boot 备份并 patch

#### Scenario: 未解锁 BL 的临时 root
- **WHEN** 设备探测结果显示 Bootloader 未解锁
- **THEN** 「临时 root」入口置灰并显示「此设备未解锁 BL，无法安全获取临时 root」
- **AND** 不执行任何提权操作

#### Scenario: userdebug 固件提权
- **WHEN** 设备探测结果显示为 userdebug 固件
- **THEN** 额外展示「adb root 一键提权」按钮，点击后通过 shell 执行 `adb root`
- **AND** 显示提权结果与当前 shell uid

### Requirement: 权限与引导
系统 SHALL 在首次启动时引导用户授予 `WRITE_SECURE_SETTINGS` 权限（通过 adb 命令或 Shizuku），并解释每项权限的用途。

#### Scenario: 首次权限引导
- **WHEN** 用户首次打开应用且未授予 `WRITE_SECURE_SETTINGS`
- **THEN** 展示权限引导页，提供两条路径：1) PC adb 授权；2) Shizuku 授权
- **AND** 用户可跳过，但功能受限项在主界面明确标注
