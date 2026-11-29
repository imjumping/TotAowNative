package com.totaow.nativeclient.ui.design.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * iOS 26 液态玻璃底部胶囊导航栏。
 *
 * 与「纯毛玻璃」（只 blur）的核心区别：叠加
 *  - [vibrancy] 鲜艳度（饱和 1.5）
 *  - [lens] 折射透镜（SDF 法向折射身后内容 → 立体凸起）
 *  - 顶部亮边 rim light + 底部暗边（玻璃厚度感）+ 投影
 *
 * 按下交互：按住某项时该项放大（scale 1→1.18），
 * 折射/高光随按压缩放增强——「按下放大 + 启用玻璃效果」。
 *
 * 参考 KernelSU FloatingBottomBar / Kyant0 AndroidLiquidGlass（Apache 2.0）。
 */
@Composable
fun LiquidGlassNavigationBar(
    tabs: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    isBlurEnabled: Boolean = true,
) {
    val isInDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val pillShape = remember { RoundedCornerShape(50) }
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val containerColor = if (isBlurEnabled) surfaceContainer.copy(alpha = 0.4f) else surfaceContainer
    val accentColor = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // 玻璃胶囊：折射 + 鲜艳度 + 模糊
        Row(
            modifier = Modifier
                .dropShadow(
                    shape = pillShape,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = if (isInDark) 0.25f else 0.12f,
                    ),
                )
                .then(
                    if (isBlurEnabled) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { pillShape },
                            effects = {
                                padding = maxOf(padding, 40.dp.toPx())
                                vibrancy()
                                blur(8.dp.toPx(), 8.dp.toPx())
                                lens(
                                    refractionHeight = 20.dp.toPx(),
                                    refractionAmount = 16.dp.toPx(),
                                    depthEffect = true,
                                )
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                    } else {
                        Modifier.background(containerColor, pillShape)
                    }
                )
                // 顶部亮边 rim light（独立层，绘制在玻璃之上）
                .drawBehind {
                    val rad = size.minDimension / 2f
                    val strokeW = 1.5.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0f to (if (isInDark) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.75f)),
                            0.4f to (if (isInDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.2f)),
                            1f to Color.Transparent,
                        ),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(rad, rad),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeW),
                    )
                }
                .height(64.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, (label, icon) ->
                val selected = index == selectedIndex
                val press = rememberLiquidPressAnimator()
                val tint = if (selected) accentColor else onSurface

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .graphicsLayer {
                            val s = press.scaleValue
                            scaleX = s
                            scaleY = s
                        }
                        .liquidTabGesture(press) { onSelect(index) },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.height(25.dp),
                    )
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
