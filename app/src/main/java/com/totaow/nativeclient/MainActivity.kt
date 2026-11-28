package com.totaow.nativeclient

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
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

@Composable
private fun TotAowApp() {
    val settings by ServiceLocator.settingsStore.state.collectAsStateWithLifecycle()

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
    ) {
        // 整棵 UI 树都包在这里面，才能做到「toast 出现时背景实时模糊」
        BlurToastHost {
            TotAowRoot()
        }
    }
}
