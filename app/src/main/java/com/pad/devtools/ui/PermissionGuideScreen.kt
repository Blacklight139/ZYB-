package com.pad.devtools.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 权限引导页：
 * - 解释 WRITE_SECURE_SETTINGS 权限为何需要、为何无法弹窗授予
 * - 提供「PC adb 授权」与「Shizuku 授权」两条路径
 * - 命令文本点击可复制到剪贴板
 * - 允许跳过，但提示「跳过后部分功能将受限」
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionGuideScreen(onSkip: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val grantCommand =
        "adb shell pm grant com.pad.devtools android.permission.WRITE_SECURE_SETTINGS"

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("需要权限授权") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "本应用需要 WRITE_SECURE_SETTINGS 权限才能切换 USB 调试与无线调试开关。" +
                        "该权限无法通过系统弹窗授予，请选择以下方式之一：",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // 卡片 1：PC adb 授权
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "PC adb 授权",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "步骤：",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "1) 在 PC 上安装 adb",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "2) pad 开启 USB 调试并连接 PC",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "3) 执行下方命令",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(Modifier.height(4.dp))

                        // 命令文本 + 复制按钮，整体可点击复制
                        Surface(
                            tonalElevation = 2.dp,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = grantCommand,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(grantCommand))
                                    }
                                ) {
                                    Text("复制")
                                }
                            }
                        }
                        Text(
                            text = "点击命令行右侧「复制」按钮即可复制到剪贴板",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 卡片 2：Shizuku 授权
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Shizuku 授权",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "安装 Shizuku APP 并按其引导启动服务，然后在本应用中通过 Shizuku 授权。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "简要步骤：",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "1) 安装 Shizuku APP（GitHub 或 Play 商店）",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "2) 通过 adb 启动 Shizuku 服务：" +
                                "adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "3) 在 Shizuku APP 内授权本应用",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "4) 返回本应用，相关功能即可使用",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "跳过后部分功能将受限",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    TextButton(onClick = onSkip) {
                        Text("跳过")
                    }
                }
            }
        }
    }
}
