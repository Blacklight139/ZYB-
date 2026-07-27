package com.pad.devtools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pad.devtools.ui.MainScreen
import com.pad.devtools.ui.MainViewModel
import com.pad.devtools.ui.PermissionGuideScreen
import com.pad.devtools.ui.theme.PadDevToolsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.init(applicationContext)
        viewModel.registerUsbObserver()
        setContent {
            PadDevToolsTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent(viewModel)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.unregisterUsbObserver()
    }
}

@Composable
private fun AppContent(viewModel: MainViewModel) {
    val deviceState by viewModel.deviceState.collectAsState()
    val loading by viewModel.loading.collectAsState()
    // 记录用户是否在权限页点击了「跳过」
    var skippedPermission by remember { mutableStateOf(false) }

    when {
        loading -> LoadingScreen()
        deviceState?.hasWriteSecureSettings == true -> MainScreen(viewModel)
        skippedPermission -> MainScreen(viewModel)
        else -> PermissionGuideScreen(onSkip = { skippedPermission = true })
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}
