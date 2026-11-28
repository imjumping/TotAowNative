package com.totaow.nativeclient.ui

import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.totaow.nativeclient.data.model.BackupKind
import com.totaow.nativeclient.di.ServiceLocator
import com.totaow.nativeclient.ui.screens.HomeScreen
import com.totaow.nativeclient.ui.screens.SettingsScreen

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

    var tab by remember { mutableStateOf(MainTab.Backup) }

    // 相册多选（系统 Photo Picker，无需读存储权限）
    val photoPickerContract = remember { ActivityResultContracts.PickMultipleVisualMedia(pickImagesMaxLimit()) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = photoPickerContract,
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.IMAGE)
    }

    // 任意文件多选
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addUris(uris.map { it.toString() }, BackupKind.FILE)
    }

    // 整个文件夹（tree URI）
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.addUris(listOf(uri.toString()), BackupKind.FOLDER)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(
                    selected = tab == MainTab.Backup,
                    onClick = { tab = MainTab.Backup },
                    icon = { Icon(Icons.Rounded.CloudUpload, contentDescription = null) },
                    label = { Text("备份") },
                )
                NavigationBarItem(
                    selected = tab == MainTab.Settings,
                    onClick = { tab = MainTab.Settings },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                    label = { Text("设置") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (tab) {
                MainTab.Backup -> HomeScreen(
                    items = items,
                    progress = progress,
                    lastBackupAt = settings.lastBackupAt,
                    cloudImplemented = ServiceLocator.repository.cloudImplemented,
                    onPickPhotos = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                    onPickFolder = { folderPicker.launch(null) },
                    onStartBackup = viewModel::startBackup,
                    onBackupOne = viewModel::backupOne,
                    onRemove = viewModel::remove,
                )

                MainTab.Settings -> SettingsScreen(
                    settings = settings,
                    session = session,
                    usage = usage,
                    remoteFileCount = remoteFiles.size,
                    cloudImplemented = ServiceLocator.repository.cloudImplemented,
                    onEndpointChange = viewModel::setEndpoint,
                    onSignIn = viewModel::signIn,
                    onSignOut = viewModel::signOut,
                    onQueryUsage = viewModel::queryUsage,
                    onLoadRemoteFiles = viewModel::loadRemoteFiles,
                    onWifiOnlyChange = viewModel::setWifiOnly,
                    onClearAll = viewModel::clearAll,
                    onThemeChange = viewModel::setThemeMode,
                    onDynamicColorChange = viewModel::setDynamicColor,
                )
            }
        }
    }
}
