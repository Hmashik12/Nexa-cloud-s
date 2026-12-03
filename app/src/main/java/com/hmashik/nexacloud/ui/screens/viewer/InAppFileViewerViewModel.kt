package com.hmashik.nexacloud.ui.screens.viewer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.ApkArchiveMetadata
import com.hmashik.nexacloud.utils.ApkInstallLaunchResult
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream
import javax.inject.Inject

data class ZipEntryPreview(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

@HiltViewModel
class InAppFileViewerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fileDao: FileDao,
    private val fileRepository: FileRepository,
    private val deviceStorageRepository: DeviceStorageRepository,
    preferencesDataStore: PreferencesDataStore,
    val feedbackController: NexaFeedbackController
) : ViewModel() {

    fun saveToDeviceFolder(filePath: String, displayName: String, category: FileCategory) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!FileUtils.isPathOrUriReadable(context, filePath)) {
                feedbackController.showErrorToast("File does not exist locally.")
                return@launch
            }
            val saved = FileUtils.savePathOrUriToNexaCloudMediaStore(
                context = context,
                pathOrUri = filePath,
                displayName = displayName,
                category = category
            )
            if (saved != null) {
                feedbackController.showSuccessToast("Saved to ${saved.relativeDisplayPath}")
            } else {
                feedbackController.showErrorToast("Failed to save to device folder.")
            }
        }
    }

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _cloudFile = MutableStateFlow<CloudFile?>(null)
    val cloudFile: StateFlow<CloudFile?> = _cloudFile.asStateFlow()

    private val _isDeviceFavorite = MutableStateFlow(false)
    val isDeviceFavorite: StateFlow<Boolean> = _isDeviceFavorite.asStateFlow()

    private val _textContent = MutableStateFlow<String?>(null)
    val textContent: StateFlow<String?> = _textContent.asStateFlow()

    private val _zipEntries = MutableStateFlow<List<ZipEntryPreview>>(emptyList())
    val zipEntries: StateFlow<List<ZipEntryPreview>> = _zipEntries.asStateFlow()

    private val _apkMetadata = MutableStateFlow<ApkArchiveMetadata?>(null)
    val apkMetadata: StateFlow<ApkArchiveMetadata?> = _apkMetadata.asStateFlow()

    private val _resolvedApkFile = MutableStateFlow<File?>(null)
    val resolvedApkFile: StateFlow<File?> = _resolvedApkFile.asStateFlow()

    fun loadFile(filePath: String, cloudFileUuid: String, titleHint: String = "") {
        viewModelScope.launch {
            if (cloudFileUuid.isNotBlank()) {
                _cloudFile.value = fileDao.getFileByUuid(cloudFileUuid)?.toDomain()
            } else {
                launch {
                    deviceStorageRepository.favoritePathsFlow.collect { favs ->
                        _isDeviceFavorite.value = filePath in favs
                    }
                }
            }

            val isContentUri = filePath.startsWith("content://")
            val file = if (isContentUri) null else File(filePath)
            if (!isContentUri && (file == null || !file.exists())) return@launch

            val ext = if (isContentUri) {
                titleHint.substringAfterLast('.', "").ifBlank {
                    FileUtils.queryDisplayName(context, Uri.parse(filePath)).substringAfterLast('.', "")
                }.lowercase()
            } else {
                file!!.extension.lowercase()
            }

            when {
                ext in setOf("txt", "md", "json", "csv", "xml", "log", "kt", "java", "py", "js", "ts", "html", "css", "yaml", "yml", "ini", "properties", "conf") -> {
                    _textContent.value = withContext(Dispatchers.IO) {
                        runCatching {
                            val stream = if (isContentUri) {
                                context.contentResolver.openInputStream(Uri.parse(filePath))
                            } else {
                                file!!.inputStream()
                            }
                            stream?.bufferedReader()?.use { reader ->
                                val buf = CharArray(120_000)
                                val read = reader.read(buf)
                                if (read > 0) String(buf, 0, read) else ""
                            }
                        }.getOrNull()
                    }
                }
                ext == "zip" -> {
                    _zipEntries.value = withContext(Dispatchers.IO) {
                        runCatching {
                            val list = mutableListOf<ZipEntryPreview>()
                            val stream = if (isContentUri) {
                                context.contentResolver.openInputStream(Uri.parse(filePath))
                            } else {
                                file!!.inputStream()
                            }
                            stream?.let { raw ->
                                ZipInputStream(raw.buffered()).use { zis ->
                                    var entry = zis.nextEntry
                                    while (entry != null && list.size < 300) {
                                        list += ZipEntryPreview(
                                            name = entry.name,
                                            sizeBytes = entry.size.coerceAtLeast(0L),
                                            isDirectory = entry.isDirectory
                                        )
                                        zis.closeEntry()
                                        entry = zis.nextEntry
                                    }
                                }
                            }
                            list
                        }.getOrDefault(emptyList())
                    }
                }
                ext == "apk" -> {
                    val apkLocal = withContext(Dispatchers.IO) {
                        if (isContentUri) {
                            runCatching {
                                FileUtils.stageUriToCacheSubdir(
                                    context,
                                    Uri.parse(filePath),
                                    "viewer_temp",
                                    "apk_${System.currentTimeMillis()}"
                                ).stagedFile
                            }.getOrNull()
                        } else {
                            file
                        }
                    }
                    _resolvedApkFile.value = apkLocal
                    _apkMetadata.value = withContext(Dispatchers.IO) {
                        apkLocal?.let { ApkInstallerHelper.inspectApkArchive(context, it) }
                    }
                }
            }
        }
    }

    fun toggleFavorite(filePath: String) {
        viewModelScope.launch {
            val cf = _cloudFile.value
            if (cf != null) {
                fileRepository.toggleFavorite(cf)
                _cloudFile.value = fileDao.getFileByUuid(cf.uuid)?.toDomain()
            } else {
                deviceStorageRepository.toggleDeviceFavorite(filePath)
            }
        }
    }

    fun installApk(apkFile: File) {
        when (val result = ApkInstallerHelper.installApk(context, apkFile)) {
            is ApkInstallLaunchResult.LaunchedInstaller -> {
                feedbackController.showInfoToast("Opening Android package installer…")
            }
            is ApkInstallLaunchResult.RequestedUnknownSourcesPermission -> {
                feedbackController.showAlertDialog(
                    title = "Allow App Installs",
                    message = "Enable 'Allow from this source' for NexaCloud, then tap Install APK again."
                )
            }
            is ApkInstallLaunchResult.Error -> {
                feedbackController.showErrorToast(result.message)
            }
        }
    }

    fun extractZipToDownloads(zipPathOrUri: String) {
        val uri = if (zipPathOrUri.startsWith("content://")) {
            Uri.parse(zipPathOrUri)
        } else {
            Uri.fromFile(File(zipPathOrUri))
        }
        viewModelScope.launch {
            deviceStorageRepository.extractZipToDownloads(uri)
                .onSuccess { (outDir, extracted) ->
                    feedbackController.showSuccessDialog("Extracted", "Extracted ${extracted.size} item(s) to ${outDir.name}.")
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Failed to extract ZIP archive.")
                }
        }
    }

    fun deleteFile(filePath: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val cf = _cloudFile.value
            if (cf != null) {
                if (preferences.value.useRecycleBin) {
                    fileRepository.deleteLocalOfflineCopy(cf)
                    fileRepository.moveToRecycleBin(cf)
                    feedbackController.showSuccessToast("Moved ${cf.displayName} to Recycle Bin")
                } else {
                    fileRepository.deleteLocalOfflineCopy(cf)
                    val res = fileRepository.deleteCloudFilePermanently(cf, deleteFromTelegram = true)
                    if (res.isSuccess) {
                        feedbackController.showSuccessToast("Deleted ${cf.displayName} from Telegram Cloud")
                        onDeleted()
                    } else {
                        feedbackController.showErrorToast(
                            res.exceptionOrNull()?.localizedMessage ?: "Telegram deletion failed."
                        )
                    }
                }
            } else if (filePath.startsWith("content://")) {
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.delete(Uri.parse(filePath), null, null) > 0 }
                }.onSuccess { deleted ->
                    if (deleted) {
                        feedbackController.showSuccessToast("Removed file from device")
                        onDeleted()
                    } else {
                        feedbackController.showErrorToast("Unable to delete MediaStore item without permission.")
                    }
                }.onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Unable to delete file.")
                }
            } else {
                val target = File(filePath)
                val result = if (preferences.value.useRecycleBin) {
                    deviceStorageRepository.moveToRecycleBin(target).map { Unit }
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (target.exists()) {
                                val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
                                check(deleted) { "Unable to delete file." }
                            }
                            Unit
                        }
                    }
                }
                result.onSuccess {
                    feedbackController.showSuccessToast("Removed ${target.name}")
                    onDeleted()
                }.onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Unable to delete file.")
                }
            }
        }
    }
}
