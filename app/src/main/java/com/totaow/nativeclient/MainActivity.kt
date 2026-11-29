package com.totaow.nativeclient

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.di.ServiceLocator
import com.totaow.nativeclient.ui.TotAowRoot
import com.totaow.nativeclient.ui.theme.TotAowNativeTheme
import com.totaow.nativeclient.ui.toast.BlurToastHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TotAowApp()
        }
    }
}

/** Android 17（API 37）起访问局域网需要运行时授权，否则连自建服务端会超时。 */
private const val PERMISSION_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

@Composable
private fun TotAowApp() {
    val settings by ServiceLocator.settingsStore.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val requestLocalNetwork = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            android.util.Log.w("TotAow", "本地网络权限被拒绝，将无法连接局域网服务端")
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 37 &&
            context.checkSelfPermission(PERMISSION_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        ) {
            requestLocalNetwork.launch(PERMISSION_LOCAL_NETWORK)
        }
    }

    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // 应用内切换主题时，状态栏/导航栏的图标颜色要跟着走，否则深色主题下会看不见
    val view = LocalView.current
    val activity = LocalContext.current as? Activity
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    TotAowNativeTheme(
        darkTheme = darkTheme,
        dynamicColor = settings.dynamicColor,
        uiStyle = settings.uiStyle,
    ) {
        // 整棵 UI 树都包在这里面，才能做到「toast 出现时背景实时模糊」
        BlurToastHost {
            TotAowRoot()
        }
    }
}
