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
import kotlinx.coroutines.delay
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
                var lastFailure: Throwable? = null
                for (uri in uris) {
                    val taskId = "up_${UUID.randomUUID()}"
                    val fileUuid = UUID.randomUUID().toString()
                    val staged = runCatching {
                        FileUtils.stageUriToTempFile(context, uri, taskId)
                    }.onFailure { err ->
                        lastFailure = err
                    }.getOrNull() ?: continue

                    if (staged.sizeBytes <= 0L || !staged.stagedFile.exists() || staged.stagedFile.length() <= 0L) {
                        FileUtils.cleanupUploadStagingForTask(staged.stagedFile.absolutePath)
                        continue
                    }

                    if (skipDuplicatesAgainstCloud) {
                        val key = folderId to (staged.sha256.lowercase() to staged.sizeBytes)
                        if (key in existingShaAndSize || key in existingTasksSha) {
                            FileUtils.cleanupUploadStagingForTask(staged.stagedFile.absolutePath)
                            continue
                        }
                    }
                    createdTasks.add(
                        UploadTask(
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
                    )
                }
                if (createdTasks.isEmpty() && uris.isNotEmpty() && lastFailure != null) {
                    throw lastFailure!!
                }
                for (chunk in createdTasks.chunked(100)) {
                    transferDao.upsertUploadTasks(chunk.map { it.toEntity() })
                }
                dispatchPendingTransfers()
                createdTasks.toList()
            }
        }
    }

    suspend fun enqueueUploadLocalFile(sourceFile: File, folderId: String): Result<UploadTask> {
        return withContext(Dispatchers.IO) {
            runCatching {
                require(sourceFile.exists() && sourceFile.isFile && sourceFile.length() > 0L) {
                    "Selected file is missing or empty."
                }
                val prefs = preferencesDataStore.preferencesFlow.first()
                val taskId = "up_${UUID.randomUUID()}"
                val fileUuid = UUID.randomUUID().toString()
                val stagedFile = FileUtils.createUploadStagingFile(context, taskId, sourceFile.name)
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

    suspend fun enqueueLocalEntriesUpload(
        entries: List<File>,
        targetParentFolderId: String,
        skipDuplicatesAgainstCloud: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (entries.isEmpty()) return@runCatching 0
            val prefs = preferencesDataStore.preferencesFlow.first()
            val initialStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                TransferStatus.QUEUED
            } else {
                TransferStatus.WAITING_FOR_NETWORK
            }
            val existingCloud = if (skipDuplicatesAgainstCloud) {
                fileRepository.getNonDeletedFilesOnce()
            } else emptyList()
            val existingShaAndSize = if (skipDuplicatesAgainstCloud) {
                existingCloud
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

            val createdTasks = mutableListOf<UploadTask>()

            suspend fun enqueueDirRecursive(dir: File, parentFolderId: String) {
                if (!dir.exists() || !dir.isDirectory) return
                val cloudSub = fileRepository.findOrCreateSubfolder(dir.name, parentFolderId)
                val children = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: return
                for (child in children) {
                    if (child.name.startsWith(".")) continue
                    if (child.isDirectory) {
                        enqueueDirRecursive(child, cloudSub.id)
                    } else if (child.isFile && child.length() > 0L) {
                        runCatching {
                            val taskId = "up_${UUID.randomUUID()}"
                            val fileUuid = UUID.randomUUID().toString()
                            val stagedFile = FileUtils.createUploadStagingFile(context, taskId, child.name)
                            FileUtils.copyFileStreaming(child, stagedFile)
                            if (!stagedFile.exists() || stagedFile.length() <= 0L) {
                                FileUtils.cleanupUploadStagingForTask(stagedFile.absolutePath)
                                return@runCatching
                            }
                            val sha = FileUtils.computeSha256(stagedFile)
                            if (skipDuplicatesAgainstCloud) {
                                val key = cloudSub.id to (sha.lowercase() to stagedFile.length())
                                if (key in existingShaAndSize || key in existingTasksSha) {
                                    FileUtils.cleanupUploadStagingForTask(stagedFile.absolutePath)
                                    return@runCatching
                                }
                            }
                            val mime = FileUtils.resolveMimeType(context, Uri.fromFile(child), child.name)
                            createdTasks += UploadTask(
                                id = taskId,
                                fileUuid = fileUuid,
                                fileName = child.name,
                                mimeType = mime,
                                totalBytes = stagedFile.length(),
                                uploadedBytes = 0L,
                                bytesPerSecond = 0L,
                                status = initialStatus,
                                folderId = cloudSub.id,
                                sourceUri = Uri.fromFile(child).toString(),
                                localTempPath = stagedFile.absolutePath,
                                sha256 = sha
                            )
                        }
                    }
                }
            }

            for (entry in entries) {
                if (!entry.exists()) continue
                if (entry.isDirectory) {
                    enqueueDirRecursive(entry, targetParentFolderId)
                } else if (entry.isFile && entry.length() > 0L) {
                    runCatching {
                        val taskId = "up_${UUID.randomUUID()}"
                        val fileUuid = UUID.randomUUID().toString()
                        val stagedFile = FileUtils.createUploadStagingFile(context, taskId, entry.name)
                        FileUtils.copyFileStreaming(entry, stagedFile)
                        if (!stagedFile.exists() || stagedFile.length() <= 0L) {
                            FileUtils.cleanupUploadStagingForTask(stagedFile.absolutePath)
                            return@runCatching
                        }
                        val sha = FileUtils.computeSha256(stagedFile)
                        if (skipDuplicatesAgainstCloud) {
                            val key = targetParentFolderId to (sha.lowercase() to stagedFile.length())
                            if (key in existingShaAndSize || key in existingTasksSha) {
                                FileUtils.cleanupUploadStagingForTask(stagedFile.absolutePath)
                                return@runCatching
                            }
                        }
                        val mime = FileUtils.resolveMimeType(context, Uri.fromFile(entry), entry.name)
                        createdTasks += UploadTask(
                            id = taskId,
                            fileUuid = fileUuid,
                            fileName = entry.name,
                            mimeType = mime,
                            totalBytes = stagedFile.length(),
                            uploadedBytes = 0L,
                            bytesPerSecond = 0L,
                            status = initialStatus,
                            folderId = targetParentFolderId,
                            sourceUri = Uri.fromFile(entry).toString(),
                            localTempPath = stagedFile.absolutePath,
                            sha256 = sha
                        )
                    }
                }
            }

            for (chunk in createdTasks.chunked(100)) {
                transferDao.upsertUploadTasks(chunk.map { it.toEntity() })
            }
            if (createdTasks.isNotEmpty()) {
                dispatchPendingTransfers()
            }
            createdTasks.size
        }
    }

    suspend fun enqueueVirtualFolderEntries(
        rootFolderName: String,
        entries: List<Pair<String, Uri>>,
        targetParentFolderId: String,
        skipDuplicatesAgainstCloud: Boolean = false
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (entries.isEmpty()) return@runCatching 0
            val rootFolder = fileRepository.findOrCreateSubfolder(rootFolderName, targetParentFolderId)
            val folderCache = mutableMapOf<String, String>("" to rootFolder.id)
            var totalQueued = 0
            val grouped = entries.groupBy { it.first.trim('/') }
            for ((subPath, items) in grouped) {
                val targetId = folderCache.getOrPut(subPath) {
                    val parts = subPath.split('/').filter { it.isNotBlank() }
                    var currId = rootFolder.id
                    for (part in parts) {
                        currId = fileRepository.findOrCreateSubfolder(part, currId).id
                    }
                    currId
                }
                val res = enqueueUploads(
                    uris = items.map { it.second },
                    folderId = targetId,
                    skipDuplicatesAgainstCloud = skipDuplicatesAgainstCloud
                )
                totalQueued += res.getOrDefault(emptyList()).size
            }
            totalQueued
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
            val entries = SafTreeHelper.collectTreeEntries(context, treeUri, maxFiles = Int.MAX_VALUE)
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
                val res = runCatching {
                    enqueueUploads(
                        uris = uris,
                        folderId = destFolderId,
                        skipDuplicatesAgainstCloud = skipExistingCloudFiles
                    )
                }.getOrNull()
                queuedCount += res?.getOrNull()?.size ?: 0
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

    suspend fun pauseUploadsByCategory(category: FileCategory?): Int = withContext(Dispatchers.IO) {
        if (category == null) {
            workManager.cancelAllWorkByTag(TAG_UPLOAD_WORK)
            return@withContext transferDao.pauseAllActiveUploads()
        }
        val current = transferDao.observeUploadTasks().first()
        val matching = current.filter { task ->
            CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category &&
                (task.status == TransferStatus.RUNNING.name ||
                    task.status == TransferStatus.QUEUED.name ||
                    task.status == TransferStatus.WAITING_FOR_NETWORK.name)
        }
        if (matching.isEmpty()) return@withContext 0
        for (chunk in matching.map { it.id }.chunked(500)) {
            transferDao.pauseUploadsByIds(chunk)
        }
        matching.filter { it.status == TransferStatus.RUNNING.name || it.status == TransferStatus.QUEUED.name }
            .forEach { workManager.cancelUniqueWork(uploadWorkName(it.id)) }
        dispatchPendingTransfers()
        matching.size
    }

    suspend fun resumeUploadsByCategory(category: FileCategory?): Int = withContext(Dispatchers.IO) {
        val prefs = preferencesDataStore.preferencesFlow.first()
        val nextStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
            TransferStatus.QUEUED
        } else {
            TransferStatus.WAITING_FOR_NETWORK
        }
        if (category == null) {
            val count = transferDao.resumeAllPausedUploads(nextStatus.name)
            if (count > 0) dispatchPendingTransfers()
            return@withContext count
        }
        val current = transferDao.observeUploadTasks().first()
        val ids = current.filter { task ->
            CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category &&
                (task.status == TransferStatus.PAUSED.name || task.status == TransferStatus.WAITING_FOR_NETWORK.name)
        }.map { it.id }
        if (ids.isEmpty()) return@withContext 0
        for (chunk in ids.chunked(500)) {
            transferDao.resumeUploadsByIds(chunk, nextStatus.name)
        }
        dispatchPendingTransfers()
        ids.size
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
            FileUtils.cleanupUploadStagingForTask(existing.localTempPath)
        }
        workManager.cancelUniqueWork(uploadWorkName(taskId))
        dispatchPendingTransfers()
    }

    suspend fun clearFinishedUploads() = withContext(Dispatchers.IO) {
        transferDao.clearFinishedUploads()
        scope.launch { cleanupOrphanedCaches() }
    }

    suspend fun clearAllUploads() = withContext(Dispatchers.IO) {
        workManager.cancelAllWorkByTag(TAG_UPLOAD_WORK)
        transferDao.clearAllUploads()
        scope.launch {
            runCatching {
                File(context.cacheDir, "upload_staging").takeIf { it.exists() }?.deleteRecursively()
            }
        }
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

    suspend fun pauseDownloadsByCategory(category: FileCategory?): Int = withContext(Dispatchers.IO) {
        if (category == null) {
            workManager.cancelAllWorkByTag(TAG_DOWNLOAD_WORK)
            val current = transferDao.observeDownloadTasks().first()
            current.filter { it.status == TransferStatus.RUNNING.name && it.telegramFileId > 0 }
                .forEach { runCatching { telegramDownloadService.cancelDownload(it.telegramFileId) } }
            return@withContext transferDao.pauseAllActiveDownloads()
        }
        val current = transferDao.observeDownloadTasks().first()
        val matching = current.filter { task ->
            CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category &&
                (task.status == TransferStatus.RUNNING.name ||
                    task.status == TransferStatus.QUEUED.name ||
                    task.status == TransferStatus.WAITING_FOR_NETWORK.name)
        }
        if (matching.isEmpty()) return@withContext 0
        for (chunk in matching.map { it.id }.chunked(500)) {
            transferDao.pauseDownloadsByIds(chunk)
        }
        matching.filter { it.status == TransferStatus.RUNNING.name || it.status == TransferStatus.QUEUED.name }
            .forEach { task ->
                if (task.telegramFileId > 0) runCatching { telegramDownloadService.cancelDownload(task.telegramFileId) }
                workManager.cancelUniqueWork(downloadWorkName(task.id))
            }
        dispatchPendingTransfers()
        matching.size
    }

    suspend fun resumeDownloadsByCategory(category: FileCategory?): Int = withContext(Dispatchers.IO) {
        val nextStatus = if (isValidatedOnline()) {
            TransferStatus.QUEUED
        } else {
            TransferStatus.WAITING_FOR_NETWORK
        }
        if (category == null) {
            val count = transferDao.resumeAllPausedDownloads(nextStatus.name)
            if (count > 0) dispatchPendingTransfers()
            return@withContext count
        }
        val current = transferDao.observeDownloadTasks().first()
        val ids = current.filter { task ->
            CloudFile.categorizeMimeAndName(task.mimeType, task.fileName) == category &&
                (task.status == TransferStatus.PAUSED.name || task.status == TransferStatus.WAITING_FOR_NETWORK.name)
        }.map { it.id }
        if (ids.isEmpty()) return@withContext 0
        for (chunk in ids.chunked(500)) {
            transferDao.resumeDownloadsByIds(chunk, nextStatus.name)
        }
        dispatchPendingTransfers()
        ids.size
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

    suspend fun clearFinishedDownloads() = withContext(Dispatchers.IO) {
        transferDao.clearFinishedDownloads()
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        workManager.cancelAllWorkByTag(TAG_DOWNLOAD_WORK)
        transferDao.clearAllDownloads()
    }

    suspend fun onWorkerFinished(completedTaskId: String? = null, isUpload: Boolean = true) {
        dispatchPendingTransfers(
            excludingUploadId = if (isUpload) completedTaskId else null,
            excludingDownloadId = if (!isUpload) completedTaskId else null
        )
        scope.launch {
            delay(250L)
            dispatchPendingTransfers()
        }
    }

    suspend fun dispatchPendingTransfers(
        excludingUploadId: String? = null,
        excludingDownloadId: String? = null
    ) {
        dispatchMutex.withLock {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val maxUploads = prefs.maxConcurrentUploads.coerceIn(1, 30)
            val maxDownloads = prefs.maxConcurrentDownloads.coerceIn(1, 30)

            // 1. Schedule bounded parallel uploads
            val uploadNetworkOk = isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)
            val allUploads = transferDao.observeUploadTasks().first()
            if (!uploadNetworkOk) {
                val queued = allUploads.filter { it.status == TransferStatus.QUEUED.name }
                if (queued.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    for (chunk in queued.chunked(200)) {
                        transferDao.upsertUploadTasks(
                            chunk.map {
                                it.copy(
                                    status = TransferStatus.WAITING_FOR_NETWORK.name,
                                    bytesPerSecond = 0L,
                                    updatedAt = now
                                )
                            }
                        )
                    }
                }
            } else {
                val waiting = allUploads.filter { it.status == TransferStatus.WAITING_FOR_NETWORK.name }
                if (waiting.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    for (chunk in waiting.chunked(200)) {
                        transferDao.upsertUploadTasks(
                            chunk.map {
                                it.copy(
                                    status = TransferStatus.QUEUED.name,
                                    updatedAt = now
                                )
                            }
                        )
                    }
                }
                val refreshedUploads = if (waiting.isEmpty()) allUploads else transferDao.observeUploadTasks().first()
                val uploadStatusById = refreshedUploads.associate { it.id to it.status }
                val workInfos = runCatching { workManager.getWorkInfosByTag(TAG_UPLOAD_WORK).get() }.getOrDefault(emptyList())
                var activeWorkCount = 0
                for (info in workInfos) {
                    if (info.state != WorkInfo.State.RUNNING && info.state != WorkInfo.State.ENQUEUED) continue
                    val taggedTaskId = info.tags.firstOrNull { it.startsWith("task:") }?.removePrefix("task:")
                    if (taggedTaskId != null && taggedTaskId == excludingUploadId) continue
                    val dbStatus = taggedTaskId?.let { uploadStatusById[it] }
                    if (taggedTaskId != null && (dbStatus == null ||
                            dbStatus == TransferStatus.FAILED.name ||
                            dbStatus == TransferStatus.PAUSED.name ||
                            dbStatus == TransferStatus.CANCELLED.name ||
                            dbStatus == TransferStatus.COMPLETED.name)
                    ) {
                        workManager.cancelWorkById(info.id)
                        continue
                    }
                    activeWorkCount++
                }
                val runningDbCount = refreshedUploads.count {
                    it.status == TransferStatus.RUNNING.name && it.id != excludingUploadId
                }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableUploadSlots = (maxUploads - inFlightCount).coerceAtLeast(0)
                if (availableUploadSlots > 0) {
                    val toStart = refreshedUploads
                        .filter { it.status == TransferStatus.QUEUED.name && it.id != excludingUploadId }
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
                val queued = allDownloads.filter { it.status == TransferStatus.QUEUED.name }
                if (queued.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    for (chunk in queued.chunked(200)) {
                        transferDao.upsertDownloadTasks(
                            chunk.map {
                                it.copy(
                                    status = TransferStatus.WAITING_FOR_NETWORK.name,
                                    bytesPerSecond = 0L,
                                    updatedAt = now
                                )
                            }
                        )
                    }
                }
            } else {
                val waiting = allDownloads.filter { it.status == TransferStatus.WAITING_FOR_NETWORK.name }
                if (waiting.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    for (chunk in waiting.chunked(200)) {
                        transferDao.upsertDownloadTasks(
                            chunk.map {
                                it.copy(
                                    status = TransferStatus.QUEUED.name,
                                    updatedAt = now
                                )
                            }
                        )
                    }
                }
                val refreshedDownloads = if (waiting.isEmpty()) allDownloads else transferDao.observeDownloadTasks().first()
                val downloadStatusById = refreshedDownloads.associate { it.id to it.status }
                val workInfos = runCatching { workManager.getWorkInfosByTag(TAG_DOWNLOAD_WORK).get() }.getOrDefault(emptyList())
                var activeWorkCount = 0
                for (info in workInfos) {
                    if (info.state != WorkInfo.State.RUNNING && info.state != WorkInfo.State.ENQUEUED) continue
                    val taggedTaskId = info.tags.firstOrNull { it.startsWith("task:") }?.removePrefix("task:")
                    if (taggedTaskId != null && taggedTaskId == excludingDownloadId) continue
                    val dbStatus = taggedTaskId?.let { downloadStatusById[it] }
                    if (taggedTaskId != null && (dbStatus == null ||
                            dbStatus == TransferStatus.FAILED.name ||
                            dbStatus == TransferStatus.PAUSED.name ||
                            dbStatus == TransferStatus.CANCELLED.name ||
                            dbStatus == TransferStatus.COMPLETED.name)
                    ) {
                        workManager.cancelWorkById(info.id)
                        continue
                    }
                    activeWorkCount++
                }
                val runningDbCount = refreshedDownloads.count {
                    it.status == TransferStatus.RUNNING.name && it.id != excludingDownloadId
                }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableDownloadSlots = (maxDownloads - inFlightCount).coerceAtLeast(0)
                if (availableDownloadSlots > 0) {
                    val toStart = refreshedDownloads
                        .filter { it.status == TransferStatus.QUEUED.name && it.id != excludingDownloadId }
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
            .addTag("task:$taskId")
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
            .addTag("task:$taskId")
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
            .flatMap { entity ->
                val path = entity.localTempPath.takeIf { it.isNotBlank() } ?: return@flatMap emptyList()
                val f = File(path)
                val fileCanonical = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                val parent = f.parentFile
                if (parent != null && parent.parentFile?.name == "upload_staging") {
                    val parentCanonical = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
                    listOf(fileCanonical, parentCanonical)
                } else {
                    listOf(fileCanonical)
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
