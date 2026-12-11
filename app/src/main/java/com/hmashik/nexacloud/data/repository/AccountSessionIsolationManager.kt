package com.hmashik.nexacloud.data.repository

import android.content.Context
import androidx.room.withTransaction
import androidx.work.WorkManager
import com.hmashik.nexacloud.data.local.AccountScopedPrefsSnapshot
import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.ActivityEntity
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.AutomationRuleEntity
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.FileEntity
import com.hmashik.nexacloud.data.local.FileVersionDao
import com.hmashik.nexacloud.data.local.FileVersionEntity
import com.hmashik.nexacloud.data.local.FolderDao
import com.hmashik.nexacloud.data.local.FolderEntity
import com.hmashik.nexacloud.data.local.LinkedChatDao
import com.hmashik.nexacloud.data.local.LinkedChatEntity
import com.hmashik.nexacloud.data.local.NexaCloudDatabase
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.SearchHistoryDao
import com.hmashik.nexacloud.data.local.SearchHistoryEntity
import com.hmashik.nexacloud.data.local.SyncQueueDao
import com.hmashik.nexacloud.data.local.TransferDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AccountCatalogSwitchResult(
    val switched: Boolean,
    val previousAccountId: Long,
    val currentAccountId: Long,
    val restoredFromSnapshot: Boolean
)

@Singleton
class AccountSessionIsolationManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: NexaCloudDatabase,
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val fileVersionDao: FileVersionDao,
    private val transferDao: TransferDao,
    private val linkedChatDao: LinkedChatDao,
    private val syncQueueDao: SyncQueueDao,
    private val activityDao: ActivityDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val automationRuleDao: AutomationRuleDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val workManager: WorkManager,
    private val json: Json
) {
    private val switchMutex = Mutex()

    private fun snapshotsDir(): File =
        File(context.filesDir, "account_catalogs").apply { mkdirs() }

    private fun snapshotFileFor(accountId: Long): File =
        File(snapshotsDir(), "acct_${accountId}.json")

    /**
     * Isolates all Room cloud catalog data and account-scoped preferences when switching,
     * adding, or signing into a Telegram account. Snapshots the outgoing account's local
     * catalog (so switching back is instant), clears all account-scoped Room tables & active
     * transfers, and restores any existing snapshot for [targetAccountId].
     */
    suspend fun switchToAccountCatalog(
        targetAccountId: Long,
        previousAccountIdHint: Long = 0L
    ): AccountCatalogSwitchResult = withContext(Dispatchers.IO) {
        switchMutex.withLock {
            val storedOwnerId = preferencesDataStore.getCatalogOwnerAccountId()
            val prefsActiveId = runCatching {
                preferencesDataStore.preferencesFlow.first().activeTelegramAccountId
            }.getOrDefault(0L)

            // On first upgrade before CATALOG_OWNER_ACCOUNT_ID existed, adopt the existing owner
            // if the Room DB currently belongs to targetAccountId.
            if (storedOwnerId == 0L && targetAccountId > 0L &&
                (prefsActiveId == 0L || prefsActiveId == targetAccountId) &&
                (previousAccountIdHint == 0L || previousAccountIdHint == targetAccountId)
            ) {
                preferencesDataStore.setCatalogOwnerAccountId(targetAccountId)
                return@withLock AccountCatalogSwitchResult(
                    switched = false,
                    previousAccountId = 0L,
                    currentAccountId = targetAccountId,
                    restoredFromSnapshot = false
                )
            }

            val effectivePreviousId = when {
                storedOwnerId > 0L -> storedOwnerId
                previousAccountIdHint > 0L -> previousAccountIdHint
                else -> prefsActiveId
            }

            if (targetAccountId > 0L && effectivePreviousId == targetAccountId) {
                if (storedOwnerId != targetAccountId) {
                    preferencesDataStore.setCatalogOwnerAccountId(targetAccountId)
                }
                return@withLock AccountCatalogSwitchResult(
                    switched = false,
                    previousAccountId = effectivePreviousId,
                    currentAccountId = targetAccountId,
                    restoredFromSnapshot = false
                )
            }

            cancelAccountTransferWork()

            if (effectivePreviousId > 0L && effectivePreviousId != targetAccountId) {
                runCatching { saveCurrentCatalogSnapshot(effectivePreviousId) }
            }

            clearAllAccountCatalogData()

            var restored = false
            if (targetAccountId > 0L) {
                restored = restoreCatalogSnapshotIfPresent(targetAccountId)
            }
            preferencesDataStore.setCatalogOwnerAccountId(targetAccountId)

            AccountCatalogSwitchResult(
                switched = true,
                previousAccountId = effectivePreviousId,
                currentAccountId = targetAccountId,
                restoredFromSnapshot = restored
            )
        }
    }

    suspend fun clearOnLogout(loggedOutAccountId: Long) = withContext(Dispatchers.IO) {
        switchMutex.withLock {
            cancelAccountTransferWork()
            clearAllAccountCatalogData()
            preferencesDataStore.setCatalogOwnerAccountId(0L)
            preferencesDataStore.setActiveTelegramAccountId(0L)
            if (loggedOutAccountId > 0L) {
                runCatching { snapshotFileFor(loggedOutAccountId).delete() }
            }
        }
    }

    suspend fun deleteAccountSnapshot(accountId: Long) = withContext(Dispatchers.IO) {
        if (accountId > 0L) {
            runCatching { snapshotFileFor(accountId).delete() }
        }
    }

    private fun cancelAccountTransferWork() {
        runCatching {
            workManager.cancelAllWorkByTag(TransferRepository.TAG_UPLOAD_WORK_PUBLIC)
            workManager.cancelAllWorkByTag(TransferRepository.TAG_DOWNLOAD_WORK_PUBLIC)
            workManager.cancelUniqueWork(TransferRepository.FOLDER_SYNC_PERIODIC_WORK_PUBLIC)
            workManager.cancelUniqueWork(TransferRepository.FOLDER_SYNC_ONCE_WORK_PUBLIC)
        }
    }

    private suspend fun saveCurrentCatalogSnapshot(accountId: Long) {
        val files = (fileDao.getAllNonDeletedFilesOnce() + fileDao.getRecycleBinFilesOnce())
            .distinctBy { it.uuid }
            .map { it.toSnapshot() }
        val folders = folderDao.getAllFoldersOnce().map { it.toSnapshot() }
        val versions = fileVersionDao.getAllOnce().map { it.toSnapshot() }
        val linkedChats = linkedChatDao.getLinkedChatsOnce().map { it.toSnapshot() }
        val activities = activityDao.getAllOnce().map { it.toSnapshot() }
        val searchHistory = searchHistoryDao.getAllOnce().map { it.toSnapshot() }
        val rules = automationRuleDao.getAllOnce().map { it.toSnapshot() }
        val scopedPrefs = preferencesDataStore.getAccountScopedSyncSnapshot()

        val snapshot = AccountCatalogSnapshot(
            accountId = accountId,
            savedAt = System.currentTimeMillis(),
            files = files,
            folders = folders,
            fileVersions = versions,
            linkedChats = linkedChats,
            activities = activities,
            searchHistory = searchHistory,
            automationRules = rules,
            storageDestinationChatId = scopedPrefs.storageDestinationChatId,
            storageDestinationTitle = scopedPrefs.storageDestinationTitle,
            storageDestinationType = scopedPrefs.storageDestinationType,
            storageDestinationUsername = scopedPrefs.storageDestinationUsername,
            lastSyncTimestamp = scopedPrefs.lastSyncTimestamp,
            syncedFolderUri = scopedPrefs.syncedFolderUri,
            syncedFolderLabel = scopedPrefs.syncedFolderLabel,
            syncedTargetCloudFolderId = scopedPrefs.syncedTargetCloudFolderId,
            lastFolderSyncAt = scopedPrefs.lastFolderSyncAt
        )
        val target = snapshotFileFor(accountId)
        val tmp = File(snapshotsDir(), "acct_${accountId}.json.tmp")
        tmp.writeText(json.encodeToString(snapshot))
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    private suspend fun clearAllAccountCatalogData() {
        database.withTransaction {
            fileDao.clearAll()
            folderDao.clearAll()
            fileVersionDao.clearAll()
            transferDao.clearAllUploads()
            transferDao.clearAllDownloads()
            linkedChatDao.clearAll()
            syncQueueDao.clearAll()
            activityDao.clearAll()
            searchHistoryDao.clearAll()
            automationRuleDao.clearAll()
        }
        preferencesDataStore.clearAccountScopedPreferences()
    }

    private suspend fun restoreCatalogSnapshotIfPresent(accountId: Long): Boolean {
        val file = snapshotFileFor(accountId)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return false
        val snapshot = runCatching {
            json.decodeFromString<AccountCatalogSnapshot>(file.readText())
        }.getOrNull() ?: return false
        if (snapshot.accountId != accountId) return false

        database.withTransaction {
            if (snapshot.folders.isNotEmpty()) {
                folderDao.upsertAll(snapshot.folders.map { it.toEntity() })
            }
            if (snapshot.files.isNotEmpty()) {
                fileDao.upsertAll(snapshot.files.map { it.toEntity() })
            }
            if (snapshot.fileVersions.isNotEmpty()) {
                fileVersionDao.upsertAll(snapshot.fileVersions.map { it.toEntity() })
            }
            if (snapshot.linkedChats.isNotEmpty()) {
                linkedChatDao.upsertAll(snapshot.linkedChats.map { it.toEntity() })
            }
            if (snapshot.activities.isNotEmpty()) {
                activityDao.upsertAll(snapshot.activities.map { it.toEntity() })
            }
            if (snapshot.searchHistory.isNotEmpty()) {
                searchHistoryDao.upsertAll(snapshot.searchHistory.map { it.toEntity() })
            }
            if (snapshot.automationRules.isNotEmpty()) {
                automationRuleDao.upsertAll(snapshot.automationRules.map { it.toEntity() })
            }
        }
        preferencesDataStore.restoreAccountScopedPreferences(
            AccountScopedPrefsSnapshot(
                storageDestinationChatId = snapshot.storageDestinationChatId,
                storageDestinationTitle = snapshot.storageDestinationTitle,
                storageDestinationType = snapshot.storageDestinationType,
                storageDestinationUsername = snapshot.storageDestinationUsername,
                lastSyncTimestamp = snapshot.lastSyncTimestamp,
                syncedFolderUri = snapshot.syncedFolderUri,
                syncedFolderLabel = snapshot.syncedFolderLabel,
                syncedTargetCloudFolderId = snapshot.syncedTargetCloudFolderId,
                lastFolderSyncAt = snapshot.lastFolderSyncAt
            )
        )
        return true
    }
}

@Serializable
private data class AccountCatalogSnapshot(
    val accountId: Long,
    val savedAt: Long,
    val files: List<SnapshotFileRecord> = emptyList(),
    val folders: List<SnapshotFolderRecord> = emptyList(),
    val fileVersions: List<SnapshotFileVersionRecord> = emptyList(),
    val linkedChats: List<SnapshotLinkedChatRecord> = emptyList(),
    val activities: List<SnapshotActivityRecord> = emptyList(),
    val searchHistory: List<SnapshotSearchRecord> = emptyList(),
    val automationRules: List<SnapshotAutomationRecord> = emptyList(),
    val storageDestinationChatId: Long = 0L,
    val storageDestinationTitle: String = com.hmashik.nexacloud.domain.model.UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE,
    val storageDestinationType: String = com.hmashik.nexacloud.domain.model.StorageDestinationType.OWN_GROUP.name,
    val storageDestinationUsername: String? = null,
    val lastSyncTimestamp: Long = 0L,
    val syncedFolderUri: String? = null,
    val syncedFolderLabel: String? = null,
    val syncedTargetCloudFolderId: String = com.hmashik.nexacloud.domain.model.CloudFile.ROOT_FOLDER_ID,
    val lastFolderSyncAt: Long = 0L
)

@Serializable
private data class SnapshotFileRecord(
    val uuid: String,
    val originalName: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val folderId: String,
    val telegramChatId: Long,
    val telegramMessageId: Long,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val uploadedAt: Long,
    val modifiedAt: Long,
    val uploadedDeviceId: String,
    val isFavorite: Boolean,
    val isHidden: Boolean,
    val isDeleted: Boolean,
    val deletedAt: Long?,
    val revision: Long,
    val syncPending: Boolean,
    val localCachedPath: String?,
    val thumbnailPath: String? = null,
    val tagsCsv: String = "",
    val versionCount: Int = 1,
    val isVaultEncrypted: Boolean = false,
    val vaultEncryptedPath: String? = null,
    val uploadStatus: String = "UPLOADED"
)

@Serializable
private data class SnapshotFolderRecord(
    val id: String,
    val name: String,
    val parentId: String,
    val colorHex: String,
    val iconName: String,
    val createdAt: Long,
    val modifiedAt: Long,
    val revision: Long,
    val isDeleted: Boolean,
    val syncPending: Boolean,
    val telegramChatId: Long
)

@Serializable
private data class SnapshotFileVersionRecord(
    val id: String,
    val fileUuid: String,
    val versionNumber: Int,
    val displayName: String,
    val sizeBytes: Long,
    val sha256: String,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val telegramMessageId: Long,
    val createdAt: Long
)

@Serializable
private data class SnapshotLinkedChatRecord(
    val chatId: Long,
    val title: String,
    val chatType: String,
    val isProtected: Boolean,
    val memberCount: Int,
    val unreadCount: Int,
    val linkedAt: Long
)

@Serializable
private data class SnapshotActivityRecord(
    val id: String,
    val actionType: String,
    val targetName: String,
    val targetId: String,
    val deviceName: String,
    val timestamp: Long,
    val details: String
)

@Serializable
private data class SnapshotSearchRecord(
    val query: String,
    val timestamp: Long
)

@Serializable
private data class SnapshotAutomationRecord(
    val id: String,
    val name: String,
    val ruleType: String,
    val sourceUri: String,
    val targetFolderId: String,
    val wifiOnly: Boolean,
    val enabled: Boolean,
    val lastRunAt: Long
)

private fun FileEntity.toSnapshot() = SnapshotFileRecord(
    uuid = uuid,
    originalName = originalName,
    displayName = displayName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    sha256 = sha256,
    folderId = folderId,
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    uploadedAt = uploadedAt,
    modifiedAt = modifiedAt,
    uploadedDeviceId = uploadedDeviceId,
    isFavorite = isFavorite,
    isHidden = isHidden,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    revision = revision,
    syncPending = syncPending,
    localCachedPath = localCachedPath,
    thumbnailPath = thumbnailPath,
    tagsCsv = tagsCsv,
    versionCount = versionCount,
    isVaultEncrypted = isVaultEncrypted,
    vaultEncryptedPath = vaultEncryptedPath,
    uploadStatus = uploadStatus
)

private fun SnapshotFileRecord.toEntity() = FileEntity(
    uuid = uuid,
    originalName = originalName,
    displayName = displayName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    sha256 = sha256,
    folderId = folderId,
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    uploadedAt = uploadedAt,
    modifiedAt = modifiedAt,
    uploadedDeviceId = uploadedDeviceId,
    isFavorite = isFavorite,
    isHidden = isHidden,
    isDeleted = isDeleted,
    deletedAt = deletedAt,
    revision = revision,
    syncPending = syncPending,
    localCachedPath = localCachedPath,
    thumbnailPath = thumbnailPath,
    tagsCsv = tagsCsv,
    versionCount = versionCount,
    isVaultEncrypted = isVaultEncrypted,
    vaultEncryptedPath = vaultEncryptedPath,
    uploadStatus = uploadStatus
)

private fun FolderEntity.toSnapshot() = SnapshotFolderRecord(
    id = id,
    name = name,
    parentId = parentId,
    colorHex = colorHex,
    iconName = iconName,
    createdAt = createdAt,
    modifiedAt = modifiedAt,
    revision = revision,
    isDeleted = isDeleted,
    syncPending = syncPending,
    telegramChatId = telegramChatId
)

private fun SnapshotFolderRecord.toEntity() = FolderEntity(
    id = id,
    name = name,
    parentId = parentId,
    colorHex = colorHex,
    iconName = iconName,
    createdAt = createdAt,
    modifiedAt = modifiedAt,
    revision = revision,
    isDeleted = isDeleted,
    syncPending = syncPending,
    telegramChatId = telegramChatId
)

private fun FileVersionEntity.toSnapshot() = SnapshotFileVersionRecord(
    id = id,
    fileUuid = fileUuid,
    versionNumber = versionNumber,
    displayName = displayName,
    sizeBytes = sizeBytes,
    sha256 = sha256,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    telegramMessageId = telegramMessageId,
    createdAt = createdAt
)

private fun SnapshotFileVersionRecord.toEntity() = FileVersionEntity(
    id = id,
    fileUuid = fileUuid,
    versionNumber = versionNumber,
    displayName = displayName,
    sizeBytes = sizeBytes,
    sha256 = sha256,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    telegramMessageId = telegramMessageId,
    createdAt = createdAt
)

private fun LinkedChatEntity.toSnapshot() = SnapshotLinkedChatRecord(
    chatId = chatId,
    title = title,
    chatType = chatType,
    isProtected = isProtected,
    memberCount = memberCount,
    unreadCount = unreadCount,
    linkedAt = linkedAt
)

private fun SnapshotLinkedChatRecord.toEntity() = LinkedChatEntity(
    chatId = chatId,
    title = title,
    chatType = chatType,
    isProtected = isProtected,
    memberCount = memberCount,
    unreadCount = unreadCount,
    linkedAt = linkedAt
)

private fun ActivityEntity.toSnapshot() = SnapshotActivityRecord(
    id = id,
    actionType = actionType,
    targetName = targetName,
    targetId = targetId,
    deviceName = deviceName,
    timestamp = timestamp,
    details = details
)

private fun SnapshotActivityRecord.toEntity() = ActivityEntity(
    id = id,
    actionType = actionType,
    targetName = targetName,
    targetId = targetId,
    deviceName = deviceName,
    timestamp = timestamp,
    details = details
)

private fun SearchHistoryEntity.toSnapshot() = SnapshotSearchRecord(query = query, timestamp = timestamp)
private fun SnapshotSearchRecord.toEntity() = SearchHistoryEntity(query = query, timestamp = timestamp)

private fun AutomationRuleEntity.toSnapshot() = SnapshotAutomationRecord(
    id = id,
    name = name,
    ruleType = ruleType,
    sourceUri = sourceUri,
    targetFolderId = targetFolderId,
    wifiOnly = wifiOnly,
    enabled = enabled,
    lastRunAt = lastRunAt
)

private fun SnapshotAutomationRecord.toEntity() = AutomationRuleEntity(
    id = id,
    name = name,
    ruleType = ruleType,
    sourceUri = sourceUri,
    targetFolderId = targetFolderId,
    wifiOnly = wifiOnly,
    enabled = enabled,
    lastRunAt = lastRunAt
)
