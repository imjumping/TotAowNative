package com.totaow.nativeclient.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.totaow.nativeclient.ui.design.AppButton
import com.totaow.nativeclient.ui.design.LocalGlassTopBar
import com.totaow.nativeclient.ui.design.AppCard
import com.totaow.nativeclient.ui.design.AppDialog
import com.totaow.nativeclient.ui.design.AppLinearProgress
import com.totaow.nativeclient.ui.design.AppSectionTitle
import com.totaow.nativeclient.ui.design.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.ui.BackupProgress
import com.totaow.nativeclient.ui.components.BackupItemRow
import com.totaow.nativeclient.ui.util.formatBytes
import com.totaow.nativeclient.ui.util.formatRelativeTime

@Composable
fun HomeScreen(
    items: List<BackupItem>,
    progress: BackupProgress,
    lastBackupAt: Long?,
    cloudImplemented: Boolean,
    onPickPhotos: () -> Unit,
    onPickVideos: () -> Unit,
    onPickAudio: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onStartBackup: () -> Unit,
    onBackupOne: (String) -> Unit,
    onRemove: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    var showApiDialog by rememberSaveable { mutableStateOf(false) }
    val pending = items.count { it.status != BackupStatus.DONE }
    val pendingBytes = items.filter { it.status != BackupStatus.DONE }.sumOf { it.sizeBytes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp + contentPadding.calculateStartPadding(LocalLayoutDirection.current),
            end = 20.dp + contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            top = 8.dp + contentPadding.calculateTopPadding(),
            bottom = 32.dp + contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            if (!LocalGlassTopBar.current) HeaderBlock()
        }
        item(key = "summary") {
            SummaryCard(
                totalItems = items.size,
                pending = pending,
                pendingBytes = pendingBytes,
                progress = progress,
                lastBackupAt = lastBackupAt,
                onStartBackup = onStartBackup,
                onOpenApiList = { showApiDialog = true },
            )
        }
        item(key = "actions-label") { SectionLabel("添加数据") }
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AddCard(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = "照片",
                        subtitle = "相册多选",
                        onClick = onPickPhotos,
                        modifier = Modifier.weight(1f),
                    )
                    AddCard(
                        icon = Icons.Rounded.Videocam,
                        title = "视频",
                        subtitle = "相册视频",
                        onClick = onPickVideos,
                        modifier = Modifier.weight(1f),
                    )
                    AddCard(
                        icon = Icons.Rounded.MusicNote,
                        title = "音乐",
                        subtitle = "音频文件",
                        onClick = onPickAudio,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AddCard(
                        icon = Icons.Rounded.Description,
                        title = "文件",
                        subtitle = "任意类型",
                        onClick = onPickFiles,
                        modifier = Modifier.weight(1f),
                    )
                    AddCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = "文件夹",
                        subtitle = "打包上传",
                        onClick = onPickFolder,
                        modifier = Modifier.weight(1f),
                    )
                    // 占位，保证第二行两个卡片宽度和上面三个一致
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        item(key = "list-label") { ListHeader(count = items.size) }

        if (items.isEmpty()) {
            item(key = "empty") { EmptyBlock(onPickPhotos = onPickPhotos) }
        } else {
            items(items = items, key = { it.uri }) { item ->
                BackupItemRow(
                    item = item,
                    onBackup = { onBackupOne(item.uri) },
                    onRemove = { onRemove(item.uri) },
                )
            }
            item(key = "footer") {
                Text(
                    text = if (cloudImplemented) {
                        "已连接云端，未备份的数据可以随时补传。"
                    } else {
                        "点「开始备份」会把选中的内容直传到服务器；清单里的原文件不会被改动。"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
        }
    }

    if (showApiDialog) {
        ApiChecklistDialog(onDismiss = { showApiDialog = false })
    }
}

@Composable
private fun HeaderBlock() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "云端备份",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "照片 · 视频 · 音乐 · 文件 · 文件夹，统一备份上云",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SummaryCard(
    totalItems: Int,
    pending: Int,
    pendingBytes: Long,
    progress: BackupProgress,
    lastBackupAt: Long?,
    onStartBackup: () -> Unit,
    onOpenApiList: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    val headline = when {
        progress.running -> "正在备份 ${progress.done}/${progress.total}"
        pending == 0 && totalItems > 0 -> "全部已备份"
        pending == 0 -> "还没有待备份数据"
        else -> "待备份 $pending 项"
    }
    val subline = when {
        totalItems == 0 -> "选照片、视频、音乐、文件或文件夹加入清单"
        pendingBytes > 0 -> "共 $totalItems 项 · 待上传 ${formatBytes(pendingBytes)}"
        else -> "共 $totalItems 项"
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (progress.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = scheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                totalItems == 0 -> Icons.Rounded.CloudOff
                                pending == 0 -> Icons.Rounded.CloudDone
                                else -> Icons.Rounded.CloudUpload
                            },
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            if (progress.running) {
                Spacer(Modifier.height(12.dp))
                AppLinearProgress(progress = progress.fraction, modifier = Modifier.fillMaxWidth())
                val current = progress.currentName
                if (current != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = current,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            } else if (lastBackupAt != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "上次备份 ${formatRelativeTime(lastBackupAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppButton(
                    text = "开始备份",
                    onClick = onStartBackup,
                    enabled = pending > 0 && !progress.running,
                )
                AppTextButton(text = "接口说明", onClick = onOpenApiList)
            }
        }
    }
}

@Composable
private fun AddCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    AppSectionTitle(text)
}

@Composable
private fun ListHeader(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "备份清单",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyBlock(onPickPhotos: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(52.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "清单还是空的",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "从上面选照片、视频、音乐、文件或整个文件夹，加入后就能一键备份",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        AppTextButton(text = "先选几张照片", onClick = onPickPhotos)
    }
}

@Composable
private fun ApiChecklistDialog(onDismiss: () -> Unit) {
    AppDialog(
        title = "云端接口",
        confirmText = "知道了",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        dismissText = "关闭",
    ) {
        Text(
            text = "接口已接通自托管服务端：登录拿 token → 申请上传凭证 → PUT 原始字节；拉取走 GET /download/{id}。",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        EndpointRow("login", "POST /api/auth/login")
        EndpointRow("logout", "POST /api/auth/logout")
        EndpointRow("fetchAccount", "GET /api/me")
        EndpointRow("requestUploadTicket", "POST /api/uploads")
        EndpointRow("uploadObject", "PUT {uploadUrl}")
        EndpointRow("fetchRemoteFiles", "GET /api/files")
        EndpointRow("download", "GET /download/{id}")
        EndpointRow("deleteRemote", "DELETE /api/files/{id}")
        EndpointRow("fetchUsage", "GET /api/usage")
        Spacer(Modifier.height(8.dp))
        Text(
            text = "服务器地址在「设置」里改，默认指向局域网里的树莓派。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EndpointRow(name: String, path: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "· $name",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(150.dp),
        )
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
