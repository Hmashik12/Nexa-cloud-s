package com.hmashik.nexacloud.ui.screens.files

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.DuplicateFileInFolderException
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class FilesUiState(
    val currentDirectory: File = File("/storage/emulated/0"),
    val isRootDirectory: Boolean = true,
    val hasAllFilesAccess: Boolean = false,
    val hasMediaAccess: Boolean = false,
    val folders: List<DeviceFileItem> = emptyList(),
    val files: List<DeviceFileItem> = emptyList(),
    val favoritePaths: Set<String> = emptySet(),
    val starredCloudFiles: List<CloudFile> = emptyList(),
    val viewMode: ViewMode = ViewMode.GRID,
    val sortField: SortField = SortField.NAME,
    val sortOrder: SortOrder = SortOrder.ASCENDING,
    val showHiddenFiles: Boolean = false,
    val showFileExtensions: Boolean = true,
    val useRecycleBin: Boolean = true,
    val confirmBeforeDeleting: Boolean = true,
    val selectedPaths: Set<String> = emptySet(),
    val activeTransferCount: Int = 0,
    val isLoading: Boolean = false
)

@HiltViewModel
class FilesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val currentDirFlow = MutableStateFlow(deviceStorageRepository.getRootDirectory())
    private val rawItemsFlow = MutableStateFlow<List<DeviceFileItem>>(emptyList())
    private val sortFieldFlow = MutableStateFlow(SortField.NAME)
    private val sortOrderFlow = MutableStateFlow(SortOrder.ASCENDING)
    private val isLoadingFlow = MutableStateFlow(false)
    private val permissionVersion = MutableStateFlow(0)
    private val selectedPathsFlow = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            preferencesDataStore.preferencesFlow
                .map { it.showHiddenFiles }
                .distinctUntilChanged()
                .collect {
                    refreshDirectory()
                }
        }
    }

    val uiState: StateFlow<FilesUiState> = combine(
        currentDirFlow,
        rawItemsFlow,
        deviceStorageRepository.favoritePathsFlow,
        fileRepository.observeFavoriteFiles(),
        preferencesDataStore.preferencesFlow,
        sortFieldFlow,
        sortOrderFlow,
        isLoadingFlow,
        permissionVersion,
        selectedPathsFlow,
        transferRepository.observeActiveTransferCount()
    ) { arr ->
        val dir = arr[0] as File
        @Suppress("UNCHECKED_CAST")
        val raw = arr[1] as List<DeviceFileItem>
        @Suppress("UNCHECKED_CAST")
        val favPaths = arr[2] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val starredCloud = arr[3] as List<CloudFile>
        val prefs = arr[4] as UserPreferences
        val sField = arr[5] as SortField
        val sOrder = arr[6] as SortOrder
        val loading = arr[7] as Boolean
        @Suppress("UNCHECKED_CAST")
        val selectedPaths = arr[9] as Set<String>
        val activeTransfers = arr[10] as Int

        val folders = raw.filter { it.isDirectory }.sortedBy { it.name.lowercase() }
        val sortedFiles = raw.filter { !it.isDirectory }.let { list ->
            when (sField) {
                SortField.NAME -> list.sortedBy { it.name.lowercase() }
                SortField.DATE -> list.sortedBy { it.lastModified }
                SortField.SIZE -> list.sortedBy { it.sizeBytes }
                SortField.TYPE -> list.sortedBy { it.mimeType }
            }.let { if (sOrder == SortOrder.DESCENDING) it.reversed() else it }
        }

        val activeFileSet = sortedFiles.map { it.path }.toSet()
        val prunedSelection = selectedPaths.intersect(activeFileSet)

        val rootPath = deviceStorageRepository.getRootDirectory().absolutePath
        FilesUiState(
            currentDirectory = dir,
            isRootDirectory = dir.absolutePath == rootPath,
            hasAllFilesAccess = deviceStorageRepository.hasAllFilesAccess(),
            hasMediaAccess = deviceStorageRepository.hasMediaPermissions(),
            folders = folders,
            files = sortedFiles,
            favoritePaths = favPaths,
            starredCloudFiles = starredCloud,
            viewMode = prefs.defaultViewMode,
            sortField = sField,
            sortOrder = sOrder,
            showHiddenFiles = prefs.showHiddenFiles,
            showFileExtensions = prefs.showFileExtensions,
            useRecycleBin = prefs.useRecycleBin,
            confirmBeforeDeleting = prefs.confirmBeforeDeleting,
            selectedPaths = prunedSelection,
            activeTransferCount = activeTransfers,
            isLoading = loading
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilesUiState())

    fun refreshDirectory() {
        viewModelScope.launch {
            isLoadingFlow.value = true
            permissionVersion.value++
            val dir = currentDirFlow.value
            val showHidden = preferencesDataStore.preferencesFlow.first().showHiddenFiles
            val items = if (deviceStorageRepository.hasAllFilesAccess()) {
                deviceStorageRepository.listDirectory(dir, showHidden = showHidden)
            } else if (deviceStorageRepository.hasMediaPermissions()) {
                (deviceStorageRepository.queryMediaFiles(FileCategory.IMAGES) +
                    deviceStorageRepository.queryMediaFiles(FileCategory.VIDEOS) +
                    deviceStorageRepository.queryMediaFiles(FileCategory.AUDIO))
                    .filter { showHidden || !it.isHidden }
                    .sortedByDescending { it.lastModified }
            } else {
                emptyList()
            }
            rawItemsFlow.value = items
            isLoadingFlow.value = false
        }
    }

    fun openDirectory(path: String) {
        val target = File(path)
        if (target.exists() && target.isDirectory) {
            currentDirFlow.value = target
            refreshDirectory()
        }
    }

    fun navigateUp(): Boolean {
        val root = deviceStorageRepository.getRootDirectory().absolutePath
        val current = currentDirFlow.value
        if (current.absolutePath == root) return false
        currentDirFlow.value = current.parentFile ?: deviceStorageRepository.getRootDirectory()
        refreshDirectory()
        return true
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch {
            preferencesDataStore.setDefaultViewMode(mode)
        }
    }

    fun toggleViewMode() {
        viewModelScope.launch {
            val next = if (uiState.value.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID
            preferencesDataStore.setDefaultViewMode(next)
        }
    }

    fun setSort(field: SortField, order: SortOrder) {
        sortFieldFlow.value = field
        sortOrderFlow.value = order
    }

    fun toggleDeviceFavorite(path: String) {
        viewModelScope.launch {
            deviceStorageRepository.toggleDeviceFavorite(path)
        }
    }

    fun toggleCloudFavorite(file: CloudFile) {
        viewModelScope.launch {
            fileRepository.toggleFavorite(file)
        }
    }

    fun downloadCloudFile(file: CloudFile) {
        viewModelScope.launch {
            transferRepository.enqueueDownload(file)
            feedbackController.showDownloadingToast("Downloading ${file.displayName}…", 0)
        }
    }

    fun installDeviceApk(apkFile: File) {
        com.hmashik.nexacloud.utils.ApkInstallerHelper.installApkWithFeedback(
            context = context,
            apkFile = apkFile,
            feedbackController = feedbackController
        )
    }

    fun toggleFileSelection(path: String) {
        val next = selectedPathsFlow.value.toMutableSet()
        if (!next.add(path)) next.remove(path)
        selectedPathsFlow.value = next
    }

    fun selectAllFiles() {
        val all = uiState.value.files.map { it.path }.toSet()
        selectedPathsFlow.value = if (selectedPathsFlow.value.containsAll(all) && all.isNotEmpty()) {
            emptySet()
        } else {
            all
        }
    }

    fun clearSelection() {
        selectedPathsFlow.value = emptySet()
    }

    fun saveDeviceFileToNexaCloud(item: DeviceFileItem) {
        resolveLocalPathForViewing(item) { playablePath ->
            viewModelScope.launch(Dispatchers.IO) {
                val saved = FileUtils.saveFileToNexaCloudMediaStore(
                    context = context,
                    sourceFile = File(playablePath),
                    displayName = item.name,
                    category = item.category
                )
                if (saved != null) {
                    feedbackController.showSuccessToast("Saved to ${saved.relativeDisplayPath}")
                } else {
                    feedbackController.showErrorToast("Failed to save ${item.name} to NexaCloud folder.")
                }
            }
        }
    }

    fun batchUploadSelected() {
        val selected = uiState.value.files.filter { it.path in uiState.value.selectedPaths }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var queued = 0
            var skippedDuplicates = 0
            selected.forEach { item ->
                val file = File(item.path)
                if (file.exists() && file.canRead() && file.length() > 0L) {
                    transferRepository.enqueueUploadLocalFile(file, CloudFile.ROOT_FOLDER_ID)
                        .onSuccess { queued++ }
                        .onFailure { err ->
                            if (err is DuplicateFileInFolderException) skippedDuplicates++
                        }
                } else if (!item.contentUri.isNullOrBlank()) {
                    transferRepository.enqueueUploads(
                        listOf(Uri.parse(item.contentUri)),
                        CloudFile.ROOT_FOLDER_ID,
                        skipDuplicatesAgainstCloud = true
                    ).onSuccess { tasks ->
                        if (tasks.isNotEmpty()) queued += tasks.size else skippedDuplicates++
                    }
                }
            }
            selectedPathsFlow.value = emptySet()
            when {
                queued > 0 && skippedDuplicates > 0 ->
                    feedbackController.showUploadingToast("Uploading $queued file(s) ($skippedDuplicates duplicate skipped)…", 0)
                queued > 0 ->
                    feedbackController.showUploadingToast("Uploading $queued selected file(s)…", 0)
                skippedDuplicates > 0 ->
                    feedbackController.showInfoToast("Skipped $skippedDuplicates duplicate file(s) already in folder.")
                else ->
                    feedbackController.showErrorToast("Unable to queue selected files for upload.")
            }
        }
    }

    fun batchSaveSelectedToNexaCloud() {
        val selected = uiState.value.files.filter { it.path in uiState.value.selectedPaths }
        if (selected.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var savedCount = 0
            selected.forEach { item ->
                val src = File(item.path).takeIf { it.exists() && it.canRead() }
                val saved = when {
                    src != null -> FileUtils.saveFileToNexaCloudMediaStore(context, src, item.name, item.category)
                    !item.contentUri.isNullOrBlank() -> FileUtils.saveUriToNexaCloudMediaStore(
                        context = context,
                        sourceUri = Uri.parse(item.contentUri),
                        displayName = item.name,
                        category = item.category,
                        mimeTypeHint = item.mimeType
                    )
                    else -> null
                }
                if (saved != null) savedCount++
            }
            selectedPathsFlow.value = emptySet()
            if (savedCount > 0) {
                feedbackController.showSuccessToast("Saved $savedCount file(s) to NexaCloud folders")
            } else {
                feedbackController.showErrorToast("Failed to export selected files.")
            }
        }
    }

    fun batchCompressSelected() {
        val selected = uiState.value.files.filter { it.path in uiState.value.selectedPaths }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val localFiles = selected.mapNotNull { File(it.path).takeIf { f -> f.exists() } }
            if (localFiles.isEmpty()) {
                feedbackController.showErrorToast("Select local files to compress.")
                return@launch
            }
            val zipName = "NexaCloud_Batch_${System.currentTimeMillis().toString().takeLast(5)}.zip"
            deviceStorageRepository.compressFilesToDownloads(localFiles, zipName)
                .onSuccess { zip ->
                    selectedPathsFlow.value = emptySet()
                    feedbackController.showSuccessDialog("Archive Created", "Saved ${zip.name} in Downloads.")
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Batch compression failed.")
                }
        }
    }

    fun batchDeleteSelected() {
        val selected = uiState.value.files.filter { it.path in uiState.value.selectedPaths }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            var removed = 0
            selected.forEach { item ->
                val target = File(item.path)
                val ok = if (prefs.useRecycleBin) {
                    deviceStorageRepository.moveToRecycleBin(target).isSuccess
                } else {
                    withContext(Dispatchers.IO) {
                        if (target.isDirectory) target.deleteRecursively() else target.delete()
                    }
                }
                if (ok) removed++
            }
            selectedPathsFlow.value = emptySet()
            refreshDirectory()
            if (removed > 0) {
                feedbackController.showSuccessToast(
                    if (prefs.useRecycleBin) "Moved $removed file(s) to Recycle Bin" else "Deleted $removed file(s)"
                )
            }
        }
    }

    fun uploadDeviceFileToCloud(item: DeviceFileItem) {
        viewModelScope.launch {
            val file = File(item.path)
            if (file.exists() && file.canRead() && file.length() > 0L) {
                feedbackController.showUploadingToast("Preparing ${item.name}…", 0)
                transferRepository.enqueueUploadLocalFile(file, CloudFile.ROOT_FOLDER_ID)
                    .onSuccess {
                        feedbackController.showUploadingToast("Uploading ${item.name}…", 0)
                    }
                    .onFailure { err ->
                        if (err is DuplicateFileInFolderException) {
                            feedbackController.showInfoToast("\"${item.name}\" already exists in this folder.")
                        } else {
                            feedbackController.showErrorToast(err.localizedMessage ?: "Failed to upload file.")
                        }
                    }
            } else if (!item.contentUri.isNullOrBlank()) {
                feedbackController.showUploadingToast("Preparing ${item.name}…", 0)
                transferRepository.enqueueUploads(
                    listOf(Uri.parse(item.contentUri)),
                    CloudFile.ROOT_FOLDER_ID,
                    skipDuplicatesAgainstCloud = true
                ).onSuccess { tasks ->
                    if (tasks.isNotEmpty()) {
                        feedbackController.showUploadingToast("Uploading ${item.name}…", 0)
                    } else {
                        feedbackController.showInfoToast("\"${item.name}\" already exists in this folder.")
                    }
                }.onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Failed to upload file.")
                }
            } else {
                feedbackController.showErrorToast("File cannot be read.")
            }
        }
    }

    fun resolveLocalPathForViewing(item: DeviceFileItem, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val direct = File(item.path)
            if (direct.exists() && direct.canRead()) {
                onReady(direct.absolutePath)
                return@launch
            }
            val uriStr = item.contentUri ?: item.path
            if (uriStr.startsWith("content://")) {
                val isApk = com.hmashik.nexacloud.utils.ApkInstallerHelper.isApkFile(item.name, item.mimeType)
                if (!isApk) {
                    onReady(uriStr)
                    return@launch
                }
                val staged = withContext(Dispatchers.IO) {
                    runCatching {
                        FileUtils.stageUriToCacheSubdir(
                            context,
                            Uri.parse(uriStr),
                            "viewer_temp",
                            "view_${System.currentTimeMillis()}"
                        ).stagedFile.absolutePath
                    }.getOrNull()
                }
                if (staged != null) {
                    onReady(staged)
                    return@launch
                }
            }
            feedbackController.showErrorToast("Cannot read ${item.name} on this device.")
        }
    }

    fun renameDeviceFile(item: DeviceFileItem, newName: String) {
        viewModelScope.launch {
            deviceStorageRepository.renameFile(File(item.path), newName)
                .onSuccess {
                    feedbackController.showSuccessToast("Renamed to \"$newName\"")
                    refreshDirectory()
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Rename failed.")
                }
        }
    }

    fun compressDeviceFile(item: DeviceFileItem) {
        viewModelScope.launch {
            val baseName = File(item.path).nameWithoutExtension.ifBlank { item.name }
            deviceStorageRepository.compressFilesToDownloads(listOf(File(item.path)), "$baseName.zip")
                .onSuccess { zip ->
                    feedbackController.showSuccessDialog(
                        "Compressed to ZIP",
                        "Created ${zip.name} in Downloads."
                    )
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Compression failed.")
                }
        }
    }

    fun deleteDeviceFile(item: DeviceFileItem) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val target = File(item.path)
            if (prefs.useRecycleBin) {
                deviceStorageRepository.moveToRecycleBin(target)
                    .onSuccess {
                        feedbackController.showSuccessToast("Moved ${item.name} to Recycle Bin")
                        refreshDirectory()
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Delete failed.")
                    }
            } else {
                val ok = withContext(Dispatchers.IO) {
                    if (target.isDirectory) target.deleteRecursively() else target.delete()
                }
                if (ok) {
                    feedbackController.showSuccessToast("Deleted ${item.name}")
                    refreshDirectory()
                } else {
                    feedbackController.showErrorToast("Delete failed.")
                }
            }
        }
    }

    suspend fun loadMediaLibrary(mode: String): List<DeviceFileItem> {
        return when (mode) {
            "PHOTOS_VIDEOS" -> (deviceStorageRepository.queryMediaFiles(FileCategory.IMAGES) +
                deviceStorageRepository.queryMediaFiles(FileCategory.VIDEOS))
                .sortedByDescending { it.lastModified }
            "MUSIC" -> deviceStorageRepository.queryMediaFiles(FileCategory.AUDIO)
            "STARRED" -> {
                val favPaths = uiState.value.favoritePaths
                favPaths.mapNotNull { path ->
                    val f = File(path)
                    if (f.exists()) {
                        DeviceFileItem(
                            path = f.absolutePath,
                            name = f.name,
                            sizeBytes = f.length(),
                            lastModified = f.lastModified(),
                            mimeType = android.webkit.MimeTypeMap.getSingleton()
                                .getMimeTypeFromExtension(f.extension.lowercase())
                                ?: "application/octet-stream",
                            isDirectory = f.isDirectory
                        )
                    } else null
                }
            }
            else -> emptyList()
        }
    }
}
