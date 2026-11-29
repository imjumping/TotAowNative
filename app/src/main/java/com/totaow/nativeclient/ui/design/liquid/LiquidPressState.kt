package com.totaow.nativeclient.ui.design.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val PressSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMedium,
)

/**
 * iOS 26 液态玻璃胶囊的按压反馈：
 * 按下时 `pressProgress` 0→1、`scale` 1→约 1.18（控件放大），
 * 折射透镜 / 内阴影强度都随 `pressProgress` 增强——「按下放大 + 启用玻璃效果」。
 *
 * 简化自 KernelSU 的 DampedDragAnimation（只保留按压-释放的弹性动画，去掉拖拽/rubber-band）。
 */
class LiquidPressAnimator internal constructor(
    private val scope: CoroutineScope,
    internal val pressProgress: Animatable<Float, AnimationVector1D>,
    internal val scale: Animatable<Float, AnimationVector1D>,
) {
    val pressProgressValue: Float get() = pressProgress.value
    val scaleValue: Float get() = scale.value

    fun press() {
        scope.launch { pressProgress.animateTo(1f, PressSpring) }
        scope.launch { scale.animateTo(1.18f, PressSpring) }
    }

    fun release() {
        scope.launch { pressProgress.animateTo(0f, PressSpring) }
        scope.launch { scale.animateTo(1f, PressSpring) }
    }
}

/**
 * 给标签项挂「点击 + 按压动画」手势。
 * 用 detectTapGestures 的 onPress（触发放大）和 onTap（触发切换），
 * 避免与 clickable 的手势竞争导致点击失效。
 */
fun Modifier.liquidTabGesture(
    press: LiquidPressAnimator,
    onTap: () -> Unit,
): Modifier = this.pointerInput(Unit) {
    detectTapGestures(
        onPress = {
            press.press()
            tryAwaitRelease()
            press.release()
        },
        onTap = { onTap() },
    )
}

@Composable
fun rememberLiquidPressAnimator(): LiquidPressAnimator {
    val scope = rememberCoroutineScope()
    val pressProgress = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    return remember(scope, pressProgress, scale) {
        LiquidPressAnimator(scope, pressProgress, scale)
    }
}
