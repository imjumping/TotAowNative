package com.totaow.nativeclient.ui.toast

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * 一次 toast 请求。
 *
 * @param id 用于区分连续弹出的多条消息（同一个 id 不会重复播动画）。
 */
data class ToastRequest(
    val id: Long,
    val message: String,
    val title: String? = null,
    val durationMillis: Long = 2_600L,
)

/**
 * 全局 toast 入口 —— 用法和 `Toast.makeText(...).show()` 一样，随便在哪个线程调用都行。
 *
 * 区别在于：它会把屏幕内容实时模糊掉，再浮出一条和系统 toast 长得一样的黑胶囊。
 * 系统原生 Toast 的窗口由 SystemUI 绘制，没有办法给它加背景模糊，
 * 所以这里用「全屏 Overlay + RenderEffect」的方式模拟，观感更贴近 Material 3。
 *
 * 使用前需要在页面根部包一层 [BlurToastHost]。
 */
object BlurToast {

    private val counter = AtomicLong(0L)
    private val _current = MutableStateFlow<ToastRequest?>(null)

    /** 当前正在展示的 toast，由 [BlurToastHost] 订阅。 */
    val current: StateFlow<ToastRequest?> = _current.asStateFlow()

    fun show(
        message: String,
        title: String? = null,
        durationMillis: Long = 2_600L,
    ) {
        if (message.isBlank()) return
        _current.value = ToastRequest(
            id = counter.incrementAndGet(),
            message = message,
            title = title,
            durationMillis = durationMillis,
        )
    }

    fun dismiss() {
        _current.value = null
    }
}
