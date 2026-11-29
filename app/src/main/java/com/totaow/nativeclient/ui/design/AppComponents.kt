package com.totaow.nativeclient.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.LinearProgressIndicator as MaterialLinearProgress
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar as MaterialNavigationBar
import androidx.compose.material3.NavigationBarItem as MaterialNavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold as MaterialScaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.totaow.nativeclient.data.local.UiStyle
import com.totaow.nativeclient.ui.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgress
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设计系统适配层：同一套调用，Material 模式走 Material 3，Miuix 模式走官方 Miuix 组件。
 *
 * 这样不需要维护两棵 UI 树，也能保证 Miuix 模式下真正用的是
 * `top.yukonga.miuix.kmp` 的实现（圆角 16dp、白底卡片、官方水波纹、官方底栏）。
 */
@Composable
private fun isMiuix(): Boolean = LocalUiStyle.current == UiStyle.MIUIX

// ---------------------------------------------------------------- 骨架

@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    if (isMiuix()) {
        MiuixScaffold(modifier = modifier, bottomBar = bottomBar, content = content)
    } else {
        MaterialScaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surface,
            bottomBar = bottomBar,
            content = content,
        )
    }
}

@Composable
fun AppNavigationBar(content: @Composable RowScope.() -> Unit) {
    if (isMiuix()) {
        MiuixNavigationBar(content = content)
    } else {
        MaterialNavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            content = content,
        )
    }
}

@Composable
fun RowScope.AppNavigationItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
) {
    if (isMiuix()) {
        MiuixNavigationBarItem(selected = selected, onClick = onClick, icon = icon, label = label)
    } else {
        MaterialNavigationBarItem(
            selected = selected,
            onClick = onClick,
            icon = { Icon(icon, contentDescription = null) },
            label = { MaterialText(label) },
        )
    }
}

// ---------------------------------------------------------------- 容器

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isMiuix()) {
        MiuixCard(modifier = modifier, onClick = onClick, content = content)
    } else {
        val shape = RoundedCornerShape(24.dp)
        val colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        )
        if (onClick != null) {
            MaterialCard(onClick = onClick, modifier = modifier, shape = shape, colors = colors) {
                content()
            }
        } else {
            MaterialCard(modifier = modifier, shape = shape, colors = colors) {
                content()
            }
        }
    }
}

@Composable
fun AppSectionTitle(text: String) {
    if (isMiuix()) {
        MiuixSmallTitle(text = text)
    } else {
        MaterialText(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
    }
}

// ---------------------------------------------------------------- 控件

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (isMiuix()) {
        MiuixButton(onClick = onClick, modifier = modifier, enabled = enabled) {
            MiuixText(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        MaterialButton(onClick = onClick, modifier = modifier, enabled = enabled) {
            MaterialText(text)
        }
    }
}

@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: androidx.compose.ui.graphics.Color? = null,
) {
    if (isMiuix()) {
        MiuixTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = if (color != null) {
                MiuixButtonDefaults.textButtonColors(textColor = color)
            } else {
                MiuixButtonDefaults.textButtonColors(
                    textColor = MiuixTheme.colorScheme.onSecondaryVariant,
                )
            },
        )
    } else {
        MaterialTextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                contentColor = color ?: MaterialTheme.colorScheme.primary,
            ),
        ) {
            MaterialText(text)
        }
    }
}

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    if (isMiuix()) {
        MiuixSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    } else {
        MaterialSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    if (isMiuix()) {
        MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = label,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            cornerRadius = 12.dp,
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { MaterialText(label) },
            modifier = modifier,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            shape = RoundedCornerShape(16.dp),
        )
    }
}

/**
 * 单选标签行：Miuix 用官方色板的分段控件，Material 用 Material 3 的分段按钮。
 *
 * Miuix 分支不直接套官方 `TabRow`：它内部是 LazyRow + `scrollToSelected(centerOffset)`，
 * 只有 2~3 项且外层 `fillMaxWidth()` 铺满时，居中滚动会把选中指示器推出容器；
 * 再叠加方角外层背景和 `fillMaxHeight()` 的指示器，就会出现选中块方角溢出、
 * 容器四角黑缺口、选中块与选项宽度不一致。这里按官方 `TabRowWithContour` 的规格
 * （45dp 高 / 5dp 内边距 / 8dp 圆角 / 官方色板）做几何可控的等价实现。
 */
@Composable
fun AppTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return

    if (isMiuix()) {
        MiuixSegmentedRow(
            labels = labels,
            selectedIndex = selectedIndex.coerceIn(0, labels.lastIndex),
            onSelect = onSelect,
            modifier = modifier,
        )
    } else {
        SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = selectedIndex == index,
                    onClick = { onSelect(index) },
                    shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                ) {
                    MaterialText(label)
                }
            }
        }
    }
}

/** Miuix 分段选择器：外层圆角裁切 + 等宽选项，选中块严格落在容器内。 */
@Composable
private fun MiuixSegmentedRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    // 官方 TabRowWithContour：内圆角 8dp + 5dp contour = 外圆角 13dp
    val outerShape = RoundedCornerShape(13.dp)
    val itemShape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(45.dp)
            .clip(outerShape)
            .background(colors.surface)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(itemShape)
                    .background(if (selected) colors.surfaceContainer else Color.Transparent)
                    .then(
                        if (!selected) {
                            Modifier.border(1.dp, colors.outline, itemShape)
                        } else {
                            Modifier
                        },
                    )
                    // Miuix 没有 Material 3 的点击波纹
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                MiuixText(
                    text = label,
                    color = if (selected) colors.onBackground else colors.onSurfaceVariantSummary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun AppLinearProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    if (isMiuix()) {
        MiuixLinearProgress(modifier = modifier, progress = progress, height = 6.dp)
    } else {
        if (progress == null) {
            MaterialLinearProgress(modifier = modifier.height(6.dp))
        } else {
            MaterialLinearProgress(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = modifier.height(6.dp),
            )
        }
    }
}

@Composable
fun AppIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (isMiuix()) {
        MiuixIconButton(onClick = onClick, modifier = modifier) {
            Icon(icon, contentDescription = contentDescription, tint = tint)
        }
    } else {
        MaterialIconButton(onClick = onClick, modifier = modifier) {
            Icon(icon, contentDescription = contentDescription, tint = tint)
        }
    }
}

/**
 * 对话框：Miuix 没有 Material 的 AlertDialog，这里用官方 Card + TextButton 拼一个
 * HyperOS 风格弹窗（白/深色卡片、16dp 圆角、蓝色文字按钮），而不是混入 Material 弹窗。
 */
@Composable
fun AppDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "取消",
    message: String? = null,
    destructive: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (!isMiuix()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { MaterialText(title) },
            text = {
                if (content != null) {
                    Column { content() }
                } else if (message != null) {
                    MaterialText(message)
                }
            },
            confirmButton = {
                MaterialTextButton(onClick = onConfirm) {
                    MaterialText(
                        text = confirmText,
                        color = if (destructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = {
                MaterialTextButton(onClick = onDismiss) { MaterialText(dismissText) }
            },
        )
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        MiuixCard(modifier = Modifier.widthIn(min = 280.dp, max = 420.dp)) {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                MiuixText(
                    text = title,
                    style = MiuixTheme.textStyles.title3,
                )

                if (message != null) {
                    MiuixText(
                        text = message,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                if (content != null) {
                    Column(modifier = Modifier.padding(top = 10.dp)) { content() }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixTextButton(text = dismissText, onClick = onDismiss)
                    MiuixTextButton(
                        text = confirmText,
                        onClick = onConfirm,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
