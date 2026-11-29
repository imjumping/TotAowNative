package com.totaow.nativeclient.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.totaow.nativeclient.ui.design.AppButton
import com.totaow.nativeclient.ui.design.LocalGlassTopBar
import com.totaow.nativeclient.ui.design.AppCard
import com.totaow.nativeclient.ui.design.AppDialog
import com.totaow.nativeclient.ui.design.AppSwitch
import com.totaow.nativeclient.ui.design.AppTabRow
import com.totaow.nativeclient.ui.design.AppTextField
import com.totaow.nativeclient.ui.design.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.local.AppSettings
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.data.local.UiStyle
import com.totaow.nativeclient.data.remote.RemoteAccount
import com.totaow.nativeclient.data.remote.RemoteUsage
import com.totaow.nativeclient.ui.util.formatBytes
import com.totaow.nativeclient.ui.util.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    session: RemoteAccount?,
    usage: RemoteUsage?,
    remoteFileCount: Int,
    cloudImplemented: Boolean,
    onEndpointChange: (String) -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onQueryUsage: () -> Unit,
    onLoadRemoteFiles: () -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit,
    onGlassBarsChange: (Boolean) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    var endpoint by rememberSaveable { mutableStateOf(settings.endpoint) }
    var account by rememberSaveable { mutableStateOf(settings.account) }
    var secret by rememberSaveable { mutableStateOf("") }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
    ) {
        if (!LocalGlassTopBar.current) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "云端账号、备份策略与外观",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(20.dp))
        SettingsSection(title = "云端账号") {
            AppTextField(
                value = endpoint,
                onValueChange = {
                    endpoint = it
                    onEndpointChange(it)
                },
                label = "服务器地址",
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            AppTextField(
                value = account,
                onValueChange = { account = it },
                label = "账号 / 邮箱",
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            AppTextField(
                value = secret,
                onValueChange = { secret = it },
                label = "密码 / Token",
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            AppButton(
                text = if (session == null) "登录" else "重新登录",
                onClick = { onSignIn(account, secret) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (settings.token.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "当前账号：${settings.account}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    AppTextButton(text = "退出登录", onClick = onSignOut)
                }
            }
            Text(
                text = "登录会在服务器上换一个 token 并存在本机，重启应用不用重新登录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        SettingsSection(title = "备份策略") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "仅 Wi-Fi 上传", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "移动网络下不自动备份大文件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppSwitch(checked = settings.wifiOnly, onCheckedChange = onWifiOnlyChange)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "上次备份", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = settings.lastBackupAt?.let { formatRelativeTime(it) } ?: "从未备份",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "清空备份清单", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "只删除本机清单，不会动设备上的原文件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTextButton(
                    text = "清空",
                    onClick = { showClearDialog = true },
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SettingsSection(title = "云端空间") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "已用空间", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = usage?.let {
                            "${formatBytes(it.usedBytes)} / ${formatBytes(it.quotaBytes)} · ${it.fileCount} 个文件"
                        } ?: "未获取",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTextButton(text = "查询", onClick = onQueryUsage)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "云端文件", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (settings.token.isEmpty()) "登录后可拉取" else "已拉取 $remoteFileCount 个",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTextButton(text = "拉取", onClick = onLoadRemoteFiles)
            }
        }

        Spacer(Modifier.height(16.dp))
        SettingsSection(title = "拉取位置") {
            PullLocationRow("照片", "Pictures/totaowbackups")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PullLocationRow("视频", "Videos/totaowbackups（系统限定为 Movies）")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PullLocationRow("音乐", "Music/totaowbackups")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PullLocationRow("其它文件", "Download/totaowbackups")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PullLocationRow("文件夹包 / 克隆包", "还原时自己选目录")
        }

        Spacer(Modifier.height(16.dp))
        SettingsSection(title = "外观") {
            Text(text = "主题模式", style = MaterialTheme.typography.titleSmall)
            AppTabRow(
                labels = ThemeMode.entries.map { it.label() },
                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                onSelect = { onThemeChange(ThemeMode.entries[it]) },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(text = "界面风格", style = MaterialTheme.typography.titleSmall)
            AppTabRow(
                labels = UiStyle.entries.map { it.label() },
                selectedIndex = UiStyle.entries.indexOf(settings.uiStyle),
                onSelect = { onUiStyleChange(UiStyle.entries[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Miuix 模式使用官方组件：白/深灰底、16dp 圆角、#3482FF 主色，底栏、开关、标签页都是 Miuix 原生样式。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "液态玻璃底栏 / 顶栏", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "用 Miuix 官方玻璃组件采样身后画面，实时模糊（Android 13+，仅 Miuix 风格）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppSwitch(
                    checked = settings.glassBars,
                    onCheckedChange = onGlassBarsChange,
                    enabled = settings.uiStyle == UiStyle.MIUIX,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "动态配色", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "跟随系统壁纸取色（Miuix 模式使用固定蓝色主色）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppSwitch(
                    checked = settings.dynamicColor,
                    onCheckedChange = onDynamicColorChange,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SettingsSection(title = "关于") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "版本", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "1.0 (1)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "网络层", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (cloudImplemented) "OkHttp 直连" else "未接入",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "备份清单存在 filesDir/totaow_backups.json；原文件不动，只记录 SAF 授权后的 content:// URI。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(36.dp))
    }

    if (showClearDialog) {
        AppDialog(
            title = "清空备份清单？",
            message = "本机的备份清单会被清空，设备上的照片和文件不受影响。",
            confirmText = "确认清空",
            onConfirm = {
                showClearDialog = false
                onClearAll()
            },
            dismissText = "取消",
            onDismiss = { showClearDialog = false },
            destructive = true,
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )

        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun PullLocationRow(label: String, path: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun UiStyle.label(): String = when (this) {
    UiStyle.MATERIAL -> "Material 3"
    UiStyle.MIUIX -> "Miuix"
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}
