package com.totaow.nativeclient.data.remote

import com.totaow.nativeclient.ui.toast.BlurToast

/**
 * 网络层的空实现。
 *
 * 每个方法都做同一件事：先弹出「尚未实现」的提示（背景模糊 toast），再抛
 * [RemoteNotImplementedException]。UI 只要忽略这个异常，用户看到的就是一条提示 ——
 * 提醒你把真正的请求补上。
 */
class StubCloudApi : CloudApi {

    override val isImplemented: Boolean = false

    override suspend fun login(endpoint: String, account: String, secret: String): AuthSession =
        notImplemented("login()", "POST /auth/login")

    override suspend fun logout() {
        notImplemented("logout()", "POST /auth/logout")
    }

    override suspend fun fetchAccount(): RemoteAccount =
        notImplemented("fetchAccount()", "GET /me")

    override suspend fun requestUploadTicket(
        name: String,
        sizeBytes: Long,
        mimeType: String?,
    ): UploadTicket = notImplemented(
        "requestUploadTicket()",
        "POST /uploads · 申请直传地址",
    )

    override suspend fun uploadObject(ticket: UploadTicket, uri: String): RemoteFile =
        notImplemented("uploadObject()", "PUT ${ticket.uploadUrl}")

    override suspend fun fetchRemoteFiles(): List<RemoteFile> =
        notImplemented("fetchRemoteFiles()", "GET /files")

    override suspend fun deleteRemote(remoteId: String) {
        notImplemented("deleteRemote()", "DELETE /files/{id}")
    }

    override suspend fun fetchUsage(): RemoteUsage =
        notImplemented("fetchUsage()", "GET /usage")
}

/**
 * 「这里还没写」的统一出口。
 *
 * 提示走 [BlurToast]：屏幕内容实时模糊，中间浮出一个和系统 toast 一样的黑胶囊。
 * 想换回系统原生 Toast，把这里替换成
 * `Toast.makeText(context, "...", Toast.LENGTH_LONG).show()` 即可（系统 toast 无法做背景模糊）。
 */
private fun notImplemented(method: String, hint: String): Nothing {
    BlurToast.show(
        title = "云端接口未实现",
        message = "$method 还没实现\n$hint",
        durationMillis = 3_200L,
    )
    throw RemoteNotImplementedException("未实现的网络方法：$method")
}
