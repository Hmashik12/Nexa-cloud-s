package com.hmashik.nexacloud.firebase.sync

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.ActivityEntity
import com.hmashik.nexacloud.data.local.DeviceDao
import com.hmashik.nexacloud.data.local.DeviceEntity
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.FolderDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.SyncQueueDao
import com.hmashik.nexacloud.data.local.SyncQueueEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.SyncState
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthManager
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthUiState
import com.hmashik.nexacloud.firebase.database.FirebaseRtdbService
import com.hmashik.nexacloud.workers.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SyncFilePayload(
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
    val tags: List<String> = emptyList(),
    val versionCount: Int = 1,
    val isVaultEncrypted: Boolean = false,
    val uploadStatus: String = "UPLOADED"
)

@Serializable
private data class SyncFolderPayload(
    val id: String,
    val name: String,
    val parentId: String,
    val colorHex: String = "#3B82F6",
    val iconName: String = "default",
    val createdAt: Long,
    val modifiedAt: Long,
    val revision: Long,
    val isDeleted: Boolean,
    val telegramChatId: Long = 0L
)

@Serializable
private data class SyncActivityPayload(
    val id: String,
    val actionType: String,
    val targetName: String,
    val targetId: String,
    val deviceName: String,
    val timestamp: Long,
    val details: String
)

@Serializable
private data class SyncFileDeletePayload(
    val uuid: String,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L
)

@Singleton
class SyncRepository @Inject constructor(
    private val firebaseAuthManager: FirebaseAuthManager,
    private val rtdbService: FirebaseRtdbService,
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val deviceDao: DeviceDao,
    private val activityDao: ActivityDao,
    private val syncQueueDao: SyncQueueDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val connectivityManager: ConnectivityManager,
    private val workManager: WorkManager,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _isDeviceRevoked = MutableStateFlow(false)
    val isDeviceRevoked: StateFlow<Boolean> = _isDeviceRevoked.asStateFlow()

    private var syncJobs: MutableList<Job> = mutableListOf()
    private var networkCallbackRegistered = false

    fun startObserving() {
        registerConnectivityListener()
        scope.launch {
            firebaseAuthManager.authStateFlow.collectLatest { state ->
                cancelSyncJobs()
                when (state) {
                    is FirebaseAuthUiState.Authenticated -> {
                        val deviceId = preferencesDataStore.getOrCreateDeviceId()
                        runCatching {
                            rtdbService.upsertUserProfile(state.user)
                            rtdbService.registerCurrentDevice(state.user.uid, deviceId, "Online")
                        }.onFailure { err ->
                            _syncError.value = err.localizedMessage
                        }
                        startRealtimeListeners(state.user.uid, deviceId)
                        flushOfflineQueue()
                    }
                    else -> {
                        _syncState.value = SyncState.IDLE
                        _isDeviceRevoked.value = false
                    }
                }
            }
        }
    }

    private fun cancelSyncJobs() {
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()
    }

    private fun startRealtimeListeners(uid: String, currentDeviceId: String) {
        _syncState.value = SyncState.SYNCING

        syncJobs += scope.launch {
            rtdbService.observeFiles(uid)
                .catch { err -> handleSyncFailure(err) }
                .collect { remoteFiles ->
                    reconcileRemoteFiles(remoteFiles)
                    markSynced(uid, currentDeviceId)
                }
        }

        syncJobs += scope.launch {
            rtdbService.observeFolders(uid)
                .catch { err -> handleSyncFailure(err) }
                .collect { remoteFolders ->
                    reconcileRemoteFolders(remoteFolders)
                    markSynced(uid, currentDeviceId)
                }
        }

        syncJobs += scope.launch {
            rtdbService.observeDevices(uid, currentDeviceId)
                .catch { err -> handleSyncFailure(err) }
                .collect { devices ->
                    val current = devices.find { it.deviceId == currentDeviceId }
                    _isDeviceRevoked.value = current?.isRevoked == true
                    deviceDao.clearAll()
                    deviceDao.upsertAll(
                        devices.map {
                            DeviceEntity(
                                deviceId = it.deviceId,
                                deviceName = it.deviceName,
                                manufacturer = it.manufacturer,
                                osVersion = it.osVersion,
                                lastActiveAt = it.lastActiveAt,
                                syncStatus = it.syncStatus,
                                isRevoked = it.isRevoked
                            )
                        }
                    )
                }
        }

        syncJobs += scope.launch {
            rtdbService.observeActivities(uid)
                .catch { err -> handleSyncFailure(err) }
                .collect { events ->
                    activityDao.upsertAll(
                        events.map {
                            ActivityEntity(
                                id = it.id,
                                actionType = it.actionType,
                                targetName = it.targetName,
                                targetId = it.targetId,
                                deviceName = it.deviceName,
                                timestamp = it.timestamp,
                                details = it.details
                            )
                        }
                    )
                }
        }

        syncJobs += scope.launch {
            rtdbService.observePreferences(uid)
                .catch { /* keep local defaults if permission/network issue */ }
                .collect { remotePrefs ->
                    if (remotePrefs != null) {
                        preferencesDataStore.applyRemotePreferences(remotePrefs)
                    }
                }
        }
    }

    /**
     * Revision and timestamp conflict resolution:
     * Keep local copy if syncPending is true and its revision/modifiedAt is newer than remote;
     * otherwise accept remote state and preserve any localCachedPath.
     */
    private suspend fun reconcileRemoteFiles(remoteFiles: List<CloudFile>) {
        val localExisting = fileDao.getAllNonDeletedFilesOnce().associateBy { it.uuid }
        val toSave = mutableListOf<com.hmashik.nexacloud.data.local.FileEntity>()
        val remoteIds = remoteFiles.map { it.uuid }.toSet()

        for (remote in remoteFiles) {
            val local = localExisting[remote.uuid]
            if (local != null && local.syncPending) {
                val localWins = local.revision > remote.revision ||
                    (local.revision == remote.revision && local.modifiedAt > remote.modifiedAt)
                if (localWins) {
                    toSave.add(local)
                } else {
                    toSave.add(
                        remote.copy(
                            localCachedPath = local.localCachedPath,
                            thumbnailPath = local.thumbnailPath
                        ).toEntity()
                    )
                }
            } else {
                toSave.add(
                    remote.copy(
                        localCachedPath = local?.localCachedPath,
                        thumbnailPath = local?.thumbnailPath
                    ).toEntity()
                )
            }
        }

        // Keep any unsynced local files queued while offline
        for ((uuid, local) in localExisting) {
            if (uuid !in remoteIds && local.syncPending) {
                toSave.add(local)
            } else if (uuid !in remoteIds && !local.syncPending) {
                fileDao.deleteByUuid(uuid)
            }
        }
        if (toSave.isNotEmpty()) {
            fileDao.upsertAll(toSave)
        }
    }

    private suspend fun reconcileRemoteFolders(remoteFolders: List<CloudFolder>) {
        val localExisting = folderDao.getAllFoldersOnce().associateBy { it.id }
        val toSave = mutableListOf<com.hmashik.nexacloud.data.local.FolderEntity>()
        val remoteIds = remoteFolders.map { it.id }.toSet()

        for (remote in remoteFolders) {
            val local = localExisting[remote.id]
            if (local != null && local.syncPending) {
                val localWins = local.revision > remote.revision ||
                    (local.revision == remote.revision && local.modifiedAt > remote.modifiedAt)
                toSave.add(if (localWins) local else remote.toEntity())
            } else {
                toSave.add(remote.toEntity())
            }
        }

        for ((id, local) in localExisting) {
            if (id !in remoteIds && local.syncPending) {
                toSave.add(local)
            } else if (id !in remoteIds && !local.syncPending) {
                folderDao.deleteById(id)
            }
        }
        if (toSave.isNotEmpty()) {
            folderDao.upsertAll(toSave)
        }
    }

    suspend fun syncFileNowOrQueue(file: CloudFile) {
        val uid = firebaseAuthManager.currentUid ?: return
        if (_isDeviceRevoked.value) {
            _syncError.value = "This device has been unlinked. Re-authenticate to resume cloud sync."
            return
        }
        if (!isOnline()) {
            enqueueFileUpsert(file)
            _syncState.value = SyncState.OFFLINE
            scheduleSyncWorker()
            return
        }
        runCatching {
            rtdbService.upsertFile(uid, file)
            fileDao.upsert(file.copy(syncPending = false).toEntity())
            markSynced(uid, preferencesDataStore.getOrCreateDeviceId())
        }.onFailure { err ->
            enqueueFileUpsert(file)
            handleSyncFailure(err)
            scheduleSyncWorker()
        }
    }

    suspend fun deleteFileMetadataNowOrQueue(
        uuid: String,
        telegramChatId: Long = 0L,
        telegramMessageId: Long = 0L
    ) {
        val uid = firebaseAuthManager.currentUid ?: return
        val encodedPayload = json.encodeToString(
            SyncFileDeletePayload(
                uuid = uuid,
                telegramChatId = telegramChatId,
                telegramMessageId = telegramMessageId
            )
        )
        if (!isOnline()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FILE_DELETE",
                    entityId = uuid,
                    operation = "DELETE",
                    payloadJson = encodedPayload
                )
            )
            scheduleSyncWorker()
            return
        }
        runCatching {
            rtdbService.deleteFileMetadata(uid, uuid, telegramChatId, telegramMessageId)
        }.onFailure {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FILE_DELETE",
                    entityId = uuid,
                    operation = "DELETE",
                    payloadJson = encodedPayload
                )
            )
            scheduleSyncWorker()
        }
    }

    suspend fun syncFolderNowOrQueue(folder: CloudFolder) {
        val uid = firebaseAuthManager.currentUid ?: return
        if (!isOnline()) {
            enqueueFolderUpsert(folder)
            _syncState.value = SyncState.OFFLINE
            scheduleSyncWorker()
            return
        }
        runCatching {
            rtdbService.upsertFolder(uid, folder)
            folderDao.upsert(folder.copy(syncPending = false).toEntity())
            markSynced(uid, preferencesDataStore.getOrCreateDeviceId())
        }.onFailure { err ->
            enqueueFolderUpsert(folder)
            handleSyncFailure(err)
            scheduleSyncWorker()
        }
    }

    suspend fun deleteFolderMetadataNowOrQueue(folderId: String) {
        val uid = firebaseAuthManager.currentUid ?: return
        if (!isOnline()) {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER_DELETE",
                    entityId = folderId,
                    operation = "DELETE",
                    payloadJson = folderId
                )
            )
            scheduleSyncWorker()
            return
        }
        runCatching {
            rtdbService.deleteFolderMetadata(uid, folderId)
        }.onFailure {
            syncQueueDao.enqueue(
                SyncQueueEntity(
                    entityType = "FOLDER_DELETE",
                    entityId = folderId,
                    operation = "DELETE",
                    payloadJson = folderId
                )
            )
            scheduleSyncWorker()
        }
    }

    suspend fun recordActivity(actionType: String, targetName: String, targetId: String, details: String = "") {
        val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        val event = ActivityEvent(
            id = "act_${System.currentTimeMillis()}_${targetId.take(6)}",
            actionType = actionType,
            targetName = targetName,
            targetId = targetId,
            deviceName = deviceName,
            timestamp = System.currentTimeMillis(),
            details = details
        )
        activityDao.upsert(
            ActivityEntity(
                id = event.id,
                actionType = event.actionType,
                targetName = event.targetName,
                targetId = event.targetId,
                deviceName = event.deviceName,
                timestamp = event.timestamp,
                details = event.details
            )
        )
        val uid = firebaseAuthManager.currentUid ?: return
        if (isOnline()) {
            runCatching { rtdbService.pushActivity(uid, event) }.onFailure {
                enqueueActivity(event)
            }
        } else {
            enqueueActivity(event)
        }
    }

    suspend fun syncPreferences(prefs: UserPreferences) {
        val uid = firebaseAuthManager.currentUid ?: return
        if (isOnline()) {
            runCatching { rtdbService.pushPreferences(uid, prefs) }
        }
    }

    suspend fun flushOfflineQueue(): Boolean {
        val uid = firebaseAuthManager.currentUid ?: return false
        if (!isOnline() || _isDeviceRevoked.value) {
            _syncState.value = if (!isOnline()) SyncState.OFFLINE else SyncState.ERROR
            return false
        }
        val items = syncQueueDao.getPendingItemsOnce()
        if (items.isEmpty()) {
            _syncState.value = SyncState.SYNCED
            return true
        }
        _syncState.value = SyncState.SYNCING
        var allSucceeded = true

        for (item in items) {
            val result = runCatching {
                when (item.entityType) {
                    "FILE" -> {
                        val p = json.decodeFromString<SyncFilePayload>(item.payloadJson)
                        val domain = CloudFile(
                            uuid = p.uuid,
                            originalName = p.originalName,
                            displayName = p.displayName,
                            mimeType = p.mimeType,
                            sizeBytes = p.sizeBytes,
                            sha256 = p.sha256,
                            folderId = p.folderId,
                            telegramChatId = p.telegramChatId,
                            telegramMessageId = p.telegramMessageId,
                            telegramFileId = p.telegramFileId,
                            telegramRemoteFileId = p.telegramRemoteFileId,
                            uploadedAt = p.uploadedAt,
                            modifiedAt = p.modifiedAt,
                            uploadedDeviceId = p.uploadedDeviceId,
                            isFavorite = p.isFavorite,
                            isHidden = p.isHidden,
                            isDeleted = p.isDeleted,
                            deletedAt = p.deletedAt,
                            revision = p.revision,
                            syncPending = false,
                            tags = p.tags,
                            versionCount = p.versionCount,
                            isVaultEncrypted = p.isVaultEncrypted,
                            uploadStatus = p.uploadStatus
                        )
                        rtdbService.upsertFile(uid, domain)
                        val existingLocal = fileDao.getFileByUuid(p.uuid)
                        fileDao.upsert(
                            domain.copy(
                                localCachedPath = existingLocal?.localCachedPath,
                                thumbnailPath = existingLocal?.thumbnailPath,
                                vaultEncryptedPath = existingLocal?.vaultEncryptedPath
                            ).toEntity()
                        )
                    }
                    "FILE_DELETE" -> {
                        val deletePayload = runCatching {
                            json.decodeFromString<SyncFileDeletePayload>(item.payloadJson)
                        }.getOrNull()
                        rtdbService.deleteFileMetadata(
                            uid = uid,
                            uuid = deletePayload?.uuid ?: item.entityId,
                            telegramChatId = deletePayload?.telegramChatId ?: 0L,
                            telegramMessageId = deletePayload?.telegramMessageId ?: 0L
                        )
                    }
                    "FOLDER" -> {
                        val f = json.decodeFromString<SyncFolderPayload>(item.payloadJson)
                        val domain = CloudFolder(
                            id = f.id,
                            name = f.name,
                            parentId = f.parentId,
                            colorHex = f.colorHex,
                            iconName = f.iconName,
                            createdAt = f.createdAt,
                            modifiedAt = f.modifiedAt,
                            revision = f.revision,
                            isDeleted = f.isDeleted,
                            syncPending = false,
                            telegramChatId = f.telegramChatId
                        )
                        rtdbService.upsertFolder(uid, domain)
                        folderDao.upsert(domain.toEntity())
                    }
                    "FOLDER_DELETE" -> rtdbService.deleteFolderMetadata(uid, item.entityId)
                    "ACTIVITY" -> {
                        val a = json.decodeFromString<SyncActivityPayload>(item.payloadJson)
                        rtdbService.pushActivity(
                            uid,
                            ActivityEvent(
                                id = a.id,
                                actionType = a.actionType,
                                targetName = a.targetName,
                                targetId = a.targetId,
                                deviceName = a.deviceName,
                                timestamp = a.timestamp,
                                details = a.details
                            )
                        )
                    }
                }
            }
            if (result.isSuccess) {
                syncQueueDao.removeById(item.id)
            } else {
                allSucceeded = false
                _syncError.value = result.exceptionOrNull()?.localizedMessage
            }
        }
        val deviceId = preferencesDataStore.getOrCreateDeviceId()
        if (allSucceeded) {
            markSynced(uid, deviceId)
        } else {
            _syncState.value = SyncState.ERROR
        }
        return allSucceeded
    }

    suspend fun triggerManualSync() {
        if (!isOnline()) {
            _syncState.value = SyncState.OFFLINE
            _syncError.value = "No internet connection. Changes remain queued locally."
            return
        }
        _syncError.value = null
        flushOfflineQueue()
    }

    private suspend fun markSynced(uid: String, deviceId: String) {
        val now = System.currentTimeMillis()
        preferencesDataStore.updateLastSyncTimestamp(now)
        _syncState.value = SyncState.SYNCED
        _syncError.value = null
        runCatching { rtdbService.updateDeviceSyncStatus(uid, deviceId, "Synced") }
    }

    private fun handleSyncFailure(err: Throwable) {
        _syncState.value = if (!isOnline()) SyncState.OFFLINE else SyncState.ERROR
        _syncError.value = err.localizedMessage ?: "Firebase sync failed."
    }

    private suspend fun enqueueFileUpsert(file: CloudFile) {
        val payload = SyncFilePayload(
            uuid = file.uuid,
            originalName = file.originalName,
            displayName = file.displayName,
            mimeType = file.mimeType,
            sizeBytes = file.sizeBytes,
            sha256 = file.sha256,
            folderId = file.folderId,
            telegramChatId = file.telegramChatId,
            telegramMessageId = file.telegramMessageId,
            telegramFileId = file.telegramFileId,
            telegramRemoteFileId = file.telegramRemoteFileId,
            uploadedAt = file.uploadedAt,
            modifiedAt = file.modifiedAt,
            uploadedDeviceId = file.uploadedDeviceId,
            isFavorite = file.isFavorite,
            isHidden = file.isHidden,
            isDeleted = file.isDeleted,
            deletedAt = file.deletedAt,
            revision = file.revision,
            tags = file.tags,
            versionCount = file.versionCount,
            isVaultEncrypted = file.isVaultEncrypted,
            uploadStatus = file.uploadStatus
        )
        syncQueueDao.enqueue(
            SyncQueueEntity(
                entityType = "FILE",
                entityId = file.uuid,
                operation = "UPSERT",
                payloadJson = json.encodeToString(payload)
            )
        )
    }

    private suspend fun enqueueFolderUpsert(folder: CloudFolder) {
        val payload = SyncFolderPayload(
            id = folder.id,
            name = folder.name,
            parentId = folder.parentId,
            colorHex = folder.colorHex,
            iconName = folder.iconName,
            createdAt = folder.createdAt,
            modifiedAt = folder.modifiedAt,
            revision = folder.revision,
            isDeleted = folder.isDeleted,
            telegramChatId = folder.telegramChatId
        )
        syncQueueDao.enqueue(
            SyncQueueEntity(
                entityType = "FOLDER",
                entityId = folder.id,
                operation = "UPSERT",
                payloadJson = json.encodeToString(payload)
            )
        )
    }

    private suspend fun enqueueActivity(event: ActivityEvent) {
        val payload = SyncActivityPayload(
            id = event.id,
            actionType = event.actionType,
            targetName = event.targetName,
            targetId = event.targetId,
            deviceName = event.deviceName,
            timestamp = event.timestamp,
            details = event.details
        )
        syncQueueDao.enqueue(
            SyncQueueEntity(
                entityType = "ACTIVITY",
                entityId = event.id,
                operation = "UPSERT",
                payloadJson = json.encodeToString(payload)
            )
        )
    }

    private fun scheduleSyncWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork("nexacloud_sync_queue", ExistingWorkPolicy.REPLACE, request)
    }

    private fun registerConnectivityListener() {
        if (networkCallbackRegistered) return
        networkCallbackRegistered = true
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch { flushOfflineQueue() }
                }

                override fun onLost(network: Network) {
                    if (!isOnline()) {
                        _syncState.value = SyncState.OFFLINE
                    }
                }
            })
        }
    }

    fun isOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isOnUnmeteredWifi(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
