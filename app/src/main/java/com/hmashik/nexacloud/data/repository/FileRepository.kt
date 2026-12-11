package com.hmashik.nexacloud.data.repository

import androidx.room.withTransaction
import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.AutomationRuleEntity
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.FileVersionDao
import com.hmashik.nexacloud.data.local.FileVersionEntity
import com.hmashik.nexacloud.data.local.FolderDao
import com.hmashik.nexacloud.data.local.NexaCloudDatabase
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.SearchHistoryDao
import com.hmashik.nexacloud.data.local.SearchHistoryEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.CategoryStorageStat
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.CloudSyncStats
import com.hmashik.nexacloud.domain.model.DuplicateGroup
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.FileVersionInfo
import com.hmashik.nexacloud.domain.model.StorageAnalytics
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.data.remote.ImgbbUploadService
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.telegram.client.ChatAccessStatus
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import org.drinkless.tdlib.TdApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class NexaMetadataBackupSnapshot(
    val exportedAt: Long,
    val appVersion: Int = 3,
    val folders: List<BackupFolderRecord> = emptyList(),
    val files: List<BackupFileRecord> = emptyList(),
    val automationRules: List<BackupRuleRecord> = emptyList()
)

@Serializable
data class BackupFolderRecord(
    val id: String,
    val name: String,
    val parentId: String,
    val colorHex: String,
    val iconName: String = "default",
    val createdAt: Long,
    val modifiedAt: Long
)

@Serializable
data class BackupFileRecord(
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
    val isFavorite: Boolean,
    val isHidden: Boolean,
    val tags: List<String> = emptyList()
)

@Serializable
data class BackupRuleRecord(
    val id: String,
    val name: String,
    val ruleType: String,
    val sourceUri: String,
    val targetFolderId: String,
    val wifiOnly: Boolean,
    val enabled: Boolean
)

data class CloudReconciliationReport(
    val checkedTelegramCount: Int,
    val matchedCount: Int,
    val restoredCount: Int,
    val orphanedLocalFiles: List<CloudFile>
)

data class FolderDeleteProgress(
    val folderId: String,
    val folderName: String,
    val processedItems: Int,
    val totalItems: Int,
    val currentItemName: String,
    val isCompleted: Boolean = false,
    val errorMessage: String? = null
)

class InaccessibleFolderGroupException(message: String) : IllegalStateException(message)

@Singleton
class FileRepository @Inject constructor(
    private val database: NexaCloudDatabase,
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val fileVersionDao: FileVersionDao,
    private val activityDao: ActivityDao,
    private val automationRuleDao: AutomationRuleDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val syncRepository: SyncRepository,
    private val telegramDownloadService: TelegramDownloadService,
    private val tdLibClientManager: TdLibClientManager,
    private val imgbbUploadService: ImgbbUploadService,
    private val json: Json
) {
    private val folderMutex = Mutex()

    fun observeActiveVisibleFiles(): Flow<List<CloudFile>> =
        fileDao.observeActiveVisibleFiles().map { list -> list.map { it.toDomain() } }

    fun observeFilesInFolder(folderId: String): Flow<List<CloudFile>> =
        fileDao.observeFilesInFolder(folderId).map { list -> list.map { it.toDomain() } }

    fun observeHiddenFiles(): Flow<List<CloudFile>> =
        fileDao.observeHiddenFiles().map { list -> list.map { it.toDomain() } }

    fun observeRecycleBinFiles(): Flow<List<CloudFile>> =
        fileDao.observeRecycleBinFiles().map { list -> list.map { it.toDomain() } }

    fun observeFavoriteFiles(): Flow<List<CloudFile>> =
        fileDao.observeFavoriteFiles().map { list -> list.map { it.toDomain() } }

    fun observeAllFolders(): Flow<List<CloudFolder>> =
        folderDao.observeAllFolders().map { list -> list.map { it.toDomain() } }

    fun observeChildFolders(parentId: String): Flow<List<CloudFolder>> =
        folderDao.observeChildFolders(parentId).map { list -> list.map { it.toDomain() } }

    fun observeStorageAnalytics(): Flow<StorageAnalytics> = combine(
        fileDao.observeAllNonDeletedFiles(),
        fileDao.observeRecycleBinFiles(),
        folderDao.observeAllFolders()
    ) { activeEntities, binEntities, folderEntities ->
        val activeFiles = activeEntities.map { it.toDomain() }
        val hiddenCount = activeFiles.count { it.isHidden }
        val categoryMap = activeFiles.groupBy { it.category }
        val stats = FileCategory.entries
            .filter { it != FileCategory.ALL }
            .map { cat ->
                val files = categoryMap[cat].orEmpty()
                CategoryStorageStat(
                    category = cat,
                    fileCount = files.size,
                    totalBytes = files.sumOf { it.sizeBytes }
                )
            }
            .filter { it.fileCount > 0 }
            .sortedByDescending { it.totalBytes }

        StorageAnalytics(
            totalFiles = activeFiles.size,
            totalFolders = folderEntities.size,
            totalBytes = activeFiles.sumOf { it.sizeBytes },
            hiddenCount = hiddenCount,
            recycleBinCount = binEntities.size,
            categories = stats
        )
    }

    fun observeDuplicateGroups(): Flow<List<DuplicateGroup>> =
        fileDao.observeActiveVisibleFiles().map { entities ->
            entities.map { it.toDomain() }
                .filter { it.sha256.isNotBlank() }
                .groupBy { it.sha256 }
                .values
                .filter { it.size > 1 }
                .map { group ->
                    DuplicateGroup(
                        sha256 = group.first().sha256,
                        sizeBytes = group.first().sizeBytes,
                        files = group.sortedByDescending { it.uploadedAt }
                    )
                }
                .sortedByDescending { it.sizeBytes * it.files.size }
        }

    fun searchFiles(query: String): Flow<List<CloudFile>> =
        fileDao.searchFiles(query).map { list -> list.map { it.toDomain() } }

    fun searchFolders(query: String): Flow<List<CloudFolder>> =
        folderDao.searchFolders(query).map { list -> list.map { it.toDomain() } }

    fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeHistory().map { list -> list.map { it.query } }

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun removeSearchQuery(query: String) {
        searchHistoryDao.deleteQuery(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    suspend fun createFolder(
        name: String,
        parentId: String,
        colorHex: String = "#3B82F6",
        iconName: String = "default",
        customPhotoPath: String? = null,
        onProgress: suspend (step: Int, total: Int, label: String) -> Unit = { _, _, _ -> }
    ): CloudFolder = folderMutex.withLock {
        createFolderLocked(name, parentId, colorHex, iconName, customPhotoPath, onProgress)
    }

    private suspend fun createFolderLocked(
        name: String,
        parentId: String,
        colorHex: String = "#3B82F6",
        iconName: String = "default",
        customPhotoPath: String? = null,
        onProgress: suspend (step: Int, total: Int, label: String) -> Unit = { _, _, _ -> }
    ): CloudFolder {
        val cleanName = tdLibClientManager.cleanFolderDisplayName(name).ifBlank { "Folder" }
        val hasCustomPhoto = !customPhotoPath.isNullOrBlank() && File(customPhotoPath).exists()
        val totalSteps = if (hasCustomPhoto) 4 else 3
        onProgress(1, totalSteps, "Preparing \"$cleanName\"…")

        var hostedCoverUrl: String? = null
        if (hasCustomPhoto && customPhotoPath != null) {
            val apiKey = runCatching { preferencesDataStore.preferencesFlow.first().imgbbApiKey }.getOrDefault("")
            if (apiKey.isNotBlank()) {
                onProgress(2, totalSteps, "Uploading group cover photo…")
                hostedCoverUrl = imgbbUploadService.uploadImage(
                    imageFile = File(customPhotoPath),
                    apiKey = apiKey,
                    name = cleanName
                ).getOrNull()
            } else {
                onProgress(2, totalSteps, "Preparing custom group photo…")
            }
        }

        val existingDuplicate = folderDao.getAllFoldersOnce().firstOrNull {
            !it.isDeleted &&
                it.parentId == parentId &&
                tdLibClientManager.cleanFolderDisplayName(it.name).equals(cleanName, ignoreCase = true)
        }
        if (existingDuplicate != null) {
            if (existingDuplicate.telegramChatId != 0L) {
                if (hasCustomPhoto) {
                    onProgress(totalSteps, totalSteps, "Updating Telegram group cover…")
                    runCatching {
                        tdLibClientManager.getOrCreateFolderStorageGroup(
                            existingDuplicate.id,
                            cleanName,
                            existingDuplicate.colorHex,
                            existingDuplicate.parentId,
                            customPhotoPath
                        )
                    }
                } else {
                    onProgress(totalSteps, totalSteps, "Finalizing folder…")
                }
                return existingDuplicate.toDomain()
            }
            onProgress(totalSteps - 1, totalSteps, "Creating Telegram storage group…")
            val chatId = runCatching {
                tdLibClientManager.getOrCreateFolderStorageGroup(
                    existingDuplicate.id,
                    cleanName,
                    existingDuplicate.colorHex,
                    existingDuplicate.parentId,
                    customPhotoPath
                ).getOrNull()
            }.getOrNull() ?: 0L
            if (chatId != 0L) {
                val updated = existingDuplicate.copy(name = cleanName, telegramChatId = chatId, syncPending = true)
                folderDao.upsert(updated)
                syncRepository.syncFolderNowOrQueue(updated.toDomain())
                runCatching { syncNeXaCloudChatFolderTab() }
                onProgress(totalSteps, totalSteps, "Ready")
                return updated.toDomain()
            }
            onProgress(totalSteps, totalSteps, "Ready")
            return existingDuplicate.toDomain()
        }

        val now = System.currentTimeMillis()
        val folderId = "fld_${UUID.randomUUID()}"
        onProgress(totalSteps - 1, totalSteps, "Creating Telegram storage group…")
        val tgChatId = runCatching {
            tdLibClientManager.getOrCreateFolderStorageGroup(
                folderUuid = folderId,
                folderName = cleanName,
                accent = colorHex,
                parentId = parentId,
                customPhotoPath = customPhotoPath
            ).getOrNull()
        }.getOrNull() ?: 0L

        val folder = CloudFolder(
            id = folderId,
            name = cleanName,
            parentId = parentId,
            colorHex = colorHex,
            iconName = iconName,
            createdAt = now,
            modifiedAt = now,
            revision = 1L,
            isDeleted = false,
            syncPending = true,
            telegramChatId = tgChatId
        )
        onProgress(totalSteps, totalSteps, "Adding to Nexa Cloud tab…")
        folderDao.upsert(folder.toEntity())
        syncRepository.syncFolderNowOrQueue(folder)
        val details = if (!hostedCoverUrl.isNullOrBlank()) "Cover: $hostedCoverUrl" else ""
        syncRepository.recordActivity("FOLDER_CREATED", folder.name, folder.id, details)
        runCatching { syncNeXaCloudChatFolderTab() }
        return folder
    }

    suspend fun getFolderById(folderId: String): CloudFolder? =
        folderDao.getFolderById(folderId)?.toDomain()

    suspend fun getOrInitializeFolderTelegramChat(folderId: String): Long {
        if (folderId.isBlank() || folderId == CloudFile.ROOT_FOLDER_ID) {
            val rootId = runCatching { tdLibClientManager.getOrCreateRootStorageGroup().getOrNull() }.getOrNull() ?: 0L
            if (rootId != 0L) {
                runCatching { syncNeXaCloudChatFolderTab() }
            }
            return rootId
        }
        val preExisting = folderDao.getFolderById(folderId) ?: return 0L
        if (preExisting.telegramChatId != 0L) {
            val access = tdLibClientManager.checkChatAccess(preExisting.telegramChatId)
            if (access == ChatAccessStatus.INACCESSIBLE) {
                throw InaccessibleFolderGroupException(
                    "Telegram storage group for \"${preExisting.name}\" is no longer accessible. Recover or relink it instead of creating a duplicate group."
                )
            }
            return preExisting.telegramChatId
        }

        return folderMutex.withLock {
            val existing = folderDao.getFolderById(folderId) ?: return@withLock 0L
            if (existing.telegramChatId != 0L) {
                val access = tdLibClientManager.checkChatAccess(existing.telegramChatId)
                if (access == ChatAccessStatus.INACCESSIBLE) {
                    throw InaccessibleFolderGroupException(
                        "Telegram storage group for \"${existing.name}\" is no longer accessible. Recover or relink it instead of creating a duplicate group."
                    )
                }
                return@withLock existing.telegramChatId
            }
            val cleanName = tdLibClientManager.cleanFolderDisplayName(existing.name).ifBlank { "Folder" }
            val discoveredExisting = runCatching {
                tdLibClientManager.findChatByFolderId(existing.id)?.id
            }.getOrNull()
            val resolvedChatId = discoveredExisting ?: runCatching {
                tdLibClientManager.getOrCreateFolderStorageGroup(
                    folderUuid = existing.id,
                    folderName = cleanName,
                    accent = existing.colorHex,
                    parentId = existing.parentId
                ).getOrNull()
            }.getOrNull() ?: return@withLock 0L

            val updated = existing.copy(
                name = cleanName,
                telegramChatId = resolvedChatId,
                syncPending = true
            )
            folderDao.upsert(updated)
            syncRepository.syncFolderNowOrQueue(updated.toDomain())
            runCatching { syncNeXaCloudChatFolderTab() }
            resolvedChatId
        }
    }

    suspend fun updateFolderColor(folder: CloudFolder, colorHex: String) {
        updateFolderAppearance(folder, colorHex, folder.iconName)
    }

    suspend fun updateFolderAppearance(folder: CloudFolder, colorHex: String, iconName: String) {
        val updated = folder.copy(
            colorHex = colorHex,
            iconName = iconName,
            modifiedAt = System.currentTimeMillis(),
            revision = folder.revision + 1,
            syncPending = true
        )
        folderDao.upsert(updated.toEntity())
        syncRepository.syncFolderNowOrQueue(updated)
    }

    suspend fun renameFolder(folder: CloudFolder, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val updated = folder.copy(
            name = clean,
            modifiedAt = System.currentTimeMillis(),
            revision = folder.revision + 1,
            syncPending = true
        )
        folderDao.upsert(updated.toEntity())
        syncRepository.syncFolderNowOrQueue(updated)
        syncRepository.recordActivity("FOLDER_RENAMED", clean, folder.id)
        if (folder.telegramChatId != 0L) {
            val formattedTgTitle = tdLibClientManager.formatTelegramFolderGroupTitle(clean)
            tdLibClientManager.updateChatTitle(folder.telegramChatId, formattedTgTitle)
        }
        runCatching { syncNeXaCloudChatFolderTab() }
    }

    private suspend fun syncNeXaCloudChatFolderTab() {
        runCatching {
            val chatIds = mutableSetOf<Long>()
            folderDao.getAllFoldersOnce().filter { !it.isDeleted && it.telegramChatId != 0L }.forEach {
                chatIds += it.telegramChatId
            }
            tdLibClientManager.getOrCreateRootStorageGroup().getOrNull()?.takeIf { it != 0L }?.let { chatIds += it }
            tdLibClientManager.syncNeXaCloudChatFolder(chatIds)
        }
    }

    suspend fun getFolderSubtreePostOrder(rootFolderId: String): List<CloudFolder> {
        val all = folderDao.getAllFoldersOnce().map { it.toDomain() }
        val byParent = all.groupBy { it.parentId }
        val byId = all.associateBy { it.id }
        val ordered = mutableListOf<CloudFolder>()
        val visited = mutableSetOf<String>()

        fun dfs(folderId: String) {
            if (!visited.add(folderId)) return
            val children = byParent[folderId].orEmpty().sortedBy { it.name.lowercase() }
            for (child in children) {
                dfs(child.id)
            }
            byId[folderId]?.let { ordered.add(it) }
        }

        dfs(rootFolderId)
        return ordered
    }

    suspend fun getDescendantFolderIds(rootFolderId: String): Set<String> =
        getFolderSubtreePostOrder(rootFolderId).map { it.id }.toSet()

    suspend fun moveFolder(folder: CloudFolder, targetParentId: String) {
        if (folder.id == targetParentId) return
        val forbiddenTargets = getDescendantFolderIds(folder.id)
        if (targetParentId in forbiddenTargets) return
        val updated = folder.copy(
            parentId = targetParentId,
            modifiedAt = System.currentTimeMillis(),
            revision = folder.revision + 1,
            syncPending = true
        )
        folderDao.upsert(updated.toEntity())
        syncRepository.syncFolderNowOrQueue(updated)
    }

    /**
     * Deleting a virtual folder moves contained files back to Root without touching original Telegram files.
     */
    suspend fun deleteFolder(folder: CloudFolder) {
        val now = System.currentTimeMillis()
        val movedFiles = fileDao.getAllNonDeletedFilesOnce()
            .filter { it.folderId == folder.id }
            .map { entity ->
                entity.toDomain().copy(
                    folderId = CloudFile.ROOT_FOLDER_ID,
                    modifiedAt = now,
                    revision = entity.revision + 1,
                    syncPending = true
                )
            }

        val movedSubfolders = folderDao.getAllFoldersOnce()
            .filter { it.parentId == folder.id }
            .map { sub ->
                sub.toDomain().copy(
                    parentId = folder.parentId,
                    modifiedAt = now,
                    revision = sub.revision + 1,
                    syncPending = true
                )
            }

        database.withTransaction {
            if (movedFiles.isNotEmpty()) {
                fileDao.upsertAll(movedFiles.map { it.toEntity() })
            }
            if (movedSubfolders.isNotEmpty()) {
                folderDao.upsertAll(movedSubfolders.map { it.toEntity() })
            }
            folderDao.deleteById(folder.id)
        }

        movedFiles.forEach { syncRepository.syncFileNowOrQueue(it) }
        movedSubfolders.forEach { syncRepository.syncFolderNowOrQueue(it) }
        syncRepository.deleteFolderMetadataNowOrQueue(folder.id)
        syncRepository.recordActivity("FOLDER_DELETED", folder.name, folder.id)
    }

    /**
     * Deletes a folder and its entire nested subtree strictly bottom-up (deepest child files/folders first),
     * permanently deleting Telegram Saved Messages files + Firebase metadata + Room index + local caches.
     */
    fun deleteFolderRecursively(
        folder: CloudFolder,
        deleteFromTelegram: Boolean = true
    ): Flow<FolderDeleteProgress> = flow {
        val subtreePostOrder = getFolderSubtreePostOrder(folder.id)
        val orderedFolders = if (subtreePostOrder.isEmpty()) listOf(folder) else subtreePostOrder
        val folderIds = orderedFolders.map { it.id }.toSet()
        val depthOrderIndex = orderedFolders.withIndex().associate { it.value.id to it.index }

        val allFiles = (fileDao.getAllNonDeletedFilesOnce() + fileDao.getRecycleBinFilesOnce())
            .distinctBy { it.uuid }
            .map { it.toDomain() }
            .filter { it.folderId in folderIds }
            .sortedBy { depthOrderIndex[it.folderId] ?: Int.MAX_VALUE }

        val totalItems = (allFiles.size + orderedFolders.size).coerceAtLeast(1)
        var processed = 0

        emit(
            FolderDeleteProgress(
                folderId = folder.id,
                folderName = folder.name,
                processedItems = 0,
                totalItems = totalItems,
                currentItemName = allFiles.firstOrNull()?.displayName ?: orderedFolders.first().name
            )
        )

        for (file in allFiles) {
            emit(
                FolderDeleteProgress(
                    folderId = folder.id,
                    folderName = folder.name,
                    processedItems = processed,
                    totalItems = totalItems,
                    currentItemName = file.displayName
                )
            )
            val result = deleteCloudFilePermanently(file, deleteFromTelegram = deleteFromTelegram)
            if (result.isFailure) {
                emit(
                    FolderDeleteProgress(
                        folderId = folder.id,
                        folderName = folder.name,
                        processedItems = processed,
                        totalItems = totalItems,
                        currentItemName = file.displayName,
                        isCompleted = true,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to delete ${file.displayName}"
                    )
                )
                return@flow
            }
            processed++
        }

        for (targetFolder in orderedFolders) {
            emit(
                FolderDeleteProgress(
                    folderId = folder.id,
                    folderName = folder.name,
                    processedItems = processed,
                    totalItems = totalItems,
                    currentItemName = targetFolder.name
                )
            )
            if (deleteFromTelegram && targetFolder.telegramChatId != 0L) {
                runCatching { tdLibClientManager.deleteEmptyFolderChat(targetFolder.telegramChatId) }
            }
            folderDao.deleteById(targetFolder.id)
            syncRepository.deleteFolderMetadataNowOrQueue(targetFolder.id)
            syncRepository.recordActivity("FOLDER_DELETED", targetFolder.name, targetFolder.id)
            processed++
        }

        emit(
            FolderDeleteProgress(
                folderId = folder.id,
                folderName = folder.name,
                processedItems = totalItems,
                totalItems = totalItems,
                currentItemName = folder.name,
                isCompleted = true
            )
        )
    }.flowOn(Dispatchers.IO)

    suspend fun renameFile(file: CloudFile, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val updated = file.copy(
            displayName = clean,
            modifiedAt = System.currentTimeMillis(),
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity("FILE_RENAMED", clean, file.uuid)
    }

    suspend fun moveFile(file: CloudFile, targetFolderId: String) {
        val updated = file.copy(
            folderId = targetFolderId,
            modifiedAt = System.currentTimeMillis(),
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity("FILE_MOVED", file.displayName, file.uuid)
    }

    suspend fun duplicateMetadataCopy(file: CloudFile, targetFolderId: String) {
        val now = System.currentTimeMillis()
        val copy = file.copy(
            uuid = UUID.randomUUID().toString(),
            displayName = "Copy of ${file.displayName}",
            folderId = targetFolderId,
            uploadedAt = now,
            modifiedAt = now,
            uploadedDeviceId = preferencesDataStore.getOrCreateDeviceId(),
            revision = 1L,
            syncPending = true
        )
        fileDao.upsert(copy.toEntity())
        syncRepository.syncFileNowOrQueue(copy)
        syncRepository.recordActivity("METADATA_COPIED", copy.displayName, copy.uuid)
    }

    suspend fun toggleFavorite(file: CloudFile) {
        val updated = file.copy(
            isFavorite = !file.isFavorite,
            modifiedAt = System.currentTimeMillis(),
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
    }

    suspend fun toggleHidden(file: CloudFile) {
        setHidden(file, !file.isHidden)
    }

    suspend fun setHidden(file: CloudFile, hidden: Boolean) {
        val updated = file.copy(
            isHidden = hidden,
            modifiedAt = System.currentTimeMillis(),
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity(
            if (updated.isHidden) "FILE_HIDDEN" else "FILE_UNHIDDEN",
            file.displayName,
            file.uuid
        )
    }

    suspend fun moveToRecycleBin(file: CloudFile) {
        val now = System.currentTimeMillis()
        val updated = file.copy(
            isDeleted = true,
            deletedAt = now,
            modifiedAt = now,
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity("MOVED_TO_BIN", file.displayName, file.uuid)
    }

    suspend fun batchMoveToRecycleBin(files: List<CloudFile>) {
        if (files.isEmpty()) return
        val now = System.currentTimeMillis()
        val updatedList = files.map { file ->
            file.copy(
                isDeleted = true,
                deletedAt = now,
                modifiedAt = now,
                revision = file.revision + 1,
                syncPending = true
            )
        }
        database.withTransaction {
            fileDao.upsertAll(updatedList.map { it.toEntity() })
        }
        updatedList.forEach { syncRepository.syncFileNowOrQueue(it) }
        syncRepository.recordActivity("MOVED_TO_BIN", "${files.size} files", files.first().uuid)
    }

    suspend fun restoreFromRecycleBin(file: CloudFile) {
        val now = System.currentTimeMillis()
        val updated = file.copy(
            isDeleted = false,
            deletedAt = null,
            modifiedAt = now,
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity("RESTORED", file.displayName, file.uuid)
    }

    suspend fun batchRestoreFromRecycleBin(files: List<CloudFile>) {
        if (files.isEmpty()) return
        val now = System.currentTimeMillis()
        val updatedList = files.map { file ->
            file.copy(
                isDeleted = false,
                deletedAt = null,
                modifiedAt = now,
                revision = file.revision + 1,
                syncPending = true
            )
        }
        database.withTransaction {
            fileDao.upsertAll(updatedList.map { it.toEntity() })
        }
        updatedList.forEach { syncRepository.syncFileNowOrQueue(it) }
        syncRepository.recordActivity("RESTORED", "${files.size} files", files.first().uuid)
    }

    /**
     * Permanently deletes NexaCloud metadata without destroying the original Telegram Saved Messages file.
     */
    suspend fun deleteMetadataPermanently(file: CloudFile) {
        fileVersionDao.deleteAllForFile(file.uuid)
        fileDao.deleteByUuid(file.uuid)
        syncRepository.deleteFileMetadataNowOrQueue(
            uuid = file.uuid,
            telegramChatId = file.telegramChatId,
            telegramMessageId = file.telegramMessageId
        )
        syncRepository.recordActivity("METADATA_REMOVED", file.displayName, file.uuid)
    }

    /**
     * Core Telegram message deletion logic within the File Management system:
     * 1. Validates that the message belongs to a verified NexaCloud-mapped file before triggering TDLib.
     * 2. Triggers the Telegram TDLib delete function.
     * 3. Verifies deletion success with Telegram before updating Firebase metadata and Recycle Bin status.
     */
    suspend fun deleteCloudFileWithTelegramVerification(
        file: CloudFile,
        deleteFromTelegram: Boolean = true,
        moveToRecycleBin: Boolean = false
    ): Result<Unit> {
        if (deleteFromTelegram && (file.telegramChatId != 0L || file.telegramMessageId != 0L)) {
            // Step 1: Validate message belongs to a NexaCloud-mapped file
            if (!file.isNexaCloudMapped()) {
                return Result.failure(
                    IllegalStateException("Security validation failed: File '${file.displayName}' does not belong to a verified NexaCloud-mapped Telegram message. Telegram deletion was refused.")
                )
            }
            // Step 2 & 3: Trigger Telegram TDLib delete function and verify success
            val tgResult = tdLibClientManager.deleteTelegramMessage(file.telegramChatId, file.telegramMessageId)
            if (tgResult.isFailure) {
                return Result.failure(
                    tgResult.exceptionOrNull() ?: IllegalStateException("Telegram message deletion failed for ${file.displayName}")
                )
            }
        }

        // Clean local offline & vault caches
        file.localCachedPath?.let { path -> runCatching { java.io.File(path).delete() } }
        file.vaultEncryptedPath?.let { path -> runCatching { java.io.File(path).delete() } }

        return if (moveToRecycleBin) {
            // Update Recycle Bin status locally and sync to Firebase metadata
            val now = System.currentTimeMillis()
            val updated = file.copy(
                isDeleted = true,
                deletedAt = now,
                modifiedAt = now,
                revision = file.revision + 1,
                syncPending = true
            )
            fileDao.upsert(updated.toEntity())
            syncRepository.syncFileNowOrQueue(updated)
            syncRepository.recordActivity("MOVED_TO_BIN", file.displayName, file.uuid)
            Result.success(Unit)
        } else {
            // Permanent deletion: clean local versions, remove from Room Recycle Bin index, and wipe Firebase metadata
            fileVersionDao.deleteAllForFile(file.uuid)
            fileDao.deleteByUuid(file.uuid)
            syncRepository.deleteFileMetadataNowOrQueue(
                uuid = file.uuid,
                telegramChatId = file.telegramChatId,
                telegramMessageId = file.telegramMessageId
            )
            syncRepository.recordActivity("PERMANENTLY_DELETED", file.displayName, file.uuid)
            Result.success(Unit)
        }
    }

    /**
     * Permanently deletes a cloud file from its exact mapped Telegram chat + message (only for NexaCloud-uploaded
     * and mapped files), then cleans local offline/vault/thumbnail caches, Room index, and Firebase RTDB.
     */
    suspend fun deleteCloudFilePermanently(
        file: CloudFile,
        deleteFromTelegram: Boolean = true
    ): Result<Unit> {
        return deleteCloudFileWithTelegramVerification(
            file = file,
            deleteFromTelegram = deleteFromTelegram,
            moveToRecycleBin = false
        )
    }

    suspend fun saveConfirmedTelegramFileLocally(file: CloudFile) {
        fileDao.upsert(file.copy(syncPending = true).toEntity())
    }

    suspend fun syncUploadedFileMetadata(file: CloudFile, destinationLabel: String = "Saved Messages"): Result<Unit> {
        return runCatching {
            fileDao.upsert(file.copy(syncPending = true).toEntity())
            syncRepository.syncFileNowOrQueue(file)
            syncRepository.recordActivity("UPLOADED", file.displayName, file.uuid, destinationLabel)
        }
    }

    suspend fun registerUploadedFile(file: CloudFile, destinationLabel: String = "Saved Messages") {
        fileDao.upsert(file.copy(syncPending = true).toEntity())
        syncRepository.syncFileNowOrQueue(file)
        syncRepository.recordActivity("UPLOADED", file.displayName, file.uuid, destinationLabel)
    }

    suspend fun updateLocalCachedPath(fileUuid: String, path: String?) {
        val existing = fileDao.getFileByUuid(fileUuid) ?: return
        fileDao.upsert(existing.copy(localCachedPath = path))
    }

    suspend fun deleteLocalOfflineCopy(file: CloudFile) {
        file.localCachedPath?.let { path ->
            runCatching { java.io.File(path).delete() }
        }
        updateLocalCachedPath(file.uuid, null)
    }

    suspend fun cleanAllOfflineCloudCopies(downloadsDir: java.io.File? = null): Int {
        var cleared = 0
        val allFiles = fileDao.getAllNonDeletedFilesOnce() + fileDao.getRecycleBinFilesOnce()
        val updatedEntities = mutableListOf<com.hmashik.nexacloud.data.local.FileEntity>()
        for (entity in allFiles) {
            val path = entity.localCachedPath
            if (!path.isNullOrBlank()) {
                runCatching { java.io.File(path).delete() }
                updatedEntities += entity.copy(localCachedPath = null)
                cleared++
            }
        }
        if (updatedEntities.isNotEmpty()) {
            database.withTransaction {
                fileDao.upsertAll(updatedEntities)
            }
        }
        downloadsDir?.takeIf { it.exists() }?.listFiles()?.forEach { child ->
            runCatching {
                if (child.deleteRecursively()) cleared++
            }
        }
        return cleared
    }

    suspend fun findOrCreateSubfolder(
        name: String,
        parentId: String,
        colorHex: String = "#3B82F6"
    ): CloudFolder = folderMutex.withLock {
        val clean = tdLibClientManager.cleanFolderDisplayName(name).ifBlank { "Folder" }
        val existing = folderDao.getAllFoldersOnce()
            .firstOrNull {
                !it.isDeleted &&
                    it.parentId == parentId &&
                    tdLibClientManager.cleanFolderDisplayName(it.name).equals(clean, ignoreCase = true)
            }
        if (existing != null) return@withLock existing.toDomain()
        createFolderLocked(clean, parentId, colorHex)
    }

    suspend fun getNonDeletedFilesOnce(): List<CloudFile> {
        return fileDao.getAllNonDeletedFilesOnce().map { it.toDomain() }
    }

    suspend fun getExistingMessageIds(): Set<Long> {
        return (fileDao.getAllNonDeletedFilesOnce() + fileDao.getRecycleBinFilesOnce())
            .map { it.telegramMessageId }
            .filter { it != 0L }
            .toSet()
    }

    /**
     * Builds a stable "Parent/Child/Leaf" path for a folder so it can be embedded in the
     * Telegram caption and later recreated with its files during sync. Returns "" for the root.
     */
    suspend fun folderPathFor(folderId: String): String {
        if (folderId.isBlank() || folderId == CloudFile.ROOT_FOLDER_ID) return ""
        val byId = folderDao.getAllFoldersOnce().associateBy { it.id }
        val segments = ArrayDeque<String>()
        var cursor = folderId
        var guard = 0
        while (cursor.isNotBlank() && cursor != CloudFile.ROOT_FOLDER_ID && guard < 64) {
            val node = byId[cursor] ?: break
            segments.addFirst(node.name)
            cursor = node.parentId
            guard++
        }
        return segments.joinToString("/")
    }

    /**
     * Resolves (creating when missing) the folder tree described by a "A/B/C" caption path and
     * returns the leaf folder id. A blank path resolves to the root folder.
     */
    suspend fun findOrCreateFolderPath(path: String): String = folderMutex.withLock {
        val segments = path.split('/')
            .map { tdLibClientManager.cleanFolderDisplayName(it) }
            .filter { it.isNotBlank() }
        if (segments.isEmpty()) return@withLock CloudFile.ROOT_FOLDER_ID
        val existing = folderDao.getAllFoldersOnce().filter { !it.isDeleted }.toMutableList()
        var parentId = CloudFile.ROOT_FOLDER_ID
        for (segment in segments) {
            val match = existing.firstOrNull {
                it.parentId == parentId &&
                    tdLibClientManager.cleanFolderDisplayName(it.name).equals(segment, ignoreCase = true)
            }
            if (match != null) {
                parentId = match.id
            } else {
                val created = createFolderLocked(segment, parentId)
                existing.add(created.toEntity())
                parentId = created.id
            }
        }
        parentId
    }

    fun observeActivityTimeline(): Flow<List<ActivityEvent>> =
        activityDao.observeRecentActivity().map { list -> list.map { it.toDomain() } }

    fun observeVersionsForFile(fileUuid: String): Flow<List<FileVersionInfo>> =
        fileVersionDao.observeVersionsForFile(fileUuid).map { list -> list.map { it.toDomain() } }

    suspend fun updateTags(file: CloudFile, tags: List<String>) {
        val cleaned = normalizeTags(tags)
        val updated = file.copy(
            tags = cleaned,
            modifiedAt = System.currentTimeMillis(),
            revision = file.revision + 1,
            syncPending = true
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.syncFileNowOrQueue(updated)
        syncRepository.recordActivity(
            "TAGS_UPDATED",
            file.displayName,
            file.uuid,
            cleaned.joinToString(", ")
        )
    }

    suspend fun recordFileVersion(file: CloudFile): FileVersionInfo {
        val existing = fileVersionDao.getVersionsForFileOnce(file.uuid)
        val nextNum = (existing.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val entity = FileVersionEntity(
            id = "ver_${UUID.randomUUID()}",
            fileUuid = file.uuid,
            versionNumber = nextNum,
            displayName = file.displayName,
            sizeBytes = file.sizeBytes,
            sha256 = file.sha256,
            telegramFileId = file.telegramFileId,
            telegramRemoteFileId = file.telegramRemoteFileId,
            telegramMessageId = file.telegramMessageId,
            createdAt = System.currentTimeMillis()
        )
        fileVersionDao.upsert(entity)
        val allAfter = fileVersionDao.getVersionsForFileOnce(file.uuid)
        val toDelete = idsBeyondVersionRetention(allAfter, MAX_VERSIONS_PER_FILE)
        if (toDelete.isNotEmpty()) {
            fileVersionDao.deleteByIds(toDelete)
        }
        val finalCount = (allAfter.size - toDelete.size).coerceAtLeast(1)
        val updatedFile = file.copy(
            versionCount = finalCount,
            modifiedAt = System.currentTimeMillis()
        )
        fileDao.upsert(updatedFile.toEntity())
        syncRepository.recordActivity(
            "VERSION_SAVED",
            file.displayName,
            file.uuid,
            "v$nextNum"
        )
        return entity.toDomain()
    }

    suspend fun restoreFileVersion(version: FileVersionInfo) {
        val existing = fileDao.getFileByUuid(version.fileUuid)?.toDomain() ?: return
        recordFileVersion(existing)
        val restored = existing.copy(
            displayName = version.displayName,
            sizeBytes = version.sizeBytes,
            sha256 = version.sha256,
            telegramFileId = version.telegramFileId,
            telegramRemoteFileId = version.telegramRemoteFileId,
            telegramMessageId = version.telegramMessageId,
            localCachedPath = null,
            modifiedAt = System.currentTimeMillis(),
            revision = existing.revision + 1,
            syncPending = true
        )
        fileDao.upsert(restored.toEntity())
        syncRepository.syncFileNowOrQueue(restored)
        syncRepository.recordActivity(
            "VERSION_RESTORED",
            restored.displayName,
            restored.uuid,
            "Restored v${version.versionNumber}"
        )
    }

    suspend fun updateVaultEncryption(
        file: CloudFile,
        isEncrypted: Boolean,
        encryptedPath: String?,
        clearPlainCache: Boolean = true
    ) {
        val updated = file.copy(
            isVaultEncrypted = isEncrypted,
            vaultEncryptedPath = encryptedPath,
            localCachedPath = if (clearPlainCache) null else file.localCachedPath,
            modifiedAt = System.currentTimeMillis()
        )
        fileDao.upsert(updated.toEntity())
        syncRepository.recordActivity(
            if (isEncrypted) "VAULT_ENCRYPTED" else "VAULT_DECRYPTED",
            file.displayName,
            file.uuid
        )
    }

    suspend fun performFolderAwareCloudSync(
        limitPerChat: Int = 0,
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): CloudSyncStats = coroutineScope {
        onProgress(5, "Connecting to Telegram Cloud…")
        val manualSyncJob = async { runCatching { syncRepository.triggerManualSync() } }

        if (tdLibClientManager.authorizationState.value !is TdApi.AuthorizationStateReady) {
            manualSyncJob.await()
            onProgress(100, "Sync finished")
            return@coroutineScope CloudSyncStats(
                errors = listOf("Telegram is not connected. Connect Telegram to sync folder groups and files.")
            )
        }

        val errors = mutableListOf<String>()
        val inaccessibleNames = mutableListOf<String>()
        var foldersReconstructed = 0

        onProgress(15, "Scanning Telegram folder groups…")
        // 1. Discover NexaCloud folder groups in parallel directly from Telegram descriptions
        val discoveredGroups = runCatching { tdLibClientManager.discoverNexaCloudFolderGroups() }
            .onFailure { errors += (it.localizedMessage ?: "Failed to scan Telegram folder groups.") }
            .getOrDefault(emptyList())

        onProgress(28, "Mapping cloud folders…")

        val existingFolders = folderDao.getAllFoldersOnce()
            .filter { !it.isDeleted }
            .associateBy { it.id }
            .toMutableMap()
        val foldersToBatchUpsert = mutableListOf<CloudFolder>()
        val now = System.currentTimeMillis()

        // Strip emojis from any previously synced local folder names
        for ((id, entity) in existingFolders.entries.toList()) {
            val clean = tdLibClientManager.cleanFolderDisplayName(entity.name)
            if (clean != entity.name && clean.isNotBlank()) {
                val fixed = entity.copy(name = clean, syncPending = true)
                existingFolders[id] = fixed
                foldersToBatchUpsert += fixed.toDomain()
            }
        }

        for (group in discoveredGroups) {
            if (group.folderId == CloudFile.ROOT_FOLDER_ID) continue
            val cleanGroupName = tdLibClientManager.cleanFolderDisplayName(group.name).ifBlank { "Folder" }
            val local = existingFolders[group.folderId]
            if (local == null) {
                val restored = CloudFolder(
                    id = group.folderId,
                    name = cleanGroupName,
                    parentId = group.parentId.ifBlank { CloudFile.ROOT_FOLDER_ID },
                    colorHex = if (group.accent.startsWith("#")) group.accent else "#3B82F6",
                    iconName = "default",
                    createdAt = now,
                    modifiedAt = now,
                    revision = 1L,
                    isDeleted = false,
                    syncPending = true,
                    telegramChatId = group.chatId
                )
                existingFolders[restored.id] = restored.toEntity()
                foldersToBatchUpsert += restored
                foldersReconstructed++
            } else if ((local.telegramChatId == 0L && group.chatId != 0L) || local.name != cleanGroupName) {
                val linked = local.copy(
                    name = cleanGroupName,
                    telegramChatId = if (local.telegramChatId == 0L) group.chatId else local.telegramChatId,
                    syncPending = true
                )
                existingFolders[linked.id] = linked
                foldersToBatchUpsert += linked.toDomain()
            }
        }

        // Ensure reconstructed nested folders never reference a missing parentId
        val validFolderIds = existingFolders.keys + CloudFile.ROOT_FOLDER_ID
        val recoveryNeeded = existingFolders.values.any { it.parentId !in validFolderIds }
        if (recoveryNeeded) {
            val recoveryFolder = ensureRecoveryFolder()
            existingFolders[recoveryFolder.id] = recoveryFolder.toEntity()
            for (entity in existingFolders.values.toList()) {
                if (entity.parentId !in validFolderIds && entity.id != recoveryFolder.id) {
                    val fixed = entity.copy(parentId = recoveryFolder.id, syncPending = true)
                    existingFolders[fixed.id] = fixed
                    foldersToBatchUpsert += fixed.toDomain()
                }
            }
        }

        if (foldersToBatchUpsert.isNotEmpty()) {
            val distinctFolders = foldersToBatchUpsert.distinctBy { it.id }
            folderDao.upsertAll(distinctFolders.map { it.toEntity() })
            syncRepository.syncFoldersBatchNowOrQueue(distinctFolders)
        }

        // 2. Check folder group accessibility in parallel & assemble chats to scan
        val rootGroupChatId = runCatching {
            discoveredGroups.firstOrNull { it.folderId == CloudFile.ROOT_FOLDER_ID }?.chatId
                ?: tdLibClientManager.getOrCreateRootStorageGroup().getOrNull()
        }.getOrNull() ?: 0L
        val savedMessagesChatId = runCatching { tdLibClientManager.ensureSavedMessagesChatId() }.getOrNull() ?: 0L

        val chatsToScan = LinkedHashSet<Long>()
        if (rootGroupChatId != 0L) chatsToScan += rootGroupChatId
        if (savedMessagesChatId != 0L) chatsToScan += savedMessagesChatId
        val discoveredChatIds = discoveredGroups.mapNotNull { it.chatId.takeIf { id -> id != 0L } }.toSet()
        chatsToScan += discoveredChatIds

        val accessSemaphore = Semaphore(8)
        val folderAccessChecks = existingFolders.values
            .filter { it.telegramChatId != 0L && it.telegramChatId !in discoveredChatIds }
            .map { folderEntity ->
                async {
                    accessSemaphore.withPermit {
                        folderEntity to tdLibClientManager.checkChatAccess(folderEntity.telegramChatId)
                    }
                }
            }
            .awaitAll()
        for ((folderEntity, status) in folderAccessChecks) {
            when (status) {
                ChatAccessStatus.ACCESSIBLE -> chatsToScan += folderEntity.telegramChatId
                ChatAccessStatus.INACCESSIBLE -> inaccessibleNames += folderEntity.name
                ChatAccessStatus.NOT_CONNECTED -> Unit
            }
        }

        val folderByChatId = existingFolders.values
            .filter { it.telegramChatId != 0L }
            .associate { it.telegramChatId to it.id }

        val existingLocalFiles = (fileDao.getAllNonDeletedFilesOnce() + fileDao.getRecycleBinFilesOnce())
            .distinctBy { it.uuid }
        val existingChatMessagePairs = existingLocalFiles
            .filter { it.telegramChatId != 0L && it.telegramMessageId != 0L }
            .map { it.telegramChatId to it.telegramMessageId }
            .toMutableSet()
        val existingFileUuids = existingLocalFiles.map { it.uuid }.toMutableSet()
        val deviceId = preferencesDataStore.getOrCreateDeviceId()

        onProgress(35, "Fetching files across ${chatsToScan.size.coerceAtLeast(1)} chat(s)…")
        // 3. Fetch chat histories in parallel (bounded concurrency)
        val fetchSemaphore = Semaphore(6)
        val completedChats = AtomicInteger(0)
        val totalChats = chatsToScan.size.coerceAtLeast(1)
        val fetchedPerChat = chatsToScan.map { chatId ->
            async {
                fetchSemaphore.withPermit {
                    val result = runCatching {
                        telegramDownloadService.fetchRecentChatFiles(chatId, limitPerChat)
                    }.onFailure { err ->
                        synchronized(errors) {
                            errors += (err.localizedMessage ?: "Failed to read Telegram chat $chatId.")
                        }
                    }.getOrDefault(emptyList())
                    val done = completedChats.incrementAndGet()
                    val pct = 35 + ((done * 55) / totalChats)
                    onProgress(pct.coerceIn(35, 90), "Syncing cloud ($done/$totalChats)…")
                    result
                }
            }
        }.awaitAll()

        onProgress(93, "Updating local index…")

        var newFiles = 0
        var photos = 0
        var videos = 0
        var documents = 0
        var audio = 0
        var other = 0
        var duplicatesSkipped = 0
        var orphanedRecoveryCount = 0
        val newCloudFiles = mutableListOf<CloudFile>()

        for (remoteItems in fetchedPerChat) {
            for (item in remoteItems) {
                val pair = item.chatId to item.messageId
                val duplicateByMessage = pair in existingChatMessagePairs
                val duplicateByUuid = item.fileUuid.isNotBlank() && item.fileUuid in existingFileUuids
                if (duplicateByMessage || duplicateByUuid) {
                    duplicatesSkipped++
                    continue
                }

                val targetFolderId = resolveSyncTargetFolderId(
                    item = item,
                    existingFolders = existingFolders,
                    folderByChatId = folderByChatId,
                    rootGroupChatId = rootGroupChatId,
                    savedMessagesChatId = savedMessagesChatId,
                    onOrphanedToRecovery = { orphanedRecoveryCount++ }
                )

                val resolvedUuid = item.fileUuid.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                val newCloudFile = CloudFile(
                    uuid = resolvedUuid,
                    originalName = item.fileName,
                    displayName = item.fileName,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    sha256 = item.sha256,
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
                newCloudFiles += newCloudFile
                existingChatMessagePairs += pair
                existingFileUuids += resolvedUuid
                newFiles++
                when (newCloudFile.category) {
                    FileCategory.IMAGES -> photos++
                    FileCategory.VIDEOS -> videos++
                    FileCategory.DOCUMENTS -> documents++
                    FileCategory.AUDIO -> audio++
                    else -> other++
                }
            }
        }

        // 4. Bulk commit discovered files to Room + batch Firebase RTDB write
        if (newCloudFiles.isNotEmpty()) {
            database.withTransaction {
                fileDao.upsertAll(newCloudFiles.map { it.toEntity() })
            }
            syncRepository.syncFilesBatchNowOrQueue(newCloudFiles)
        }

        manualSyncJob.await()

        val stats = CloudSyncStats(
            foldersSynced = existingFolders.size,
            foldersReconstructed = foldersReconstructed,
            newFilesDiscovered = newFiles,
            photosSynced = photos,
            videosSynced = videos,
            documentsSynced = documents,
            audioSynced = audio,
            otherSynced = other,
            duplicatesSkipped = duplicatesSkipped,
            orphanedPlacedInRecovery = orphanedRecoveryCount,
            inaccessibleFolderNames = inaccessibleNames.distinct(),
            errors = errors.distinct()
        )
        syncRepository.recordActivity(
            "CLOUD_SYNCED",
            "NexaCloud Storage",
            "sync",
            "${stats.foldersSynced} folders • ${stats.newFilesDiscovered} new files"
        )
        onProgress(100, "Cloud sync complete")
        stats
    }

    private suspend fun ensureRecoveryFolder(): CloudFolder {
        val existing = folderDao.getFolderById(RECOVERY_FOLDER_ID)
        if (existing != null && !existing.isDeleted) return existing.toDomain()
        val now = System.currentTimeMillis()
        val recovery = CloudFolder(
            id = RECOVERY_FOLDER_ID,
            name = "Recovered / Unsorted",
            parentId = CloudFile.ROOT_FOLDER_ID,
            colorHex = "#F59E0B",
            iconName = "default",
            createdAt = now,
            modifiedAt = now,
            revision = 1L,
            isDeleted = false,
            syncPending = true
        )
        folderDao.upsert(recovery.toEntity())
        syncRepository.syncFolderNowOrQueue(recovery)
        return recovery
    }

    private suspend fun resolveSyncTargetFolderId(
        item: com.hmashik.nexacloud.telegram.download.DiscoveredSavedMessageFile,
        existingFolders: MutableMap<String, com.hmashik.nexacloud.data.local.FolderEntity>,
        folderByChatId: Map<Long, String>,
        rootGroupChatId: Long,
        savedMessagesChatId: Long,
        onOrphanedToRecovery: () -> Unit
    ): String {
        if (item.folderId == CloudFile.ROOT_FOLDER_ID) return CloudFile.ROOT_FOLDER_ID
        if (item.folderId.isNotBlank() && existingFolders.containsKey(item.folderId)) {
            return item.folderId
        }
        val mappedChatFolder = folderByChatId[item.chatId]
        if (!mappedChatFolder.isNullOrBlank()) {
            return mappedChatFolder
        }
        if (item.folderPath.isNotBlank()) {
            val resolvedPathId = runCatching { findOrCreateFolderPath(item.folderPath) }.getOrNull()
            if (!resolvedPathId.isNullOrBlank()) {
                folderDao.getFolderById(resolvedPathId)?.let { existingFolders[it.id] = it }
                return resolvedPathId
            }
        }
        if (item.folderId.isNotBlank() && item.folderId != CloudFile.ROOT_FOLDER_ID) {
            val recovery = ensureRecoveryFolder()
            existingFolders[recovery.id] = recovery.toEntity()
            onOrphanedToRecovery()
            return recovery.id
        }
        if (item.chatId == rootGroupChatId || item.chatId == savedMessagesChatId) {
            return CloudFile.ROOT_FOLDER_ID
        }
        val recovery = ensureRecoveryFolder()
        existingFolders[recovery.id] = recovery.toEntity()
        onOrphanedToRecovery()
        return recovery.id
    }

    suspend fun reconcileCloudWithSavedMessages(limit: Int = 0): CloudReconciliationReport {
        val syncStats = performFolderAwareCloudSync(limitPerChat = limit)
        val scannedChatIds = buildSet {
            folderDao.getAllFoldersOnce()
                .filter { !it.isDeleted && it.telegramChatId != 0L }
                .forEach { add(it.telegramChatId) }
            runCatching { tdLibClientManager.getOrCreateRootStorageGroup().getOrNull() }
                .getOrNull()?.takeIf { it != 0L }?.let { add(it) }
            runCatching { tdLibClientManager.ensureSavedMessagesChatId() }
                .getOrNull()?.takeIf { it != 0L }?.let { add(it) }
        }
        val remoteFiles = scannedChatIds.flatMap { chatId ->
            runCatching { telegramDownloadService.fetchRecentChatFiles(chatId, limit) }.getOrDefault(emptyList())
        }
        val remoteMessageKeys = remoteFiles.map { it.chatId to it.messageId }.toSet()
        val localFiles = fileDao.getAllNonDeletedFilesOnce().map { it.toDomain() }
        val orphaned = localFiles.filter {
            it.telegramChatId != 0L && it.telegramMessageId != 0L && (it.telegramChatId to it.telegramMessageId) !in remoteMessageKeys
        }
        return CloudReconciliationReport(
            checkedTelegramCount = remoteFiles.size,
            matchedCount = localFiles.size - orphaned.size,
            restoredCount = syncStats.newFilesDiscovered,
            orphanedLocalFiles = orphaned
        )
    }

    suspend fun exportMetadataJson(): String {
        val folders = folderDao.getAllFoldersOnce().map {
            BackupFolderRecord(
                id = it.id,
                name = it.name,
                parentId = it.parentId,
                colorHex = it.colorHex,
                iconName = it.iconName,
                createdAt = it.createdAt,
                modifiedAt = it.modifiedAt
            )
        }
        val files = fileDao.getAllNonDeletedFilesOnce().map {
            val d = it.toDomain()
            BackupFileRecord(
                uuid = d.uuid,
                originalName = d.originalName,
                displayName = d.displayName,
                mimeType = d.mimeType,
                sizeBytes = d.sizeBytes,
                sha256 = d.sha256,
                folderId = d.folderId,
                telegramChatId = d.telegramChatId,
                telegramMessageId = d.telegramMessageId,
                telegramFileId = d.telegramFileId,
                telegramRemoteFileId = d.telegramRemoteFileId,
                uploadedAt = d.uploadedAt,
                modifiedAt = d.modifiedAt,
                isFavorite = d.isFavorite,
                isHidden = d.isHidden,
                tags = d.tags
            )
        }
        val rules = automationRuleDao.getEnabledRulesOnce().map {
            BackupRuleRecord(
                id = it.id,
                name = it.name,
                ruleType = it.ruleType,
                sourceUri = it.sourceUri,
                targetFolderId = it.targetFolderId,
                wifiOnly = it.wifiOnly,
                enabled = it.enabled
            )
        }
        val snapshot = NexaMetadataBackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            folders = folders,
            files = files,
            automationRules = rules
        )
        return json.encodeToString(snapshot)
    }

    suspend fun importMetadataJson(rawJson: String): Int {
        val snapshot = json.decodeFromString<NexaMetadataBackupSnapshot>(rawJson)
        val deviceId = preferencesDataStore.getOrCreateDeviceId()
        val foldersToInsert = mutableListOf<com.hmashik.nexacloud.data.local.FolderEntity>()
        val filesToInsert = mutableListOf<com.hmashik.nexacloud.data.local.FileEntity>()
        for (f in snapshot.folders) {
            if (folderDao.getFolderById(f.id) == null) {
                foldersToInsert += CloudFolder(
                    id = f.id,
                    name = f.name,
                    parentId = f.parentId,
                    colorHex = f.colorHex,
                    iconName = f.iconName,
                    createdAt = f.createdAt,
                    modifiedAt = f.modifiedAt,
                    syncPending = true
                ).toEntity()
            }
        }
        for (rec in snapshot.files) {
            if (fileDao.getFileByUuid(rec.uuid) == null) {
                filesToInsert += CloudFile(
                    uuid = rec.uuid,
                    originalName = rec.originalName,
                    displayName = rec.displayName,
                    mimeType = rec.mimeType,
                    sizeBytes = rec.sizeBytes,
                    sha256 = rec.sha256,
                    folderId = rec.folderId,
                    telegramChatId = rec.telegramChatId,
                    telegramMessageId = rec.telegramMessageId,
                    telegramFileId = rec.telegramFileId,
                    telegramRemoteFileId = rec.telegramRemoteFileId,
                    uploadedAt = rec.uploadedAt,
                    modifiedAt = rec.modifiedAt,
                    uploadedDeviceId = deviceId,
                    isFavorite = rec.isFavorite,
                    isHidden = rec.isHidden,
                    tags = rec.tags,
                    syncPending = true
                ).toEntity()
            }
        }
        database.withTransaction {
            if (foldersToInsert.isNotEmpty()) folderDao.upsertAll(foldersToInsert)
            if (filesToInsert.isNotEmpty()) fileDao.upsertAll(filesToInsert)
            for (r in snapshot.automationRules) {
                automationRuleDao.upsert(
                    AutomationRuleEntity(
                        id = r.id,
                        name = r.name,
                        ruleType = r.ruleType,
                        sourceUri = r.sourceUri,
                        targetFolderId = r.targetFolderId,
                        wifiOnly = r.wifiOnly,
                        enabled = r.enabled,
                        lastRunAt = 0L
                    )
                )
            }
        }
        val imported = foldersToInsert.size + filesToInsert.size
        syncRepository.recordActivity("BACKUP_IMPORTED", "Metadata JSON", "backup", "$imported item(s) restored")
        return imported
    }

    companion object {
        const val MAX_VERSIONS_PER_FILE = 5
        const val RECOVERY_FOLDER_ID = "fld_recovered_unsorted"

        fun normalizeTags(tags: List<String>): List<String> =
            tags.map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .take(10)

        fun idsBeyondVersionRetention(
            versions: List<FileVersionEntity>,
            keepCount: Int = MAX_VERSIONS_PER_FILE
        ): List<String> =
            versions.sortedByDescending { it.versionNumber }
                .drop(keepCount)
                .map { it.id }
    }
}
