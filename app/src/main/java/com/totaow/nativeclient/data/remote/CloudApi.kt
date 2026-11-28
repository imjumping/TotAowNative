package com.totaow.nativeclient.data.remote

/** 云端账号。 */
data class RemoteAccount(
    val id: String,
    val nickname: String,
    val email: String,
)

/** 登录成功后的会话。 */
data class AuthSession(
    val account: RemoteAccount,
    val token: String,
)

/** 上传凭证：云端签发的直传地址 + 本次备份的远端 id。 */
data class UploadTicket(
    val remoteId: String,
    val uploadUrl: String,
    val expiresAt: Long,
)

/** 云端最终落盘的文件。 */
data class RemoteFile(
    val remoteId: String,
    val name: String,
    val sizeBytes: Long,
    val uploadedAt: Long,
)

/** 云端空间用量。 */
data class RemoteUsage(
    val fileCount: Int,
    val usedBytes: Long,
    val quotaBytes: Long,
)

/**
 * 云端备份接口契约 —— 后端还没写，所以这里只有空实现。
 *
 * **接入步骤**
 * 1. 新建 `RemoteCloudApi : CloudApi`，用 OkHttp / Retrofit / Ktor 实现下面 8 个方法；
 * 2. 把 [com.totaow.nativeclient.di.ServiceLocator] 里的 `StubCloudApi()` 换成它；
 * 3. 真实上传建议先拿 [requestUploadTicket] 的直传地址，再用 PUT 把 uri 的字节流推上去。
 *
 * **约定**：未实现的方法沿用 [StubCloudApi] 的写法 —— 先弹提示，再抛
 * [RemoteNotImplementedException]，UI 层会吞掉异常，只留下那条提示。
 */
interface CloudApi {

    /** 当前实现是否已经接通真实网络。 */
    val isImplemented: Boolean

    /** POST {endpoint}/auth/login */
    suspend fun login(endpoint: String, account: String, secret: String): AuthSession

    /** POST {endpoint}/auth/logout */
    suspend fun logout()

    /** GET {endpoint}/me */
    suspend fun fetchAccount(): RemoteAccount

    /** POST {endpoint}/uploads：申请直传凭证。 */
    suspend fun requestUploadTicket(name: String, sizeBytes: Long, mimeType: String?): UploadTicket

    /** PUT {uploadUrl}：把 [uri] 指向的数据本体推上云端。 */
    suspend fun uploadObject(ticket: UploadTicket, uri: String): RemoteFile

    /** GET {endpoint}/files：云端已有文件的清单（用于恢复 / 查重）。 */
    suspend fun fetchRemoteFiles(): List<RemoteFile>

    /** DELETE {endpoint}/files/{remoteId} */
    suspend fun deleteRemote(remoteId: String)

    /** GET {endpoint}/usage */
    suspend fun fetchUsage(): RemoteUsage
}

/** 调用到未实现的网络方法时抛出，UI 层捕获后静默即可（提示已经弹过）。 */
class RemoteNotImplementedException(message: String) : IllegalStateException(message)
