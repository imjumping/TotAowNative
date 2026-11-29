package com.totaow.nativeclient.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.totaow.nativeclient.data.local.UiStyle

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF00105C),

    secondary = TealSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFAEF2E6),
    onSecondaryContainer = Color(0xFF00201C),

    tertiary = Color(0xFF8E4C86),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7F3),
    onTertiaryContainer = Color(0xFF38003A),

    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    background = LightSurface,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFE4E1E9),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = Color(0xFF001C7A),
    primaryContainer = Color(0xFF2036C0),
    onPrimaryContainer = Color(0xFFDDE1FF),

    secondary = TealDarkSecondary,
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005047),
    onSecondaryContainer = Color(0xFF8EF8E7),

    tertiary = Color(0xFFF0B0E4),
    onTertiary = Color(0xFF551D52),
    tertiaryContainer = Color(0xFF6F3469),
    onTertiaryContainer = Color(0xFFFFD7F3),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = Color(0xFF46464F),
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF34343B),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

@Composable
fun TotAowNativeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Android 12+ 支持动态取色
    dynamicColor: Boolean = true,
    uiStyle: UiStyle = UiStyle.MATERIAL,
    content: @Composable () -> Unit,
) {
    if (uiStyle == UiStyle.MIUIX) {
        // 真·Miuix：官方组件 + 官方色板（白底 / 16dp 圆角 / #3482FF）
        MiuixBridgeTheme(darkTheme = darkTheme, content = content)
        return
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
