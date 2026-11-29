package com.totaow.nativeclient.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.totaow.nativeclient.ui.design.AppCard
import com.totaow.nativeclient.ui.design.AppIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.ui.util.formatBytes
import com.totaow.nativeclient.ui.util.formatRelativeTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BackupItemRow(
    item: BackupItem,
    onBackup: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    AppCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackupThumbnail(item = item)

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = itemSubtitle(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))
            BackupStatusPill(item.status)

            Box {
                AppIconButton(
                    onClick = { menuExpanded = true },
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "更多操作",
                    modifier = Modifier.size(32.dp),
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (item.status != BackupStatus.DONE) {
                        DropdownMenuItem(
                            text = { Text("立即备份") },
                            leadingIcon = { Icon(Icons.Rounded.CloudUpload, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onBackup()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("从清单移除") },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun BackupThumbnail(
    item: BackupItem,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
) {
    val context = LocalContext.current
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, item.uri, item.kind) {
        value = if (item.kind == BackupKind.IMAGE) loadThumbnail(context, item.uri) else null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = thumbnail
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = kindIcon(item.kind),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = kindTint(item.kind),
            )
        }
    }
}

@Composable
private fun kindTint(kind: BackupKind) = when (kind) {
    BackupKind.IMAGE -> MaterialTheme.colorScheme.primary
    BackupKind.VIDEO -> MaterialTheme.colorScheme.tertiary
    BackupKind.AUDIO -> MaterialTheme.colorScheme.secondary
    BackupKind.FILE -> MaterialTheme.colorScheme.onSurfaceVariant
    BackupKind.FOLDER -> MaterialTheme.colorScheme.secondary
}

private fun kindIcon(kind: BackupKind): ImageVector = when (kind) {
    BackupKind.IMAGE -> Icons.Rounded.Image
    BackupKind.VIDEO -> Icons.Rounded.Videocam
    BackupKind.AUDIO -> Icons.Rounded.MusicNote
    BackupKind.FILE -> Icons.AutoMirrored.Rounded.InsertDriveFile
    BackupKind.FOLDER -> Icons.Rounded.Folder
}

private fun itemSubtitle(item: BackupItem): String {
    val kindLabel = when (item.kind) {
        BackupKind.IMAGE -> "照片"
        BackupKind.VIDEO -> "视频"
        BackupKind.AUDIO -> "音乐"
        BackupKind.FILE -> "文件"
        BackupKind.FOLDER -> "文件夹（打包上传）"
    }
    val sizePart = if (item.sizeBytes > 0) "${formatBytes(item.sizeBytes)} · " else ""
    val tail = when (item.status) {
        BackupStatus.DONE -> item.uploadedAt?.let { " · 备份于 ${formatRelativeTime(it)}" }.orEmpty()
        BackupStatus.FAILED -> " · ${item.errorMessage ?: "上传失败"}"
        else -> ""
    }
    return "$sizePart$kindLabel$tail"
}

/** 只解一张 160px 的小图当缩略图，避免把原图整个读进内存。 */
private suspend fun loadThumbnail(context: Context, uriString: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, Uri.parse(uriString))
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = maxOf(info.size.width, info.size.height, 1)
                val scale = 160f / maxSide
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            bitmap.asImageBitmap()
        }.getOrNull()
    }
