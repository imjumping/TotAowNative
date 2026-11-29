package com.totaow.nativeclient.ui

import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.di.ServiceLocator
import com.totaow.nativeclient.ui.screens.CloneScreen
import com.totaow.nativeclient.ui.screens.CloudScreen
import com.totaow.nativeclient.ui.screens.HomeScreen
import com.totaow.nativeclient.ui.screens.SettingsScreen
import com.totaow.nativeclient.ui.design.GlassAwareShell
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 不同机型对相册多选的数量上限不同，这里跟着系统给的上限走。 */
private fun pickImagesMaxLimit(): Int {
    val limit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { MediaStore.getPickImagesMaxLimit() }.getOrDefault(100)
    } else {
        100
    }
    return limit.coerceAtLeast(2)
}

private enum class MainTab {
    Backup,
    Cloud,
    Clone,
    Settings,
}

@Composable
fun TotAowRoot() {
    val viewModel: AppViewModel = viewModel(factory = AppViewModel.factory(ServiceLocator.repository))
    val items by viewModel.items.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()
    val remoteFiles by viewModel.remoteFiles.collectAsStateWithLifecycle()
    val cloudLoading by viewModel.cloudLoading.collectAsStateWithLifecycle()
    val cloudFilter by viewModel.cloudFilter.collectAsStateWithLifecycle()
    val restoreProgress by viewModel.restoreProgress.collectAsStateWithLifecycle()
    val awaitingTarget by viewModel.awaitingTarget.collectAsStateWithLifecycle()
    val cloneFolders by viewModel.cloneFolders.collectAsStateWithLifecycle()
    val cloneProgress by viewModel.cloneProgress.collectAsStateWithLifecycle()
    val lastClone by viewModel.lastClone.collectAsStateWithLifecycle()

    var tab by remember { mutableStateOf(MainTab.Backup) }

    // 相册多选（系统 Photo Picker，无需读存储权限）
    val photoPickerContract = remember { ActivityResultContracts.PickMultipleVisualMedia(pickImagesMaxLimit()) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = photoPickerContract,
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.IMAGE)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = photoPickerContract,
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.VIDEO)
    }

    // 任意文件 / 音频多选
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.FILE)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.AUDIO)
    }

    // 整个文件夹（tree URI）
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.addUris(listOf(uri.toString()), BackupKind.FOLDER)
    }

    // 克隆模式：可反复添加多个目录
    val cloneFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.addCloneFolder(uri.toString())
    }

    // 还原压缩包时选目标目录
    val targetFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.restoreTo(uri) else viewModel.cancelAwaitingTarget()
    }

    // 用户点了「还原到…」之后自动弹目录选择
    LaunchedEffect(awaitingTarget) {
        if (awaitingTarget != null) targetFolderPicker.launch(null)
    }

    // 切到云端/克隆页时顺手刷新一次，避免看到旧列表
    LaunchedEffect(tab, settings.token) {
        if ((tab == MainTab.Cloud || tab == MainTab.Clone) && settings.token.isNotEmpty()) {
            viewModel.refreshCloud()
        }
    }

    val tabs = listOf(
        "备份" to Icons.Rounded.CloudUpload,
        "云端" to Icons.Rounded.Cloud,
        "克隆" to Icons.Rounded.ContentCopy,
        "设置" to Icons.Rounded.Tune,
    )
    val pageTitle = when (tab) {
        MainTab.Backup -> "云端备份"
        MainTab.Cloud -> "云端文件"
        MainTab.Clone -> "克隆模式"
        MainTab.Settings -> "设置"
    }

    GlassAwareShell(
        glassEnabled = settings.glassBars,
        title = pageTitle,
        tabs = tabs,
        selectedIndex = tab.ordinal,
        onSelectTab = { tab = MainTab.entries[it] },
        topBarActions = {
            if (tab == MainTab.Cloud) {
                GlassIconButton(onClick = viewModel::refreshCloud) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    ) { innerPadding ->
        // innerPadding 作为各页滚动区的 contentPadding：首尾条目避开玻璃栏，
        // 但滚动时条目会从玻璃底下经过，玻璃才有内容可模糊。
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            when (tab) {
                MainTab.Backup -> HomeScreen(
                    items = items,
                    progress = progress,
                    lastBackupAt = settings.lastBackupAt,
                    cloudImplemented = ServiceLocator.repository.cloudImplemented,
                    contentPadding = innerPadding,
                    onPickPhotos = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickVideos = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                    onPickFolder = { folderPicker.launch(null) },
                    onStartBackup = viewModel::startBackup,
                    onBackupOne = viewModel::backupOne,
                    onRemove = viewModel::remove,
                )

                MainTab.Cloud -> CloudScreen(
                    files = remoteFiles,
                    usage = usage,
                    loading = cloudLoading,
                    filter = cloudFilter,
                    restore = restoreProgress,
                    contentPadding = innerPadding,
                    onRefresh = viewModel::refreshCloud,
                    onFilter = viewModel::setCloudFilter,
                    onRestore = viewModel::restore,
                    onDelete = viewModel::deleteCloudFile,
                    onRestoreAll = viewModel::restoreAll,
                )

                MainTab.Clone -> CloneScreen(
                    folders = cloneFolders,
                    progress = cloneProgress,
                    bundles = remoteFiles.filter { it.kind == "bundle" },
                    lastClone = lastClone,
                    contentPadding = innerPadding,
                    onAddFolder = { cloneFolderPicker.launch(null) },
                    onRemoveFolder = viewModel::removeCloneFolder,
                    onStart = viewModel::startCloneBackup,
                    onRestoreBundle = viewModel::restore,
                )

                MainTab.Settings -> SettingsScreen(
                    settings = settings,
                    session = session,
                    usage = usage,
                    remoteFileCount = remoteFiles.size,
                    cloudImplemented = ServiceLocator.repository.cloudImplemented,
                    contentPadding = innerPadding,
                    onEndpointChange = viewModel::setEndpoint,
                    onSignIn = viewModel::signIn,
                    onSignOut = viewModel::signOut,
                    onQueryUsage = viewModel::queryUsage,
                    onLoadRemoteFiles = viewModel::loadRemoteFiles,
                    onWifiOnlyChange = viewModel::setWifiOnly,
                    onClearAll = viewModel::clearAll,
                    onThemeChange = viewModel::setThemeMode,
                    onDynamicColorChange = viewModel::setDynamicColor,
                    onUiStyleChange = viewModel::setUiStyle,
                    onGlassBarsChange = viewModel::setGlassBars,
                )
            }
        }
    }
}
