package com.totaow.nativeclient.data.model

/** 备份来源类型。 */
enum class BackupKind {
    IMAGE,
    VIDEO,
    AUDIO,
    FILE,
    FOLDER,
}

/** 单条数据的备份状态。 */
enum class BackupStatus {
    /** 已加入清单，还没传过。 */
    PENDING,

    /** 正在上传。 */
    UPLOADING,

    /** 云端已有副本。 */
    DONE,

    /** 上传失败（接口接通后才会出现）。 */
    FAILED,
}

/**
 * 一条待备份的数据。
 *
 * 用 SAF 拿到的 content:// URI 做唯一标识；[sizeBytes] 对文件夹不可知，保持 0。
 */
data class BackupItem(
    val uri: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val kind: BackupKind,
    val addedAt: Long = System.currentTimeMillis(),
    val status: BackupStatus = BackupStatus.PENDING,
    val remoteId: String? = null,
    val uploadedAt: Long? = null,
    val errorMessage: String? = null,
) {
    val id: String get() = uri
}
