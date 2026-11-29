package com.totaow.nativeclient.data.local

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 用 SAF 授权把「用户选中的 URI」变成可展示的清单项：
 * 读名字、大小、MIME，并尽量把读权限持久化下来（重启后还能读）。
 */
class LocalFileInspector(private val resolver: ContentResolver) {

    suspend fun inspect(uri: Uri, requestedKind: BackupKind): BackupItem? = withContext(Dispatchers.IO) {
        persistReadPermission(uri)

        val mimeType = runCatching { resolver.getType(uri) }.getOrNull()

        if (requestedKind == BackupKind.FOLDER) {
            val name = treeDisplayName(uri) ?: uri.lastPathSegment ?: return@withContext null
            return@withContext BackupItem(
                uri = uri.toString(),
                name = name,
                sizeBytes = 0L,
                mimeType = null,
                kind = BackupKind.FOLDER,
            )
        }

        val (queriedName, size) = queryMeta(uri)
        val rawName = queriedName ?: uri.lastPathSegment ?: return@withContext null
        // 部分系统相册给出的 DISPLAY_NAME 只是纯数字（如 8733.jpg），换成可读的名字
        val name = if (requestedKind == BackupKind.IMAGE) prettifyImageName(rawName, mimeType) else rawName
        val kind = when {
            requestedKind == BackupKind.IMAGE ||
                requestedKind == BackupKind.VIDEO ||
                requestedKind == BackupKind.AUDIO -> requestedKind

            mimeType?.startsWith("image/") == true -> BackupKind.IMAGE
            mimeType?.startsWith("video/") == true -> BackupKind.VIDEO
            mimeType?.startsWith("audio/") == true -> BackupKind.AUDIO
            else -> BackupKind.FILE
        }
        BackupItem(
            uri = uri.toString(),
            name = name,
            sizeBytes = size,
            mimeType = mimeType,
            kind = kind,
        )
    }

    fun persistReadPermission(uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun queryMeta(uri: Uri): Pair<String?, Long> = try {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null to 0L
            } else {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L
                name to size
            }
        } ?: (null to 0L)
    } catch (_: Throwable) {
        null to 0L
    }

    private fun prettifyImageName(raw: String, mimeType: String?): String {
        val base = raw.substringBeforeLast('.', raw)
        if (base.isEmpty() || base.any { !it.isDigit() }) return raw
        val extension = when {
            raw.contains('.') -> raw.substringAfterLast('.')
            mimeType == "image/png" -> "png"
            else -> "jpg"
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())
        return "照片_$stamp.$extension"
    }

    /** 文件夹（tree URI）没有 DISPLAY_NAME，用 documentId 的最后一段当名字。 */
    private fun treeDisplayName(uri: Uri): String? = runCatching {
        DocumentsContract.getTreeDocumentId(uri)
            ?.substringAfterLast(':')
            ?.takeIf { it.isNotBlank() }
            ?.substringAfterLast('/')
    }.getOrNull()
}
