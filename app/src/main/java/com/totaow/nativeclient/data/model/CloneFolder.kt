package com.totaow.nativeclient.data.model

/** 克隆模式里选中的一个源文件夹（SAF tree URI）。 */
data class CloneFolder(
    val uri: String,
    val name: String,
    val addedAt: Long = System.currentTimeMillis(),
)
