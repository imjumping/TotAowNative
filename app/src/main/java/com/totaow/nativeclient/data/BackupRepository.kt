package com.totaow.nativeclient.data

import android.net.Uri
import com.totaow.nativeclient.data.local.AppSettings
import com.totaow.nativeclient.data.local.BackupStore
import com.totaow.nativeclient.data.local.LocalFileInspector
import com.totaow.nativeclient.data.local.SettingsStore
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.data.local.TreeArchive
import com.totaow.nativeclient.data.local.UiStyle
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.data.model.CloneFolder
import com.totaow.nativeclient.data.remote.AuthSession
import com.totaow.nativeclient.data.remote.CloudApi
import com.totaow.nativeclient.data.remote.CloudException
import com.totaow.nativeclient.data.remote.RemoteFile
import com.totaow.nativeclient.data.remote.RemoteUsage
import com.totaow.nativeclient.data.restore.RestoreService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 备份清单 + 云端读写的协调者。
 *
 * 普通备份保持原来的「申请凭证 → PUT 字节流」流程不变；
 * 文件夹和克隆模式会先在本地打成 zip（保留目录结构），再当成一个文件上传，
 * 还原时下载并解到用户选中的目录。
 */
class BackupRepository(
    private val store: BackupStore,
    private val settings: SettingsStore,
    private val inspector: LocalFileInspector,
    private val api: CloudApi,
    private val archive: TreeArchive,
    private val restoreService: RestoreService,
    private val cacheDir: File,
) {

    val items: StateFlow<List<BackupItem>> = store.items
    val settingsState: StateFlow<AppSettings> = settings.state
    val cloudImplemented: Boolean get() = api.isImplemented

    suspend fun bootstrap() = store.ensureLoaded()

    /** 把选中的 URI 加入清单，返回新增条数。 */
    suspend fun addUris(uris: List<String>, kind: BackupKind): Int {
        store.ensureLoaded()
        val inspected = uris.mapNotNull { raw -> inspector.inspect(Uri.parse(raw), kind) }
        return store.addAll(inspected)
    }

    /** 从清单移除，并删掉云端副本（删不掉也不阻塞本地）。 */
    suspend fun remove(uri: String) {
        val record = store.find(uri)
        val remoteId = record?.remoteId
        if (!remoteId.isNullOrEmpty()) {
            runCatching { api.deleteRemote(remoteId) }
        }
        store.remove(uri)
    }

    suspend fun clearAll() {
        store.clear()
        settings.clearLastBackup()
    }

    /**
     * 上传单条。文件夹会先打成 zip（保留目录结构）再上传。
     */
    suspend fun backup(item: BackupItem) {
        if (item.status == BackupStatus.DONE) return
        store.update(item.uri) { it.copy(status = BackupStatus.UPLOADING, errorMessage = null) }
        try {
            val remote = if (item.kind == BackupKind.FOLDER) {
                backupFolder(item)
            } else {
                val ticket = api.requestUploadTicket(
                    name = item.name,
                    sizeBytes = item.sizeBytes,
                    mimeType = item.mimeType,
                    kind = cloudKind(item.kind),
                    origin = "",
                )
                api.uploadObject(ticket, item.uri)
            }

            store.update(item.uri) {
                it.copy(
                    status = BackupStatus.DONE,
                    remoteId = remote.remoteId,
                    uploadedAt = System.currentTimeMillis(),
                    errorMessage = null,
                )
            }
            settings.markBackup(System.currentTimeMillis())
        } catch (error: Throwable) {
            store.update(item.uri) {
                it.copy(status = BackupStatus.FAILED, errorMessage = error.message ?: "上传失败")
            }
            throw error
        }
    }

    private suspend fun backupFolder(item: BackupItem): RemoteFile = withContext(Dispatchers.IO) {
        val tree = Uri.parse(item.uri)
        val zipFile = File(cacheDir, "folder-${System.currentTimeMillis()}.zip")
        try {
            val count = archive.zip(listOf(tree), zipFile)
            if (count == 0) throw CloudException("这个文件夹是空的，没有可上传的内容")

            val ticket = api.requestUploadTicket(
                name = "${item.name}.zip",
                sizeBytes = zipFile.length(),
                mimeType = "application/zip",
                kind = "folder",
                origin = item.name,
            )
            api.uploadObject(ticket, Uri.fromFile(zipFile).toString())
        } finally {
            zipFile.delete()
        }
    }

    // ------------------------------------------------------------ 克隆模式

    /**
     * 把多个文件夹原样打包成一个克隆包上传。
     * [onProgress] 给出「打包中 / 上传中」这类阶段文案。
     */
    suspend fun backupClone(
        folders: List<CloneFolder>,
        onProgress: (String) -> Unit,
    ): RemoteFile = withContext(Dispatchers.IO) {
        if (folders.isEmpty()) throw CloudException("先添加要克隆的文件夹")

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())
        val zipFile = File(cacheDir, "clone-$stamp.zip")
        try {
            onProgress("正在打包 ${folders.size} 个文件夹…")
            val count = archive.zip(folders.map { Uri.parse(it.uri) }, zipFile)
            if (count == 0) throw CloudException("选中的文件夹都是空的")

            onProgress("正在上传 ${count} 个文件…")
            val ticket = api.requestUploadTicket(
                name = "克隆包_$stamp.zip",
                sizeBytes = zipFile.length(),
                mimeType = "application/zip",
                kind = "bundle",
                origin = folders.joinToString(", ") { it.name },
            )
            val remote = api.uploadObject(ticket, Uri.fromFile(zipFile).toString())
            settings.markBackup(System.currentTimeMillis())
            remote
        } finally {
            zipFile.delete()
        }
    }

    // ------------------------------------------------------------ 拉取

    suspend fun restore(
        file: RemoteFile,
        targetTree: Uri? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): RestoreService.Outcome = restoreService.restore(file, targetTree, onProgress)

    suspend fun deleteRemote(file: RemoteFile) = api.deleteRemote(file.remoteId)

    /** SAF 目录显示名（克隆模式加文件夹时用）。 */
    fun treeName(uri: String): String = archive.displayName(Uri.parse(uri))

    // ------------------------------------------------------------ 其它

    suspend fun queryUsage(): RemoteUsage = api.fetchUsage()

    suspend fun fetchRemoteFiles(): List<RemoteFile> = api.fetchRemoteFiles()

    suspend fun signIn(account: String, secret: String): AuthSession {
        val session = api.login(settings.state.value.endpoint, account, secret)
        settings.saveSession(account, session.token)
        return session
    }

    suspend fun signOut() {
        runCatching { api.logout() }
        settings.clearSession()
    }

    fun setEndpoint(value: String) = settings.setEndpoint(value)

    fun setWifiOnly(enabled: Boolean) = settings.setWifiOnly(enabled)

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    fun setUiStyle(style: UiStyle) = settings.setUiStyle(style)

    fun setGlassBars(enabled: Boolean) = settings.setGlassBars(enabled)

    private fun cloudKind(kind: BackupKind): String = when (kind) {
        BackupKind.IMAGE -> "image"
        BackupKind.VIDEO -> "video"
        BackupKind.AUDIO -> "audio"
        BackupKind.FOLDER -> "folder"
        BackupKind.FILE -> "file"
    }
}
