package com.hmashik.nexacloud.data.repository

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
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.SyncState
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.workers.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local metadata, activity, connectivity, and offline queue coordinator backed by Room + WorkManager
 * with Telegram Cloud as the sole cloud backend (no Firebase / Gmail dependency).
 */
@Singleton
class SyncRepository @Inject constructor(
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val deviceDao: DeviceDao,
    private val activityDao: ActivityDao,
    private val syncQueueDao: SyncQueueDao,
    private val preferencesDataStore: PreferencesDataStore,
    private val connectivityManager: ConnectivityManager,
    private val workManager: WorkManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var networkCallbackRegistered = false

    fun startObserving() {
        registerConnectivityListener()
        scope.launch {
            val deviceId = preferencesDataStore.getOrCreateDeviceId()
            val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
            runCatching {
                deviceDao.upsert(
                    DeviceEntity(
                        deviceId = deviceId,
                        deviceName = deviceName,
                        manufacturer = Build.MANUFACTURER,
                        osVersion = "Android ${Build.VERSION.RELEASE}",
                        lastActiveAt = System.currentTimeMillis(),
                        syncStatus = if (isOnline()) "Online" else "Offline",
                        isRevoked = false
                    )
                )
            }
            _syncState.value = if (isOnline()) SyncState.SYNCED else SyncState.OFFLINE
        }
    }

    suspend fun syncFileNowOrQueue(file: CloudFile) {
        fileDao.upsert(file.copy(syncPending = false).toEntity())
        markSyncedLocal()
    }

    suspend fun syncFilesBatchNowOrQueue(files: List<CloudFile>) {
        if (files.isEmpty()) return
        fileDao.upsertAll(files.map { it.copy(syncPending = false).toEntity() })
        markSyncedLocal()
    }

    suspend fun deleteFileMetadataNowOrQueue(
        uuid: String,
        telegramChatId: Long = 0L,
        telegramMessageId: Long = 0L
    ) {
        syncQueueDao.clearAll()
        markSyncedLocal()
    }

    suspend fun syncFolderNowOrQueue(folder: CloudFolder) {
        folderDao.upsert(folder.copy(syncPending = false).toEntity())
        markSyncedLocal()
    }

    suspend fun syncFoldersBatchNowOrQueue(folders: List<CloudFolder>) {
        if (folders.isEmpty()) return
        folderDao.upsertAll(folders.map { it.copy(syncPending = false).toEntity() })
        markSyncedLocal()
    }

    suspend fun deleteFolderMetadataNowOrQueue(folderId: String) {
        markSyncedLocal()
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
    }

    suspend fun syncPreferences(prefs: UserPreferences) {
        // Preferences are persisted locally in DataStore.
    }

    suspend fun flushOfflineQueue(): Boolean {
        if (!isOnline()) {
            _syncState.value = SyncState.OFFLINE
            return false
        }
        val items = syncQueueDao.getPendingItemsOnce()
        items.forEach { syncQueueDao.removeById(it.id) }
        markSyncedLocal()
        return true
    }

    suspend fun triggerManualSync() {
        if (!isOnline()) {
            _syncState.value = SyncState.OFFLINE
            _syncError.value = "No internet connection. Local catalog remains available offline."
            return
        }
        _syncError.value = null
        flushOfflineQueue()
    }

    private suspend fun markSyncedLocal() {
        preferencesDataStore.updateLastSyncTimestamp(System.currentTimeMillis())
        _syncState.value = if (isOnline()) SyncState.SYNCED else SyncState.OFFLINE
        _syncError.value = null
    }

    @Suppress("unused")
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
