package com.totaow.nativeclient.di

import android.content.Context
import com.totaow.nativeclient.data.BackupRepository
import com.totaow.nativeclient.data.local.BackupStore
import com.totaow.nativeclient.data.local.LocalFileInspector
import com.totaow.nativeclient.data.local.SettingsStore
import com.totaow.nativeclient.data.remote.CloudApi
import com.totaow.nativeclient.data.remote.StubCloudApi

/**
 * 极简依赖容器。等云端接口写好，只需要把 [api] 换成真实实现。
 */
object ServiceLocator {

    private lateinit var appContext: Context

    val backupStore: BackupStore by lazy { BackupStore(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val fileInspector: LocalFileInspector by lazy { LocalFileInspector(appContext.contentResolver) }

    /** TODO(接入云端)：把 StubCloudApi() 换成 RemoteCloudApi(...)。 */
    val api: CloudApi by lazy { StubCloudApi() }

    val repository: BackupRepository by lazy {
        BackupRepository(
            store = backupStore,
            settings = settingsStore,
            inspector = fileInspector,
            api = api,
        )
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
