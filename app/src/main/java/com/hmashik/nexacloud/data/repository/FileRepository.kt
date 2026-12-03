package com.hmashik.nexacloud.data.repository

import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.AutomationRuleEntity
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.FileVersionDao
import com.hmashik.nexacloud.data.local.FileVersionEntity
import com.hmashik.nexacloud.data.local.FolderDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.SearchHistoryDao
import com.hmashik.nexacloud.data.local.SearchHistoryEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.CategoryStorageStat
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DuplicateGroup
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.FileVersionInfo
import com.hmashik.nexacloud.domain.model.StorageAnalytics
import com.hmashik.nexacloud.firebase.sync.SyncRepository
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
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

@Singleton
class FileRepository @Inject constructor(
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
    private val json: Json
) {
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
        iconName: String = "default"
    ): CloudFolder {
        val now = System.currentTimeMillis()
        val folder = CloudFolder(
            id = "fld_${UUID.randomUUID()}",
            name = name.trim(),
            parentId = parentId,
            colorHex = colorHex,
            iconName = iconName,
            createdAt = now,
            modifiedAt = now,
            revision = 1L,
            isDeleted = false,
            syncPending = true
        )
        folderDao.upsert(folder.toEntity())
        syncRepository.syncFolderNowOrQueue(folder)
        syncRepository.recordActivity("FOLDER_CREATED", folder.name, folder.id)
        return folder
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
        val childFiles = fileDao.getAllNonDeletedFilesOnce()
            .filter { it.folderId == folder.id }
        for (entity in childFiles) {
            val moved = entity.toDomain().copy(
                folderId = CloudFile.ROOT_FOLDER_ID,
                modifiedAt = System.currentTimeMillis(),
                revision = entity.revision + 1,
                syncPending = true
            )
            fileDao.upsert(moved.toEntity())
            syncRepository.syncFileNowOrQueue(moved)
        }

        val childFolders = folderDao.getAllFoldersOnce()
            .filter { it.parentId == folder.id }
        for (sub in childFolders) {
            val movedSub = sub.toDomain().copy(
                parentId = folder.parentId,
                modifiedAt = System.currentTimeMillis(),
                revision = sub.revision + 1,
                syncPending = true
            )
            folderDao.upsert(movedSub.toEntity())
            syncRepository.syncFolderNowOrQueue(movedSub)
        }

        folderDao.deleteById(folder.id)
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
        for (entity in allFiles) {
            val path = entity.localCachedPath
            if (!path.isNullOrBlank()) {
                runCatching { java.io.File(path).delete() }
                fileDao.upsert(entity.copy(localCachedPath = null))
                cleared++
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
    ): CloudFolder {
        val clean = name.trim().ifBlank { "Folder" }
        val existing = folderDao.getAllFoldersOnce()
            .firstOrNull { !it.isDeleted && it.parentId == parentId && it.name.equals(clean, ignoreCase = true) }
        if (existing != null) return existing.toDomain()
        return createFolder(clean, parentId, colorHex)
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
    suspend fun findOrCreateFolderPath(path: String): String {
        val segments = path.split('/').map { it.trim() }.filter { it.isNotBlank() }
        if (segments.isEmpty()) return CloudFile.ROOT_FOLDER_ID
        val existing = folderDao.getAllFoldersOnce().filter { !it.isDeleted }
        var parentId = CloudFile.ROOT_FOLDER_ID
        for (segment in segments) {
            val match = existing.firstOrNull {
                it.parentId == parentId && it.name.equals(segment, ignoreCase = true)
            }
            parentId = match?.id ?: createFolder(segment, parentId).id
        }
        return parentId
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

    suspend fun reconcileCloudWithSavedMessages(limit: Int = 100): CloudReconciliationReport {
        val remoteFiles = telegramDownloadService.fetchRecentSavedMessagesFiles(limit = limit)
        val localFiles = fileDao.getAllNonDeletedFilesOnce().map { it.toDomain() }
        val localByMessageId = localFiles.filter { it.telegramMessageId != 0L }.associateBy { it.telegramMessageId }
        val remoteMessageIds = remoteFiles.map { it.messageId }.toSet()
        val deviceId = preferencesDataStore.getOrCreateDeviceId()

        var matched = 0
        var restored = 0
        for (remote in remoteFiles) {
            if (remote.messageId in localByMessageId) {
                matched++
            } else {
                // Rebuild the original folder tree from the caption so the file is restored
                // *inside* its folder (with its siblings) instead of loosely at the root.
                val targetFolderId = runCatching { findOrCreateFolderPath(remote.folderPath) }
                    .getOrDefault(CloudFile.ROOT_FOLDER_ID)
                registerUploadedFile(
                    CloudFile(
                        uuid = UUID.randomUUID().toString(),
                        originalName = remote.fileName,
                        displayName = remote.fileName,
                        mimeType = remote.mimeType,
                        sizeBytes = remote.sizeBytes,
                        sha256 = "",
                        folderId = targetFolderId,
                        telegramChatId = remote.chatId,
                        telegramMessageId = remote.messageId,
                        telegramFileId = remote.fileId,
                        telegramRemoteFileId = remote.remoteFileId,
                        uploadedAt = remote.timestampMs,
                        modifiedAt = remote.timestampMs,
                        uploadedDeviceId = deviceId,
                        revision = 1L,
                        syncPending = true
                    )
                )
                restored++
            }
        }
        val orphaned = localFiles.filter { it.telegramMessageId != 0L && it.telegramMessageId !in remoteMessageIds }
        syncRepository.recordActivity(
            "CLOUD_RECONCILED",
            "Saved Messages",
            "reconcile",
            "$restored restored • ${orphaned.size} orphaned"
        )
        return CloudReconciliationReport(
            checkedTelegramCount = remoteFiles.size,
            matchedCount = matched,
            restoredCount = restored,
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
        var imported = 0
        for (f in snapshot.folders) {
            val existing = folderDao.getFolderById(f.id)
            if (existing == null) {
                folderDao.upsert(
                    CloudFolder(
                        id = f.id,
                        name = f.name,
                        parentId = f.parentId,
                        colorHex = f.colorHex,
                        iconName = f.iconName,
                        createdAt = f.createdAt,
                        modifiedAt = f.modifiedAt,
                        syncPending = true
                    ).toEntity()
                )
                imported++
            }
        }
        val deviceId = preferencesDataStore.getOrCreateDeviceId()
        for (rec in snapshot.files) {
            val existing = fileDao.getFileByUuid(rec.uuid)
            if (existing == null) {
                fileDao.upsert(
                    CloudFile(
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
                )
                imported++
            }
        }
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
        syncRepository.recordActivity("BACKUP_IMPORTED", "Metadata JSON", "backup", "$imported item(s) restored")
        return imported
    }

    companion object {
        const val MAX_VERSIONS_PER_FILE = 5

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
