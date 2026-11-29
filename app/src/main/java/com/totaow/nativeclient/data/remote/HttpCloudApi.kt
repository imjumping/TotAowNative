package com.totaow.nativeclient.data.remote

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** 云端返回了错误，或者网络本身不通。[message] 可以直接展示给用户。 */
class CloudException(
    message: String,
    val status: Int = 0,
    val code: String = "",
) : IOException(message)

/**
 * 真·云端实现：对接自托管的 TotAow 服务端（默认 `http://<树莓派IP>:5000`）。
 *
 * 上传流程和 native 版一致：先 `POST /api/uploads` 拿直传地址，再用 PUT 把文件本体推上去，
 * 服务端边收边落盘，所以大文件也不会整个读进内存。
 */
class HttpCloudApi(
    private val resolver: ContentResolver,
    private val endpointProvider: () -> String,
    private val tokenProvider: () -> String,
) : CloudApi {

    override val isImplemented: Boolean = true

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // ------------------------------------------------------------ 登录

    override suspend fun login(endpoint: String, account: String, secret: String): AuthSession =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("account", account)
                .put("secret", secret)
                .toString()

            val request = Request.Builder()
                .url(url(endpoint, "/api/auth/login"))
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            execute(request) { body ->
                val json = JSONObject(body)
                val accountJson = json.getJSONObject("account")
                AuthSession(
                    account = RemoteAccount(
                        id = accountJson.optString("id"),
                        nickname = accountJson.optString("nickname"),
                        email = accountJson.optString("email"),
                    ),
                    token = json.getString("token"),
                )
            }
        }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            val request = authorized("/api/auth/logout").post(EMPTY_BODY).build()
            runCatching { execute(request) { "" } }
            Unit
        }
    }

    override suspend fun fetchAccount(): RemoteAccount = withContext(Dispatchers.IO) {
        val request = authorized("/api/me").get().build()
        execute(request) { body ->
            val json = JSONObject(body)
            RemoteAccount(
                id = json.optString("id"),
                nickname = json.optString("nickname"),
                email = json.optString("email"),
            )
        }
    }

    // ------------------------------------------------------------ 上传

    override suspend fun requestUploadTicket(
        name: String,
        sizeBytes: Long,
        mimeType: String?,
        kind: String,
        origin: String,
    ): UploadTicket = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("name", name)
            .put("sizeBytes", sizeBytes)
            .put("mimeType", mimeType ?: "")
            .put("kind", kind)
            .put("origin", origin)
            .toString()

        val request = authorized("/api/uploads")
            .post(payload.toRequestBody(jsonMediaType))
            .build()

        execute(request) { body ->
            val json = JSONObject(body)
            UploadTicket(
                remoteId = json.getString("remoteId"),
                uploadUrl = json.getString("uploadUrl"),
                expiresAt = json.optLong("expiresAt"),
            )
        }
    }

    override suspend fun uploadObject(ticket: UploadTicket, uri: String): RemoteFile =
        withContext(Dispatchers.IO) {            val parsed = Uri.parse(uri)
            val contentType = resolver.getType(parsed)?.toMediaTypeOrNull()
                ?: "application/octet-stream".toMediaType()
            val size = querySize(parsed)

            val body = object : RequestBody() {
                override fun contentType() = contentType

                override fun contentLength(): Long = size

                override fun writeTo(sink: BufferedSink) {
                    val input = resolver.openInputStream(parsed)
                        ?: throw CloudException("读不到本地文件，可能授权已失效，请重新选一次")
                    input.source().use { source -> sink.writeAll(source) }
                }
            }

            // 上传地址是服务端签发的完整 URL，直接 PUT 原始字节
            val request = Request.Builder()
                .url(ticket.uploadUrl)
                .put(body)
                .build()

            execute(request) { responseBody ->
                val json = JSONObject(responseBody)
                RemoteFile(
                    remoteId = json.getString("remoteId"),
                    name = json.optString("name"),
                    sizeBytes = json.optLong("sizeBytes"),
                    uploadedAt = json.optLong("uploadedAt").toEpochMillis(),
                    kind = json.optString("kind", "file"),
                    origin = json.optString("origin"),
                    mimeType = json.optString("mimeType"),
                )
            }
        }

    override suspend fun downloadTo(
        remoteId: String,
        sink: java.io.OutputStream,
        onProgress: (Long, Long) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        val request = authorized("/download/$remoteId").get().build()

        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            throw CloudException("连不上服务器：${error.message ?: "网络错误"}")
        }

        response.use { result ->
            if (!result.isSuccessful) {
                throw parseError(result.code, result.body?.string().orEmpty())
            }

            val body = result.body ?: throw CloudException("服务器没有返回文件内容")
            val total = body.contentLength()
            var done = 0L
            var lastReported = 0L

            body.byteStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    sink.write(buffer, 0, read)
                    done += read
                    // 每 256KB 报一次，别让主线程被进度刷屏
                    if (done - lastReported >= 256 * 1024 || (total > 0 && done == total)) {
                        lastReported = done
                        onProgress(done, total)
                    }
                }
            }
            sink.flush()
            onProgress(done, if (total > 0) total else done)
            done
        }
    }

    // ------------------------------------------------------------ 列表 / 用量 / 删除

    override suspend fun fetchRemoteFiles(): List<RemoteFile> = withContext(Dispatchers.IO) {
        val request = authorized("/api/files").get().build()
        execute(request) { body ->
            val array = JSONArray(body)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        RemoteFile(
                            remoteId = item.optString("remoteId"),
                            name = item.optString("name"),
                            sizeBytes = item.optLong("sizeBytes"),
                            uploadedAt = item.optLong("uploadedAt").toEpochMillis(),
                            kind = item.optString("kind", "file"),
                            origin = item.optString("origin"),
                            mimeType = item.optString("mimeType"),
                        )
                    )
                }
            }
        }
    }

    override suspend fun deleteRemote(remoteId: String) {
        withContext(Dispatchers.IO) {
            val request = authorized("/api/files/$remoteId").delete().build()
            execute(request) { "" }
            Unit
        }
    }

    override suspend fun fetchUsage(): RemoteUsage = withContext(Dispatchers.IO) {
        val request = authorized("/api/usage").get().build()
        execute(request) { body ->
            val json = JSONObject(body)
            RemoteUsage(
                fileCount = json.optInt("fileCount"),
                usedBytes = json.optLong("usedBytes"),
                quotaBytes = json.optLong("quotaBytes"),
            )
        }
    }

    // ------------------------------------------------------------ 内部

    private fun url(endpoint: String, path: String): String = normalize(endpoint) + path

    private fun authorized(path: String): Request.Builder {
        val builder = Request.Builder().url(url(endpointProvider(), path))
        val token = tokenProvider()
        if (token.isNotEmpty()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private fun normalize(raw: String): String {
        var value = raw.trim().ifEmpty { "http://127.0.0.1:5000" }
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "http://$value"
        }
        return value.trimEnd('/')
    }

    private fun querySize(uri: Uri): Long {
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun <T> execute(request: Request, parse: (String) -> T): T {
        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            throw CloudException("连不上服务器：${error.message ?: "网络错误"}")
        }

        response.use { result ->
            val text = result.body?.string().orEmpty()
            if (!result.isSuccessful) {
                throw parseError(result.code, text)
            }
            return parse(text)
        }
    }

    private fun parseError(status: Int, body: String): CloudException {
        val message = runCatching {
            val json = JSONObject(body)
            json.optString("message").ifEmpty { json.optString("error") }
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val friendly = message ?: when (status) {
            401 -> "登录已过期，请重新登录"
            403 -> "没有权限"
            404 -> "接口不存在，检查服务器地址"
            413 -> "文件太大，超过服务端上限"
            507 -> "云端空间不足"
            else -> "服务器返回 HTTP $status"
        }
        return CloudException(friendly, status)
    }

    private companion object {
        val EMPTY_BODY: RequestBody = "".toRequestBody("application/json; charset=utf-8".toMediaType())
    }

    /** 服务端时间戳是秒，客户端统一用毫秒。 */
    private fun Long.toEpochMillis(): Long = if (this in 1..99_999_999_999L) this * 1000 else this
}
