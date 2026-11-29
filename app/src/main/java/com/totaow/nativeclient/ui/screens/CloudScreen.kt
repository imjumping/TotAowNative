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
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.totaow.nativeclient.ui.design.AppCard
import com.totaow.nativeclient.ui.design.LocalGlassTopBar
import com.totaow.nativeclient.ui.design.AppDialog
import com.totaow.nativeclient.ui.design.AppIconButton
import com.totaow.nativeclient.ui.design.AppLinearProgress
import com.totaow.nativeclient.ui.design.AppTabRow
import com.totaow.nativeclient.ui.design.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.remote.RemoteFile
import com.totaow.nativeclient.data.remote.RemoteUsage
import com.totaow.nativeclient.ui.RestoreProgress
import com.totaow.nativeclient.ui.util.formatBytes
import com.totaow.nativeclient.ui.util.formatRelativeTime

private val FILTERS = listOf(
    "all" to "全部",
    "image" to "照片",
    "video" to "视频",
    "audio" to "音乐",
    "bundle" to "克隆包",
    "folder" to "文件夹",
    "file" to "文件",
)

@Composable
fun CloudScreen(
    files: List<RemoteFile>,
    usage: RemoteUsage?,
    loading: Boolean,
    filter: String,
    restore: RestoreProgress,
    onRefresh: () -> Unit,
    onFilter: (String) -> Unit,
    onRestore: (RemoteFile) -> Unit,
    onDelete: (RemoteFile) -> Unit,
    onRestoreAll: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<RemoteFile?>(null) }

    val visible = remember(files, filter) {
        if (filter == "all") files else files.filter { it.kind == filter }
    }
    val bundles = remember(files) { files.count { it.kind == "bundle" } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp + contentPadding.calculateStartPadding(LocalLayoutDirection.current),
            end = 20.dp + contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            top = 8.dp + contentPadding.calculateTopPadding(),
            bottom = 32.dp + contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") {
            if (LocalGlassTopBar.current) return@item
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "云端文件",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "浏览备份、按类型拉回本机，或删除不要的副本",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(12.dp)
                            .size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    AppIconButton(
                        onClick = onRefresh,
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                    )
                }
            }
        }

        item(key = "usage") {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = usage?.let {
                            if (it.quotaBytes > 0) {
                                "${formatBytes(it.usedBytes)} / ${formatBytes(it.quotaBytes)}"
                            } else {
                                "${formatBytes(it.usedBytes)} · 不限配额"
                            }
                        } ?: "还没登录或未获取用量",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "共 ${files.size} 个文件" +
                            if (bundles > 0) " · $bundles 个克隆包" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (usage != null && usage.quotaBytes > 0) {
                        val fraction = (usage.usedBytes.toFloat() / usage.quotaBytes).coerceIn(0f, 1f)
                        Spacer(Modifier.height(10.dp))
                        AppLinearProgress(
                            progress = fraction,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (restore.running) {
                        Spacer(Modifier.height(12.dp))
                        AppLinearProgress(
                            progress = restore.fraction,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                if (restore.total > 1) append("${restore.done}/${restore.total} · ")
                                append(restore.detail)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                        AppTextButton(
                            text = "全部拉取到默认目录",
                            onClick = onRestoreAll,
                            enabled = files.any { !it.isArchive },
                        )
                    }
                }
            }
        }

        item(key = "filters") {
            val selectedIndex = FILTERS.indexOfFirst { it.first == filter }.coerceAtLeast(0)
            AppTabRow(
                labels = FILTERS.map { it.second },
                selectedIndex = selectedIndex,
                onSelect = { onFilter(FILTERS[it].first) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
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
                        text = if (files.isEmpty()) "云端还没有文件" else "这个分类下没有文件",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "先在「备份」页上传，或点右上角刷新试试",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(items = visible, key = { it.remoteId }) { file ->
                CloudFileRow(
                    file = file,
                    onRestore = { onRestore(file) },
                    onDelete = { pendingDelete = file },
                )
            }
        }

        item(key = "hint") {
            Text(
                text = "照片 → Pictures/totaowbackups · 视频 → Videos/totaowbackups · 音乐 → Music/totaowbackups · " +
                    "其它 → Download/totaowbackups；文件夹包和克隆包会解到你自己选的目录。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
        }
    }

    pendingDelete?.let { file ->
        AppDialog(
            title = "删除云端文件？",
            message = "「${file.name}」会从服务器上删掉，本机已有的副本不受影响。",
            confirmText = "删除",
            onConfirm = {
                pendingDelete = null
                onDelete(file)
            },
            dismissText = "取消",
            onDismiss = { pendingDelete = null },
            destructive = true,
        )
    }
}

@Composable
private fun CloudFileRow(
    file: RemoteFile,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(kindTint(file.kind).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = kindIcon(file.kind),
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = kindTint(file.kind),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(formatBytes(file.sizeBytes))
                        append(" · ")
                        append(kindLabel(file.kind))
                        append(" · ")
                        append(formatRelativeTime(file.uploadedAt))
                        if (file.origin.isNotBlank() && file.isArchive) {
                            append(" · ")
                            append(file.origin)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AppIconButton(
                onClick = onRestore,
                icon = Icons.Rounded.CloudDownload,
                contentDescription = if (file.isArchive) "还原到文件夹" else "拉取",
                tint = MaterialTheme.colorScheme.primary,
            )
            AppIconButton(
                onClick = onDelete,
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    "image" -> "照片"
    "video" -> "视频"
    "audio" -> "音乐"
    "folder" -> "文件夹包"
    "bundle" -> "克隆包"
    else -> "文件"
}

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "image" -> Icons.Rounded.Image
    "video" -> Icons.Rounded.Videocam
    "audio" -> Icons.Rounded.MusicNote
    "folder", "bundle" -> Icons.Rounded.FolderZip
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

@Composable
private fun kindTint(kind: String): Color = when (kind) {
    "image" -> MaterialTheme.colorScheme.primary
    "video" -> MaterialTheme.colorScheme.tertiary
    "audio" -> MaterialTheme.colorScheme.secondary
    "folder", "bundle" -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
