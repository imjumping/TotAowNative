package com.totaow.nativeclient.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.totaow.nativeclient.data.BackupRepository
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.data.local.UiStyle
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.data.model.CloneFolder
import com.totaow.nativeclient.data.remote.CloudException
import com.totaow.nativeclient.data.remote.RemoteAccount
import com.totaow.nativeclient.data.remote.RemoteFile
import com.totaow.nativeclient.data.remote.RemoteUsage
import com.totaow.nativeclient.ui.toast.BlurToast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 备份进度：跑批量时给 UI 用。 */
data class BackupProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val currentName: String? = null,
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

/** 拉取进度（单文件或批量）。 */
data class RestoreProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val fraction: Float = 0f,
    val detail: String = "",
)

/** 克隆打包进度。 */
data class CloneProgress(
    val running: Boolean = false,
    val phase: String = "",
)

class AppViewModel(private val repository: BackupRepository) : ViewModel() {

    val items: StateFlow<List<BackupItem>> = repository.items
    val settings = repository.settingsState

    private val _progress = MutableStateFlow(BackupProgress())
    val progress: StateFlow<BackupProgress> = _progress.asStateFlow()

    private val _session = MutableStateFlow<RemoteAccount?>(null)
    val session: StateFlow<RemoteAccount?> = _session.asStateFlow()

    private val _usage = MutableStateFlow<RemoteUsage?>(null)
    val usage: StateFlow<RemoteUsage?> = _usage.asStateFlow()

    private val _remoteFiles = MutableStateFlow<List<RemoteFile>>(emptyList())
    val remoteFiles: StateFlow<List<RemoteFile>> = _remoteFiles.asStateFlow()

    private val _cloudLoading = MutableStateFlow(false)
    val cloudLoading: StateFlow<Boolean> = _cloudLoading.asStateFlow()

    private val _cloudFilter = MutableStateFlow("all")
    val cloudFilter: StateFlow<String> = _cloudFilter.asStateFlow()

    private val _restoreProgress = MutableStateFlow(RestoreProgress())
    val restoreProgress: StateFlow<RestoreProgress> = _restoreProgress.asStateFlow()

    /** 等待用户选择目标目录的压缩包（文件夹备份 / 克隆包）。 */
    private val _awaitingTarget = MutableStateFlow<RemoteFile?>(null)
    val awaitingTarget: StateFlow<RemoteFile?> = _awaitingTarget.asStateFlow()

    private val _cloneFolders = MutableStateFlow<List<CloneFolder>>(emptyList())
    val cloneFolders: StateFlow<List<CloneFolder>> = _cloneFolders.asStateFlow()

    private val _cloneProgress = MutableStateFlow(CloneProgress())
    val cloneProgress: StateFlow<CloneProgress> = _cloneProgress.asStateFlow()

    private val _lastClone = MutableStateFlow<RemoteFile?>(null)
    val lastClone: StateFlow<RemoteFile?> = _lastClone.asStateFlow()

    init {
        viewModelScope.launch { repository.bootstrap() }
    }

    // ------------------------------------------------------------ 备份

    fun addUris(uris: List<String>, kind: BackupKind) {
        if (uris.isEmpty()) return
        viewModelScope.launch { repository.addUris(uris, kind) }
    }

    fun remove(uri: String) {
        viewModelScope.launch { repository.remove(uri) }
    }

    fun backupOne(uri: String) {
        if (_progress.value.running) return
        if (!ensureLoggedIn()) return
        viewModelScope.launch {
            val item = repository.items.value.firstOrNull { it.uri == uri } ?: return@launch
            _progress.value = BackupProgress(running = true, total = 1, currentName = item.name)
            try {
                repository.backup(item)
                _progress.value = BackupProgress(running = false, done = 1, total = 1)
            } catch (error: Throwable) {
                toastError("上传失败", error)
                _progress.value = BackupProgress()
            }
        }
    }

    fun startBackup() {
        if (_progress.value.running) return
        if (!ensureLoggedIn()) return
        val pending = repository.items.value.filter { it.status != BackupStatus.DONE }
        if (pending.isEmpty()) return
        viewModelScope.launch {
            _progress.value = BackupProgress(running = true, total = pending.size)
            try {
                pending.forEachIndexed { index, item ->
                    _progress.value = _progress.value.copy(done = index, currentName = item.name)
                    repository.backup(item)
                    _progress.value = _progress.value.copy(done = index + 1)
                }
            } catch (error: CloudException) {
                toastError("备份中断", error)
            } catch (error: Throwable) {
                toastError("备份中断", error)
            } finally {
                _progress.value = _progress.value.copy(running = false, currentName = null)
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearAll()
            _progress.value = BackupProgress()
            _usage.value = null
        }
    }

    // ------------------------------------------------------------ 云端浏览

    fun refreshCloud() {
        if (settings.value.token.isEmpty()) return
        viewModelScope.launch {
            _cloudLoading.value = true
            try {
                _usage.value = repository.queryUsage()
                _remoteFiles.value = repository.fetchRemoteFiles()
            } catch (error: Throwable) {
                toastError("拉取云端清单失败", error)
            } finally {
                _cloudLoading.value = false
            }
        }
    }

    fun setCloudFilter(kind: String) {
        _cloudFilter.value = kind
    }

    fun deleteCloudFile(file: RemoteFile) {
        viewModelScope.launch {
            network("删除失败") {
                repository.deleteRemote(file)
                _remoteFiles.value = repository.fetchRemoteFiles()
                _usage.value = repository.queryUsage()
                BlurToast.show("已删除「${file.name}」", title = "云端文件", durationMillis = 2_400L)
            }
        }
    }

    // ------------------------------------------------------------ 拉取

    /** 普通文件直接还原；压缩包先让用户挑目标目录。 */
    fun restore(file: RemoteFile) {
        if (_restoreProgress.value.running) return
        if (!ensureLoggedIn()) return

        if (file.isArchive) {
            _awaitingTarget.value = file
            return
        }

        viewModelScope.launch {
            _restoreProgress.value = RestoreProgress(running = true, total = 1, detail = file.name)
            try {
                val outcome = repository.restore(file) { fraction, detail ->
                    _restoreProgress.value = _restoreProgress.value.copy(fraction = fraction, detail = detail)
                }
                _restoreProgress.value = RestoreProgress()
                BlurToast.show(
                    message = "已保存到 ${outcome.location}/${file.name}",
                    title = "拉取完成",
                    durationMillis = 2_800L,
                )
            } catch (error: Throwable) {
                _restoreProgress.value = RestoreProgress()
                toastError("拉取失败", error)
            }
        }
    }

    fun cancelAwaitingTarget() {
        _awaitingTarget.value = null
    }

    /** 用户选好目录后继续还原压缩包。 */
    fun restoreTo(treeUri: Uri) {
        val file = _awaitingTarget.value ?: return
        _awaitingTarget.value = null
        viewModelScope.launch {
            _restoreProgress.value = RestoreProgress(running = true, total = 1, detail = file.name)
            try {
                val outcome = repository.restore(file, treeUri) { fraction, detail ->
                    _restoreProgress.value = _restoreProgress.value.copy(fraction = fraction, detail = detail)
                }
                _restoreProgress.value = RestoreProgress()
                BlurToast.show(
                    message = "${outcome.items} 个文件已还原到 ${outcome.location}",
                    title = "还原完成",
                    durationMillis = 3_000L,
                )
            } catch (error: Throwable) {
                _restoreProgress.value = RestoreProgress()
                toastError("还原失败", error)
            }
        }
    }

    /** 一次性把云端普通文件全部拉回默认目录；压缩包会跳过。 */
    fun restoreAll() {
        if (_restoreProgress.value.running) return
        if (!ensureLoggedIn()) return

        val targets = _remoteFiles.value.filter { !it.isArchive }
        if (targets.isEmpty()) {
            BlurToast.show("云端没有可直接拉取的文件", title = "暂无可拉取内容", durationMillis = 2_600L)
            return
        }

        viewModelScope.launch {
            var done = 0
            var failed = 0
            _restoreProgress.value = RestoreProgress(running = true, total = targets.size)

            targets.forEach { file ->
                _restoreProgress.value = _restoreProgress.value.copy(
                    done = done,
                    fraction = 0f,
                    detail = file.name,
                )
                val result = runCatching {
                    repository.restore(file) { fraction, detail ->
                        _restoreProgress.value = _restoreProgress.value.copy(
                            fraction = fraction,
                            detail = detail,
                        )
                    }
                }
                if (result.isFailure) failed++
                done++
                _restoreProgress.value = _restoreProgress.value.copy(done = done)
            }

            _restoreProgress.value = RestoreProgress()
            val text = if (failed == 0) {
                "${targets.size} 个文件已按类型存好"
            } else {
                "完成 ${targets.size - failed} 个，失败 $failed 个"
            }
            BlurToast.show(text, title = "全部拉取结束", durationMillis = 3_000L)
        }
    }

    // ------------------------------------------------------------ 克隆模式

    fun addCloneFolder(uri: String) {
        val name = repository.treeName(uri)
        val current = _cloneFolders.value
        if (current.any { it.uri == uri }) return
        _cloneFolders.value = current + CloneFolder(uri = uri, name = name)
    }

    fun removeCloneFolder(uri: String) {
        _cloneFolders.value = _cloneFolders.value.filterNot { it.uri == uri }
    }

    fun startCloneBackup() {
        if (_cloneProgress.value.running) return
        if (!ensureLoggedIn()) return
        val folders = _cloneFolders.value
        if (folders.isEmpty()) {
            BlurToast.show("先添加至少一个文件夹", title = "克隆模式", durationMillis = 2_400L)
            return
        }

        viewModelScope.launch {
            _cloneProgress.value = CloneProgress(running = true, phase = "准备中…")
            try {
                val remote = repository.backupClone(folders) { phase ->
                    _cloneProgress.value = CloneProgress(running = true, phase = phase)
                }
                _lastClone.value = remote
                _cloneProgress.value = CloneProgress()
                _remoteFiles.value = runCatching { repository.fetchRemoteFiles() }
                    .getOrDefault(_remoteFiles.value)
                BlurToast.show(
                    "已上传「${remote.name}」，换设备时可以从云端还原",
                    title = "克隆备份完成",
                    durationMillis = 3_200L,
                )
            } catch (error: Throwable) {
                _cloneProgress.value = CloneProgress()
                toastError("克隆备份失败", error)
            }
        }
    }

    // ------------------------------------------------------------ 账号与外观

    fun queryUsage() {
        viewModelScope.launch { network { _usage.value = repository.queryUsage() } }
    }

    fun loadRemoteFiles() {
        viewModelScope.launch { network { _remoteFiles.value = repository.fetchRemoteFiles() } }
    }

    fun signIn(account: String, secret: String) {
        viewModelScope.launch {
            network("登录失败") {
                _session.value = repository.signIn(account, secret).account
                BlurToast.show(
                    message = "已连接 ${settings.value.endpoint}",
                    title = "登录成功",
                    durationMillis = 2_600L,
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _session.value = null
            network { repository.signOut() }
        }
    }

    fun setEndpoint(value: String) = repository.setEndpoint(value)

    fun setThemeMode(mode: ThemeMode) = repository.setThemeMode(mode)

    fun setDynamicColor(enabled: Boolean) = repository.setDynamicColor(enabled)

    fun setWifiOnly(enabled: Boolean) = repository.setWifiOnly(enabled)

    fun setUiStyle(style: UiStyle) = repository.setUiStyle(style)

    fun setGlassBars(enabled: Boolean) = repository.setGlassBars(enabled)

    // ------------------------------------------------------------ 内部

    private suspend fun network(title: String = "云端请求失败", block: suspend () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            toastError(title, error)
        }
    }

    private fun ensureLoggedIn(): Boolean {
        if (settings.value.token.isNotEmpty()) return true
        BlurToast.show(
            message = "先在「设置」里填服务器地址和账号，登录之后再备份",
            title = "还没登录云端",
            durationMillis = 3_200L,
        )
        return false
    }

    private fun toastError(title: String, error: Throwable) {
        BlurToast.show(
            message = error.message ?: "未知错误",
            title = title,
            durationMillis = 3_200L,
        )
    }

    companion object {
        fun factory(repository: BackupRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel(repository) }
        }
    }
}
