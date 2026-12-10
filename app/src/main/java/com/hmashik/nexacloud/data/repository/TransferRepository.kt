package com.hmashik.nexacloud.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.TransferDao
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.telegram.upload.TelegramUploadService
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.SafTreeHelper
import com.hmashik.nexacloud.workers.DownloadWorker
import com.hmashik.nexacloud.workers.FolderSyncWorker
import com.hmashik.nexacloud.workers.UploadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransferRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transferDao: TransferDao,
    private val fileRepository: FileRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val workManager: WorkManager,
    private val connectivityManager: ConnectivityManager,
    private val telegramUploadService: TelegramUploadService,
    private val telegramDownloadService: TelegramDownloadService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dispatchMutex = Mutex()

    init {
        registerConnectivityMonitor()
        scope.launch {
            preferencesDataStore.preferencesFlow
                .map { Triple(it.maxConcurrentUploads, it.maxConcurrentDownloads, it.wifiOnlyUploads) }
                .distinctUntilChanged()
                .collect {
                    dispatchPendingTransfers()
                }
        }
        scope.launch {
            dispatchPendingTransfers()
        }
    }

    fun observeUploadTasks(): Flow<List<UploadTask>> =
        transferDao.observeUploadTasks().map { list -> list.map { it.toDomain() } }

    fun observeDownloadTasks(): Flow<List<DownloadTask>> =
        transferDao.observeDownloadTasks().map { list -> list.map { it.toDomain() } }

    fun observeActiveTransferCount(): Flow<Int> = combine(
        observeUploadTasks(),
        observeDownloadTasks()
    ) { uploads, downloads ->
        uploads.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        } + downloads.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        }
    }

    suspend fun enqueueUploads(
        uris: List<Uri>,
        folderId: String,
        skipDuplicatesAgainstCloud: Boolean = false
    ): Result<List<UploadTask>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesDataStore.preferencesFlow.first()
                val existingFiles = if (skipDuplicatesAgainstCloud) {
                    fileRepository.getNonDeletedFilesOnce()
                } else emptyList()
                val existingShaAndSize = if (skipDuplicatesAgainstCloud) {
                    existingFiles
                        .filter { it.sha256.isNotBlank() && it.telegramMessageId != 0L }
                        .map { it.folderId to (it.sha256.lowercase() to it.sizeBytes) }
                        .toSet()
                } else emptySet()
                val existingTasksSha = if (skipDuplicatesAgainstCloud) {
                    transferDao.observeUploadTasks().first()
                        .filter {
                            it.status == TransferStatus.RUNNING.name ||
                                it.status == TransferStatus.QUEUED.name ||
                                it.status == TransferStatus.WAITING_FOR_NETWORK.name
                        }
                        .map { it.folderId to (it.sha256.lowercase() to it.totalBytes) }
                        .toSet()
                } else emptySet()

                val initialStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                    TransferStatus.QUEUED
                } else {
                    TransferStatus.WAITING_FOR_NETWORK
                }

                val createdTasks = mutableListOf<UploadTask>()
                for (uri in uris) {
                    val taskId = "up_${UUID.randomUUID()}"
                    val fileUuid = UUID.randomUUID().toString()
                    val staged = FileUtils.stageUriToTempFile(context, uri, taskId)
                    if (skipDuplicatesAgainstCloud) {
                        val key = folderId to (staged.sha256.lowercase() to staged.sizeBytes)
                        if (key in existingShaAndSize || key in existingTasksSha) {
                            runCatching { staged.stagedFile.delete() }
                            continue
                        }
                    }
                    val task = UploadTask(
                        id = taskId,
                        fileUuid = fileUuid,
                        fileName = staged.fileName,
                        mimeType = staged.mimeType,
                        totalBytes = staged.sizeBytes,
                        uploadedBytes = 0L,
                        bytesPerSecond = 0L,
                        status = initialStatus,
                        folderId = folderId,
                        sourceUri = uri.toString(),
                        localTempPath = staged.stagedFile.absolutePath,
                        sha256 = staged.sha256
                    )
                    transferDao.upsertUploadTask(task.toEntity())
                    createdTasks.add(task)
                }
                dispatchPendingTransfers()
                createdTasks.toList()
            }
        }
    }

    suspend fun enqueueUploadLocalFile(sourceFile: File, folderId: String): Result<UploadTask> {
        return withContext(Dispatchers.IO) {
            runCatching {
                require(sourceFile.exists() && sourceFile.isFile) { "Selected file is not readable." }
                val prefs = preferencesDataStore.preferencesFlow.first()
                val taskId = "up_${UUID.randomUUID()}"
                val fileUuid = UUID.randomUUID().toString()
                val uploadDir = File(context.cacheDir, "upload_staging").apply { mkdirs() }
                val stagedFile = File(uploadDir, "${taskId}_${FileUtils.sanitizeFileName(sourceFile.name)}")
                FileUtils.copyFileStreaming(sourceFile, stagedFile)
                val sha = FileUtils.computeSha256(stagedFile)
                val mime = FileUtils.resolveMimeType(context, Uri.fromFile(sourceFile), sourceFile.name)
                val initialStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                    TransferStatus.QUEUED
                } else {
                    TransferStatus.WAITING_FOR_NETWORK
                }
                val task = UploadTask(
                    id = taskId,
                    fileUuid = fileUuid,
                    fileName = sourceFile.name,
                    mimeType = mime,
                    totalBytes = stagedFile.length(),
                    uploadedBytes = 0L,
                    bytesPerSecond = 0L,
                    status = initialStatus,
                    folderId = folderId,
                    sourceUri = Uri.fromFile(sourceFile).toString(),
                    localTempPath = stagedFile.absolutePath,
                    sha256 = sha
                )
                transferDao.upsertUploadTask(task.toEntity())
                dispatchPendingTransfers()
                task
            }
        }
    }

    suspend fun enqueueFolderTreeUpload(
        treeUri: Uri,
        targetParentFolderId: String,
        skipExistingCloudFiles: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val folderName = SafTreeHelper.getTreeDisplayName(context, treeUri)
            val rootCloudFolder = fileRepository.findOrCreateSubfolder(folderName, targetParentFolderId)
            val entries = SafTreeHelper.collectTreeEntries(context, treeUri)
            if (entries.isEmpty()) return@runCatching 0

            val folderCache = mutableMapOf<List<String>, String>()
            folderCache[emptyList()] = rootCloudFolder.id

            val existingCloud = if (skipExistingCloudFiles) {
                fileRepository.getNonDeletedFilesOnce()
            } else emptyList()

            val existingNameSizeSignatures = if (skipExistingCloudFiles) {
                existingCloud
                    .flatMap { f ->
                        listOf(
                            Triple(f.folderId, f.displayName.lowercase(), f.sizeBytes),
                            Triple(f.folderId, f.originalName.lowercase(), f.sizeBytes)
                        )
                    }
                    .toSet()
            } else emptySet()

            val existingActiveQueueSignatures = if (skipExistingCloudFiles) {
                transferDao.observeUploadTasks().first()
                    .filter {
                        it.status == TransferStatus.RUNNING.name ||
                            it.status == TransferStatus.QUEUED.name ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK.name
                    }
                    .map { Triple(it.folderId, it.fileName.lowercase(), it.totalBytes) }
                    .toSet()
            } else emptySet()

            suspend fun resolveFolderId(parts: List<String>): String {
                folderCache[parts]?.let { return it }
                var currentParent = rootCloudFolder.id
                val prefix = mutableListOf<String>()
                for (part in parts) {
                    prefix += part
                    val cached = folderCache[prefix]
                    currentParent = if (cached != null) {
                        cached
                    } else {
                        val sub = fileRepository.findOrCreateSubfolder(part, currentParent)
                        folderCache[prefix.toList()] = sub.id
                        sub.id
                    }
                }
                return currentParent
            }

            var queuedCount = 0
            val grouped = mutableMapOf<String, MutableList<Uri>>()
            for (entry in entries) {
                val destFolderId = resolveFolderId(entry.relativeParentParts)
                val sig = Triple(destFolderId, entry.displayName.lowercase(), entry.sizeBytes)
                if (skipExistingCloudFiles && (sig in existingNameSizeSignatures || sig in existingActiveQueueSignatures)) {
                    continue
                }
                grouped.getOrPut(destFolderId) { mutableListOf() }.add(entry.uri)
            }

            for ((destFolderId, uris) in grouped) {
                val res = enqueueUploads(
                    uris = uris,
                    folderId = destFolderId,
                    skipDuplicatesAgainstCloud = skipExistingCloudFiles
                )
                queuedCount += res.getOrNull()?.size ?: 0
            }
            queuedCount
        }
    }

    suspend fun pauseUpload(taskId: String) {
        val existing = transferDao.getUploadTask(taskId) ?: return
        if (existing.status == TransferStatus.RUNNING.name ||
            existing.status == TransferStatus.QUEUED.name ||
            existing.status == TransferStatus.WAITING_FOR_NETWORK.name
        ) {
            transferDao.upsertUploadTask(
                existing.copy(
                    status = TransferStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            workManager.cancelUniqueWork(uploadWorkName(taskId))
            dispatchPendingTransfers()
        }
    }

    suspend fun resumeUpload(taskId: String) {
        val existing = transferDao.getUploadTask(taskId) ?: return
        if (existing.status == TransferStatus.PAUSED.name ||
            existing.status == TransferStatus.FAILED.name ||
            existing.status == TransferStatus.CANCELLED.name ||
            existing.status == TransferStatus.WAITING_FOR_NETWORK.name
        ) {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val nextStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                TransferStatus.QUEUED
            } else {
                TransferStatus.WAITING_FOR_NETWORK
            }
            transferDao.upsertUploadTask(
                existing.copy(
                    status = nextStatus.name,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dispatchPendingTransfers()
        }
    }

    suspend fun pauseUploadsByCategory(category: FileCategory?): Int {
        val current = transferDao.observeUploadTasks().first()
        var count = 0
        for (task in current) {
            val matches = category == null ||
                CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category
            if (matches && (task.status == TransferStatus.RUNNING.name ||
                    task.status == TransferStatus.QUEUED.name ||
                    task.status == TransferStatus.WAITING_FOR_NETWORK.name)
            ) {
                pauseUpload(task.id)
                count++
            }
        }
        return count
    }

    suspend fun resumeUploadsByCategory(category: FileCategory?): Int {
        val current = transferDao.observeUploadTasks().first()
        var count = 0
        for (task in current) {
            val matches = category == null ||
                CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category
            if (matches && (task.status == TransferStatus.PAUSED.name || task.status == TransferStatus.WAITING_FOR_NETWORK.name)) {
                resumeUpload(task.id)
                count++
            }
        }
        return count
    }

    suspend fun retryUpload(taskId: String) {
        val existing = transferDao.getUploadTask(taskId) ?: return
        val prefs = preferencesDataStore.preferencesFlow.first()
        val nextStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
            TransferStatus.QUEUED
        } else {
            TransferStatus.WAITING_FOR_NETWORK
        }
        val reset = existing.copy(
            status = nextStatus.name,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        transferDao.upsertUploadTask(reset)
        dispatchPendingTransfers()
    }

    suspend fun cancelUpload(taskId: String) {
        val existing = transferDao.getUploadTask(taskId)
        if (existing != null) {
            transferDao.upsertUploadTask(
                existing.copy(
                    status = TransferStatus.CANCELLED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (existing.telegramChatId != 0L && existing.telegramMessageId != 0L &&
                existing.status != TransferStatus.COMPLETED.name
            ) {
                telegramUploadService.cancelPendingUpload(existing.telegramChatId, existing.telegramMessageId)
            }
            runCatching { File(existing.localTempPath).delete() }
        }
        workManager.cancelUniqueWork(uploadWorkName(taskId))
        dispatchPendingTransfers()
    }

    suspend fun clearFinishedUploads() {
        transferDao.clearFinishedUploads()
    }

    suspend fun enqueueDownload(
        file: CloudFile,
        destinationUri: Uri? = null
    ): DownloadTask {
        val taskId = "dl_${UUID.randomUUID()}"
        val initialStatus = if (isValidatedOnline()) {
            TransferStatus.QUEUED
        } else {
            TransferStatus.WAITING_FOR_NETWORK
        }
        val task = DownloadTask(
            id = taskId,
            fileUuid = file.uuid,
            fileName = file.displayName,
            mimeType = file.mimeType,
            totalBytes = file.sizeBytes,
            downloadedBytes = 0L,
            bytesPerSecond = 0L,
            status = initialStatus,
            telegramChatId = file.telegramChatId,
            telegramMessageId = file.telegramMessageId,
            telegramFileId = file.telegramFileId,
            telegramRemoteFileId = file.telegramRemoteFileId,
            destinationUri = destinationUri?.toString()
        )
        transferDao.upsertDownloadTask(task.toEntity())
        dispatchPendingTransfers()
        return task
    }

    suspend fun pauseDownload(taskId: String) {
        val existing = transferDao.getDownloadTask(taskId) ?: return
        if (existing.status == TransferStatus.RUNNING.name ||
            existing.status == TransferStatus.QUEUED.name ||
            existing.status == TransferStatus.WAITING_FOR_NETWORK.name
        ) {
            transferDao.upsertDownloadTask(
                existing.copy(
                    status = TransferStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (existing.telegramFileId > 0) {
                telegramDownloadService.cancelDownload(existing.telegramFileId)
            }
            workManager.cancelUniqueWork(downloadWorkName(taskId))
            dispatchPendingTransfers()
        }
    }

    suspend fun resumeDownload(taskId: String) {
        val existing = transferDao.getDownloadTask(taskId) ?: return
        if (existing.status == TransferStatus.PAUSED.name ||
            existing.status == TransferStatus.FAILED.name ||
            existing.status == TransferStatus.CANCELLED.name ||
            existing.status == TransferStatus.WAITING_FOR_NETWORK.name
        ) {
            val nextStatus = if (isValidatedOnline()) {
                TransferStatus.QUEUED
            } else {
                TransferStatus.WAITING_FOR_NETWORK
            }
            transferDao.upsertDownloadTask(
                existing.copy(
                    status = nextStatus.name,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            dispatchPendingTransfers()
        }
    }

    suspend fun pauseDownloadsByCategory(category: FileCategory?): Int {
        val current = transferDao.observeDownloadTasks().first()
        var count = 0
        for (task in current) {
            val matches = category == null ||
                CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category
            if (matches && (task.status == TransferStatus.RUNNING.name ||
                    task.status == TransferStatus.QUEUED.name ||
                    task.status == TransferStatus.WAITING_FOR_NETWORK.name)
            ) {
                pauseDownload(task.id)
                count++
            }
        }
        return count
    }

    suspend fun resumeDownloadsByCategory(category: FileCategory?): Int {
        val current = transferDao.observeDownloadTasks().first()
        var count = 0
        for (task in current) {
            val matches = category == null ||
                CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category
            if (matches && (task.status == TransferStatus.PAUSED.name || task.status == TransferStatus.WAITING_FOR_NETWORK.name)) {
                resumeDownload(task.id)
                count++
            }
        }
        return count
    }

    suspend fun retryDownload(taskId: String) {
        val existing = transferDao.getDownloadTask(taskId) ?: return
        val nextStatus = if (isValidatedOnline()) {
            TransferStatus.QUEUED
        } else {
            TransferStatus.WAITING_FOR_NETWORK
        }
        transferDao.upsertDownloadTask(
            existing.copy(
                status = nextStatus.name,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
        dispatchPendingTransfers()
    }

    suspend fun cancelDownload(taskId: String) {
        val existing = transferDao.getDownloadTask(taskId)
        if (existing != null) {
            transferDao.upsertDownloadTask(
                existing.copy(
                    status = TransferStatus.CANCELLED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (existing.telegramFileId > 0) {
                telegramDownloadService.cancelDownload(existing.telegramFileId)
            }
        }
        workManager.cancelUniqueWork(downloadWorkName(taskId))
        dispatchPendingTransfers()
    }

    suspend fun clearFinishedDownloads() {
        transferDao.clearFinishedDownloads()
    }

    suspend fun onWorkerFinished() {
        dispatchPendingTransfers()
    }

    suspend fun dispatchPendingTransfers() {
        dispatchMutex.withLock {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val maxUploads = prefs.maxConcurrentUploads.coerceIn(1, 5)
            val maxDownloads = prefs.maxConcurrentDownloads.coerceIn(1, 5)

            // 1. Schedule bounded parallel uploads
            val uploadNetworkOk = isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)
            val allUploads = transferDao.observeUploadTasks().first()
            if (!uploadNetworkOk) {
                for (task in allUploads) {
                    if (task.status == TransferStatus.QUEUED.name) {
                        transferDao.upsertUploadTask(
                            task.copy(
                                status = TransferStatus.WAITING_FOR_NETWORK.name,
                                bytesPerSecond = 0L,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            } else {
                for (task in allUploads) {
                    if (task.status == TransferStatus.WAITING_FOR_NETWORK.name) {
                        transferDao.upsertUploadTask(
                            task.copy(
                                status = TransferStatus.QUEUED.name,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
                val refreshedUploads = transferDao.observeUploadTasks().first()
                val activeWorkCount = runCatching {
                    workManager.getWorkInfosByTag(TAG_UPLOAD_WORK).get()
                        .count { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
                }.getOrDefault(0)
                val runningDbCount = refreshedUploads.count { it.status == TransferStatus.RUNNING.name }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableUploadSlots = (maxUploads - inFlightCount).coerceAtLeast(0)
                if (availableUploadSlots > 0) {
                    val toStart = refreshedUploads
                        .filter { it.status == TransferStatus.QUEUED.name }
                        .sortedBy { it.createdAt }
                        .take(availableUploadSlots)
                    for (task in toStart) {
                        enqueueUploadWork(task.id, prefs.wifiOnlyUploads)
                    }
                }
            }

            // 2. Schedule bounded parallel downloads
            val downloadNetworkOk = isValidatedOnline()
            val allDownloads = transferDao.observeDownloadTasks().first()
            if (!downloadNetworkOk) {
                for (task in allDownloads) {
                    if (task.status == TransferStatus.QUEUED.name) {
                        transferDao.upsertDownloadTask(
                            task.copy(
                                status = TransferStatus.WAITING_FOR_NETWORK.name,
                                bytesPerSecond = 0L,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            } else {
                for (task in allDownloads) {
                    if (task.status == TransferStatus.WAITING_FOR_NETWORK.name) {
                        transferDao.upsertDownloadTask(
                            task.copy(
                                status = TransferStatus.QUEUED.name,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
                val refreshedDownloads = transferDao.observeDownloadTasks().first()
                val activeWorkCount = runCatching {
                    workManager.getWorkInfosByTag(TAG_DOWNLOAD_WORK).get()
                        .count { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
                }.getOrDefault(0)
                val runningDbCount = refreshedDownloads.count { it.status == TransferStatus.RUNNING.name }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableDownloadSlots = (maxDownloads - inFlightCount).coerceAtLeast(0)
                if (availableDownloadSlots > 0) {
                    val toStart = refreshedDownloads
                        .filter { it.status == TransferStatus.QUEUED.name }
                        .sortedBy { it.createdAt }
                        .take(availableDownloadSlots)
                    for (task in toStart) {
                        enqueueDownloadWork(task.id)
                    }
                }
            }
        }
    }

    fun isValidatedOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isNetworkSatisfiedForUploads(wifiOnly: Boolean): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!online) return false
        return !wifiOnly || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun registerConnectivityMonitor() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch { dispatchPendingTransfers() }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    scope.launch { dispatchPendingTransfers() }
                }

                override fun onLost(network: Network) {
                    scope.launch { dispatchPendingTransfers() }
                }
            })
        }
    }

    fun schedulePeriodicFolderSync(wifiOnly: Boolean) {
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder().setRequiredNetworkType(networkType).build()
        val request = PeriodicWorkRequestBuilder<FolderSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            FOLDER_SYNC_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerFolderSyncNow() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = OneTimeWorkRequestBuilder<FolderSyncWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(FOLDER_SYNC_ONCE_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelPeriodicFolderSync() {
        workManager.cancelUniqueWork(FOLDER_SYNC_PERIODIC_WORK)
        workManager.cancelUniqueWork(FOLDER_SYNC_ONCE_WORK)
    }

    private fun enqueueUploadWork(taskId: String, wifiOnly: Boolean) {
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder().setRequiredNetworkType(networkType).build()
        val data = Data.Builder().putString(UploadWorker.KEY_TASK_ID, taskId).build()
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .addTag(TAG_UPLOAD_WORK)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(uploadWorkName(taskId), ExistingWorkPolicy.KEEP, request)
    }

    private fun enqueueDownloadWork(taskId: String) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val data = Data.Builder().putString(DownloadWorker.KEY_TASK_ID, taskId).build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .addTag(TAG_DOWNLOAD_WORK)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(downloadWorkName(taskId), ExistingWorkPolicy.KEEP, request)
    }

    suspend fun getActiveUploadStagingPaths(): Set<String> = withContext(Dispatchers.IO) {
        transferDao.observeUploadTasks().first()
            .filter {
                it.status == TransferStatus.RUNNING.name ||
                    it.status == TransferStatus.QUEUED.name ||
                    it.status == TransferStatus.PAUSED.name ||
                    it.status == TransferStatus.WAITING_FOR_NETWORK.name
            }
            .mapNotNull { entity ->
                entity.localTempPath.takeIf { it.isNotBlank() }?.let { path ->
                    val f = File(path)
                    runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                }
            }
            .toSet()
    }

    suspend fun cleanupOrphanedCaches() = withContext(Dispatchers.IO) {
        val activeStaging = getActiveUploadStagingPaths()
        val cutoffMillis = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(12)
        val stagingDir = File(context.cacheDir, "upload_staging")
        if (stagingDir.exists()) {
            stagingDir.listFiles()?.forEach { child ->
                val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                if (canonical !in activeStaging && child.lastModified() < cutoffMillis) {
                    runCatching { child.deleteRecursively() }
                }
            }
        }
        listOf(
            "viewer_temp",
            "apk_share",
            "image_cache",
            "vault_view",
            "vault_import_stage",
            "vault_restore_stage",
            "doc_scan_temp"
        ).forEach { dirName ->
            val dir = File(context.cacheDir, dirName)
            if (dir.exists()) {
                val maxAge = if (dirName.startsWith("vault_")) 0L else cutoffMillis
                dir.listFiles()?.forEach { child ->
                    if (maxAge == 0L || child.lastModified() < maxAge) {
                        runCatching { child.deleteRecursively() }
                    }
                }
            }
        }
    }

    private fun uploadWorkName(taskId: String) = "nexacloud_upload_$taskId"
    private fun downloadWorkName(taskId: String) = "nexacloud_download_$taskId"

    companion object {
        private const val FOLDER_SYNC_PERIODIC_WORK = "nexacloud_folder_sync_periodic"
        private const val FOLDER_SYNC_ONCE_WORK = "nexacloud_folder_sync_once"
        private const val TAG_UPLOAD_WORK = "nexacloud_upload"
        private const val TAG_DOWNLOAD_WORK = "nexacloud_download"
    }
}
