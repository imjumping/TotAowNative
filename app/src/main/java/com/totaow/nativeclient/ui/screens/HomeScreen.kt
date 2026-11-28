package com.totaow.nativeclient.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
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
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onStartBackup: () -> Unit,
    onBackupOne: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showApiDialog by rememberSaveable { mutableStateOf(false) }
    val pending = items.count { it.status != BackupStatus.DONE }
    val pendingBytes = items.filter { it.status != BackupStatus.DONE }.sumOf { it.sizeBytes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            HeaderBlock()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AddCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "照片",
                    subtitle = "相册多选",
                    onClick = onPickPhotos,
                    modifier = Modifier.weight(1f),
                )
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
                    subtitle = "整个目录",
                    onClick = onPickFolder,
                    modifier = Modifier.weight(1f),
                )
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
                        "SAF 只授予只读权限；网络层还没实现，点「开始备份」会先弹提示。"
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
                text = "照片 · 文件 · 文件夹，统一备份上云",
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
        totalItems == 0 -> "选照片、文件或文件夹加入清单"
        pendingBytes > 0 -> "共 $totalItems 项 · 待上传 ${formatBytes(pendingBytes)}"
        else -> "共 $totalItems 项"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scheme.onPrimaryContainer.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (progress.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimaryContainer,
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                totalItems == 0 -> Icons.Rounded.CloudOff
                                pending == 0 -> Icons.Rounded.CloudDone
                                else -> Icons.Rounded.CloudUpload
                            },
                            contentDescription = null,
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
                        color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
            }

            if (progress.running) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = scheme.onPrimaryContainer,
                    trackColor = scheme.onPrimaryContainer.copy(alpha = 0.18f),
                )
                val current = progress.currentName
                if (current != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = current,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                        maxLines = 1,
                    )
                }
            } else if (lastBackupAt != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "上次备份 ${formatRelativeTime(lastBackupAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onStartBackup,
                    enabled = pending > 0 && !progress.running,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.onPrimaryContainer,
                        contentColor = scheme.primaryContainer,
                    ),
                ) {
                    Text("开始备份")
                }
                TextButton(
                    onClick = onOpenApiList,
                    colors = ButtonDefaults.textButtonColors(contentColor = scheme.onPrimaryContainer),
                ) {
                    Text("待接入接口")
                }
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
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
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
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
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
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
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
            text = "从上面选照片、文件或整个文件夹，加入后就能一键备份",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onPickPhotos) { Text("先选几张照片") }
    }
}

@Composable
private fun ApiChecklistDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("待接入的云端接口") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "网络层现在是 StubCloudApi：每个方法都会先弹「未实现」提示（背景模糊），再抛异常。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                EndpointRow("login", "POST /auth/login")
                EndpointRow("logout", "POST /auth/logout")
                EndpointRow("fetchAccount", "GET /me")
                EndpointRow("requestUploadTicket", "POST /uploads")
                EndpointRow("uploadObject", "PUT {uploadUrl}")
                EndpointRow("fetchRemoteFiles", "GET /files")
                EndpointRow("deleteRemote", "DELETE /files/{id}")
                EndpointRow("fetchUsage", "GET /usage")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "实现 CloudApi 后，改 ServiceLocator 一行即可切换。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        },
    )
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
