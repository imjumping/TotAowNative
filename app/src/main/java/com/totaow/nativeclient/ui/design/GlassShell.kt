package com.totaow.nativeclient.ui.design

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.local.UiStyle
import com.totaow.nativeclient.ui.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.totaow.nativeclient.ui.design.liquid.LiquidGlassNavigationBar

/** 屏幕自己的页眉在玻璃顶栏模式下要收起来，避免两个标题叠在一起。 */
val LocalGlassTopBar = compositionLocalOf { false }

/**
 * Miuix 液态玻璃外壳（对齐官方 example/GlassPage 的布局契约）：
 *
 * - Scaffold 的 topBar / bottomBar 放 GlassTopAppBar / GlassNavigationBar（浮动胶囊）；
 * - 正文层 `fillMaxSize().layerBackdrop(backdrop)` 与玻璃栏是兄弟节点，
 *   正文**从玻璃底下滚过去**，玻璃实时模糊身后内容 —— 这才是液态玻璃该有的样子；
 * - innerPadding 作为滚动区 contentPadding 传给页面（不是把页面顶开），
 *   保证首尾条目能避开玻璃栏，但滚动时条目会经过玻璃底下；
 * - 顶栏用 MiuixScrollBehavior + nestedScroll：静止时是大标题，内容滚上来后收合成玻璃带。
 */
@Composable
fun GlassAwareShell(
    glassEnabled: Boolean,
    title: String,
    tabs: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    topBarActions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val useGlass = LocalUiStyle.current == UiStyle.MIUIX &&
        glassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    if (!useGlass) {
        AppScaffold(
            bottomBar = {
                AppNavigationBar {
                    tabs.forEachIndexed { index, tab ->
                        AppNavigationItem(
                            selected = selectedIndex == index,
                            onClick = { onSelectTab(index) },
                            icon = tab.second,
                            label = tab.first,
                        )
                    }
                }
            },
            content = content,
        )
        return
    }

    // 官方 demo：不传 backgroundColor，背景画在采样层内部
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = MiuixScrollBehavior()

    // 切页时顶栏恢复展开态，避免上一页的收合状态带过来
    LaunchedEffect(selectedIndex) {
        scrollBehavior.state.heightOffset = 0f
        scrollBehavior.state.contentOffset = 0f
    }

    CompositionLocalProvider(LocalGlassTopBar provides true) {
        MiuixScaffold(
            topBar = {
                GlassTopAppBar(
                    title = title,
                    expandable = true,
                    progressiveBlur = true,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    actions = topBarActions,
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    LiquidGlassNavigationBar(
                        tabs = tabs,
                        selectedIndex = selectedIndex,
                        onSelect = onSelectTab,
                        backdrop = backdrop,
                    )
                }
            },
        ) { innerPadding ->
            // 正文铺满全屏并作为玻璃的采样源；滚动时条目从玻璃底下经过。
            // bottom padding 略减，让最后的内容能滚到胶囊「底下」一点，
            // 玻璃的折射透镜才采得到身后的内容，又不至于遮挡太多。
            val contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = innerPadding.calculateEndPadding(LocalLayoutDirection.current),
                top = innerPadding.calculateTopPadding(),
                bottom = (innerPadding.calculateBottomPadding() - 20.dp).coerceAtLeast(0.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(MiuixTheme.colorScheme.surface)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                content(contentPadding)
            }
        }
    }
}
