package com.totaow.nativeclient.data.restore

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.totaow.nativeclient.data.local.TreeArchive
import com.totaow.nativeclient.data.remote.CloudApi
import com.totaow.nativeclient.data.remote.CloudException
import com.totaow.nativeclient.data.remote.RemoteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * 「拉取」：把云端文件还原到本机。
 *
 * - 图片 → `Pictures/totaowbackups`
 * - 视频 → `Videos/totaowbackups`（系统拒绝时退回 `Movies/totaowbackups`）
 * - 音乐 → `Music/totaowbackups`
 * - 其它文件 → `Download/totaowbackups`
 * - 文件夹包 / 克隆包 → 解压到用户选中的 SAF 目录（目录结构原样还原）
 *
 * 全部走 MediaStore，不需要申请存储权限。
 */
class RestoreService(
    private val resolver: ContentResolver,
    private val api: CloudApi,
    private val archive: TreeArchive,
    private val cacheDir: File,
) {

    data class Outcome(val items: Int, val location: String)

    suspend fun restore(
        file: RemoteFile,
        targetTree: Uri? = null,
        onProgress: (fraction: Float, detail: String) -> Unit = { _, _ -> },
    ): Outcome = withContext(Dispatchers.IO) {
        if (file.isArchive) {
            extractArchive(file, targetTree, onProgress)
        } else {
            saveToPublicDir(file, onProgress)
        }
    }

    // ------------------------------------------------------------ 文件夹包

    private suspend fun extractArchive(
        file: RemoteFile,
        targetTree: Uri?,
        onProgress: (Float, String) -> Unit,
    ): Outcome {
        val tree = targetTree ?: throw CloudException("请先选择一个目标文件夹")
        archive.persistWrite(tree)

        val temp = File(cacheDir, "restore-${file.remoteId}.zip")
        try {
            onProgress(0f, "正在下载 ${file.name}")
            temp.outputStream().buffered().use { sink ->
                api.downloadTo(file.remoteId, sink) { done, total ->
                    val base = if (total > 0) total else file.sizeBytes
                    if (base > 0) {
                        onProgress((done.toFloat() / base).coerceIn(0f, 0.85f), "正在下载 ${file.name}")
                    }
                }
            }

            onProgress(0.88f, "正在解压")
            val count = archive.extract(temp, tree)
            onProgress(1f, "完成")
            return Outcome(count, "「${archive.displayName(tree)}」")
        } finally {
            temp.delete()
        }
    }

    // ------------------------------------------------------------ 普通文件

    private suspend fun saveToPublicDir(
        file: RemoteFile,
        onProgress: (Float, String) -> Unit,
    ): Outcome {
        val displayName = safeName(file)
        var lastError: Throwable? = null

        destinationsFor(file.kind).forEach { destination ->
            // 同名同目录已存在就直接覆盖，避免每次拉取都多一个「(1)」
            val existing = findExisting(destination.collection, destination.relativePath, displayName)
            if (existing != null) {
                try {
                    resolver.openOutputStream(existing, "wt")?.use { sink ->
                        api.downloadTo(file.remoteId, sink) { done, total ->
                            val base = if (total > 0) total else file.sizeBytes
                            if (base > 0) {
                                onProgress(
                                    (done.toFloat() / base).coerceIn(0f, 1f),
                                    "正在下载 ${file.name}",
                                )
                            }
                        }
                    } ?: throw IOException("打不开写入通道")
                    onProgress(1f, "已覆盖 ${destination.relativePath}/$displayName")
                    return Outcome(1, destination.relativePath)
                } catch (error: Throwable) {
                    lastError = error
                    return@forEach
                }
            }

            val pending = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(file, displayName))
                put(MediaStore.MediaColumns.RELATIVE_PATH, destination.relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = runCatching { resolver.insert(destination.collection, pending) }
                .getOrElse { error ->
                    lastError = error
                    null
                } ?: return@forEach

            try {
                resolver.openOutputStream(uri, "w")?.use { sink ->
                    api.downloadTo(file.remoteId, sink) { done, total ->
                        val base = if (total > 0) total else file.sizeBytes
                        if (base > 0) {
                            onProgress((done.toFloat() / base).coerceIn(0f, 1f), "正在下载 ${file.name}")
                        }
                    }
                } ?: throw IOException("打不开写入通道")

                val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, publish, null, null)
                onProgress(1f, "已保存到 ${destination.relativePath}")
                return Outcome(1, destination.relativePath)
            } catch (error: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                lastError = error
            }
        }

        throw CloudException(lastError?.message ?: "系统不允许写入公共目录")
    }

    private fun findExisting(collection: Uri, relativePath: String, displayName: String): Uri? =
        runCatching {
            val wanted = relativePath.trimEnd('/')
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH),
                "${MediaStore.MediaColumns.DISPLAY_NAME}=?",
                arrayOf(displayName),
                null,
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val pathIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val stored = cursor.getString(pathIndex)?.trimEnd('/')
                    if (stored == wanted) {
                        return ContentUris.withAppendedId(collection, cursor.getLong(idIndex))
                    }
                }
                null
            }
        }.getOrNull()

    private data class Destination(val collection: Uri, val relativePath: String)

    private fun destinationsFor(kind: String): List<Destination> = when (kind) {
        "image" -> listOf(
            Destination(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/totaowbackups"),
        )

        "video" -> listOf(
            // 用户更习惯叫 Videos；部分 ROM 只接受 Movies，所以留一个退路
            Destination(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Videos/totaowbackups"),
            Destination(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/totaowbackups"),
        )

        "audio" -> listOf(
            Destination(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "Music/totaowbackups"),
        )

        else -> listOf(
            Destination(
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                "${Environment.DIRECTORY_DOWNLOADS}/totaowbackups",
            ),
        )
    }

    private fun safeName(file: RemoteFile): String {
        var name = file.name.replace('/', '_').replace('\u0000', '_').trim()
        if (name.isBlank()) name = "totaow-${file.remoteId.take(8)}"

        if (!name.contains('.')) {
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(file.mimeType)
                ?.takeIf { it.isNotBlank() }
            if (extension != null) name = "$name.$extension"
        }
        return name
    }

    private fun mimeOf(file: RemoteFile, displayName: String): String {
        if (file.mimeType.isNotBlank()) return file.mimeType
        val extension = displayName.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }
}
