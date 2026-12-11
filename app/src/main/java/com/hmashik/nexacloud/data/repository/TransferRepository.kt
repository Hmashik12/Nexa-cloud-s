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
import com.hmashik.nexacloud.data.local.UploadTaskEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.telegram.upload.TelegramUploadService
import com.hmashik.nexacloud.telegram.upload.TransferDiagnosticsLogger
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.SafTreeHelper
import com.hmashik.nexacloud.workers.DownloadWorker
import com.hmashik.nexacloud.workers.FolderSyncWorker
import com.hmashik.nexacloud.workers.UploadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

class DuplicateFileInFolderException(
    val fileName: String,
    val folderId: String
) : IllegalStateException("\"$fileName\" already exists in this folder.")

@Singleton
class TransferRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transferDao: TransferDao,
    private val fileRepository: FileRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val workManager: WorkManager,
    private val connectivityManager: ConnectivityManager,
    private val telegramUploadService: TelegramUploadService,
    private val telegramDownloadService: TelegramDownloadService,
    private val diagnosticsLogger: TransferDiagnosticsLogger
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
        transferDao.observeUploadTasks().map { list ->
            sortUploadTasksForDisplay(list.map { it.toDomain() })
        }

    fun observeDownloadTasks(): Flow<List<DownloadTask>> =
        transferDao.observeDownloadTasks().map { list ->
            sortDownloadTasksForDisplay(list.map { it.toDomain() })
        }

    fun observeActiveTransferCount(): Flow<Int> = combine(
        observeUploadTasks(),
        observeDownloadTasks()
    ) { uploads, downloads ->
        countActiveUploads(uploads) + countActiveDownloads(downloads)
    }

    private class DuplicateUploadGuard(
        existingFiles: List<CloudFile>,
        existingTasks: List<com.hmashik.nexacloud.data.local.UploadTaskEntity>
    ) {
        private val shaKeys = mutableSetOf<Triple<String, String, Long>>()
        private val nameKeys = mutableSetOf<Triple<String, String, Long>>()

        init {
            for (f in existingFiles) {
                if (f.telegramMessageId == 0L && !f.uploadStatus.equals("UPLOADED", ignoreCase = true)) {
                    continue
                }
                if (f.sha256.isNotBlank()) {
                    shaKeys += Triple(f.folderId, f.sha256.lowercase(), f.sizeBytes)
                }
                if (f.displayName.isNotBlank()) {
                    nameKeys += Triple(f.folderId, f.displayName.lowercase(), f.sizeBytes)
                }
                if (f.originalName.isNotBlank()) {
                    nameKeys += Triple(f.folderId, f.originalName.lowercase(), f.sizeBytes)
                }
            }
            for (t in existingTasks) {
                val active = t.status == TransferStatus.RUNNING.name ||
                    t.status == TransferStatus.QUEUED.name ||
                    t.status == TransferStatus.WAITING_FOR_NETWORK.name ||
                    t.status == TransferStatus.PAUSED.name
                if (!active) continue
                if (t.sha256.isNotBlank()) {
                    shaKeys += Triple(t.folderId, t.sha256.lowercase(), t.totalBytes)
                }
                if (t.fileName.isNotBlank()) {
                    nameKeys += Triple(t.folderId, t.fileName.lowercase(), t.totalBytes)
                }
            }
        }

        fun hasNameAndSize(folderId: String, fileName: String, sizeBytes: Long): Boolean {
            if (fileName.isBlank() || sizeBytes <= 0L) return false
            return Triple(folderId, fileName.lowercase(), sizeBytes) in nameKeys
        }

        fun isDuplicate(folderId: String, fileName: String, sha256: String, sizeBytes: Long): Boolean {
            if (sha256.isNotBlank() && Triple(folderId, sha256.lowercase(), sizeBytes) in shaKeys) {
                return true
            }
            return hasNameAndSize(folderId, fileName, sizeBytes)
        }

        fun markAccepted(folderId: String, fileName: String, sha256: String, sizeBytes: Long) {
            if (sha256.isNotBlank()) {
                shaKeys += Triple(folderId, sha256.lowercase(), sizeBytes)
            }
            if (fileName.isNotBlank() && sizeBytes > 0L) {
                nameKeys += Triple(folderId, fileName.lowercase(), sizeBytes)
            }
        }
    }

    private suspend fun buildDuplicateUploadGuard(): DuplicateUploadGuard {
        val existingFiles = fileRepository.getNonDeletedFilesOnce()
        val existingTasks = transferDao.observeUploadTasks().first()
        return DuplicateUploadGuard(existingFiles, existingTasks)
    }

    suspend fun enqueueUploads(
        uris: List<Uri>,
        folderId: String,
        skipDuplicatesAgainstCloud: Boolean = true
    ): Result<List<UploadTask>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesDataStore.preferencesFlow.first()
                val guard = if (skipDuplicatesAgainstCloud) buildDuplicateUploadGuard() else null

                val initialStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                    TransferStatus.QUEUED
                } else {
                    TransferStatus.WAITING_FOR_NETWORK
                }

                val hashSemaphore = Semaphore(4)
                var lastFailure: Throwable? = null
                val candidates = uris.mapIndexed { idx, uri -> idx to uri }
                val inspected = coroutineScope {
                    candidates.map { (idx, uri) ->
                        async {
                            if (guard != null) {
                                val quickFile = FileUtils.resolveDirectReadableFile(context, uri)
                                val quickName = quickFile?.name?.let { FileUtils.sanitizeFileName(it) }
                                    ?: FileUtils.queryDisplayName(context, uri)
                                val quickSize = quickFile?.length() ?: FileUtils.queryFileSize(context, uri)
                                if (quickSize > 0L && guard.hasNameAndSize(folderId, quickName, quickSize)) {
                                    return@async idx to null
                                }
                            }
                            hashSemaphore.withPermit {
                                val info = runCatching {
                                    FileUtils.inspectUriForDirectUpload(context, uri)
                                }.onFailure { err ->
                                    synchronized(this@TransferRepository) { lastFailure = err }
                                }.getOrNull()
                                idx to (info?.let { uri to it })
                            }
                        }
                    }.awaitAll().sortedBy { it.first }
                }

                val createdTasks = mutableListOf<UploadTask>()
                for ((_, pair) in inspected) {
                    val (uri, info) = pair ?: continue
                    if (info.sizeBytes <= 0L) continue
                    if (guard != null && guard.isDuplicate(folderId, info.fileName, info.sha256, info.sizeBytes)) {
                        continue
                    }

                    val taskId = "up_${UUID.randomUUID()}"
                    val fileUuid = UUID.randomUUID().toString()
                    val directSourceUri = info.directFile?.let { Uri.fromFile(it).toString() } ?: uri.toString()

                    guard?.markAccepted(folderId, info.fileName, info.sha256, info.sizeBytes)
                    createdTasks.add(
                        UploadTask(
                            id = taskId,
                            fileUuid = fileUuid,
                            fileName = info.fileName,
                            mimeType = info.mimeType,
                            totalBytes = info.sizeBytes,
                            uploadedBytes = 0L,
                            bytesPerSecond = 0L,
                            status = initialStatus,
                            folderId = folderId,
                            sourceUri = directSourceUri,
                            localTempPath = "",
                            sha256 = info.sha256
                        )
                    )
                }
                if (createdTasks.isEmpty() && uris.isNotEmpty() && lastFailure != null) {
                    throw lastFailure!!
                }
                for (chunk in createdTasks.chunked(100)) {
                    transferDao.upsertUploadTasks(chunk.map { it.toEntity() })
                }
                createdTasks.forEach { task ->
                    diagnosticsLogger.recordTransition(
                        taskId = task.id,
                        fileName = task.fileName,
                        fromStage = "NONE",
                        toStage = task.uploadStage.name,
                        status = task.status.name,
                        note = "Enqueued upload (${task.totalBytes} bytes)"
                    )
                }
                if (createdTasks.isNotEmpty()) {
                    dispatchPendingTransfers()
                }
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
                val fileSize = sourceFile.length()
                val guard = buildDuplicateUploadGuard()
                if (guard.hasNameAndSize(folderId, sourceFile.name, fileSize)) {
                    throw DuplicateFileInFolderException(sourceFile.name, folderId)
                }
                val sha = FileUtils.computeSha256(sourceFile)
                if (guard.isDuplicate(folderId, sourceFile.name, sha, fileSize)) {
                    throw DuplicateFileInFolderException(sourceFile.name, folderId)
                }
                val prefs = preferencesDataStore.preferencesFlow.first()
                val taskId = "up_${UUID.randomUUID()}"
                val fileUuid = UUID.randomUUID().toString()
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
                    totalBytes = fileSize,
                    uploadedBytes = 0L,
                    bytesPerSecond = 0L,
                    status = initialStatus,
                    folderId = folderId,
                    sourceUri = Uri.fromFile(sourceFile).toString(),
                    localTempPath = "",
                    sha256 = sha
                )
                transferDao.upsertUploadTask(task.toEntity())
                diagnosticsLogger.recordTransition(
                    taskId = task.id,
                    fileName = task.fileName,
                    fromStage = "NONE",
                    toStage = task.uploadStage.name,
                    status = task.status.name,
                    note = "Enqueued local file (${task.totalBytes} bytes)"
                )
                dispatchPendingTransfers()
                task
            }
        }
    }

    suspend fun enqueueLocalEntriesUpload(
        entries: List<File>,
        targetParentFolderId: String,
        skipDuplicatesAgainstCloud: Boolean = true
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (entries.isEmpty()) return@runCatching 0
            val prefs = preferencesDataStore.preferencesFlow.first()
            val initialStatus = if (isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                TransferStatus.QUEUED
            } else {
                TransferStatus.WAITING_FOR_NETWORK
            }
            val guard = if (skipDuplicatesAgainstCloud) buildDuplicateUploadGuard() else null
            val pendingEntries = mutableListOf<Pair<File, String>>()

            fun collectDirectCandidate(file: File, destFolderId: String) {
                val fileSize = file.length()
                if (!file.exists() || !file.isFile || !file.canRead() || fileSize <= 0L) return
                if (guard != null && guard.hasNameAndSize(destFolderId, file.name, fileSize)) {
                    return
                }
                pendingEntries += file to destFolderId
            }

            suspend fun enqueueDirRecursive(dir: File, parentFolderId: String) {
                if (!dir.exists() || !dir.isDirectory) return
                val cloudSub = fileRepository.findOrCreateSubfolder(dir.name, parentFolderId)
                val children = dir.listFiles()?.sortedBy { it.name.lowercase() } ?: return
                for (child in children) {
                    if (child.name.startsWith(".")) continue
                    if (child.isDirectory) {
                        enqueueDirRecursive(child, cloudSub.id)
                    } else if (child.isFile && child.length() > 0L) {
                        runCatching { collectDirectCandidate(child, cloudSub.id) }
                    }
                }
            }

            for (entry in entries) {
                if (!entry.exists()) continue
                if (entry.isDirectory) {
                    enqueueDirRecursive(entry, targetParentFolderId)
                } else if (entry.isFile && entry.length() > 0L) {
                    runCatching { collectDirectCandidate(entry, targetParentFolderId) }
                }
            }

            val hashSemaphore = Semaphore(4)
            val hashedEntries = coroutineScope {
                pendingEntries.mapIndexed { idx, (file, destFolderId) ->
                    async {
                        hashSemaphore.withPermit {
                            val sha = runCatching { FileUtils.computeSha256(file) }.getOrNull()
                            Triple(idx, Triple(file, destFolderId, file.length()), sha)
                        }
                    }
                }.awaitAll().sortedBy { it.first }
            }

            val createdTasks = mutableListOf<UploadTask>()
            for ((_, meta, sha) in hashedEntries) {
                if (sha == null) continue
                val (file, destFolderId, fileSize) = meta
                if (guard != null && guard.isDuplicate(destFolderId, file.name, sha, fileSize)) {
                    continue
                }
                guard?.markAccepted(destFolderId, file.name, sha, fileSize)
                val taskId = "up_${UUID.randomUUID()}"
                val fileUuid = UUID.randomUUID().toString()
                val mime = FileUtils.resolveMimeType(context, Uri.fromFile(file), file.name)
                createdTasks += UploadTask(
                    id = taskId,
                    fileUuid = fileUuid,
                    fileName = file.name,
                    mimeType = mime,
                    totalBytes = fileSize,
                    uploadedBytes = 0L,
                    bytesPerSecond = 0L,
                    status = initialStatus,
                    folderId = destFolderId,
                    sourceUri = Uri.fromFile(file).toString(),
                    localTempPath = "",
                    sha256 = sha
                )
            }

            for (chunk in createdTasks.chunked(100)) {
                transferDao.upsertUploadTasks(chunk.map { it.toEntity() })
            }
            createdTasks.forEach { task ->
                diagnosticsLogger.recordTransition(
                    taskId = task.id,
                    fileName = task.fileName,
                    fromStage = "NONE",
                    toStage = task.uploadStage.name,
                    status = task.status.name,
                    note = "Enqueued folder/batch entry (${task.totalBytes} bytes)"
                )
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
        skipDuplicatesAgainstCloud: Boolean = true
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
        skipExistingCloudFiles: Boolean = true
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
                    .filter { it.telegramMessageId != 0L || it.uploadStatus.equals("UPLOADED", ignoreCase = true) }
                    .flatMap { f ->
                        listOf(
                            Triple(f.folderId, f.displayName.lowercase(), f.sizeBytes),
                            Triple(f.folderId, f.originalName.lowercase(), f.sizeBytes)
                        )
                    }
                    .toMutableSet()
            } else mutableSetOf()

            val existingActiveQueueSignatures = if (skipExistingCloudFiles) {
                transferDao.observeUploadTasks().first()
                    .filter {
                        it.status == TransferStatus.RUNNING.name ||
                            it.status == TransferStatus.QUEUED.name ||
                            it.status == TransferStatus.WAITING_FOR_NETWORK.name ||
                            it.status == TransferStatus.PAUSED.name
                    }
                    .map { Triple(it.folderId, it.fileName.lowercase(), it.totalBytes) }
                    .toMutableSet()
            } else mutableSetOf()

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
                if (skipExistingCloudFiles) {
                    existingActiveQueueSignatures += sig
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
            val existingStage = UploadStage.fromStoredOrNull(existing.uploadStage)
            transferDao.upsertUploadTask(
                existing.copy(
                    status = TransferStatus.PAUSED.name,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = existing.fileName,
                requestId = existing.uploadRequestId,
                fromStage = existingStage?.name ?: existing.uploadStage,
                toStage = "PAUSED",
                status = TransferStatus.PAUSED.name,
                telegramFileId = existing.telegramFileId,
                telegramChatId = existing.telegramChatId,
                telegramMessageId = existing.telegramMessageId,
                note = "Paused by user"
            )
            if (existing.telegramFileId > 0 &&
                existing.telegramMessageId == 0L &&
                existingStage?.hasCompletedByteTransfer() != true
            ) {
                telegramUploadService.cancelPreliminaryUpload(existing.telegramFileId)
            }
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
            val prepared = prepareTaskForRetry(existing, nextStatus)
            transferDao.upsertUploadTask(prepared)
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = existing.fileName,
                requestId = existing.uploadRequestId,
                fromStage = existing.uploadStage,
                toStage = prepared.uploadStage,
                status = prepared.status,
                telegramFileId = prepared.telegramFileId,
                telegramChatId = prepared.telegramChatId,
                telegramMessageId = prepared.telegramMessageId,
                note = "Resumed by user (from ${existing.status})"
            )
            dispatchPendingTransfers()
        }
    }

    suspend fun pauseUploadsByCategory(category: FileCategory?): Int = withContext(Dispatchers.IO) {
        if (category == null) {
            workManager.cancelAllWorkByTag(TAG_UPLOAD_WORK)
            val active = transferDao.observeUploadTasks().first()
            active.filter {
                val stage = UploadStage.fromStoredOrNull(it.uploadStage)
                it.status == TransferStatus.RUNNING.name &&
                    it.telegramFileId > 0 &&
                    it.telegramMessageId == 0L &&
                    stage?.hasCompletedByteTransfer() != true
            }.forEach { telegramUploadService.cancelPreliminaryUpload(it.telegramFileId) }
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
            .forEach { task ->
                val stage = UploadStage.fromStoredOrNull(task.uploadStage)
                if (task.telegramFileId > 0 &&
                    task.telegramMessageId == 0L &&
                    stage?.hasCompletedByteTransfer() != true
                ) {
                    telegramUploadService.cancelPreliminaryUpload(task.telegramFileId)
                }
                workManager.cancelUniqueWork(uploadWorkName(task.id))
            }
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
        val prepared = prepareTaskForRetry(existing, nextStatus)
        transferDao.upsertUploadTask(prepared)
        diagnosticsLogger.recordTransition(
            taskId = taskId,
            fileName = existing.fileName,
            requestId = existing.uploadRequestId,
            fromStage = existing.failedStage ?: existing.uploadStage,
            toStage = prepared.uploadStage,
            status = prepared.status,
            telegramFileId = prepared.telegramFileId,
            telegramChatId = prepared.telegramChatId,
            telegramMessageId = prepared.telegramMessageId,
            note = "Retry scheduled safely (from ${existing.status})"
        )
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
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = existing.fileName,
                requestId = existing.uploadRequestId,
                fromStage = existing.uploadStage,
                toStage = "CANCELLED",
                status = TransferStatus.CANCELLED.name,
                telegramFileId = existing.telegramFileId,
                telegramChatId = existing.telegramChatId,
                telegramMessageId = existing.telegramMessageId,
                note = "Cancelled by user"
            )
            if (existing.status != TransferStatus.COMPLETED.name) {
                telegramUploadService.cancelPendingUpload(
                    chatId = existing.telegramChatId,
                    messageId = existing.telegramMessageId,
                    fileId = existing.telegramFileId
                )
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
                val activeTaggedUploadIds = mutableSetOf<String>()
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
                    if (taggedTaskId != null) activeTaggedUploadIds += taggedTaskId
                    activeWorkCount++
                }
                // Recover orphaned RUNNING rows that have no active WorkManager worker
                val staleCutoffMs = System.currentTimeMillis() - 45_000L
                val orphanedRunningUploads = refreshedUploads.filter {
                    it.status == TransferStatus.RUNNING.name &&
                        it.id != excludingUploadId &&
                        it.id !in activeTaggedUploadIds &&
                        it.updatedAt < staleCutoffMs
                }
                if (orphanedRunningUploads.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    transferDao.upsertUploadTasks(
                        orphanedRunningUploads.map {
                            it.copy(status = TransferStatus.QUEUED.name, bytesPerSecond = 0L, updatedAt = now)
                        }
                    )
                }
                val effectiveUploads = if (orphanedRunningUploads.isEmpty()) {
                    refreshedUploads
                } else {
                    transferDao.observeUploadTasks().first()
                }
                val runningDbCount = effectiveUploads.count {
                    it.status == TransferStatus.RUNNING.name && it.id != excludingUploadId
                }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableUploadSlots = (maxUploads - inFlightCount).coerceAtLeast(0)
                if (availableUploadSlots > 0) {
                    val toStart = effectiveUploads
                        .filter {
                            it.status == TransferStatus.QUEUED.name &&
                                it.id != excludingUploadId &&
                                it.id !in activeTaggedUploadIds
                        }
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
                val activeTaggedDownloadIds = mutableSetOf<String>()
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
                    if (taggedTaskId != null) activeTaggedDownloadIds += taggedTaskId
                    activeWorkCount++
                }
                val staleCutoffMs = System.currentTimeMillis() - 10_000L
                val orphanedRunningDownloads = refreshedDownloads.filter {
                    it.status == TransferStatus.RUNNING.name &&
                        it.id != excludingDownloadId &&
                        it.id !in activeTaggedDownloadIds &&
                        it.updatedAt < staleCutoffMs
                }
                if (orphanedRunningDownloads.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    transferDao.upsertDownloadTasks(
                        orphanedRunningDownloads.map {
                            it.copy(status = TransferStatus.QUEUED.name, bytesPerSecond = 0L, updatedAt = now)
                        }
                    )
                }
                val effectiveDownloads = if (orphanedRunningDownloads.isEmpty()) {
                    refreshedDownloads
                } else {
                    transferDao.observeDownloadTasks().first()
                }
                val runningDbCount = effectiveDownloads.count {
                    it.status == TransferStatus.RUNNING.name && it.id != excludingDownloadId
                }
                val inFlightCount = maxOf(activeWorkCount, runningDbCount)
                val availableDownloadSlots = (maxDownloads - inFlightCount).coerceAtLeast(0)
                if (availableDownloadSlots > 0) {
                    val toStart = effectiveDownloads
                        .filter {
                            it.status == TransferStatus.QUEUED.name &&
                                it.id != excludingDownloadId &&
                                it.id !in activeTaggedDownloadIds
                        }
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
        workManager.enqueueUniqueWork(uploadWorkName(taskId), ExistingWorkPolicy.REPLACE, request)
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
        workManager.enqueueUniqueWork(downloadWorkName(taskId), ExistingWorkPolicy.REPLACE, request)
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

        const val FOLDER_SYNC_PERIODIC_WORK_PUBLIC = FOLDER_SYNC_PERIODIC_WORK
        const val FOLDER_SYNC_ONCE_WORK_PUBLIC = FOLDER_SYNC_ONCE_WORK
        const val TAG_UPLOAD_WORK_PUBLIC = TAG_UPLOAD_WORK
        const val TAG_DOWNLOAD_WORK_PUBLIC = TAG_DOWNLOAD_WORK

        fun isActiveTransferStatus(status: TransferStatus): Boolean =
            status == TransferStatus.RUNNING ||
                status == TransferStatus.QUEUED ||
                status == TransferStatus.WAITING_FOR_NETWORK

        fun countActiveUploads(tasks: List<UploadTask>): Int =
            tasks.count { isActiveTransferStatus(it.status) }

        fun countActiveDownloads(tasks: List<DownloadTask>): Int =
            tasks.count { isActiveTransferStatus(it.status) }

        /**
         * Prepares a task safely for retry/resume according to the stage reached:
         * - Already confirmed on Telegram (chatId + messageId present): preserve references and only retry metadata sync.
         * - Bytes completed (UPLOAD_COMPLETE / SENDING_TELEGRAM_MESSAGE): keep fileId & submission flag for duplicate-safe confirmation.
         * - Failed earlier (QUEUED / PREPARING / UPLOADING): discard invalid fileId so TDLib starts cleanly without reusing broken handles.
         */
        fun prepareTaskForRetry(
            existing: UploadTaskEntity,
            nextStatus: TransferStatus,
            now: Long = System.currentTimeMillis()
        ): UploadTaskEntity {
            val currentStage = UploadStage.fromStoredOrNull(existing.uploadStage)
            val failedStage = UploadStage.fromStoredOrNull(existing.failedStage)
            val confirmedOnTelegram = existing.telegramChatId != 0L &&
                existing.telegramMessageId != 0L &&
                (existing.telegramMessageReturned ||
                    currentStage == UploadStage.TELEGRAM_CONFIRMED ||
                    currentStage == UploadStage.METADATA_SYNCING ||
                    currentStage == UploadStage.SUCCESS)

            if (confirmedOnTelegram) {
                return existing.copy(
                    status = TransferStatus.QUEUED.name,
                    bytesPerSecond = 0L,
                    uploadedBytes = existing.totalBytes,
                    uploadStage = UploadStage.TELEGRAM_CONFIRMED.name,
                    failedStage = null,
                    tdlibErrorCode = null,
                    tdlibErrorMessage = null,
                    errorMessage = null,
                    updatedAt = now
                )
            }

            val bytesCompleted = currentStage?.hasCompletedByteTransfer() == true ||
                failedStage == UploadStage.UPLOAD_COMPLETE ||
                failedStage == UploadStage.SENDING_TELEGRAM_MESSAGE

            if (bytesCompleted && existing.telegramFileId > 0) {
                return existing.copy(
                    status = nextStatus.name,
                    bytesPerSecond = 0L,
                    uploadedBytes = existing.totalBytes,
                    uploadStage = UploadStage.UPLOAD_COMPLETE.name,
                    failedStage = null,
                    tdlibErrorCode = null,
                    tdlibErrorMessage = null,
                    errorMessage = null,
                    updatedAt = now
                )
            }

            return existing.copy(
                status = nextStatus.name,
                bytesPerSecond = 0L,
                uploadedBytes = 0L,
                telegramFileId = 0,
                telegramRemoteFileId = "",
                uploadStage = UploadStage.QUEUED.name,
                failedStage = null,
                tdlibErrorCode = null,
                tdlibErrorMessage = null,
                messageSubmissionStarted = false,
                telegramMessageReturned = false,
                metadataSyncSucceeded = false,
                errorMessage = null,
                updatedAt = now
            )
        }

        fun statusSortRank(status: TransferStatus): Int = when (status) {
            TransferStatus.RUNNING -> 0
            TransferStatus.QUEUED -> 1
            TransferStatus.WAITING_FOR_NETWORK -> 2
            TransferStatus.PAUSED -> 3
            TransferStatus.FAILED -> 4
            TransferStatus.CANCELLED -> 5
            TransferStatus.COMPLETED -> 6
        }

        fun sortUploadTasksForDisplay(tasks: List<UploadTask>): List<UploadTask> =
            tasks.sortedWith { a, b ->
                val rankCmp = statusSortRank(a.status).compareTo(statusSortRank(b.status))
                if (rankCmp != 0) return@sortedWith rankCmp
                if (a.status == TransferStatus.RUNNING) {
                    val createdCmp = a.createdAt.compareTo(b.createdAt)
                    if (createdCmp != 0) createdCmp else a.id.compareTo(b.id)
                } else {
                    val updatedCmp = b.updatedAt.compareTo(a.updatedAt)
                    if (updatedCmp != 0) updatedCmp else b.createdAt.compareTo(a.createdAt)
                }
            }

        fun sortDownloadTasksForDisplay(tasks: List<DownloadTask>): List<DownloadTask> =
            tasks.sortedWith { a, b ->
                val rankCmp = statusSortRank(a.status).compareTo(statusSortRank(b.status))
                if (rankCmp != 0) return@sortedWith rankCmp
                if (a.status == TransferStatus.RUNNING) {
                    val createdCmp = a.createdAt.compareTo(b.createdAt)
                    if (createdCmp != 0) createdCmp else a.id.compareTo(b.id)
                } else {
                    val updatedCmp = b.updatedAt.compareTo(a.updatedAt)
                    if (updatedCmp != 0) updatedCmp else b.createdAt.compareTo(a.createdAt)
                }
            }
    }
}
