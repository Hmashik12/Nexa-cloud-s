package com.hmashik.nexacloud.ui.screens.telegram

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.LinkedChatDao
import com.hmashik.nexacloud.data.local.LinkedChatEntity
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.FolderDeleteProgress
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.FileVersionInfo
import com.hmashik.nexacloud.domain.model.LinkedChatInfo
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.client.TelegramConnectionStatus
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.filterCloudFilesByQuery
import com.hmashik.nexacloud.ui.components.sortCloudFiles
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.StorageCleanupSuggestion
import com.hmashik.nexacloud.utils.analyzeStorageSuggestions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class TelegramUiState(
    val authStep: TelegramAuthStep = TelegramAuthStep.Initializing,
    val connectionStatus: TelegramConnectionStatus = TelegramConnectionStatus.Uninitialized,
    val currentFolderId: String = CloudFile.ROOT_FOLDER_ID,
    val searchQuery: String = "",
    val allFolders: List<CloudFolder> = emptyList(),
    val childFolders: List<CloudFolder> = emptyList(),
    val filesInCurrentFolder: List<CloudFile> = emptyList(),
    val allCloudFiles: List<CloudFile> = emptyList(),
    val filteredCloudFiles: List<CloudFile> = emptyList(),
    val activeUploadsList: List<UploadTask> = emptyList(),
    val activeTransferCount: Int = 0,
    val selectedFileIds: Set<String> = emptySet(),
    val viewMode: ViewMode = ViewMode.GRID,
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val cloudUsedBytes: Long = 0L,
    val cloudQuotaBytes: Long = UserPreferences.DEFAULT_CLOUD_QUOTA_BYTES,
    val offlineCachedCount: Int = 0,
    val cleanupSuggestion: StorageCleanupSuggestion? = null,
    val confirmBeforeDeleting: Boolean = true,
    val showFileExtensions: Boolean = true,
    val linkedChats: List<LinkedChatInfo> = emptyList(),
    val telegramChats: List<TelegramChatSummary> = emptyList(),
    val isLoadingChats: Boolean = false,
    val chatsErrorMessage: String? = null,
    val isSyncing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val errorMessage: String? = null,
    val folderDeleteProgress: FolderDeleteProgress? = null,
    val storageDestinationTitle: String = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE
)

@HiltViewModel
class TelegramViewModel @Inject constructor(
    private val telegramAuthManager: TelegramAuthManager,
    private val tdLibClientManager: TdLibClientManager,
    private val linkedChatDao: LinkedChatDao,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val syncRepository: SyncRepository,
    private val telegramDownloadService: TelegramDownloadService,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val currentFolderId = MutableStateFlow(CloudFile.ROOT_FOLDER_ID)
    private val searchQueryFlow = MutableStateFlow("")
    private val selectedFileIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val isSyncing = MutableStateFlow(false)
    private val rawTelegramChats = MutableStateFlow<List<com.hmashik.nexacloud.telegram.client.LoadedTelegramChat>>(emptyList())
    private val isLoadingChats = MutableStateFlow(false)
    private val chatsErrorMessage = MutableStateFlow<String?>(null)
    private val folderDeleteProgressFlow = MutableStateFlow<FolderDeleteProgress?>(null)

    init {
        viewModelScope.launch {
            preferencesDataStore.preferencesFlow
                .map { it.activeTelegramAccountId }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    currentFolderId.value = CloudFile.ROOT_FOLDER_ID
                    selectedFileIdsFlow.value = emptySet()
                    rawTelegramChats.value = emptyList()
                    chatsErrorMessage.value = null
                }
        }
    }

    private val chatPickerStateFlow = combine(
        linkedChatDao.observeLinkedChats().map { list -> list.map { it.toDomain() } },
        rawTelegramChats,
        isLoadingChats,
        chatsErrorMessage
    ) { linked, rawChats, loading, err ->
        val linkedIds = linked.map { it.chatId }.toSet()
        val summaries = rawChats.map { c ->
            val cat = when (c.category) {
                "GROUPS" -> TelegramChatCategory.GROUPS
                "CHANNELS" -> TelegramChatCategory.CHANNELS
                else -> TelegramChatCategory.CHATS
            }
            TelegramChatSummary(
                id = c.id,
                title = c.title,
                category = cat,
                hasProtectedContent = c.hasProtectedContent,
                memberCount = c.memberCount,
                unreadCount = c.unreadCount,
                isLinked = c.id in linkedIds,
                avatarBgColor = avatarColorForChatId(c.id)
            )
        }
        QuadChatPickerState(linked, summaries, loading, err)
    }

    val uiState: StateFlow<TelegramUiState> = combine(
        telegramAuthManager.authStep,
        telegramAuthManager.connectionStatus,
        telegramAuthManager.errorMessage,
        fileRepository.observeActiveVisibleFiles(),
        fileRepository.observeAllFolders(),
        transferRepository.observeUploadTasks(),
        preferencesDataStore.preferencesFlow,
        currentFolderId,
        searchQueryFlow,
        selectedFileIdsFlow,
        isSyncing,
        chatPickerStateFlow,
        transferRepository.observeActiveTransferCount(),
        folderDeleteProgressFlow
    ) { arr ->
        val step = arr[0] as TelegramAuthStep
        val conn = arr[1] as TelegramConnectionStatus
        val err = arr[2] as String?
        @Suppress("UNCHECKED_CAST")
        val allFiles = arr[3] as List<CloudFile>
        @Suppress("UNCHECKED_CAST")
        val allFolders = arr[4] as List<CloudFolder>
        @Suppress("UNCHECKED_CAST")
        val uploads = arr[5] as List<UploadTask>
        val prefs = arr[6] as UserPreferences
        val folderId = arr[7] as String
        val query = arr[8] as String
        @Suppress("UNCHECKED_CAST")
        val selectedIds = arr[9] as Set<String>
        val syncing = arr[10] as Boolean
        val chatState = arr[11] as QuadChatPickerState
        val activeTransferCount = arr[12] as Int
        val deleteProgress = arr[13] as FolderDeleteProgress?

        val cleanQuery = query.trim()

        val childFolders = allFolders
            .filter { !it.isDeleted && it.parentId == folderId }
            .filter { cleanQuery.isEmpty() || it.name.contains(cleanQuery, ignoreCase = true) }
            .sortedBy { it.name.lowercase() }

        val folderPool = if (cleanQuery.isNotEmpty()) {
            filterCloudFilesByQuery(allFiles, cleanQuery)
        } else {
            allFiles.filter { it.folderId == folderId }
        }
        val sortedFolderFiles = sortCloudFiles(folderPool, prefs.defaultSortField, prefs.defaultSortOrder)

        val filteredAll = sortCloudFiles(
            filterCloudFilesByQuery(allFiles, cleanQuery),
            prefs.defaultSortField,
            prefs.defaultSortOrder
        )

        val runningUploads = uploads.filter {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        }

        val usedBytes = allFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val offlineCount = allFiles.count { file ->
            file.localCachedPath?.let { File(it).exists() } == true
        }
        val suggestion = analyzeStorageSuggestions(
            cloudFiles = allFiles,
            cloudUsedBytes = usedBytes,
            cloudQuotaBytes = prefs.cloudStorageQuotaBytes
        )

        val activeUuidSet = allFiles.map { it.uuid }.toSet()
        val prunedSelection = selectedIds.intersect(activeUuidSet)

        TelegramUiState(
            authStep = step,
            connectionStatus = conn,
            currentFolderId = folderId,
            searchQuery = query,
            allFolders = allFolders,
            childFolders = childFolders,
            filesInCurrentFolder = sortedFolderFiles,
            allCloudFiles = allFiles,
            filteredCloudFiles = filteredAll,
            activeUploadsList = runningUploads,
            activeTransferCount = activeTransferCount,
            selectedFileIds = prunedSelection,
            viewMode = prefs.defaultViewMode,
            sortField = prefs.defaultSortField,
            sortOrder = prefs.defaultSortOrder,
            cloudUsedBytes = usedBytes,
            cloudQuotaBytes = prefs.cloudStorageQuotaBytes,
            offlineCachedCount = offlineCount,
            cleanupSuggestion = suggestion,
            confirmBeforeDeleting = prefs.confirmBeforeDeleting,
            showFileExtensions = prefs.showFileExtensions,
            linkedChats = chatState.linked,
            telegramChats = chatState.summaries,
            isLoadingChats = chatState.loading,
            chatsErrorMessage = chatState.error,
            isSyncing = syncing,
            isInitialLoading = false,
            errorMessage = err,
            folderDeleteProgress = deleteProgress,
            storageDestinationTitle = prefs.storageDestinationTitle
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TelegramUiState())

    private data class QuadChatPickerState(
        val linked: List<LinkedChatInfo>,
        val summaries: List<TelegramChatSummary>,
        val loading: Boolean,
        val error: String?
    )

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setCloudQuotaGb(gb: Int) {
        viewModelScope.launch {
            val safeGb = gb.coerceIn(1, 10000)
            preferencesDataStore.setCloudStorageQuotaBytes(safeGb.toLong() * 1024L * 1024L * 1024L)
            feedbackController.showSuccessToast("Cloud quota updated to $safeGb GB")
        }
    }

    fun openFolder(folderId: String) {
        selectedFileIdsFlow.value = emptySet()
        currentFolderId.value = folderId
    }

    fun navigateUpFolder(): Boolean {
        val current = currentFolderId.value
        if (current == CloudFile.ROOT_FOLDER_ID) return false
        selectedFileIdsFlow.value = emptySet()
        val parent = uiState.value.allFolders.find { it.id == current }?.parentId ?: CloudFile.ROOT_FOLDER_ID
        currentFolderId.value = parent
        return true
    }

    fun toggleFileSelection(uuid: String) {
        val next = selectedFileIdsFlow.value.toMutableSet()
        if (!next.add(uuid)) next.remove(uuid)
        selectedFileIdsFlow.value = next
    }

    fun selectAll(uuids: List<String>) {
        val targetSet = uuids.toSet()
        selectedFileIdsFlow.value = if (selectedFileIdsFlow.value.containsAll(targetSet) && targetSet.isNotEmpty()) {
            emptySet()
        } else {
            targetSet
        }
    }

    fun selectAllInCurrentFolder() {
        selectAll(uiState.value.filesInCurrentFolder.map { it.uuid })
    }

    fun clearSelection() {
        selectedFileIdsFlow.value = emptySet()
    }

    fun batchDeleteSelected() {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            var removed = 0
            var lastError: String? = null
            val total = selected.size
            try {
                selected.forEachIndexed { idx, file ->
                    feedbackController.showOperationProgress(
                        title = if (prefs.useRecycleBin) "Moving to Recycle Bin" else "Deleting Cloud Files",
                        subject = "Selected files",
                        processedItems = idx,
                        totalItems = total,
                        currentItemName = file.displayName,
                        isDestructive = true
                    )
                    if (prefs.useRecycleBin) {
                        fileRepository.deleteLocalOfflineCopy(file)
                        fileRepository.moveToRecycleBin(file)
                        removed++
                    } else {
                        val res = fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                        if (res.isSuccess) removed++ else lastError = res.exceptionOrNull()?.localizedMessage
                    }
                }
            } finally {
                feedbackController.dismissOperationProgress()
            }
            selectedFileIdsFlow.value = emptySet()
            if (lastError != null && removed == 0) {
                feedbackController.showErrorToast(lastError ?: "Delete failed.")
            } else if (lastError != null) {
                feedbackController.showWarningToast("Deleted $removed item(s). Note: $lastError")
            } else {
                feedbackController.showDeleteToast(
                    if (prefs.useRecycleBin) "Moved $removed file(s) to Recycle Bin"
                    else "Deleted $removed file(s) from Telegram & Cloud"
                )
            }
        }
    }

    fun batchHideSelectedToVault() {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { file -> fileRepository.setHidden(file, true) }
            selectedFileIdsFlow.value = emptySet()
            feedbackController.showSuccessToast("Moved ${selected.size} file(s) to Private Vault")
        }
    }

    fun batchMoveSelected(targetFolderId: String) {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { file -> fileRepository.moveFile(file, targetFolderId) }
            selectedFileIdsFlow.value = emptySet()
            feedbackController.showInfoToast("Moved ${selected.size} file(s)")
        }
    }

    fun batchToggleFavoriteSelected() {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { file ->
                if (!file.isFavorite) fileRepository.toggleFavorite(file)
            }
            selectedFileIdsFlow.value = emptySet()
            feedbackController.showSuccessToast("Updated favorites for ${selected.size} file(s)")
        }
    }

    fun batchDownloadSelected() {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { file -> transferRepository.enqueueDownload(file) }
            selectedFileIdsFlow.value = emptySet()
            feedbackController.showDownloadingToast("Downloading ${selected.size} file(s)…", 0)
        }
    }

    fun batchSaveToDevice(context: android.content.Context) {
        val selected = uiState.value.allCloudFiles.filter { it.uuid in uiState.value.selectedFileIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var savedCount = 0
            var downloadCount = 0
            selected.forEach { file ->
                val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                if (cached != null) {
                    val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        FileUtils.saveFileToNexaCloudMediaStore(context, cached, file.displayName, file.category)
                    }
                    if (saved != null) savedCount++
                } else {
                    transferRepository.enqueueDownload(file)
                    downloadCount++
                }
            }
            selectedFileIdsFlow.value = emptySet()
            when {
                savedCount > 0 && downloadCount > 0 ->
                    feedbackController.showSuccessToast("Saved $savedCount file(s) & queued $downloadCount download(s)")
                savedCount > 0 ->
                    feedbackController.showSuccessToast("Saved $savedCount file(s) to NexaCloud folders on phone")
                else ->
                    feedbackController.showDownloadingToast("Downloading $downloadCount file(s) from Telegram…", 0)
            }
        }
    }

    fun loadTelegramChatsForLinking() {
        if (uiState.value.authStep !is TelegramAuthStep.Ready) return
        viewModelScope.launch {
            isLoadingChats.value = true
            chatsErrorMessage.value = null
            runCatching {
                tdLibClientManager.loadTelegramChats(limit = 300)
            }.onSuccess { chats ->
                rawTelegramChats.value = chats
            }.onFailure { err ->
                chatsErrorMessage.value = err.localizedMessage ?: "Failed to load Telegram conversations."
            }
            isLoadingChats.value = false
        }
    }

    fun linkConversation(chat: TelegramChatSummary) {
        if (chat.hasProtectedContent) {
            feedbackController.showErrorToast("\"${chat.title}\" has protected content and cannot be linked.")
            return
        }
        viewModelScope.launch {
            linkedChatDao.upsert(
                LinkedChatEntity(
                    chatId = chat.id,
                    title = chat.title,
                    chatType = chat.category.name,
                    isProtected = chat.hasProtectedContent,
                    memberCount = chat.memberCount,
                    unreadCount = chat.unreadCount,
                    linkedAt = System.currentTimeMillis()
                )
            )
            fileRepository.findOrCreateSubfolder(
                name = chat.title,
                parentId = CloudFile.ROOT_FOLDER_ID,
                colorHex = "#2AABEE"
            )
            feedbackController.showSuccessToast("Linked \"${chat.title}\" as read-only chat folder")
        }
    }

    fun updateFileTags(file: CloudFile, tags: List<String>) {
        viewModelScope.launch {
            fileRepository.updateTags(file, tags)
            feedbackController.showSuccessToast("Updated tags for ${file.displayName}")
        }
    }

    fun observeVersionsForFile(fileUuid: String): Flow<List<FileVersionInfo>> =
        fileRepository.observeVersionsForFile(fileUuid)

    fun recordFileVersionSnapshot(file: CloudFile) {
        viewModelScope.launch {
            val saved = fileRepository.recordFileVersion(file)
            feedbackController.showSuccessToast("Saved version v${saved.versionNumber} of ${file.displayName}")
        }
    }

    fun restoreFileVersion(version: FileVersionInfo) {
        viewModelScope.launch {
            fileRepository.restoreFileVersion(version)
            feedbackController.showSuccessToast("Restored version v${version.versionNumber}")
        }
    }

    fun uploadFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val targetFolder = currentFolderId.value
            feedbackController.showUploadingToast("Preparing ${uris.size} file(s)…", 0)
            transferRepository.enqueueUploads(uris, targetFolder, skipDuplicatesAgainstCloud = true)
                .onSuccess { tasks ->
                    val skipped = (uris.size - tasks.size).coerceAtLeast(0)
                    when {
                        tasks.isEmpty() ->
                            feedbackController.showInfoToast("Already exists in this folder — duplicate upload skipped.")
                        skipped > 0 ->
                            feedbackController.showSuccessToast("Queued ${tasks.size} file(s) ($skipped duplicate(s) skipped)")
                        else ->
                            feedbackController.showUploadingToast("Uploading ${tasks.size} file(s)…", 0)
                    }
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Failed to queue upload.")
                }
        }
    }

    fun uploadFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            val targetFolder = currentFolderId.value
            feedbackController.showUploadingToast("Scanning folder for upload…", 0)
            transferRepository.enqueueFolderTreeUpload(treeUri, targetFolder, skipExistingCloudFiles = true)
                .onSuccess { count ->
                    if (count > 0) {
                        feedbackController.showSuccessToast("Queued $count file(s) from folder")
                    } else {
                        feedbackController.showInfoToast("No new non-duplicate files to upload in selected folder.")
                    }
                }
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Folder upload failed.")
                }
        }
    }

    fun downloadFolder(folder: CloudFolder) {
        viewModelScope.launch {
            val allFolders = uiState.value.allFolders.filter { !it.isDeleted }
            val folderIds = mutableSetOf(folder.id)
            var added = true
            while (added) {
                added = false
                allFolders.filter { it.parentId in folderIds && it.id !in folderIds }.forEach { child ->
                    folderIds.add(child.id)
                    added = true
                }
            }
            val filesToDownload = uiState.value.allCloudFiles.filter { it.folderId in folderIds }
            if (filesToDownload.isEmpty()) {
                feedbackController.showInfoToast("\"${folder.name}\" has no cloud files to download.")
                return@launch
            }
            try {
                filesToDownload.forEachIndexed { idx, file ->
                    feedbackController.showOperationProgress(
                        title = "Queueing Folder Downloads",
                        subject = folder.name,
                        processedItems = idx,
                        totalItems = filesToDownload.size,
                        currentItemName = file.displayName
                    )
                    transferRepository.enqueueDownload(file)
                }
            } finally {
                feedbackController.dismissOperationProgress()
            }
            feedbackController.showDownloadingToast("Downloading ${filesToDownload.size} file(s) from ${folder.name}…", 0)
        }
    }

    fun createFolder(
        name: String,
        colorHex: String,
        iconName: String = "default",
        customPhotoPath: String? = null
    ) {
        viewModelScope.launch {
            feedbackController.showOperationProgress(
                title = "Creating Cloud Folder",
                subject = name,
                processedItems = 0,
                totalItems = if (!customPhotoPath.isNullOrBlank()) 4 else 3,
                currentItemName = "Initializing folder \"$name\"…"
            )
            try {
                fileRepository.createFolder(
                    name = name,
                    parentId = currentFolderId.value,
                    colorHex = colorHex,
                    iconName = iconName,
                    customPhotoPath = customPhotoPath
                ) { step, total, label ->
                    feedbackController.showOperationProgress(
                        title = "Creating Cloud Folder",
                        subject = name,
                        processedItems = step,
                        totalItems = total,
                        currentItemName = label
                    )
                }
                feedbackController.showSuccessToast("Created folder \"$name\"")
            } catch (t: Throwable) {
                feedbackController.showErrorToast(t.localizedMessage ?: "Failed to create folder.")
            } finally {
                feedbackController.dismissOperationProgress()
            }
        }
    }

    fun updateFolderAppearance(folder: CloudFolder, colorHex: String, iconName: String) {
        viewModelScope.launch {
            fileRepository.updateFolderAppearance(folder, colorHex, iconName)
            feedbackController.showSuccessToast("Updated \"${folder.name}\" style")
        }
    }

    fun renameFolder(folder: CloudFolder, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFolder(folder, newName)
            feedbackController.showSuccessToast("Renamed folder to \"$newName\"")
        }
    }

    fun moveFolder(folder: CloudFolder, targetParentId: String) {
        viewModelScope.launch {
            fileRepository.moveFolder(folder, targetParentId)
            feedbackController.showInfoToast("Moved folder")
        }
    }

    fun deleteFolder(folder: CloudFolder) {
        viewModelScope.launch {
            feedbackController.showOperationProgress(
                title = "Removing Folder",
                subject = folder.name,
                processedItems = 1,
                totalItems = 2,
                currentItemName = "Moving files back to Root…",
                isDestructive = true
            )
            try {
                fileRepository.deleteFolder(folder)
                if (currentFolderId.value == folder.id) {
                    currentFolderId.value = folder.parentId
                }
                feedbackController.showSuccessToast("Removed folder \"${folder.name}\" (files moved to Root)")
            } finally {
                feedbackController.dismissOperationProgress()
            }
        }
    }

    fun deleteFolderRecursively(folder: CloudFolder) {
        if (folderDeleteProgressFlow.value != null) return
        viewModelScope.launch {
            fileRepository.deleteFolderRecursively(folder, deleteFromTelegram = true)
                .collect { progress ->
                    if (!progress.isCompleted) {
                        folderDeleteProgressFlow.value = progress
                    } else {
                        folderDeleteProgressFlow.value = null
                        if (progress.errorMessage != null) {
                            feedbackController.showErrorToast(progress.errorMessage)
                        } else {
                            if (currentFolderId.value == folder.id) {
                                currentFolderId.value = folder.parentId
                            }
                            feedbackController.showDeleteToast("Deleted \"${folder.name}\" and all nested items")
                        }
                    }
                }
        }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch {
            preferencesDataStore.setDefaultViewMode(mode)
        }
    }

    fun toggleViewMode() {
        viewModelScope.launch {
            val entries = ViewMode.entries
            val next = entries[(entries.indexOf(uiState.value.viewMode) + 1) % entries.size]
            preferencesDataStore.setDefaultViewMode(next)
        }
    }

    fun setSort(field: SortField, order: SortOrder) {
        viewModelScope.launch {
            preferencesDataStore.setDefaultSort(field, order)
        }
    }

    fun toggleFavorite(file: CloudFile) {
        viewModelScope.launch {
            fileRepository.toggleFavorite(file)
        }
    }

    fun toggleHidden(file: CloudFile) {
        viewModelScope.launch {
            fileRepository.toggleHidden(file)
            feedbackController.showSuccessToast("${file.displayName} moved to Private Vault")
        }
    }

    fun renameFile(file: CloudFile, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFile(file, newName)
            feedbackController.showSuccessToast("Renamed to \"$newName\"")
        }
    }

    fun moveFile(file: CloudFile, targetFolderId: String) {
        viewModelScope.launch {
            fileRepository.moveFile(file, targetFolderId)
            feedbackController.showInfoToast("Moved ${file.displayName}")
        }
    }

    fun downloadFile(file: CloudFile) {
        viewModelScope.launch {
            transferRepository.enqueueDownload(file)
            feedbackController.showDownloadingToast("Downloading ${file.displayName}…", 0)
        }
    }

    fun cancelUpload(taskId: String) {
        viewModelScope.launch {
            transferRepository.cancelUpload(taskId)
        }
    }

    fun deleteFile(file: CloudFile) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            if (prefs.useRecycleBin) {
                fileRepository.deleteLocalOfflineCopy(file)
                fileRepository.moveToRecycleBin(file)
                feedbackController.showDeleteToast("${file.displayName} moved to Recycle Bin")
            } else {
                fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    .onSuccess {
                        feedbackController.showDeleteToast("${file.displayName} permanently deleted")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Failed to delete from Telegram.")
                    }
            }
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
            feedbackController.showSyncToast("Syncing Telegram Cloud…", 0)
            runCatching {
                fileRepository.performFolderAwareCloudSync(limitPerChat = 0) { pct, msg ->
                    feedbackController.showSyncToast(msg, pct)
                }
            }.onSuccess { stats ->
                feedbackController.dismissToast()
                if (stats.errors.isNotEmpty() && stats.newFilesDiscovered == 0 && stats.foldersSynced == 0) {
                    feedbackController.showErrorToast(stats.errors.first())
                } else {
                    feedbackController.showSyncSuccessDialog(stats) { syncCloudNow() }
                }
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Cloud sync failed.")
            }
            isSyncing.value = false
        }
    }

    fun reconnect() = telegramAuthManager.reconnect()

    fun logout() {
        viewModelScope.launch { telegramAuthManager.logout() }
    }

    fun clearError() = telegramAuthManager.clearError()
}
