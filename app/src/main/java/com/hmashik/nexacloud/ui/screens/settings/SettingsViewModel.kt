package com.hmashik.nexacloud.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.LoginActivityDao
import com.hmashik.nexacloud.data.local.LoginActivityEntity
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.TelegramAccountDao
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.AccountSessionIsolationManager
import com.hmashik.nexacloud.data.repository.DeviceRepository
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DeviceInfo
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.StorageCacheBreakdown
import com.hmashik.nexacloud.domain.model.StorageDestinationChat
import com.hmashik.nexacloud.domain.model.StorageDestinationType
import com.hmashik.nexacloud.domain.model.SyncState
import com.hmashik.nexacloud.domain.model.TelegramAccountInfo
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.security.BiometricAuthHelper
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.telegram.auth.TelegramUserProfile
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.SafTreeHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val telegramUser: TelegramUserProfile? = null,
    val telegramProfilePhotoPath: String? = null,
    val telegramAccounts: List<TelegramAccountInfo> = emptyList(),
    val devices: List<DeviceInfo> = emptyList(),
    val syncState: SyncState = SyncState.IDLE,
    val cacheSizeBytes: Long = 0L,
    val offlineDownloadsSizeBytes: Long = 0L,
    val cacheBreakdown: StorageCacheBreakdown = StorageCacheBreakdown(),
    val biometricSupported: Boolean = false,
    val isRebuildingIndex: Boolean = false,
    val deviceModelLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val activeTransfersCount: Int = 0,
    val destinationChats: List<StorageDestinationChat> = emptyList(),
    val isLoadingDestinations: Boolean = false,
    val destinationSearchQuery: String = "",
    val destinationError: String? = null
)

private data class DestinationPickerState(
    val chats: List<StorageDestinationChat> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val error: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val telegramAuthManager: TelegramAuthManager,
    private val tdLibClientManager: TdLibClientManager,
    private val telegramAccountDao: TelegramAccountDao,
    private val loginActivityDao: LoginActivityDao,
    private val deviceRepository: DeviceRepository,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val telegramDownloadService: TelegramDownloadService,
    private val syncRepository: SyncRepository,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val feedbackController: NexaFeedbackController,
    private val accountSessionIsolationManager: AccountSessionIsolationManager
) : ViewModel() {

    private val cacheBreakdownFlow = MutableStateFlow(StorageCacheBreakdown())
    private val isRebuildingIndex = MutableStateFlow(false)
    private val destinationChatsFlow = MutableStateFlow<List<StorageDestinationChat>>(emptyList())
    private val isLoadingDestinationsFlow = MutableStateFlow(false)
    private val destinationSearchQueryFlow = MutableStateFlow("")
    private val destinationErrorFlow = MutableStateFlow<String?>(null)

    private val destinationPickerStateFlow = combine(
        destinationChatsFlow,
        isLoadingDestinationsFlow,
        destinationSearchQueryFlow,
        destinationErrorFlow
    ) { chats, loading, query, error ->
        DestinationPickerState(chats = chats, isLoading = loading, searchQuery = query, error = error)
    }

    init {
        refreshStorageMetrics()
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesDataStore.preferencesFlow,
        telegramAuthManager.authStep,
        telegramAccountDao.observeAccounts(),
        deviceRepository.observeDevices(),
        syncRepository.syncState,
        cacheBreakdownFlow,
        isRebuildingIndex,
        transferRepository.observeActiveTransferCount(),
        destinationPickerStateFlow,
        tdLibClientManager.profilePhotoPath
    ) { arr ->
        val prefs = arr[0] as UserPreferences
        val tgStep = arr[1] as TelegramAuthStep
        @Suppress("UNCHECKED_CAST")
        val tgAccounts = (arr[2] as List<com.hmashik.nexacloud.data.local.TelegramAccountEntity>).map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val devices = arr[3] as List<DeviceInfo>
        val syncState = arr[4] as SyncState
        val breakdown = arr[5] as StorageCacheBreakdown
        val rebuilding = arr[6] as Boolean
        val activeTransfers = (arr[7] as? Int) ?: 0
        val destState = arr[8] as DestinationPickerState
        val tgPhotoPath = arr[9] as? String

        SettingsUiState(
            preferences = prefs,
            telegramUser = (tgStep as? TelegramAuthStep.Ready)?.profile,
            telegramProfilePhotoPath = tgPhotoPath,
            telegramAccounts = tgAccounts,
            devices = devices,
            syncState = syncState,
            cacheSizeBytes = breakdown.totalTemporaryBytes,
            offlineDownloadsSizeBytes = breakdown.offlineCloudBytes,
            cacheBreakdown = breakdown,
            biometricSupported = biometricAuthHelper.isBiometricOrDeviceCredentialAvailable(),
            isRebuildingIndex = rebuilding,
            activeTransfersCount = activeTransfers,
            destinationChats = destState.chats,
            isLoadingDestinations = destState.isLoading,
            destinationSearchQuery = destState.searchQuery,
            destinationError = destState.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setImgbbApiKey(apiKey: String) {
        viewModelScope.launch {
            preferencesDataStore.setImgbbApiKey(apiKey)
            val trimmed = apiKey.trim()
            feedbackController.showSuccessToast(
                if (trimmed.isEmpty()) "ImgBB API key cleared."
                else "ImgBB API key saved."
            )
        }
    }

    private suspend fun recordLoginActivity(
        provider: String,
        accountLabel: String,
        status: String,
        isSuspicious: Boolean
    ) {
        runCatching {
            loginActivityDao.upsert(
                LoginActivityEntity(
                    id = UUID.randomUUID().toString(),
                    provider = provider,
                    accountLabel = accountLabel,
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
                    timestamp = System.currentTimeMillis(),
                    status = status,
                    isSuspicious = isSuspicious
                )
            )
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { preferencesDataStore.setLanguageCode(code) }
    }

    fun switchTelegramAccount(account: TelegramAccountInfo) {
        viewModelScope.launch {
            val previousAccountId = tdLibClientManager.currentUser.value?.id
                ?: preferencesDataStore.preferencesFlow.first().activeTelegramAccountId
            accountSessionIsolationManager.switchToAccountCatalog(
                targetAccountId = account.accountId,
                previousAccountIdHint = previousAccountId
            )
            destinationChatsFlow.value = emptyList()
            destinationErrorFlow.value = null
            telegramAccountDao.setActiveAccount(account.accountId)
            preferencesDataStore.setActiveTelegramAccountId(account.accountId)
            telegramAuthManager.switchAccountDirectory(account.dbDirectoryName)
            feedbackController.showInfoToast("Switched to ${account.fullName}")
        }
    }

    fun removeTelegramAccount(account: TelegramAccountInfo) {
        viewModelScope.launch {
            if (account.isActive) {
                feedbackController.showErrorToast("Cannot remove active account. Switch to another account first.")
                return@launch
            }
            telegramAccountDao.deleteAccount(account.accountId)
            tdLibClientManager.deleteAccountFiles(account.dbDirectoryName)
            accountSessionIsolationManager.deleteAccountSnapshot(account.accountId)
            feedbackController.showInfoToast("Removed ${account.fullName}")
        }
    }

    fun addAnotherTelegramAccount(onOpenAuth: () -> Unit) {
        viewModelScope.launch {
            val newDir = "tdlib_db_acct_${System.currentTimeMillis()}"
            telegramAuthManager.startAddAccountSession(newDir)
            onOpenAuth()
        }
    }

    fun loadStorageDestinationChats(query: String = destinationSearchQueryFlow.value) {
        destinationSearchQueryFlow.value = query
        if (uiState.value.telegramUser == null) {
            destinationErrorFlow.value = "Connect your Telegram account to browse destination chats."
            destinationChatsFlow.value = listOf(
                StorageDestinationChat(
                    chatId = 0L,
                    title = UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
                    type = StorageDestinationType.OWN_GROUP,
                    isOwnerOrAdmin = true,
                    canSendMessages = true,
                    isDefaultSavedMessages = false
                )
            )
            return
        }
        viewModelScope.launch {
            isLoadingDestinationsFlow.value = true
            destinationErrorFlow.value = null
            runCatching {
                tdLibClientManager.loadStorageDestinationChats(query = query, limit = 100)
            }.onSuccess { chats ->
                destinationChatsFlow.value = chats
            }.onFailure { err ->
                destinationErrorFlow.value = err.localizedMessage ?: "Unable to load Telegram chats."
            }
            isLoadingDestinationsFlow.value = false
        }
    }

    fun selectStorageDestination(chat: StorageDestinationChat) {
        if (!chat.canSendMessages) {
            feedbackController.showWarningToast(
                "You do not have permission to send files to \"${chat.title}\"."
            )
            return
        }
        viewModelScope.launch {
            preferencesDataStore.setStorageDestination(
                chatId = if (chat.isDefaultSavedMessages) 0L else chat.chatId,
                title = chat.title,
                type = chat.type.name,
                username = chat.username
            )
            feedbackController.showSuccessToast(
                if (chat.chatId == 0L && !chat.isDefaultSavedMessages) {
                    "Root storage set to ${UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE} (Folder-Aware)"
                } else if (chat.isDefaultSavedMessages) {
                    "Root destination set to Saved Messages"
                } else {
                    "Root uploads will save to ${chat.title}"
                }
            )
        }
    }

    fun resetStorageDestinationToDefault() {
        viewModelScope.launch {
            preferencesDataStore.resetStorageDestinationToDefault()
            feedbackController.showRestoreToast("Reset upload destination to ${UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE}")
        }
    }

    fun logoutTelegram() {
        feedbackController.showAlertDialog(
            title = "Disconnect Telegram Account?",
            message = "Logging out removes this device's Telegram TDLib session and returns to the Telegram login screen.",
            confirmLabel = "Log Out",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    telegramAuthManager.logout()
                        .onSuccess { feedbackController.showInfoToast("Logged out from Telegram.") }
                        .onFailure { feedbackController.showErrorToast(it.localizedMessage ?: "Logout failed.") }
                }
            }
        )
    }

    fun resetVaultPin() {
        feedbackController.showAlertDialog(
            title = "Reset Private Vault PIN?",
            message = "Your existing 4-digit Vault PIN will be cleared. You will be prompted to choose a new PIN the next time you open Private Vault.",
            confirmLabel = "Reset PIN",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    preferencesDataStore.clearVaultPin()
                    feedbackController.showSuccessToast("Private Vault PIN reset.")
                }
            }
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesDataStore.setThemeMode(mode) }
    }

    suspend fun persistAppUiStyle(styleId: String) {
        withContext(kotlinx.coroutines.NonCancellable) {
            preferencesDataStore.setAppUiStyle(styleId)
        }
    }

    suspend fun persistAppIconPack(packId: String) {
        withContext(kotlinx.coroutines.NonCancellable) {
            preferencesDataStore.setAppIconPackId(packId)
        }
    }

    fun setAppIconPack(packId: String) {
        viewModelScope.launch { preferencesDataStore.setAppIconPackId(packId) }
    }

    fun setThemePreset(presetId: String, customAccentHex: String? = null) {
        viewModelScope.launch { preferencesDataStore.setThemePreset(presetId, customAccentHex) }
    }

    fun setUseDynamicColors(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setUseDynamicColors(enabled) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setAnimationsEnabled(enabled) }
    }

    fun setShowHiddenFiles(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setShowHiddenFiles(enabled) }
    }

    fun setShowFileExtensions(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setShowFileExtensions(enabled) }
    }

    fun setUseRecycleBin(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setUseRecycleBin(enabled) }
    }

    fun setConfirmBeforeDeleting(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setConfirmBeforeDeleting(enabled) }
    }

    fun setDefaultViewMode(mode: ViewMode) {
        viewModelScope.launch {
            preferencesDataStore.setDefaultViewMode(mode)
            syncRepository.syncPreferences(uiState.value.preferences.copy(defaultViewMode = mode))
        }
    }

    fun setDefaultSort(field: SortField, order: SortOrder) {
        viewModelScope.launch {
            preferencesDataStore.setDefaultSort(field, order)
            syncRepository.syncPreferences(
                uiState.value.preferences.copy(defaultSortField = field, defaultSortOrder = order)
            )
        }
    }

    fun setFilePreviewEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setFilePreviewEnabled(enabled)
            syncRepository.syncPreferences(uiState.value.preferences.copy(filePreviewEnabled = enabled))
        }
    }

    fun setWifiOnlyUploads(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setWifiOnlyUploads(enabled)
            syncRepository.syncPreferences(uiState.value.preferences.copy(wifiOnlyUploads = enabled))
            if (!uiState.value.preferences.syncedFolderUri.isNullOrBlank()) {
                transferRepository.schedulePeriodicFolderSync(enabled)
            }
        }
    }

    fun setAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setAutoSync(enabled)
            syncRepository.syncPreferences(uiState.value.preferences.copy(autoSyncEnabled = enabled))
        }
    }

    fun setUploadNotifications(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setUploadNotifications(enabled) }
    }

    fun setDownloadNotifications(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setDownloadNotifications(enabled) }
    }

    fun setBackupRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setBackupRemindersEnabled(enabled)
            val interval = uiState.value.preferences.backupReminderIntervalHours
            com.hmashik.nexacloud.workers.BackupReminderWorker.schedule(context, enabled, interval)
            feedbackController.showInfoToast(
                if (enabled) "Backup & activity reminders enabled (every ${interval}h)."
                else "Backup & activity reminders paused."
            )
        }
    }

    fun setBackupReminderIntervalHours(hours: Long) {
        viewModelScope.launch {
            preferencesDataStore.setBackupReminderIntervalHours(hours)
            val enabled = uiState.value.preferences.backupRemindersEnabled
            com.hmashik.nexacloud.workers.BackupReminderWorker.schedule(context, enabled, hours)
            feedbackController.showSuccessToast("Reminder frequency updated to every ${hours}h.")
        }
    }

    fun sendTestReminderNotification() {
        val posted = com.hmashik.nexacloud.workers.BackupReminderWorker.postRandomReminderNotification(context)
        if (posted) {
            feedbackController.showSuccessToast("Random push reminder sent to notification shade.")
        } else {
            feedbackController.showErrorToast("Notification permission is required to post push reminders.")
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setBiometricLockEnabled(enabled) }
    }

    fun setAppLockTimeoutSeconds(seconds: Long) {
        viewModelScope.launch { preferencesDataStore.setAppLockTimeoutSeconds(seconds) }
    }

    fun setMaxConcurrentUploads(limit: Int) {
        viewModelScope.launch { preferencesDataStore.setMaxConcurrentUploads(limit) }
    }

    fun setMaxConcurrentDownloads(limit: Int) {
        viewModelScope.launch { preferencesDataStore.setMaxConcurrentDownloads(limit) }
    }

    fun assignSyncFolder(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val label = SafTreeHelper.getTreeDisplayName(context, uri)
            val targetFolder = fileRepository.findOrCreateSubfolder(label, CloudFile.ROOT_FOLDER_ID)
            preferencesDataStore.setSyncedFolderConfig(
                uri = uri.toString(),
                label = label,
                targetCloudFolderId = targetFolder.id
            )
            transferRepository.schedulePeriodicFolderSync(uiState.value.preferences.wifiOnlyUploads)
            transferRepository.triggerFolderSyncNow()
            feedbackController.showSuccessToast("Auto-syncing \"$label\" to Telegram Cloud")
        }
    }

    fun triggerFolderSyncNow() {
        val uri = uiState.value.preferences.syncedFolderUri
        if (uri.isNullOrBlank()) {
            feedbackController.showInfoToast("Assign a folder first to start auto-sync.")
            return
        }
        transferRepository.triggerFolderSyncNow()
        feedbackController.showInfoToast("Folder sync started in background")
    }

    fun unlinkSyncFolder() {
        viewModelScope.launch {
            val currentUri = uiState.value.preferences.syncedFolderUri
            if (!currentUri.isNullOrBlank()) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(currentUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            transferRepository.cancelPeriodicFolderSync()
            preferencesDataStore.setSyncedFolderConfig(null, null, CloudFile.ROOT_FOLDER_ID)
            feedbackController.showInfoToast("Folder auto-sync stopped")
        }
    }

    fun rebuildFileIndex() {
        if (isRebuildingIndex.value) return
        viewModelScope.launch {
            isRebuildingIndex.value = true
            feedbackController.showInfoToast("Rebuilding device & folder-aware cloud index…")
            var mediaIndexed = 0
            var cloudAdded = 0
            runCatching {
                val imgs = deviceStorageRepository.queryMediaFiles(FileCategory.IMAGES)
                val vids = deviceStorageRepository.queryMediaFiles(FileCategory.VIDEOS)
                val auds = deviceStorageRepository.queryMediaFiles(FileCategory.AUDIO)
                mediaIndexed = imgs.size + vids.size + auds.size

                if (uiState.value.telegramUser != null) {
                    val syncStats = fileRepository.performFolderAwareCloudSync(limitPerChat = 0)
                    cloudAdded = syncStats.newFilesDiscovered
                }
                syncRepository.triggerManualSync()
                refreshStorageMetrics()
            }.onSuccess {
                feedbackController.showSuccessDialog(
                    title = "File Index Rebuilt",
                    message = "Indexed $mediaIndexed local media items and discovered $cloudAdded new Telegram Cloud file(s) with folder mapping preserved."
                )
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Index rebuild failed.")
            }
            isRebuildingIndex.value = false
        }
    }

    fun triggerSyncNow() {
        viewModelScope.launch {
            syncRepository.triggerManualSync()
            feedbackController.showSuccessToast("Metadata index synced.")
        }
    }

    fun removeDevice(deviceId: String) {
        viewModelScope.launch {
            deviceRepository.removeDevice(deviceId)
                .onSuccess { feedbackController.showSuccessToast("Device removed from history.") }
                .onFailure { feedbackController.showErrorToast(it.localizedMessage ?: "Failed to remove device.") }
        }
    }

    fun refreshStorageMetrics() {
        viewModelScope.launch {
            val activeStaging = transferRepository.getActiveUploadStagingPaths()
            cacheBreakdownFlow.value = deviceStorageRepository.getAppCacheBreakdown(activeStaging)
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            val activeStaging = transferRepository.getActiveUploadStagingPaths()
            val cleared = deviceStorageRepository.clearTemporaryCaches(activeStaging)
            refreshStorageMetrics()
            feedbackController.showSuccessToast(
                if (cleared > 0L) "Cleared ${FileUtils.formatBytes(cleared)} of temporary cache."
                else "Temporary cache is already clean."
            )
        }
    }

    fun cleanupDownloads() {
        feedbackController.showAlertDialog(
            title = "Remove Offline Downloads?",
            message = "This removes locally cached cloud files from device storage. Originals in Telegram Cloud are unaffected.",
            confirmLabel = "Clean Up",
            isDestructive = true,
            onConfirm = {
                viewModelScope.launch {
                    val removedCount = fileRepository.cleanAllOfflineCloudCopies(File(context.filesDir, "downloads"))
                    refreshStorageMetrics()
                    feedbackController.showSuccessToast("Removed $removedCount offline cloud file(s).")
                }
            }
        )
    }
}
