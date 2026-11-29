package com.totaow.nativeclient.di

import android.content.Context
import com.totaow.nativeclient.data.BackupRepository
import com.totaow.nativeclient.data.local.BackupStore
import com.totaow.nativeclient.data.local.LocalFileInspector
import com.totaow.nativeclient.data.local.SettingsStore
import com.totaow.nativeclient.data.local.TreeArchive
import com.totaow.nativeclient.data.remote.CloudApi
import com.totaow.nativeclient.data.remote.HttpCloudApi
import com.totaow.nativeclient.data.restore.RestoreService

/**
 * 极简依赖容器，进程内单例。
 */
object ServiceLocator {

    private lateinit var appContext: Context

    val backupStore: BackupStore by lazy { BackupStore(appContext) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val fileInspector: LocalFileInspector by lazy { LocalFileInspector(appContext.contentResolver) }
    val treeArchive: TreeArchive by lazy { TreeArchive(appContext.contentResolver) }

    /** 真实实现：OkHttp 直连自托管服务端。 */
    val api: CloudApi by lazy {
        HttpCloudApi(
            resolver = appContext.contentResolver,
            endpointProvider = { settingsStore.state.value.endpoint },
            tokenProvider = { settingsStore.state.value.token },
        )
    }

    val restoreService: RestoreService by lazy {
        RestoreService(
            resolver = appContext.contentResolver,
            api = api,
            archive = treeArchive,
            cacheDir = appContext.cacheDir,
        )
    }

    val repository: BackupRepository by lazy {
        BackupRepository(
            store = backupStore,
            settings = settingsStore,
            inspector = fileInspector,
            api = api,
            archive = treeArchive,
            restoreService = restoreService,
            cacheDir = appContext.cacheDir,
        )
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
