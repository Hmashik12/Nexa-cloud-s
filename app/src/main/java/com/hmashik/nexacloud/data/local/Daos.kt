package com.hmashik.nexacloud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FileDao {
    @Query("SELECT * FROM files WHERE isDeleted = 0 AND isHidden = 0 ORDER BY uploadedAt DESC")
    fun observeActiveVisibleFiles(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE folderId = :folderId AND isDeleted = 0 AND isHidden = 0 ORDER BY modifiedAt DESC")
    fun observeFilesInFolder(folderId: String): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE isDeleted = 0 AND isHidden = 1 ORDER BY modifiedAt DESC")
    fun observeHiddenFiles(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE isDeleted = 1 ORDER BY deletedAt DESC")
    fun observeRecycleBinFiles(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE isDeleted = 0 AND isFavorite = 1 AND isHidden = 0 ORDER BY modifiedAt DESC")
    fun observeFavoriteFiles(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE isDeleted = 0 ORDER BY modifiedAt DESC")
    fun observeAllNonDeletedFiles(): Flow<List<FileEntity>>

    @Query(
        """
        SELECT * FROM files 
        WHERE isDeleted = 0 AND isHidden = 0 
          AND (displayName LIKE '%' || :query || '%' 
               OR originalName LIKE '%' || :query || '%' 
               OR mimeType LIKE '%' || :query || '%'
               OR sha256 LIKE '%' || :query || '%')
        ORDER BY modifiedAt DESC
        """
    )
    fun searchFiles(query: String): Flow<List<FileEntity>>

    @Query("SELECT * FROM files WHERE uuid = :uuid LIMIT 1")
    suspend fun getFileByUuid(uuid: String): FileEntity?

    @Query("SELECT * FROM files WHERE sha256 = :sha256 AND isDeleted = 0 LIMIT 1")
    suspend fun findBySha256(sha256: String): FileEntity?

    @Query("SELECT * FROM files WHERE isDeleted = 0")
    suspend fun getAllNonDeletedFilesOnce(): List<FileEntity>

    @Query("SELECT * FROM files WHERE isDeleted = 1")
    suspend fun getRecycleBinFilesOnce(): List<FileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: FileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(files: List<FileEntity>)

    @Query("DELETE FROM files WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM files")
    suspend fun clearAll()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE parentId = :parentId AND isDeleted = 0 ORDER BY name ASC")
    fun observeChildFolders(parentId: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE isDeleted = 0 AND name LIKE '%' || :query || '%' ORDER BY name ASC")
    fun searchFolders(query: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getFolderById(id: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE isDeleted = 0")
    suspend fun getAllFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM folders")
    suspend fun clearAll()
}

@Dao
interface TransferDao {
    @Query(
        """
        SELECT * FROM upload_tasks
        ORDER BY CASE status
            WHEN 'RUNNING' THEN 0
            WHEN 'QUEUED' THEN 1
            WHEN 'WAITING_FOR_NETWORK' THEN 2
            WHEN 'PAUSED' THEN 3
            WHEN 'FAILED' THEN 4
            WHEN 'CANCELLED' THEN 5
            ELSE 6
        END ASC, updatedAt DESC, createdAt DESC
        """
    )
    fun observeUploadTasks(): Flow<List<UploadTaskEntity>>

    @Query("SELECT * FROM upload_tasks WHERE id = :id LIMIT 1")
    suspend fun getUploadTask(id: String): UploadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUploadTask(task: UploadTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUploadTasks(tasks: List<UploadTaskEntity>)

    @Query("UPDATE upload_tasks SET status = 'PAUSED', bytesPerSecond = 0, updatedAt = :now WHERE status IN ('RUNNING', 'QUEUED', 'WAITING_FOR_NETWORK')")
    suspend fun pauseAllActiveUploads(now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE upload_tasks SET status = 'PAUSED', bytesPerSecond = 0, updatedAt = :now WHERE id IN (:ids)")
    suspend fun pauseUploadsByIds(ids: List<String>, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE upload_tasks SET status = :targetStatus, errorMessage = NULL, failedStage = NULL, tdlibErrorCode = NULL, tdlibErrorMessage = NULL, updatedAt = :now WHERE status IN ('PAUSED', 'WAITING_FOR_NETWORK')")
    suspend fun resumeAllPausedUploads(targetStatus: String, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE upload_tasks SET status = :targetStatus, errorMessage = NULL, failedStage = NULL, tdlibErrorCode = NULL, tdlibErrorMessage = NULL, updatedAt = :now WHERE id IN (:ids)")
    suspend fun resumeUploadsByIds(ids: List<String>, targetStatus: String, now: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM upload_tasks WHERE id = :id")
    suspend fun deleteUploadTask(id: String)

    @Query("DELETE FROM upload_tasks WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinishedUploads()

    @Query("DELETE FROM upload_tasks")
    suspend fun clearAllUploads()

    @Query(
        """
        SELECT * FROM download_tasks
        ORDER BY CASE status
            WHEN 'RUNNING' THEN 0
            WHEN 'QUEUED' THEN 1
            WHEN 'WAITING_FOR_NETWORK' THEN 2
            WHEN 'PAUSED' THEN 3
            WHEN 'FAILED' THEN 4
            WHEN 'CANCELLED' THEN 5
            ELSE 6
        END ASC, updatedAt DESC, createdAt DESC
        """
    )
    fun observeDownloadTasks(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getDownloadTask(id: String): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadTask(task: DownloadTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadTasks(tasks: List<DownloadTaskEntity>)

    @Query("UPDATE download_tasks SET status = 'PAUSED', bytesPerSecond = 0, updatedAt = :now WHERE status IN ('RUNNING', 'QUEUED', 'WAITING_FOR_NETWORK')")
    suspend fun pauseAllActiveDownloads(now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE download_tasks SET status = 'PAUSED', bytesPerSecond = 0, updatedAt = :now WHERE id IN (:ids)")
    suspend fun pauseDownloadsByIds(ids: List<String>, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE download_tasks SET status = :targetStatus, errorMessage = NULL, updatedAt = :now WHERE status IN ('PAUSED', 'WAITING_FOR_NETWORK')")
    suspend fun resumeAllPausedDownloads(targetStatus: String, now: Long = System.currentTimeMillis()): Int

    @Query("UPDATE download_tasks SET status = :targetStatus, errorMessage = NULL, updatedAt = :now WHERE id IN (:ids)")
    suspend fun resumeDownloadsByIds(ids: List<String>, targetStatus: String, now: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteDownloadTask(id: String)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinishedDownloads()

    @Query("DELETE FROM download_tasks")
    suspend fun clearAllDownloads()
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue ORDER BY createdAt ASC")
    fun observeQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue ORDER BY createdAt ASC")
    suspend fun getPendingItemsOnce(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun removeById(id: Long)

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 15")
    fun observeHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteQuery(query: String)

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<SearchHistoryEntity>)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastActiveAt DESC")
    fun observeDevices(): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(devices: List<DeviceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: DeviceEntity)

    @Query("DELETE FROM devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)

    @Query("DELETE FROM devices")
    suspend fun clearAll()
}

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity_history ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentActivity(): Flow<List<ActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: ActivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<ActivityEntity>)

    @Query("SELECT * FROM activity_history ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<ActivityEntity>

    @Query("DELETE FROM activity_history")
    suspend fun clearAll()
}

@Dao
interface FileVersionDao {
    @Query("SELECT * FROM file_versions WHERE fileUuid = :fileUuid ORDER BY versionNumber DESC")
    fun observeVersionsForFile(fileUuid: String): Flow<List<FileVersionEntity>>

    @Query("SELECT * FROM file_versions WHERE fileUuid = :fileUuid ORDER BY versionNumber DESC")
    suspend fun getVersionsForFileOnce(fileUuid: String): List<FileVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(version: FileVersionEntity)

    @Query("DELETE FROM file_versions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("SELECT * FROM file_versions")
    suspend fun getAllOnce(): List<FileVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(versions: List<FileVersionEntity>)

    @Query("DELETE FROM file_versions WHERE fileUuid = :fileUuid")
    suspend fun deleteAllForFile(fileUuid: String)

    @Query("DELETE FROM file_versions")
    suspend fun clearAll()
}

@Dao
interface TelegramAccountDao {
    @Query("SELECT * FROM telegram_accounts ORDER BY lastUsedAt DESC")
    fun observeAccounts(): Flow<List<TelegramAccountEntity>>

    @Query("SELECT * FROM telegram_accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveAccount(): TelegramAccountEntity?

    @Query("SELECT * FROM telegram_accounts ORDER BY lastUsedAt DESC")
    suspend fun getAllOnce(): List<TelegramAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: TelegramAccountEntity)

    @Query("UPDATE telegram_accounts SET isActive = CASE WHEN accountId = :accountId THEN 1 ELSE 0 END")
    suspend fun setActiveAccount(accountId: Long)

    @Query("DELETE FROM telegram_accounts WHERE accountId = :accountId")
    suspend fun deleteAccount(accountId: Long)
}

@Dao
interface LinkedChatDao {
    @Query("SELECT * FROM linked_chats ORDER BY linkedAt DESC")
    fun observeLinkedChats(): Flow<List<LinkedChatEntity>>

    @Query("SELECT * FROM linked_chats ORDER BY linkedAt DESC")
    suspend fun getLinkedChatsOnce(): List<LinkedChatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(chat: LinkedChatEntity)

    @Query("DELETE FROM linked_chats WHERE chatId = :chatId")
    suspend fun deleteByChatId(chatId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chats: List<LinkedChatEntity>)

    @Query("DELETE FROM linked_chats")
    suspend fun clearAll()
}

@Dao
interface AutomationRuleDao {
    @Query("SELECT * FROM automation_rules ORDER BY name ASC")
    fun observeRules(): Flow<List<AutomationRuleEntity>>

    @Query("SELECT * FROM automation_rules WHERE enabled = 1")
    suspend fun getEnabledRulesOnce(): List<AutomationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AutomationRuleEntity)

    @Query("SELECT * FROM automation_rules ORDER BY name ASC")
    suspend fun getAllOnce(): List<AutomationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<AutomationRuleEntity>)

    @Query("DELETE FROM automation_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM automation_rules")
    suspend fun clearAll()
}

@Dao
interface LoginActivityDao {
    @Query("SELECT * FROM login_activity ORDER BY timestamp DESC LIMIT 100")
    fun observeLoginActivity(): Flow<List<LoginActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LoginActivityEntity)

    @Query("DELETE FROM login_activity")
    suspend fun clearAll()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY addedAt DESC")
    fun observeAllVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_folders ORDER BY name ASC")
    fun observeAllVaultFolders(): Flow<List<VaultFolderEntity>>

    @Query("SELECT * FROM vault_items")
    suspend fun getAllVaultItemsOnce(): List<VaultItemEntity>

    @Query("SELECT * FROM vault_items WHERE uuid = :uuid LIMIT 1")
    suspend fun getVaultItemByUuid(uuid: String): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: VaultItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<VaultItemEntity>)

    @Query("UPDATE vault_items SET folderId = :folderId, modifiedAt = :now WHERE uuid = :uuid")
    suspend fun moveItemToFolder(uuid: String, folderId: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM vault_items WHERE uuid = :uuid")
    suspend fun deleteItemByUuid(uuid: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: VaultFolderEntity)

    @Query("UPDATE vault_folders SET name = :name, modifiedAt = :now WHERE id = :id")
    suspend fun renameFolder(id: String, name: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE vault_items SET folderId = :targetFolderId, modifiedAt = :now WHERE folderId = :oldFolderId")
    suspend fun reassignItemsFromFolder(
        oldFolderId: String,
        targetFolderId: String = VaultFolderEntity.VAULT_ROOT_FOLDER_ID,
        now: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM vault_folders WHERE id = :id")
    suspend fun deleteFolderById(id: String)

    @Query("DELETE FROM vault_items")
    suspend fun clearAllItems()

    @Query("DELETE FROM vault_folders")
    suspend fun clearAllFolders()
}


