package com.totaow.nativeclient.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.totaow.nativeclient.data.BackupRepository
import com.totaow.nativeclient.data.local.ThemeMode
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import com.totaow.nativeclient.data.remote.RemoteAccount
import com.totaow.nativeclient.data.remote.RemoteFile
import com.totaow.nativeclient.data.remote.RemoteNotImplementedException
import com.totaow.nativeclient.data.remote.RemoteUsage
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

    init {
        viewModelScope.launch { repository.bootstrap() }
    }

    fun addUris(uris: List<String>, kind: BackupKind) {
        if (uris.isEmpty()) return
        viewModelScope.launch { repository.addUris(uris, kind) }
    }

    fun remove(uri: String) {
        viewModelScope.launch { repository.remove(uri) }
    }

    fun backupOne(uri: String) {
        if (_progress.value.running) return
        viewModelScope.launch {
            val item = repository.items.value.firstOrNull { it.uri == uri } ?: return@launch
            _progress.value = BackupProgress(running = true, total = 1, currentName = item.name)
            try {
                repository.backup(item)
                _progress.value = BackupProgress(running = false, done = 1, total = 1)
            } catch (_: RemoteNotImplementedException) {
                _progress.value = BackupProgress()
            } catch (_: Throwable) {
                _progress.value = BackupProgress()
            }
        }
    }

    fun startBackup() {
        if (_progress.value.running) return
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
            } catch (_: RemoteNotImplementedException) {
                // 网络层还没写，提示已弹出，剩下的保持待备份
            } catch (_: Throwable) {
                // 单条失败已经记录在条目上，继续跑下一条会更友好，这里简单收尾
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

    fun queryUsage() {
        viewModelScope.launch { network { _usage.value = repository.queryUsage() } }
    }

    fun loadRemoteFiles() {
        viewModelScope.launch { network { _remoteFiles.value = repository.fetchRemoteFiles() } }
    }

    fun signIn(account: String, secret: String) {
        viewModelScope.launch { network { _session.value = repository.signIn(account, secret).account } }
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

    /** 网络动作统一入口：未实现异常静默处理，提示已经弹过了。 */
    private suspend fun network(block: suspend () -> Unit) {
        try {
            block()
        } catch (_: RemoteNotImplementedException) {
            // ignore
        } catch (_: Throwable) {
            // ignore
        }
    }

    companion object {
        fun factory(repository: BackupRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel(repository) }
        }
    }
}
