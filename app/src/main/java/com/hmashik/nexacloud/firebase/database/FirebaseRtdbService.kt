package com.hmashik.nexacloud.firebase.database

import android.os.Build
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DeviceInfo
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.firebase.auth.FirebaseUserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseRtdbService @Inject constructor(
    private val database: FirebaseDatabase?
) {
    private fun requireUserRoot(uid: String) =
        database?.reference?.child("users")?.child(uid)
            ?: throw IllegalStateException("Firebase Realtime Database is not configured.")

    private fun userRootOrNull(uid: String) = database?.reference?.child("users")?.child(uid)

    suspend fun upsertUserProfile(profile: FirebaseUserProfile) {
        val payload = mapOf(
            "uid" to profile.uid,
            "email" to profile.email,
            "displayName" to profile.displayName,
            "lastLoginAt" to System.currentTimeMillis()
        )
        requireUserRoot(profile.uid).child("profile").updateChildren(payload).await()
    }

    suspend fun upsertFile(uid: String, file: CloudFile) {
        val filePayload = mapOf(
            "uuid" to file.uuid,
            "originalName" to file.originalName,
            "displayName" to file.displayName,
            "mimeType" to file.mimeType,
            "sizeBytes" to file.sizeBytes,
            "sha256" to file.sha256,
            "folderId" to file.folderId,
            "telegramChatId" to file.telegramChatId,
            "telegramMessageId" to file.telegramMessageId,
            "telegramFileId" to file.telegramFileId,
            "telegramRemoteFileId" to file.telegramRemoteFileId,
            "uploadedAt" to file.uploadedAt,
            "modifiedAt" to file.modifiedAt,
            "uploadedDeviceId" to file.uploadedDeviceId,
            "isFavorite" to file.isFavorite,
            "isHidden" to file.isHidden,
            "isDeleted" to file.isDeleted,
            "deletedAt" to file.deletedAt,
            "revision" to file.revision,
            "tags" to file.tags,
            "versionCount" to file.versionCount,
            "isVaultEncrypted" to file.isVaultEncrypted,
            "uploadStatus" to file.uploadStatus
        )
        if (file.isNexaCloudMapped()) {
            val mappingKey = telegramMappingKey(file.telegramChatId, file.telegramMessageId)
            val updates = mapOf<String, Any?>(
                "files/${file.uuid}" to filePayload,
                "telegram_mappings/$mappingKey" to buildTelegramMappingPayload(file)
            )
            requireUserRoot(uid).updateChildren(updates).await()
        } else {
            requireUserRoot(uid).child("files").child(file.uuid).setValue(filePayload).await()
        }
    }

    suspend fun deleteFileMetadata(
        uid: String,
        uuid: String,
        telegramChatId: Long = 0L,
        telegramMessageId: Long = 0L
    ) {
        val root = requireUserRoot(uid)
        var resolvedChatId = telegramChatId
        var resolvedMessageId = telegramMessageId
        if (resolvedChatId == 0L || resolvedMessageId == 0L) {
            val existingSnap = runCatching { root.child("files").child(uuid).get().await() }.getOrNull()
            if (existingSnap != null && existingSnap.exists()) {
                resolvedChatId = existingSnap.child("telegramChatId").getValue(Long::class.java) ?: 0L
                resolvedMessageId = existingSnap.child("telegramMessageId").getValue(Long::class.java) ?: 0L
            }
        }
        val updates = mutableMapOf<String, Any?>(
            "files/$uuid" to null
        )
        if (resolvedChatId != 0L && resolvedMessageId != 0L) {
            updates["telegram_mappings/${telegramMappingKey(resolvedChatId, resolvedMessageId)}"] = null
        }
        root.updateChildren(updates).await()
    }

    suspend fun upsertFolder(uid: String, folder: CloudFolder) {
        val payload = mapOf(
            "id" to folder.id,
            "name" to folder.name,
            "parentId" to folder.parentId,
            "colorHex" to folder.colorHex,
            "iconName" to folder.iconName,
            "createdAt" to folder.createdAt,
            "modifiedAt" to folder.modifiedAt,
            "revision" to folder.revision,
            "isDeleted" to folder.isDeleted,
            "telegramChatId" to folder.telegramChatId
        )
        requireUserRoot(uid).child("folders").child(folder.id).setValue(payload).await()
    }

    suspend fun deleteFolderMetadata(uid: String, folderId: String) {
        requireUserRoot(uid).child("folders").child(folderId).removeValue().await()
    }

    suspend fun registerCurrentDevice(uid: String, deviceId: String, syncStatus: String) {
        val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        val payload = mapOf(
            "deviceId" to deviceId,
            "deviceName" to deviceName,
            "manufacturer" to Build.MANUFACTURER,
            "osVersion" to "Android ${Build.VERSION.RELEASE}",
            "lastActiveAt" to System.currentTimeMillis(),
            "syncStatus" to syncStatus,
            "isRevoked" to false
        )
        requireUserRoot(uid).child("devices").child(deviceId).updateChildren(payload).await()
    }

    suspend fun updateDeviceSyncStatus(uid: String, deviceId: String, syncStatus: String) {
        val payload = mapOf(
            "lastActiveAt" to System.currentTimeMillis(),
            "syncStatus" to syncStatus
        )
        requireUserRoot(uid).child("devices").child(deviceId).updateChildren(payload).await()
    }

    suspend fun revokeDevice(uid: String, deviceId: String) {
        requireUserRoot(uid).child("devices").child(deviceId).child("isRevoked").setValue(true).await()
    }

    suspend fun removeDevice(uid: String, deviceId: String) {
        requireUserRoot(uid).child("devices").child(deviceId).removeValue().await()
    }

    suspend fun pushActivity(uid: String, event: ActivityEvent) {
        val payload = mapOf(
            "id" to event.id,
            "actionType" to event.actionType,
            "targetName" to event.targetName,
            "targetId" to event.targetId,
            "deviceName" to event.deviceName,
            "timestamp" to event.timestamp,
            "details" to event.details
        )
        requireUserRoot(uid).child("activity").child(event.id).setValue(payload).await()
    }

    suspend fun pushPreferences(uid: String, prefs: UserPreferences) {
        val payload = mapOf(
            "defaultViewMode" to prefs.defaultViewMode.name,
            "defaultSortField" to prefs.defaultSortField.name,
            "defaultSortOrder" to prefs.defaultSortOrder.name,
            "autoSyncEnabled" to prefs.autoSyncEnabled,
            "wifiOnlyUploads" to prefs.wifiOnlyUploads,
            "filePreviewEnabled" to prefs.filePreviewEnabled,
            "updatedAt" to System.currentTimeMillis()
        )
        requireUserRoot(uid).child("preferences").setValue(payload).await()
    }

    fun observeFiles(uid: String): Flow<List<CloudFile>> = callbackFlow {
        val ref = userRootOrNull(uid)?.child("files")
        if (ref == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { snap -> snap.toCloudFile() }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeFolders(uid: String): Flow<List<CloudFolder>> = callbackFlow {
        val ref = userRootOrNull(uid)?.child("folders")
        if (ref == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { snap -> snap.toCloudFolder() }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeDevices(uid: String, currentDeviceId: String): Flow<List<DeviceInfo>> = callbackFlow {
        val ref = userRootOrNull(uid)?.child("devices")
        if (ref == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { snap -> snap.toDeviceInfo(currentDeviceId) }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeActivities(uid: String): Flow<List<ActivityEvent>> = callbackFlow {
        val ref = userRootOrNull(uid)?.child("activity")?.orderByChild("timestamp")?.limitToLast(50)
        if (ref == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { snap -> snap.toActivityEvent() }
                    .sortedByDescending { it.timestamp }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observePreferences(uid: String): Flow<UserPreferences?> = callbackFlow {
        val ref = userRootOrNull(uid)?.child("preferences")
        if (ref == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(null)
                    return
                }
                val prefs = UserPreferences(
                    defaultViewMode = snapshot.child("defaultViewMode").getValue(String::class.java)
                        ?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() } ?: ViewMode.LIST,
                    defaultSortField = snapshot.child("defaultSortField").getValue(String::class.java)
                        ?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.DATE,
                    defaultSortOrder = snapshot.child("defaultSortOrder").getValue(String::class.java)
                        ?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DESCENDING,
                    autoSyncEnabled = snapshot.child("autoSyncEnabled").getValue(Boolean::class.java) ?: true,
                    wifiOnlyUploads = snapshot.child("wifiOnlyUploads").getValue(Boolean::class.java) ?: false,
                    filePreviewEnabled = snapshot.child("filePreviewEnabled").getValue(Boolean::class.java) ?: true
                )
                trySend(prefs)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    private fun DataSnapshot.toCloudFile(): CloudFile? {
        val uuid = child("uuid").getValue(String::class.java) ?: key ?: return null
        val displayName = child("displayName").getValue(String::class.java) ?: return null
        return CloudFile(
            uuid = uuid,
            originalName = child("originalName").getValue(String::class.java) ?: displayName,
            displayName = displayName,
            mimeType = child("mimeType").getValue(String::class.java) ?: "application/octet-stream",
            sizeBytes = child("sizeBytes").getValue(Long::class.java) ?: 0L,
            sha256 = child("sha256").getValue(String::class.java).orEmpty(),
            folderId = child("folderId").getValue(String::class.java) ?: CloudFile.ROOT_FOLDER_ID,
            telegramChatId = child("telegramChatId").getValue(Long::class.java) ?: 0L,
            telegramMessageId = child("telegramMessageId").getValue(Long::class.java) ?: 0L,
            telegramFileId = (child("telegramFileId").getValue(Long::class.java) ?: 0L).toInt(),
            telegramRemoteFileId = child("telegramRemoteFileId").getValue(String::class.java).orEmpty(),
            uploadedAt = child("uploadedAt").getValue(Long::class.java) ?: 0L,
            modifiedAt = child("modifiedAt").getValue(Long::class.java) ?: 0L,
            uploadedDeviceId = child("uploadedDeviceId").getValue(String::class.java).orEmpty(),
            isFavorite = child("isFavorite").getValue(Boolean::class.java) ?: false,
            isHidden = child("isHidden").getValue(Boolean::class.java) ?: false,
            isDeleted = child("isDeleted").getValue(Boolean::class.java) ?: false,
            deletedAt = child("deletedAt").getValue(Long::class.java),
            revision = child("revision").getValue(Long::class.java) ?: 1L,
            syncPending = false,
            tags = child("tags").children.mapNotNull { it.getValue(String::class.java)?.trim() }.filter { it.isNotEmpty() },
            versionCount = (child("versionCount").getValue(Long::class.java) ?: 1L).toInt().coerceAtLeast(1),
            isVaultEncrypted = child("isVaultEncrypted").getValue(Boolean::class.java) ?: false,
            uploadStatus = child("uploadStatus").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: "UPLOADED"
        )
    }

    private fun DataSnapshot.toCloudFolder(): CloudFolder? {
        val id = child("id").getValue(String::class.java) ?: key ?: return null
        val name = child("name").getValue(String::class.java) ?: return null
        return CloudFolder(
            id = id,
            name = name,
            parentId = child("parentId").getValue(String::class.java) ?: CloudFile.ROOT_FOLDER_ID,
            colorHex = child("colorHex").getValue(String::class.java) ?: "#3B82F6",
            iconName = child("iconName").getValue(String::class.java) ?: "default",
            createdAt = child("createdAt").getValue(Long::class.java) ?: 0L,
            modifiedAt = child("modifiedAt").getValue(Long::class.java) ?: 0L,
            revision = child("revision").getValue(Long::class.java) ?: 1L,
            isDeleted = child("isDeleted").getValue(Boolean::class.java) ?: false,
            syncPending = false,
            telegramChatId = child("telegramChatId").getValue(Long::class.java) ?: 0L
        )
    }

    private fun DataSnapshot.toDeviceInfo(currentDeviceId: String): DeviceInfo? {
        val id = child("deviceId").getValue(String::class.java) ?: key ?: return null
        return DeviceInfo(
            deviceId = id,
            deviceName = child("deviceName").getValue(String::class.java) ?: "Android Device",
            manufacturer = child("manufacturer").getValue(String::class.java).orEmpty(),
            osVersion = child("osVersion").getValue(String::class.java).orEmpty(),
            lastActiveAt = child("lastActiveAt").getValue(Long::class.java) ?: 0L,
            syncStatus = child("syncStatus").getValue(String::class.java) ?: "Idle",
            isRevoked = child("isRevoked").getValue(Boolean::class.java) ?: false,
            isCurrentDevice = id == currentDeviceId
        )
    }

    private fun DataSnapshot.toActivityEvent(): ActivityEvent? {
        val id = child("id").getValue(String::class.java) ?: key ?: return null
        return ActivityEvent(
            id = id,
            actionType = child("actionType").getValue(String::class.java) ?: "EVENT",
            targetName = child("targetName").getValue(String::class.java).orEmpty(),
            targetId = child("targetId").getValue(String::class.java).orEmpty(),
            deviceName = child("deviceName").getValue(String::class.java).orEmpty(),
            timestamp = child("timestamp").getValue(Long::class.java) ?: 0L,
            details = child("details").getValue(String::class.java).orEmpty()
        )
    }

    companion object {
        fun telegramMappingKey(chatId: Long, messageId: Long): String = "${chatId}_${messageId}"

        fun buildTelegramMappingPayload(file: CloudFile): Map<String, Any?> = mapOf(
            "fileUuid" to file.uuid,
            "telegramChatId" to file.telegramChatId,
            "telegramMessageId" to file.telegramMessageId,
            "telegramFileId" to file.telegramFileId,
            "telegramRemoteFileId" to file.telegramRemoteFileId,
            "parentFolderId" to file.folderId,
            "originalFileName" to file.originalName,
            "fileSize" to file.sizeBytes,
            "mimeType" to file.mimeType,
            "uploadDate" to file.uploadedAt,
            "uploadStatus" to file.uploadStatus,
            "isDeleted" to file.isDeleted,
            "deletedAt" to file.deletedAt
        )
    }
}
