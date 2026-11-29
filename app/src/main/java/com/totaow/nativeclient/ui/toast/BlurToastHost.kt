package com.totaow.nativeclient.ui.toast

import android.os.Build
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 把 [content] 包进来，就能获得「toast 本身下方模糊」的毛玻璃 toast。
 *
 * 原理：内容层保持完全清晰，只把它标记成采样源（layerBackdrop）；toast 胶囊用
 * drawBackdrop 采样它身后那一小块屏幕内容并模糊。这样只有胶囊下方模糊，其余不动。
 * API 33 以下没有硬件采样，退化成淡遮罩。
 */
@Composable
fun BlurToastHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val request by BlurToast.current.collectAsStateWithLifecycle()
    val visible = request != null
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // 采样层：记录「toast 身后」的内容，供胶囊采样模糊
    val backdrop = rememberLayerBackdrop()

    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible && !blurSupported) 0.30f else 0f,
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
        // 内容层：保持清晰，同时作为采样源
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            content()
        }

        val pending = lastRequest
        if (pending != null && pillAlpha > 0.01f) {
            ToastPill(
                request = pending,
                blurSupported = blurSupported,
                backdrop = backdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    },
            )
        }

        // API 33 以下没有采样模糊，用淡遮罩兜底
        if (scrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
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
private fun ToastPill(
    request: ToastRequest,
    blurSupported: Boolean,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .padding(horizontal = 32.dp)
            .padding(bottom = 104.dp)
            .widthIn(max = 360.dp)
            .pointerInput(Unit) { detectTapGestures { BlurToast.dismiss() } }
            .then(
                if (blurSupported) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            padding = maxOf(padding, 32.dp.toPx())
                            blur(24f * density)
                        },
                        onDrawSurface = { drawRect(ToastContainer) },                    )
                } else {
                    Modifier.background(ToastContainer, shape)
                }
            ),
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

private val ToastContainer = Color(0x66_2B2B31)
private val ToastContent = Color(0xFFF3F0F8)
private val ToastAccent = Color(0xFFB9C3FF)
