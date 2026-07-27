package com.pad.devtools.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.pad.devtools.detect.BootloaderState
import com.pad.devtools.detect.DeviceState
import com.pad.devtools.detect.FirmwareType
import com.pad.devtools.detect.ProbeStatus
import com.pad.devtools.devsettings.DevSettingsLauncher
import com.pad.devtools.temproot.AdbRootResult
import com.pad.devtools.temproot.FastbootStatus
import com.pad.devtools.temproot.MagiskTempBootStrategy
import com.pad.devtools.temproot.TempBootResult
import com.pad.devtools.temproot.TempRootController
import com.pad.devtools.temproot.TempRootStrategy
import com.pad.devtools.wirelessadb.PairingInfo
import com.pad.devtools.wirelessadb.PairedDevice
import com.pad.devtools.wirelessadb.PairingManager
import com.pad.devtools.wirelessadb.WirelessAdbController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val deviceState by viewModel.deviceState.collectAsState()
    val usbEnabled by viewModel.usbEnabled.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Pad 开发者工具箱") })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DeviceStateCard(
                    state = deviceState,
                    hasPermission = deviceState?.hasWriteSecureSettings == true,
                    onRefresh = viewModel::refresh
                )
            }
            item {
                DebugFunctionsCard(context, viewModel, usbEnabled)
            }
            item {
                WirelessDebugDetailCard(context, deviceState, snackbarHostState, scope)
            }
            item {
                TempRootCard(context, deviceState, snackbarHostState, scope)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 1. 设备状态卡片
// ---------------------------------------------------------------------------

@Composable
private fun DeviceStateCard(
    state: DeviceState?,
    hasPermission: Boolean,
    onRefresh: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "设备状态",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            }

            if (state == null) {
                Text(
                    text = "正在探测…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(Modifier.height(8.dp))
                InfoRow("Android 版本", state.androidVersion)
                InfoRow("SDK", state.sdkInt.toString())
                InfoRow("机型", "${state.manufacturer} ${state.model}")
                InfoRow("固件指纹", state.fingerprint, mono = true)

                HorizontalDivider(Modifier.padding(vertical = 8.dp))

                InfoRow(
                    "Bootloader 状态",
                    when (state.bootloaderState) {
                        BootloaderState.UNLOCKED -> "已解锁"
                        BootloaderState.LOCKED -> "未解锁"
                        BootloaderState.UNKNOWN -> "未知"
                    },
                    color = when (state.bootloaderState) {
                        BootloaderState.UNLOCKED -> MaterialTheme.colorScheme.tertiary
                        BootloaderState.LOCKED -> MaterialTheme.colorScheme.primary
                        BootloaderState.UNKNOWN -> MaterialTheme.colorScheme.outline
                    }
                )
                InfoRow(
                    "固件类型",
                    when (state.firmwareType) {
                        FirmwareType.USER -> "user"
                        FirmwareType.USERDEBUG -> "userdebug"
                        FirmwareType.UNKNOWN -> "未知"
                    }
                )
                InfoRow(
                    "ADB 状态",
                    when (state.adbEnabled) {
                        ProbeStatus.KNOWN -> if (state.adbEnabledValue) "已开启" else "已关闭"
                        ProbeStatus.UNKNOWN -> "未知"
                        ProbeStatus.UNSUPPORTED -> "不支持"
                    }
                )
                InfoRow(
                    "无线调试支持",
                    if (state.wirelessDebuggingSupported) "支持" else "不支持"
                )
                InfoRow(
                    "WRITE_SECURE_SETTINGS",
                    if (hasPermission) "已授予" else "未授予",
                    color = if (hasPermission) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                )
            }

            if (!hasPermission && state != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "提示：未授予 WRITE_SECURE_SETTINGS 权限，部分功能将受限。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    mono: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            fontFamily = if (mono) FontFamily.Monospace else null,
            modifier = Modifier.weight(1f)
        )
    }
}

// ---------------------------------------------------------------------------
// 2. 调试功能入口区
// ---------------------------------------------------------------------------

@Composable
private fun DebugFunctionsCard(
    context: Context,
    viewModel: MainViewModel,
    usbEnabled: Boolean?
) {
    val deviceState by viewModel.deviceState.collectAsState()
    val hasPermission = deviceState?.hasWriteSecureSettings == true
    val devLauncher = remember(context) { DevSettingsLauncher(context) }
    val wirelessController = remember(context) { WirelessAdbController(context) }
    val wirelessSupported = remember(context) { wirelessController.isSupported() }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "调试功能",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // 打开开发者设置
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "打开开发者设置",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { devLauncher.open() }) {
                    Text("打开")
                }
            }

            HorizontalDivider()

            // USB 调试开关
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "USB 调试",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = when {
                            usbEnabled == null -> "需权限"
                            usbEnabled -> "已开启"
                            else -> "已关闭"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (usbEnabled == null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = usbEnabled == true,
                    onCheckedChange = { viewModel.toggleUsbDebug() },
                    enabled = usbEnabled != null
                )
            }

            HorizontalDivider()

            // 打开无线调试设置
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "打开无线调试设置",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!wirelessSupported) {
                        Text(
                            text = "需 Android 11+",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Button(
                    onClick = { wirelessController.openWirelessDebuggingSettings() },
                    enabled = wirelessSupported
                ) {
                    Text("打开")
                }
            }

            if (!hasPermission) {
                Text(
                    text = "USB 调试开关依赖 WRITE_SECURE_SETTINGS 权限",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. 无线调试详情面板
// ---------------------------------------------------------------------------

@Composable
private fun WirelessDebugDetailCard(
    context: Context,
    state: DeviceState?,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val wirelessController = remember(context) { WirelessAdbController(context) }
    val pairingManager = remember(context) { PairingManager(context) }
    val supported = remember(context) { wirelessController.isSupported() }

    var port by remember { mutableStateOf<Int?>(null) }
    var pairingInfo by remember { mutableStateOf<PairingInfo?>(null) }
    var pairedDevices by remember { mutableStateOf<List<PairedDevice>>(emptyList()) }
    var pairedExpanded by remember { mutableStateOf(false) }

    // 降级模式 TCP 端口输入
    var tcpPortText by remember { mutableStateOf("5555") }
    var legacyResult by remember { mutableStateOf<String?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "无线调试详情",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            if (!supported) {
                // 降级 UI：设置 ADB TCP 端口
                Text(
                    text = "不支持系统级无线调试配对，需手动 adb connect。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tcpPortText,
                        onValueChange = { tcpPortText = it.filter { c -> c.isDigit() } },
                        label = { Text("端口号") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val p = tcpPortText.toIntOrNull() ?: 0
                        if (p > 0) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    wirelessController.setLegacyTcpPort(p)
                                }
                                legacyResult = if (ok) "已尝试设置 service.adb.tcp.port=$p"
                                else "setprop 失败（通常需 root 或 WRITE_SECURE_SETTINGS）"
                                snackbarHostState.showSnackbar(legacyResult!!)
                            }
                        }
                    }) {
                        Text("设置")
                    }
                }
                legacyResult?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                return@Card
            }

            // 支持：标准 UI
            LaunchedEffect(state?.probedAt) {
                port = withContext(Dispatchers.IO) { wirelessController.getPort() }
            }
            InfoRow("端口号", port?.toString() ?: "未开启或不可读")

            Spacer(Modifier.height(8.dp))

            // 显示配对码
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "配对码",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    val opened = pairingManager.openPairingActivity()
                    pairingInfo = pairingManager.getPairingInfo()
                    if (!opened) {
                        scope.launch {
                            snackbarHostState.showSnackbar("无法打开配对 Activity")
                        }
                    }
                }) {
                    Text("显示配对码")
                }
            }
            val info = pairingInfo
            if (info != null) {
                Text(
                    text = "Code: ${info.code}  Port: ${info.port}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            } else {
                Text(
                    text = "若未显示配对码，请在系统弹窗中查看",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))

            // 已配对设备
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "已配对设备（${pairedDevices.size}）",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    pairedExpanded = !pairedExpanded
                    if (pairedExpanded) {
                        pairedDevices = pairingManager.getPairedDevices()
                    }
                }) {
                    Text(if (pairedExpanded) "收起" else "展开")
                }
            }
            if (pairedExpanded) {
                if (pairedDevices.isEmpty()) {
                    Text(
                        text = "暂无已配对设备",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    pairedDevices.forEach { d ->
                        Text(
                            text = "${d.name}\n  ${d.address}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. 临时 root 面板
// ---------------------------------------------------------------------------

@Composable
private fun TempRootCard(
    context: Context,
    state: DeviceState?,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val controller = remember(context) { TempRootController(context) }
    val magiskStrategy = remember(context) { MagiskTempBootStrategy(context) }

    val status = remember(state?.probedAt) {
        if (state != null) controller.resolveStrategy(state) else null
    }

    var adbRootResult by remember { mutableStateOf<AdbRootResult?>(null) }
    var fastbootStatus by remember { mutableStateOf<FastbootStatus?>(null) }
    var tempBootResult by remember { mutableStateOf<TempBootResult?>(null) }

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val cacheFile = File(context.cacheDir, "magisk_boot_${System.currentTimeMillis()}.img")
                val ok = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        cacheFile.outputStream().use { output -> input.copyTo(output) }
                        true
                    } ?: false
                }.getOrDefault(false)
                if (!ok) {
                    return@withContext TempBootResult(success = false, output = "无法读取所选文件")
                }
                magiskStrategy.tempBoot(cacheFile.absolutePath)
            }
            tempBootResult = result
            snackbarHostState.showSnackbar(
                if (result.success) "临时引导已发出：${result.output}"
                else "临时引导失败：${result.output}"
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (status?.strategy == TempRootStrategy.DISABLED) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        } else CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "临时 root",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))

            if (status == null) {
                Text(
                    text = "正在分析设备策略…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Card
            }

            InfoRow("策略", status.strategy.name)
            Text(
                text = status.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))

            when (status.strategy) {
                TempRootStrategy.DISABLED -> {
                    Text(
                        text = "当前设备无法执行临时 root（${status.reason}）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TempRootStrategy.ADB_ROOT -> {
                    Button(onClick = {
                        scope.launch {
                            val r = controller.executeAdbRoot()
                            adbRootResult = r
                        }
                    }) {
                        Text("执行 adb root")
                    }
                }

                TempRootStrategy.MAGISK_TEMP_BOOT -> {
                    magiskStrategy.getInstructions().forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                scope.launch {
                                    fastbootStatus = magiskStrategy.detectFastbootMode()
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text("检测 fastboot 模式")
                        }
                        OutlinedButton(onClick = {
                            pickFileLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                        }) {
                            Text("选择 boot.img 并执行临时引导")
                        }
                    }

                    fastbootStatus?.let { fs ->
                        Text(
                            text = "fastboot 检测：${fs.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fs.inFastboot) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                    }

                    tempBootResult?.let { tb ->
                        Text(
                            text = "tempBoot：${tb.output}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tb.success) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "风险说明：不写系统分区、重启失效、不会变砖。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }

    // ADB root 结果对话框
    adbRootResult?.let { result ->
        AlertDialog(
            onDismissRequest = { adbRootResult = null },
            title = { Text(if (result.success) "adb root 执行成功" else "adb root 执行失败") },
            text = {
                Column {
                    Text(
                        text = "结果：${if (result.success) "成功" else "失败"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "uid：${result.uid.ifEmpty { "(空)" }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "输出：\n${result.output}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { adbRootResult = null }) { Text("关闭") }
            }
        )
    }
}
