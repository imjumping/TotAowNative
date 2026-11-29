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
    val kind: String = "file",
    val origin: String = "",
    val mimeType: String = "",
) {
    /** 需要在目标文件夹里解压还原的包（文件夹备份 / 克隆包）。 */
    val isArchive: Boolean get() = kind == "folder" || kind == "bundle"
}

/** 云端空间用量。 */
data class RemoteUsage(
    val fileCount: Int,
    val usedBytes: Long,
    val quotaBytes: Long,
)

/**
 * 云端备份接口契约，对应自托管 TotAow 服务端（默认 `http://<树莓派IP>:5000`）。
 *
 * 实现见 [HttpCloudApi]；上传走「先申请凭证、再 PUT 原始字节」的直传流程，
 * 服务端边收边落盘，大文件也不会整个读进内存。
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

    /** POST {endpoint}/uploads：申请直传凭证。[kind] 见服务端 image/video/audio/file/folder/bundle。 */
    suspend fun requestUploadTicket(
        name: String,
        sizeBytes: Long,
        mimeType: String?,
        kind: String = "file",
        origin: String = "",
    ): UploadTicket

    /** PUT {uploadUrl}：把 [uri] 指向的数据本体推上云端。 */
    suspend fun uploadObject(ticket: UploadTicket, uri: String): RemoteFile

    /** GET {endpoint}/download/{remoteId}：把文件写进 [sink]，回调 (已下载, 总大小)。 */
    suspend fun downloadTo(
        remoteId: String,
        sink: java.io.OutputStream,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Long

    /** GET {endpoint}/files：云端已有文件的清单（用于恢复 / 查重）。 */
    suspend fun fetchRemoteFiles(): List<RemoteFile>

    /** DELETE {endpoint}/files/{remoteId} */
    suspend fun deleteRemote(remoteId: String)

    /** GET {endpoint}/usage */
    suspend fun fetchUsage(): RemoteUsage
}
