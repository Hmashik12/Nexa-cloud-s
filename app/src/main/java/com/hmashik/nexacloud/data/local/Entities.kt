package com.hmashik.nexacloud.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.AutomationRule
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DeviceInfo
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileVersionInfo
import com.hmashik.nexacloud.domain.model.LinkedChatInfo
import com.hmashik.nexacloud.domain.model.LoginActivityItem
import com.hmashik.nexacloud.domain.model.TelegramAccountInfo
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask

@Entity(
    tableName = "files",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["sha256"]),
        Index(value = ["isDeleted", "isHidden"])
    ]
)
data class FileEntity(
    @PrimaryKey val uuid: String,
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

fun FileEntity.toDomain(): CloudFile = CloudFile(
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
    tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    versionCount = versionCount,
    isVaultEncrypted = isVaultEncrypted,
    vaultEncryptedPath = vaultEncryptedPath,
    uploadStatus = uploadStatus
)

fun CloudFile.toEntity(): FileEntity = FileEntity(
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
    tagsCsv = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(","),
    versionCount = versionCount,
    isVaultEncrypted = isVaultEncrypted,
    vaultEncryptedPath = vaultEncryptedPath,
    uploadStatus = uploadStatus
)

@Entity(
    tableName = "folders",
    indices = [Index(value = ["parentId"])]
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String,
    val colorHex: String = "#3B82F6",
    val iconName: String = "default",
    val createdAt: Long,
    val modifiedAt: Long,
    val revision: Long,
    val isDeleted: Boolean,
    val syncPending: Boolean,
    val telegramChatId: Long = 0L
)

fun FolderEntity.toDomain(): CloudFolder = CloudFolder(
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

fun CloudFolder.toEntity(): FolderEntity = FolderEntity(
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

@Entity(tableName = "upload_tasks")
data class UploadTaskEntity(
    @PrimaryKey val id: String,
    val fileUuid: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val bytesPerSecond: Long,
    val status: String,
    val folderId: String,
    val sourceUri: String,
    val localTempPath: String,
    val sha256: String,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val telegramChatId: Long,
    val telegramMessageId: Long,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val uploadStage: String = com.hmashik.nexacloud.domain.model.UploadStage.QUEUED.name,
    val failedStage: String? = null,
    val uploadRequestId: String = "",
    val tdlibErrorCode: Int? = null,
    val tdlibErrorMessage: String? = null,
    val messageSubmissionStarted: Boolean = false,
    val telegramMessageReturned: Boolean = false,
    val metadataSyncSucceeded: Boolean = false
)

fun UploadTaskEntity.toDomain(): UploadTask {
    val parsedStatus = TransferStatus.valueOf(status)
    return UploadTask(
        id = id,
        fileUuid = fileUuid,
        fileName = fileName,
        mimeType = mimeType,
        totalBytes = totalBytes,
        uploadedBytes = uploadedBytes,
        bytesPerSecond = bytesPerSecond,
        status = parsedStatus,
        folderId = folderId,
        sourceUri = sourceUri,
        localTempPath = localTempPath,
        sha256 = sha256,
        telegramFileId = telegramFileId,
        telegramRemoteFileId = telegramRemoteFileId,
        telegramChatId = telegramChatId,
        telegramMessageId = telegramMessageId,
        errorMessage = errorMessage,
        createdAt = createdAt,
        updatedAt = updatedAt,
        uploadStage = com.hmashik.nexacloud.domain.model.UploadStage.fromStored(uploadStage, parsedStatus),
        failedStage = com.hmashik.nexacloud.domain.model.UploadStage.fromStoredOrNull(failedStage),
        uploadRequestId = uploadRequestId,
        tdlibErrorCode = tdlibErrorCode,
        tdlibErrorMessage = tdlibErrorMessage,
        messageSubmissionStarted = messageSubmissionStarted,
        telegramMessageReturned = telegramMessageReturned || (telegramChatId != 0L && telegramMessageId != 0L),
        metadataSyncSucceeded = metadataSyncSucceeded
    )
}

fun UploadTask.toEntity(): UploadTaskEntity = UploadTaskEntity(
    id = id,
    fileUuid = fileUuid,
    fileName = fileName,
    mimeType = mimeType,
    totalBytes = totalBytes,
    uploadedBytes = uploadedBytes,
    bytesPerSecond = bytesPerSecond,
    status = status.name,
    folderId = folderId,
    sourceUri = sourceUri,
    localTempPath = localTempPath,
    sha256 = sha256,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    errorMessage = errorMessage,
    createdAt = createdAt,
    updatedAt = updatedAt,
    uploadStage = uploadStage.name,
    failedStage = failedStage?.name,
    uploadRequestId = uploadRequestId,
    tdlibErrorCode = tdlibErrorCode,
    tdlibErrorMessage = tdlibErrorMessage,
    messageSubmissionStarted = messageSubmissionStarted,
    telegramMessageReturned = telegramMessageReturned,
    metadataSyncSucceeded = metadataSyncSucceeded
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val fileUuid: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val bytesPerSecond: Long,
    val status: String,
    val telegramChatId: Long,
    val telegramMessageId: Long,
    val telegramFileId: Int,
    val telegramRemoteFileId: String,
    val destinationUri: String?,
    val savedLocalPath: String?,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long
)

fun DownloadTaskEntity.toDomain(): DownloadTask = DownloadTask(
    id = id,
    fileUuid = fileUuid,
    fileName = fileName,
    mimeType = mimeType,
    totalBytes = totalBytes,
    downloadedBytes = downloadedBytes,
    bytesPerSecond = bytesPerSecond,
    status = TransferStatus.valueOf(status),
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    destinationUri = destinationUri,
    savedLocalPath = savedLocalPath,
    errorMessage = errorMessage,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun DownloadTask.toEntity(): DownloadTaskEntity = DownloadTaskEntity(
    id = id,
    fileUuid = fileUuid,
    fileName = fileName,
    mimeType = mimeType,
    totalBytes = totalBytes,
    downloadedBytes = downloadedBytes,
    bytesPerSecond = bytesPerSecond,
    status = status.name,
    telegramChatId = telegramChatId,
    telegramMessageId = telegramMessageId,
    telegramFileId = telegramFileId,
    telegramRemoteFileId = telegramRemoteFileId,
    destinationUri = destinationUri,
    savedLocalPath = savedLocalPath,
    errorMessage = errorMessage,
    createdAt = createdAt,
    updatedAt = updatedAt
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // "FILE", "FOLDER", "FILE_DELETE", "FOLDER_DELETE", "ACTIVITY", "PREFS"
    val entityId: String,
    val operation: String, // "UPSERT", "DELETE"
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val manufacturer: String,
    val osVersion: String,
    val lastActiveAt: Long,
    val syncStatus: String,
    val isRevoked: Boolean
)

fun DeviceEntity.toDomain(currentDeviceId: String): DeviceInfo = DeviceInfo(
    deviceId = deviceId,
    deviceName = deviceName,
    manufacturer = manufacturer,
    osVersion = osVersion,
    lastActiveAt = lastActiveAt,
    syncStatus = syncStatus,
    isRevoked = isRevoked,
    isCurrentDevice = deviceId == currentDeviceId
)

@Entity(tableName = "activity_history")
data class ActivityEntity(
    @PrimaryKey val id: String,
    val actionType: String,
    val targetName: String,
    val targetId: String,
    val deviceName: String,
    val timestamp: Long,
    val details: String
)

fun ActivityEntity.toDomain(): ActivityEvent = ActivityEvent(
    id = id,
    actionType = actionType,
    targetName = targetName,
    targetId = targetId,
    deviceName = deviceName,
    timestamp = timestamp,
    details = details
)

@Entity(
    tableName = "file_versions",
    indices = [Index(value = ["fileUuid"])]
)
data class FileVersionEntity(
    @PrimaryKey val id: String,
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

fun FileVersionEntity.toDomain(): FileVersionInfo = FileVersionInfo(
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

@Entity(tableName = "telegram_accounts")
data class TelegramAccountEntity(
    @PrimaryKey val accountId: Long,
    val phoneNumber: String,
    val fullName: String,
    val username: String?,
    val dbDirectoryName: String,
    val isActive: Boolean,
    val lastUsedAt: Long
)

fun TelegramAccountEntity.toDomain(): TelegramAccountInfo = TelegramAccountInfo(
    accountId = accountId,
    phoneNumber = phoneNumber,
    fullName = fullName,
    username = username,
    dbDirectoryName = dbDirectoryName,
    isActive = isActive,
    lastUsedAt = lastUsedAt
)

@Entity(tableName = "linked_chats")
data class LinkedChatEntity(
    @PrimaryKey val chatId: Long,
    val title: String,
    val chatType: String,
    val isProtected: Boolean,
    val memberCount: Int,
    val unreadCount: Int,
    val linkedAt: Long
)

fun LinkedChatEntity.toDomain(): LinkedChatInfo = LinkedChatInfo(
    chatId = chatId,
    title = title,
    chatType = chatType,
    isProtected = isProtected,
    memberCount = memberCount,
    unreadCount = unreadCount,
    linkedAt = linkedAt
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ruleType: String,
    val sourceUri: String,
    val targetFolderId: String,
    val wifiOnly: Boolean,
    val enabled: Boolean,
    val lastRunAt: Long
)

fun AutomationRuleEntity.toDomain(): AutomationRule = AutomationRule(
    id = id,
    name = name,
    ruleType = ruleType,
    sourceUri = sourceUri,
    targetFolderId = targetFolderId,
    wifiOnly = wifiOnly,
    enabled = enabled,
    lastRunAt = lastRunAt
)

@Entity(tableName = "login_activity")
data class LoginActivityEntity(
    @PrimaryKey val id: String,
    val provider: String,
    val accountLabel: String,
    val deviceName: String,
    val timestamp: Long,
    val status: String,
    val isSuspicious: Boolean
)

fun LoginActivityEntity.toDomain(): LoginActivityItem = LoginActivityItem(
    id = id,
    provider = provider,
    accountLabel = accountLabel,
    deviceName = deviceName,
    timestamp = timestamp,
    status = status,
    isSuspicious = isSuspicious
)

@Entity(tableName = "vault_folders")
data class VaultFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String = VAULT_ROOT_FOLDER_ID,
    val colorHex: String = "#3B82F6",
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val VAULT_ROOT_FOLDER_ID = "vault_root"
    }
}

@Entity(
    tableName = "vault_items",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["categoryName"])
    ]
)
data class VaultItemEntity(
    @PrimaryKey val uuid: String,
    val displayName: String,
    val originalName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val encryptedPath: String,
    val thumbnailPath: String? = null,
    val categoryName: String,
    val folderId: String = VaultFolderEntity.VAULT_ROOT_FOLDER_ID,
    val originalPath: String? = null,
    val sourceType: String = "DEVICE_IMPORT",
    val addedAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis()
)

