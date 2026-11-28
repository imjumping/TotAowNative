package com.totaow.nativeclient.ui.toast

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

/**
 * 把 [content] 包进来，就能获得「背景模糊」的 toast。
 *
 * 原理：toast 出现时，整块内容会被套上一个 `RenderEffect` 模糊（Android 12+ 原生支持），
 * 再叠一层很淡的遮罩，最后从底部浮出一个和系统 toast 同款的黑胶囊。
 * API 30 及以下没有硬件模糊，会退化成纯遮罩，观感依然成立。
 */
@Composable
fun BlurToastHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val request by BlurToast.current.collectAsStateWithLifecycle()
    val visible = request != null
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val blurRadius by animateDpAsState(
        targetValue = if (visible && blurSupported) 24.dp else 0.dp,
        animationSpec = tween(durationMillis = if (visible) 220 else 280),
        label = "toast-blur-radius",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) (if (blurSupported) 0.30f else 0.50f) else 0f,
        animationSpec = tween(durationMillis = if (visible) 220 else 280),
        label = "toast-scrim-alpha",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 180 else 200),
        label = "toast-pill-alpha",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = tween(durationMillis = if (visible) 200 else 200),
        label = "toast-pill-scale",
    )

    // 消失动画期间 request 已经是 null，这里留住上一条内容，避免文字提前闪没。
    var lastRequest by remember { mutableStateOf<ToastRequest?>(null) }
    SideEffect {
        if (request != null && request != lastRequest) lastRequest = request
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (blurSupported) {
                        Modifier.blur(blurRadius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    }
                )
        ) {
            content()
        }

        if (scrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
            )
        }

        val pending = lastRequest
        if (pending != null && pillAlpha > 0.01f) {
            ToastPill(
                request = pending,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    },
            )
        }
    }

    LaunchedEffect(request?.id) {
        val current = request ?: return@LaunchedEffect
        delay(current.durationMillis)
        if (BlurToast.current.value?.id == current.id) BlurToast.dismiss()
    }
}

@Composable
private fun ToastPill(request: ToastRequest, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .padding(horizontal = 32.dp)
            .padding(bottom = 104.dp)
            .widthIn(max = 360.dp)
            .pointerInput(Unit) { detectTapGestures { BlurToast.dismiss() } },
        shape = RoundedCornerShape(28.dp),
        color = ToastContainer,
        contentColor = ToastContent,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            request.title?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ToastAccent,
                    textAlign = TextAlign.Center,
                )
                Box(Modifier.height(4.dp))
            }
            Text(
                text = request.message,
                style = MaterialTheme.typography.bodyMedium,
                color = ToastContent,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
        }
    }
}

private val ToastContainer = Color(0xF2_2B2B31)
private val ToastContent = Color(0xFFF3F0F8)
private val ToastAccent = Color(0xFFB9C3FF)
