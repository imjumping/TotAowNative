package com.totaow.nativeclient.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.local.UiStyle
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme

/**
 * 界面风格。Miuix 模式下整个 UI 由 Miuix 官方组件（`top.yukonga.miuix.kmp`）渲染，
 * 不是自己画的仿制皮肤。
 */
val LocalUiStyle = compositionLocalOf { UiStyle.MATERIAL }

/** Miuix 的圆角比 Material 小：卡片/按钮 16dp，不是 28~30dp。 */
val MiuixMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Miuix 主题桥：
 * - `MiuixTheme` 提供官方色板/字体/水波纹，Miuix 组件直接读它；
 * - 同时再套一层 MaterialTheme，把 Miuix 色板映射成 Material ColorScheme，
 *   这样保留的 Material 组件（Text/Icon/少量未替换的控件）颜色也一致。
 *
 * 色板直接用官方的 `lightColorScheme()` / `darkColorScheme()`，不自己调色。
 */
@Composable
fun MiuixBridgeTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val miuixColors = if (darkTheme) miuixDarkColorScheme() else miuixLightColorScheme()

    MiuixTheme(colors = miuixColors) {
        val miuixText = MiuixTheme.textStyles
        // Material 组件的字号也跟随 Miuix：标题 24/20、正文 16/14、脚注 13/11。
        val miuixTypography = androidx.compose.material3.Typography(
            headlineLarge = miuixText.title1,
            headlineMedium = miuixText.title2,
            headlineSmall = miuixText.title3,
            titleLarge = miuixText.title3,
            titleMedium = miuixText.title4,
            titleSmall = miuixText.subtitle,
            bodyLarge = miuixText.main,
            bodyMedium = miuixText.body1,
            bodySmall = miuixText.footnote1,
            labelLarge = miuixText.footnote1,
            labelMedium = miuixText.footnote2,
            labelSmall = miuixText.footnote2,
        )

        androidx.compose.material3.MaterialTheme(
            colorScheme = miuixColors.toMaterialColorScheme(darkTheme),
            typography = miuixTypography,
            shapes = MiuixMaterialShapes,
        ) {
            // Miuix 的 Surface 只设置它自己的 LocalContentColor；Material 的 Text
            // 默认色来自 Material 的 LocalContentColor，不补这一层深色下会变成黑字黑底。
            CompositionLocalProvider(
                LocalContentColor provides miuixColors.onBackground,
                LocalUiStyle provides UiStyle.MIUIX,
                content = content,
            )
        }
    }
}

/**
 * 把 Miuix 的 `Colors` 映射到 Material3。字段名按语义一一对应，
 * 不做额外“美化”，保证两套组件在同一屏里颜色一致。
 */
private fun MiuixColors.toMaterialColorScheme(@Suppress("UNUSED_PARAMETER") dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = tertiaryContainer,
        onPrimaryContainer = onTertiaryContainer,
        inversePrimary = primaryVariant,

        secondary = primaryVariant,
        onSecondary = onPrimaryVariant,
        secondaryContainer = secondaryVariant,
        onSecondaryContainer = onSecondaryVariant,

        tertiary = primaryContainer,
        onTertiary = onPrimaryContainer,
        tertiaryContainer = tertiaryContainerVariant,
        onTertiaryContainer = onTertiaryContainer,

        background = background,
        onBackground = onBackground,
        surface = background,
        onSurface = onBackground,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onBackgroundVariant,
        surfaceTint = primary,

        surfaceContainerLowest = surfaceContainer,
        surfaceContainerLow = surfaceContainer,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,

        outline = outline,
        outlineVariant = dividerLine,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        scrim = windowDimming,
        inverseSurface = onBackground,
        inverseOnSurface = background,
    )
}
