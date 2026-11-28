package com.totaow.nativeclient.data

import android.net.Uri
import com.totaow.nativeclient.data.local.AppSettings
import com.totaow.nativeclient.data.local.BackupStore
import com.totaow.nativeclient.data.local.LocalFileInspector
import com.totaow.nativeclient.data.local.SettingsStore
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.data.remote.AuthSession
import com.totaow.nativeclient.data.remote.CloudApi
import com.totaow.nativeclient.data.remote.RemoteFile
import com.totaow.nativeclient.data.remote.RemoteNotImplementedException
import com.totaow.nativeclient.data.remote.RemoteUsage
import kotlinx.coroutines.flow.StateFlow

/**
 * 备份清单 + 云端上传的协调者。
 *
 * 原则：本地清单永远可写；上传失败不会丢数据，状态会退回待备份。
 * 网络方法未实现时，[CloudApi] 的空实现会先弹提示再抛异常，这里不吞不藏，
 * 直接往上抛，由 ViewModel 统一忽略。
 */
class BackupRepository(
    private val store: BackupStore,
    private val settings: SettingsStore,
    private val inspector: LocalFileInspector,
    private val api: CloudApi,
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

    suspend fun remove(uri: String) = store.remove(uri)

    suspend fun clearAll() {
        store.clear()
        settings.clearLastBackup()
    }

    /**
     * 上传单条。接口未实现时会先弹提示再抛异常。
     *
     * TODO(接入云端)：[BackupItem.kind] 为 FOLDER 时，这里应先用
     * DocumentsContract 遍历 tree URI 下的子文件，逐个 requestUploadTicket + uploadObject，
     * 再把整棵目录的 remoteId 记到清单里。
     */
    suspend fun backup(item: BackupItem) {
        if (item.status == BackupStatus.DONE) return
        store.update(item.uri) { it.copy(status = BackupStatus.UPLOADING, errorMessage = null) }
        try {
            val ticket = api.requestUploadTicket(item.name, item.sizeBytes, item.mimeType)
            val remote = api.uploadObject(ticket, item.uri)
            store.update(item.uri) {
                it.copy(
                    status = BackupStatus.DONE,
                    remoteId = remote.remoteId,
                    uploadedAt = System.currentTimeMillis(),
                    errorMessage = null,
                )
            }
            settings.markBackup(System.currentTimeMillis())
        } catch (error: RemoteNotImplementedException) {
            // 网络层还没写：状态退回待备份，提示已经弹过。
            store.update(item.uri) { it.copy(status = BackupStatus.PENDING) }
            throw error
        } catch (error: Throwable) {
            store.update(item.uri) {
                it.copy(status = BackupStatus.FAILED, errorMessage = error.message ?: "上传失败")
            }
            throw error
        }
    }

    suspend fun queryUsage(): RemoteUsage = api.fetchUsage()

    suspend fun fetchRemoteFiles(): List<RemoteFile> = api.fetchRemoteFiles()

    suspend fun signIn(account: String, secret: String): AuthSession {
        val session = api.login(settings.state.value.endpoint, account, secret)
        settings.saveSession(account, session.token)
        return session
    }

    suspend fun signOut() {
        settings.clearSession()
        runCatching { api.logout() }
    }

    fun setEndpoint(value: String) = settings.setEndpoint(value)

    fun setWifiOnly(enabled: Boolean) = settings.setWifiOnly(enabled)

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)
}
