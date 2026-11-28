package com.totaow.nativeclient.data.local

import android.content.Context
import com.totaow.nativeclient.data.model.BackupItem
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.data.model.BackupStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 备份清单的本地索引（JSON 文件）。
 *
 * 只存「哪些数据要备份 / 备份到哪一步」，文件本体永远留在用户设备上，
 * 通过 SAF 的 content:// URI 按需读取。
 */
class BackupStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()

    private val _items = MutableStateFlow<List<BackupItem>>(emptyList())
    val items: StateFlow<List<BackupItem>> = _items.asStateFlow()

    private var loaded = false

    fun find(uri: String): BackupItem? = _items.value.firstOrNull { it.uri == uri }

    suspend fun ensureLoaded() = mutex.withLock { loadLocked() }

    /** 返回真正新增的条数（已存在的 URI 会被忽略）。 */
    suspend fun addAll(newItems: List<BackupItem>): Int = mutex.withLock {
        loadLocked()
        val existing = _items.value.map { it.uri }.toSet()
        val fresh = newItems.filter { it.uri !in existing }
        if (fresh.isEmpty()) return@withLock 0
        val next = (_items.value + fresh).sortedByDescending { it.addedAt }
        _items.value = next
        persistLocked(next)
        fresh.size
    }

    suspend fun update(uri: String, transform: (BackupItem) -> BackupItem) = mutex.withLock {
        loadLocked()
        var changed = false
        val next = _items.value.map { item ->
            if (item.uri == uri) {
                changed = true
                transform(item)
            } else {
                item
            }
        }
        if (changed) {
            _items.value = next
            persistLocked(next)
        }
    }

    suspend fun remove(uri: String) = mutex.withLock {
        loadLocked()
        val next = _items.value.filterNot { it.uri == uri }
        _items.value = next
        persistLocked(next)
    }

    suspend fun clear() = mutex.withLock {
        loadLocked()
        _items.value = emptyList()
        persistLocked(emptyList())
    }

    private suspend fun loadLocked() {
        if (loaded) return
        val list = withContext(Dispatchers.IO) {
            if (file.exists()) {
                runCatching { decode(file.readText()) }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }
        _items.value = list.sortedByDescending { it.addedAt }
        loaded = true
    }

    private suspend fun persistLocked(list: List<BackupItem>) = withContext(Dispatchers.IO) {
        runCatching { file.writeText(encode(list)) }
        Unit
    }

    private fun encode(list: List<BackupItem>): String {
        val array = JSONArray()
        list.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uri", item.uri)
                    put("name", item.name)
                    put("sizeBytes", item.sizeBytes)
                    put("mimeType", item.mimeType ?: JSONObject.NULL)
                    put("kind", item.kind.name)
                    put("addedAt", item.addedAt)
                    put("status", item.status.name)
                    put("remoteId", item.remoteId ?: JSONObject.NULL)
                    put("uploadedAt", item.uploadedAt ?: JSONObject.NULL)
                    put("errorMessage", item.errorMessage ?: JSONObject.NULL)
                }
            )
        }
        return JSONObject().put("version", 1).put("items", array).toString()
    }

    private fun decode(raw: String): List<BackupItem> {
        val array = JSONObject(raw).optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val uri = json.optString("uri")
                if (uri.isBlank()) continue
                add(
                    BackupItem(
                        uri = uri,
                        name = json.optString("name"),
                        sizeBytes = json.optLong("sizeBytes"),
                        mimeType = if (json.isNull("mimeType")) null else json.optString("mimeType"),
                        kind = runCatching { BackupKind.valueOf(json.optString("kind")) }
                            .getOrDefault(BackupKind.FILE),
                        addedAt = json.optLong("addedAt"),
                        status = runCatching { BackupStatus.valueOf(json.optString("status")) }
                            .getOrDefault(BackupStatus.PENDING),
                        remoteId = if (json.isNull("remoteId")) null else json.optString("remoteId"),
                        uploadedAt = if (json.isNull("uploadedAt")) null else json.optLong("uploadedAt"),
                        errorMessage = if (json.isNull("errorMessage")) null else json.optString("errorMessage"),
                    )
                )
            }
        }
    }

    private companion object {
        const val FILE_NAME = "totaow_backups.json"
    }
}
