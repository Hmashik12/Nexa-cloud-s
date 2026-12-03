package com.hmashik.nexacloud.ui.screens.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DeviceStorageBreakdown
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.firebase.sync.SyncRepository
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.telegram.auth.TelegramUserProfile
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.StorageCleanupSuggestion
import com.hmashik.nexacloud.utils.analyzeStorageSuggestions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class HomeUiState(
    val telegramProfile: TelegramUserProfile? = null,
    val totalCloudFiles: Int = 0,
    val totalCloudFolders: Int = 0,
    val rootFolders: List<CloudFolder> = emptyList(),
    val folderFileCounts: Map<String, Int> = emptyMap(),
    val recentCloudFiles: List<CloudFile> = emptyList(),
    val deviceStorage: DeviceStorageBreakdown = DeviceStorageBreakdown(),
    val cleanupSuggestion: StorageCleanupSuggestion? = null,
    val showFileExtensions: Boolean = true,
    val confirmBeforeDeleting: Boolean = true,
    val activeTransferCount: Int = 0,
    val isSyncing: Boolean = false,
    val isLoading: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val telegramAuthManager: TelegramAuthManager,
    private val syncRepository: SyncRepository,
    private val telegramDownloadService: TelegramDownloadService,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val deviceBreakdown = MutableStateFlow(DeviceStorageBreakdown())
    private val isSyncing = MutableStateFlow(false)
    private val deviceLoadedFlow = MutableStateFlow(false)

    init {
        refreshDeviceStorage()
    }

    val uiState: StateFlow<HomeUiState> = combine(
        telegramAuthManager.authStep,
        fileRepository.observeActiveVisibleFiles(),
        fileRepository.observeAllFolders(),
        deviceBreakdown,
        preferencesDataStore.preferencesFlow,
        isSyncing,
        deviceLoadedFlow,
        transferRepository.observeActiveTransferCount()
    ) { arr ->
        val tgStep = arr[0] as TelegramAuthStep
        @Suppress("UNCHECKED_CAST")
        val files = arr[1] as List<CloudFile>
        @Suppress("UNCHECKED_CAST")
        val folders = arr[2] as List<CloudFolder>
        val storage = arr[3] as DeviceStorageBreakdown
        val prefs = arr[4] as UserPreferences
        val syncing = arr[5] as Boolean
        val deviceLoaded = arr[6] as Boolean
        val activeTransfers = arr[7] as Int

        val visibleFolders = folders.filter { !it.isDeleted }
        val counts = files.groupingBy { it.folderId }.eachCount()
        val cloudUsed = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val suggestion = analyzeStorageSuggestions(
            cloudFiles = files,
            cloudUsedBytes = cloudUsed,
            cloudQuotaBytes = prefs.cloudStorageQuotaBytes,
            deviceUsedPercent = storage.usedPercent
        )

        HomeUiState(
            telegramProfile = (tgStep as? TelegramAuthStep.Ready)?.profile,
            totalCloudFiles = files.size,
            totalCloudFolders = visibleFolders.size,
            rootFolders = visibleFolders.filter { it.parentId == CloudFile.ROOT_FOLDER_ID },
            folderFileCounts = counts,
            recentCloudFiles = files.sortedByDescending { it.uploadedAt }.take(5),
            deviceStorage = storage,
            cleanupSuggestion = suggestion,
            showFileExtensions = prefs.showFileExtensions,
            confirmBeforeDeleting = prefs.confirmBeforeDeleting,
            activeTransferCount = activeTransfers,
            isSyncing = syncing,
            isLoading = !deviceLoaded
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun refreshDeviceStorage() {
        viewModelScope.launch {
            deviceBreakdown.value = deviceStorageRepository.getStorageBreakdown()
            deviceLoadedFlow.value = true
        }
    }

    fun uploadFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            feedbackController.showUploadingToast("Preparing ${uris.size} file(s)…", 0)
            transferRepository.enqueueUploads(uris, CloudFile.ROOT_FOLDER_ID)
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Failed to queue upload.")
                }
        }
    }

    fun uploadFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            feedbackController.showUploadingToast("Scanning folder for upload…", 0)
            transferRepository.enqueueFolderTreeUpload(treeUri, CloudFile.ROOT_FOLDER_ID)
                .onSuccess { count ->
                    if (count > 0) {
                        feedbackController.showSuccessToast("Queued $count file(s) from folder")
                    } else {
                        feedbackController.showInfoToast("Selected folder has no files to upload.")
                    }
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Folder upload failed.")
                }
        }
    }

    fun createFolder(name: String, colorHex: String, iconName: String = "default") {
        viewModelScope.launch {
            fileRepository.createFolder(name, CloudFile.ROOT_FOLDER_ID, colorHex, iconName)
            feedbackController.showSuccessToast("Created folder \"$name\"")
        }
    }

    fun toggleFavorite(file: CloudFile) {
        viewModelScope.launch {
            fileRepository.toggleFavorite(file)
        }
    }

    fun downloadFile(file: CloudFile) {
        viewModelScope.launch {
            transferRepository.enqueueDownload(file)
            feedbackController.showDownloadingToast("Downloading ${file.displayName}…", 0)
        }
    }

    fun cleanDuplicateCloudFiles() {
        val extras = uiState.value.cleanupSuggestion?.duplicateFilesToRemove.orEmpty()
        if (extras.isEmpty()) return
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            var removed = 0
            var lastError: String? = null
            extras.forEach { file ->
                if (prefs.useRecycleBin) {
                    fileRepository.deleteLocalOfflineCopy(file)
                    fileRepository.moveToRecycleBin(file)
                    removed++
                } else {
                    val res = fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    if (res.isSuccess) removed++ else lastError = res.exceptionOrNull()?.localizedMessage
                }
            }
            if (lastError != null && removed == 0) {
                feedbackController.showErrorToast(lastError ?: "Duplicate cleanup failed.")
            } else if (lastError != null) {
                feedbackController.showWarningToast("Cleaned $removed copy(ies). $lastError")
            } else {
                feedbackController.showDeleteToast("Cleaned $removed duplicate cloud copy(ies)")
            }
        }
    }

    fun clearLargeOfflineCache() {
        val cached = uiState.value.cleanupSuggestion?.largeCachedFiles.orEmpty()
        if (cached.isEmpty()) return
        viewModelScope.launch {
            cached.forEach { file -> fileRepository.deleteLocalOfflineCopy(file) }
            feedbackController.showDeleteToast("Cleared ${cached.size} large offline cached file(s)")
        }
    }

    fun syncCloudNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            feedbackController.showSyncToast("Syncing Telegram Cloud…")
            var discovered = 0
            runCatching {
                syncRepository.triggerManualSync()
                if (telegramAuthManager.authStep.value is TelegramAuthStep.Ready) {
                    val existing = fileRepository.getExistingMessageIds()
                    val remoteSaved = telegramDownloadService.fetchRecentSavedMessagesFiles()
                    val deviceId = preferencesDataStore.getOrCreateDeviceId()
                    for (item in remoteSaved) {
                        if (item.messageId !in existing) {
                            val targetFolderId = runCatching { fileRepository.findOrCreateFolderPath(item.folderPath) }
                                .getOrDefault(CloudFile.ROOT_FOLDER_ID)
                            fileRepository.registerUploadedFile(
                                CloudFile(
                                    uuid = UUID.randomUUID().toString(),
                                    originalName = item.fileName,
                                    displayName = item.fileName,
                                    mimeType = item.mimeType,
                                    sizeBytes = item.sizeBytes,
                                    sha256 = "",
                                    folderId = targetFolderId,
                                    telegramChatId = item.chatId,
                                    telegramMessageId = item.messageId,
                                    telegramFileId = item.fileId,
                                    telegramRemoteFileId = item.remoteFileId,
                                    uploadedAt = item.timestampMs,
                                    modifiedAt = item.timestampMs,
                                    uploadedDeviceId = deviceId,
                                    revision = 1L,
                                    syncPending = true
                                )
                            )
                            discovered++
                        }
                    }
                }
            }.onSuccess {
                feedbackController.showSuccessDialog(
                    "Cloud Sync Complete",
                    if (discovered > 0) "Synced metadata and discovered $discovered new file(s) from Telegram Cloud."
                    else "Your Telegram Cloud is fully synchronized."
                )
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Cloud sync failed.")
            }
            isSyncing.value = false
        }
    }
}
