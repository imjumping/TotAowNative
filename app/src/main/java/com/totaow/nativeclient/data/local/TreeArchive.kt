package com.totaow.nativeclient.data.local

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * SAF 目录（tree URI）的打包 / 解包。
 *
 * 克隆模式和「文件夹备份」都靠它：备份时把目录树压成一个 zip（保留顶层目录名），
 * 还原时按 zip 里的相对路径在用户选中的目录里逐级还原。
 */
class TreeArchive(private val resolver: ContentResolver) {

    data class TreeFile(
        val uri: Uri,
        val relativePath: String,
        val size: Long,
        val mimeType: String,
    )

    /** 目录显示名；tree URI 没有 DISPLAY_NAME，用 documentId 最后一段。 */
    fun displayName(treeUri: Uri): String = runCatching {
        DocumentsContract.getTreeDocumentId(treeUri)
            .substringAfterLast(':')
            .substringAfterLast('/')
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "文件夹"

    fun listFiles(treeUri: Uri): List<TreeFile> {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val out = mutableListOf<TreeFile>()
        walk(treeUri, rootId, "", out)
        return out
    }

    private fun walk(treeUri: Uri, docId: String, prefix: String, out: MutableList<TreeFile>) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        resolver.query(children, PROJECTION, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            val sizeIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_SIZE)

            while (cursor.moveToNext()) {
                val childId = cursor.getString(idIndex) ?: continue
                val rawName = cursor.getString(nameIndex) ?: continue
                val name = rawName.replace('/', '_')
                val mime = cursor.getString(mimeIndex).orEmpty()
                val size = if (cursor.isNull(sizeIndex)) 0L else cursor.getLong(sizeIndex)
                val path = if (prefix.isEmpty()) name else "$prefix/$name"

                if (mime == Document.MIME_TYPE_DIR) {
                    walk(treeUri, childId, path, out)
                } else {
                    out += TreeFile(
                        uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId),
                        relativePath = path,
                        size = size,
                        mimeType = mime,
                    )
                }
            }
        }
    }

    /**
     * 把多个目录打包成一个 zip：每个目录以自己的名字作为顶层目录，
     * 还原时目录结构原样回来。返回写入的文件数。
     */
    fun zip(trees: List<Uri>, target: File): Int {
        var count = 0
        val usedNames = mutableSetOf<String>()

        target.parentFile?.mkdirs()
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            trees.forEach { tree ->
                val rootName = uniqueName(displayName(tree), usedNames)
                listFiles(tree).forEach { file ->
                    zip.putNextEntry(ZipEntry("$rootName/${file.relativePath}"))
                    resolver.openInputStream(file.uri)?.use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
            }
        }
        return count
    }

    /** 把 zip 解到目标目录，返回写出的文件数。同名文件会被覆盖，不会出现一堆副本。 */
    fun extract(zipFile: File, treeUri: Uri, onEntry: (String) -> Unit = {}): Int {
        persistWrite(treeUri)

        val rootUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )

        var count = 0
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val segments = entry.name.split('/')
                    .filter { it.isNotBlank() && it != "." && it != ".." }
                if (segments.isEmpty()) {
                    zip.closeEntry()
                    continue
                }

                var parentId = DocumentsContract.getDocumentId(rootUri)
                for (index in 0 until segments.size - 1) {
                    val dir = ensureDirectory(treeUri, parentId, segments[index])
                    parentId = DocumentsContract.getDocumentId(dir)
                }

                val fileName = segments.last()
                if (entry.isDirectory) {
                    ensureDirectory(treeUri, parentId, fileName)
                } else {
                    val doc = ensureFile(treeUri, parentId, fileName)
                    resolver.openOutputStream(doc, "w")?.use { output -> zip.copyTo(output) }
                        ?: throw IOException("无法写入 $fileName")
                    count++
                    onEntry(entry.name)
                }
                zip.closeEntry()
            }
        }
        return count
    }

    fun persistWrite(treeUri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    // ---------------------------------------------------------------- 内部

    private fun ensureDirectory(treeUri: Uri, parentId: String, name: String): Uri {
        findChild(treeUri, parentId, name)?.let { (uri, mime) ->
            if (mime == Document.MIME_TYPE_DIR) return uri
            DocumentsContract.deleteDocument(resolver, uri)
        }

        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        return DocumentsContract.createDocument(resolver, parent, Document.MIME_TYPE_DIR, name)
            ?: throw IOException("无法创建目录 $name")
    }

    private fun ensureFile(treeUri: Uri, parentId: String, name: String): Uri {
        findChild(treeUri, parentId, name)?.let { (uri, mime) ->
            if (mime != Document.MIME_TYPE_DIR) return uri
            DocumentsContract.deleteDocument(resolver, uri)
        }

        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentId)
        return DocumentsContract.createDocument(resolver, parent, mimeOf(name), name)
            ?: throw IOException("无法创建文件 $name")
    }

    private fun findChild(treeUri: Uri, parentId: String, name: String): Pair<Uri, String>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        resolver.query(children, PROJECTION, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) {
                    val id = cursor.getString(idIndex) ?: continue
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, id) to
                        cursor.getString(mimeIndex).orEmpty()
                }
            }
        }
        return null
    }

    private fun uniqueName(raw: String, used: MutableSet<String>): String {
        var candidate = raw.ifBlank { "文件夹" }
        var index = 2
        while (!used.add(candidate)) {
            candidate = "${raw}_$index"
            index++
        }
        return candidate
    }

    private fun mimeOf(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    private companion object {
        val PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
        )
    }
}
