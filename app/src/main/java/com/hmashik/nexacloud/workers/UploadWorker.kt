package com.hmashik.nexacloud.workers

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.TransferDao
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.telegram.upload.TelegramUploadException
import com.hmashik.nexacloud.telegram.upload.TelegramUploadResult
import com.hmashik.nexacloud.telegram.upload.TelegramUploadService
import com.hmashik.nexacloud.telegram.upload.TransferDiagnosticsLogger
import com.hmashik.nexacloud.telegram.upload.UploadDiagnosticSnapshot
import com.hmashik.nexacloud.telegram.upload.UploadFailureKind
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

@HiltWorker
class UploadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transferDao: TransferDao,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val telegramUploadService: TelegramUploadService,
    private val diagnosticsLogger: TransferDiagnosticsLogger,
    private val notificationHelper: NotificationHelper,
    private val feedbackController: NexaFeedbackController
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        val requestId = "req_${id.toString().take(8)}_${System.currentTimeMillis()}"
        var transientStagedPath: String? = null
        var legacyStagedPath: String? = null
        var currentStage = UploadStage.QUEUED
        var lastRecordedStage = UploadStage.QUEUED.name

        return try {
            val task = transferDao.getUploadTask(taskId) ?: return Result.failure()
            lastRecordedStage = task.uploadStage
            legacyStagedPath = task.localTempPath.takeIf { it.isNotBlank() }

            if (task.status == TransferStatus.CANCELLED.name ||
                task.status == TransferStatus.PAUSED.name
            ) {
                return Result.success()
            }
            if (task.status == TransferStatus.COMPLETED.name &&
                task.metadataSyncSucceeded &&
                task.uploadStage == UploadStage.SUCCESS.name
            ) {
                return Result.success()
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            val alreadyConfirmedOnTelegram =
                task.telegramChatId != 0L &&
                    task.telegramMessageId != 0L &&
                    (task.telegramMessageReturned ||
                        task.uploadStage == UploadStage.TELEGRAM_CONFIRMED.name ||
                        task.uploadStage == UploadStage.METADATA_SYNCING.name ||
                        task.uploadStage == UploadStage.SUCCESS.name)

            if (!alreadyConfirmedOnTelegram &&
                !transferRepository.isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)
            ) {
                transferDao.upsertUploadTask(
                    task.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        bytesPerSecond = 0L,
                        uploadRequestId = requestId,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return Result.retry()
            }

            val folderObj = runCatching { fileRepository.getFolderById(task.folderId) }.getOrNull()
            val destinationLabel = folderObj?.name
                ?: prefs.storageDestinationTitle.ifBlank { UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE }
            val notifId = taskId.hashCode()
            if (prefs.uploadNotificationsEnabled) {
                runCatching {
                    setForeground(
                        buildForegroundInfo(
                            notificationId = notifId,
                            title = if (alreadyConfirmedOnTelegram) "Syncing ${task.fileName}" else "Uploading ${task.fileName}",
                            subtitle = if (alreadyConfirmedOnTelegram) "Syncing metadata for $destinationLabel…" else "Preparing upload to $destinationLabel…",
                            progress = if (alreadyConfirmedOnTelegram) 100 else 0,
                            indeterminate = true
                        )
                    )
                }
            }

            currentStage = if (alreadyConfirmedOnTelegram) {
                UploadStage.METADATA_SYNCING
            } else {
                UploadStage.PREPARING
            }

            transferDao.upsertUploadTask(
                task.copy(
                    status = TransferStatus.RUNNING.name,
                    uploadStage = currentStage.name,
                    failedStage = null,
                    uploadRequestId = requestId,
                    tdlibErrorCode = null,
                    tdlibErrorMessage = null,
                    errorMessage = null,
                    bytesPerSecond = 0L,
                    updatedAt = System.currentTimeMillis()
                )
            )
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = task.fileName,
                requestId = requestId,
                fromStage = lastRecordedStage,
                toStage = currentStage.name,
                status = TransferStatus.RUNNING.name,
                telegramFileId = task.telegramFileId,
                telegramChatId = task.telegramChatId,
                telegramMessageId = task.telegramMessageId
            )
            lastRecordedStage = currentStage.name

            // Fast-path recovery: Telegram already confirmed the message, so only metadata sync is needed.
            if (alreadyConfirmedOnTelegram) {
                val now = System.currentTimeMillis()
                val deviceId = preferencesDataStore.getOrCreateDeviceId()
                val resolvedTotalBytes = task.totalBytes.coerceAtLeast(1L)
                val cloudFile = CloudFile(
                    uuid = task.fileUuid,
                    originalName = task.fileName,
                    displayName = task.fileName,
                    mimeType = task.mimeType,
                    sizeBytes = resolvedTotalBytes,
                    sha256 = task.sha256,
                    folderId = task.folderId,
                    telegramChatId = task.telegramChatId,
                    telegramMessageId = task.telegramMessageId,
                    telegramFileId = task.telegramFileId,
                    telegramRemoteFileId = task.telegramRemoteFileId,
                    thumbnailPath = null,
                    uploadedAt = task.createdAt.takeIf { it > 0L } ?: now,
                    modifiedAt = now,
                    uploadedDeviceId = deviceId,
                    revision = 1L,
                    syncPending = true,
                    uploadStatus = "UPLOADED"
                )
                return finalizeAfterTelegramConfirmation(
                    taskId = taskId,
                    requestId = requestId,
                    notifId = notifId,
                    destinationLabel = destinationLabel,
                    resolvedTotalBytes = resolvedTotalBytes,
                    cloudFile = cloudFile,
                    legacyStagedPath = legacyStagedPath,
                    uploadNotificationsEnabled = prefs.uploadNotificationsEnabled
                )
            }

            feedbackController.showUploadingToast("Uploading ${task.fileName}…", 0)

            var activeLocalPath = task.localTempPath
            var activeSha256 = task.sha256
            var activeSizeBytes = task.totalBytes
            val currentTempFile = activeLocalPath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (currentTempFile == null || !currentTempFile.exists() || !currentTempFile.canRead() || currentTempFile.length() <= 0L) {
                val src = task.sourceUri
                require(src.isNotBlank()) { "Source file is missing or empty." }
                if (src.startsWith("file://") || src.startsWith("/")) {
                    val rawPath = if (src.startsWith("file://")) Uri.parse(src).path ?: src else src
                    val srcFile = File(rawPath)
                    require(srcFile.exists() && srcFile.isFile && srcFile.canRead() && srcFile.length() > 0L) {
                        "Source file is missing, unreadable, or empty."
                    }
                    activeLocalPath = srcFile.absolutePath
                    activeSizeBytes = srcFile.length()
                    if (activeSha256.isBlank()) {
                        activeSha256 = FileUtils.computeSha256(srcFile)
                    }
                } else if (src.startsWith("content://")) {
                    val parsedUri = Uri.parse(src)
                    val directFile = FileUtils.resolveDirectReadableFile(applicationContext, parsedUri)
                    if (directFile != null) {
                        activeLocalPath = directFile.absolutePath
                        activeSizeBytes = directFile.length()
                        if (activeSha256.isBlank()) {
                            activeSha256 = FileUtils.computeSha256(directFile)
                        }
                    } else {
                        val staged = FileUtils.stageUriToTempFile(applicationContext, parsedUri, taskId)
                        transientStagedPath = staged.stagedFile.absolutePath
                        activeLocalPath = staged.stagedFile.absolutePath
                        activeSha256 = staged.sha256
                        activeSizeBytes = staged.sizeBytes
                    }
                } else {
                    throw IllegalArgumentException("Unsupported upload source.")
                }
            }

            if (task.telegramMessageId == 0L && !task.telegramMessageReturned) {
                val existingInFolder = fileRepository.getNonDeletedFilesOnce()
                    .filter {
                        it.folderId == task.folderId &&
                            it.uuid != task.fileUuid &&
                            (it.telegramMessageId != 0L || it.uploadStatus.equals("UPLOADED", ignoreCase = true))
                    }
                val isDuplicateInFolder = existingInFolder.any { existing ->
                    (activeSha256.isNotBlank() &&
                        existing.sha256.equals(activeSha256, ignoreCase = true) &&
                        existing.sizeBytes == activeSizeBytes) ||
                        (existing.sizeBytes == activeSizeBytes && (
                            existing.displayName.equals(task.fileName, ignoreCase = true) ||
                                existing.originalName.equals(task.fileName, ignoreCase = true)
                            ))
                }
                if (isDuplicateInFolder) {
                    transferDao.upsertUploadTask(
                        task.copy(
                            status = TransferStatus.CANCELLED.name,
                            bytesPerSecond = 0L,
                            errorMessage = "Duplicate file already exists in this folder.",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    feedbackController.showInfoToast("Skipped duplicate \"${task.fileName}\" (already in folder)")
                    return Result.success()
                }
            }

            var lastNotifTime = 0L
            var lastNotifPct = -1
            var lastDbCheckMs = 0L
            var lastDbWriteMs = 0L
            var lastSavedFileId = task.telegramFileId
            val resolvedChatId = if (task.folderId == CloudFile.ROOT_FOLDER_ID && prefs.storageDestinationChatId != 0L) {
                prefs.storageDestinationChatId
            } else {
                fileRepository.getOrInitializeFolderTelegramChat(task.folderId)
                    .takeIf { it != 0L }
                    ?: prefs.storageDestinationChatId.takeIf { it != 0L }
            }
            val parentFolderId = folderObj?.parentId ?: CloudFile.ROOT_FOLDER_ID

            val priorStage = UploadStage.fromStoredOrNull(task.uploadStage)
            val priorFailedStage = UploadStage.fromStoredOrNull(task.failedStage)
            val reusableFileId = if (
                task.telegramFileId > 0 && (
                    priorStage == UploadStage.UPLOAD_COMPLETE ||
                        priorStage == UploadStage.SENDING_TELEGRAM_MESSAGE ||
                        priorFailedStage == UploadStage.SENDING_TELEGRAM_MESSAGE
                    )
            ) {
                task.telegramFileId
            } else {
                0
            }

            val uploadResult = telegramUploadService.uploadToDestination(
                targetChatId = resolvedChatId,
                localFilePath = activeLocalPath,
                displayName = task.fileName,
                fileUuid = task.fileUuid,
                sha256 = activeSha256,
                folderPath = runCatching { fileRepository.folderPathFor(task.folderId) }.getOrDefault(""),
                folderId = task.folderId,
                parentFolderId = parentFolderId,
                mimeType = task.mimeType,
                uploadRequestId = requestId,
                existingTelegramFileId = reusableFileId,
                previousMessageSubmissionStarted = task.messageSubmissionStarted,
                onStageUpdate = { stageUpdate ->
                    currentStage = stageUpdate.stage
                    val latestRow = transferDao.getUploadTask(taskId)
                    if (latestRow != null) {
                        if ((latestRow.status == TransferStatus.PAUSED.name || latestRow.status == TransferStatus.CANCELLED.name) &&
                            stageUpdate.stage.ordinal < UploadStage.TELEGRAM_CONFIRMED.ordinal
                        ) {
                            throw CancellationException("Upload ${latestRow.status.lowercase()}")
                        }
                        val resolvedTotal = activeSizeBytes.coerceAtLeast(latestRow.totalBytes)
                        val updatedBytes = when {
                            stageUpdate.stage.ordinal >= UploadStage.UPLOAD_COMPLETE.ordinal -> resolvedTotal
                            else -> latestRow.uploadedBytes
                        }
                        transferDao.upsertUploadTask(
                            latestRow.copy(
                                totalBytes = resolvedTotal,
                                uploadedBytes = updatedBytes,
                                bytesPerSecond = if (stageUpdate.stage == UploadStage.UPLOADING) latestRow.bytesPerSecond else 0L,
                                sha256 = activeSha256.ifBlank { latestRow.sha256 },
                                uploadStage = stageUpdate.stage.name,
                                failedStage = null,
                                uploadRequestId = requestId,
                                telegramFileId = stageUpdate.telegramFileId.takeIf { it > 0 } ?: latestRow.telegramFileId,
                                telegramRemoteFileId = stageUpdate.telegramRemoteFileId.ifBlank { latestRow.telegramRemoteFileId },
                                telegramChatId = stageUpdate.telegramChatId.takeIf { it != 0L } ?: latestRow.telegramChatId,
                                telegramMessageId = stageUpdate.telegramMessageId.takeIf { it != 0L } ?: latestRow.telegramMessageId,
                                messageSubmissionStarted = stageUpdate.messageSubmissionStarted || latestRow.messageSubmissionStarted,
                                telegramMessageReturned = stageUpdate.telegramMessageReturned || latestRow.telegramMessageReturned,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        if (stageUpdate.stage.name != lastRecordedStage) {
                            diagnosticsLogger.recordTransition(
                                taskId = taskId,
                                fileName = task.fileName,
                                requestId = requestId,
                                fromStage = lastRecordedStage,
                                toStage = stageUpdate.stage.name,
                                status = latestRow.status,
                                telegramFileId = stageUpdate.telegramFileId.takeIf { it > 0 } ?: latestRow.telegramFileId,
                                telegramChatId = stageUpdate.telegramChatId.takeIf { it != 0L } ?: latestRow.telegramChatId,
                                telegramMessageId = stageUpdate.telegramMessageId.takeIf { it != 0L } ?: latestRow.telegramMessageId
                            )
                            lastRecordedStage = stageUpdate.stage.name
                        }
                    }
                    if (prefs.uploadNotificationsEnabled && stageUpdate.stage == UploadStage.SENDING_TELEGRAM_MESSAGE) {
                        runCatching {
                            setForeground(
                                buildForegroundInfo(
                                    notificationId = notifId,
                                    title = "Confirming • ${task.fileName}",
                                    subtitle = "Submitting message to $destinationLabel…",
                                    subText = FileUtils.formatBytes(activeSizeBytes.coerceAtLeast(task.totalBytes)),
                                    progress = 100,
                                    indeterminate = true
                                )
                            )
                        }
                    }
                },
                onProgress = { progress ->
                    val nowMs = System.currentTimeMillis()
                    val total = progress.totalBytes.coerceAtLeast(1L)
                    val isDone = progress.uploadedBytes >= total
                    val fileIdChanged = progress.telegramFileId > 0 && progress.telegramFileId != lastSavedFileId

                    var latestTaskSnapshot = task
                    if (isDone || fileIdChanged || nowMs - lastDbCheckMs >= 300L) {
                        lastDbCheckMs = nowMs
                        val latest = transferDao.getUploadTask(taskId)
                        if (latest != null) {
                            if (latest.status == TransferStatus.PAUSED.name || latest.status == TransferStatus.CANCELLED.name) {
                                throw CancellationException("Upload ${latest.status.lowercase()}")
                            }
                            latestTaskSnapshot = latest
                        }
                    }

                    val pct = if (isDone) {
                        100
                    } else {
                        ((progress.uploadedBytes * 100) / total).toInt().coerceIn(0, 99)
                    }
                    val etaSeconds = if (!isDone && progress.bytesPerSecond > 0L && total > progress.uploadedBytes) {
                        (total - progress.uploadedBytes) / progress.bytesPerSecond
                    } else null

                    feedbackController.showUploadingToast("Uploading ${task.fileName}…", pct)

                    if (isDone || fileIdChanged || nowMs - lastDbWriteMs >= 350L) {
                        lastDbWriteMs = nowMs
                        if (progress.telegramFileId > 0) {
                            lastSavedFileId = progress.telegramFileId
                        }
                        val currentRow = if (lastDbCheckMs == nowMs) latestTaskSnapshot else transferDao.getUploadTask(taskId)
                        if (currentRow != null) {
                            if (currentRow.status == TransferStatus.PAUSED.name || currentRow.status == TransferStatus.CANCELLED.name) {
                                throw CancellationException("Upload ${currentRow.status.lowercase()}")
                            }
                            val stageNow = if (isDone) UploadStage.UPLOAD_COMPLETE.name else UploadStage.UPLOADING.name
                            currentStage = if (isDone) UploadStage.UPLOAD_COMPLETE else UploadStage.UPLOADING
                            transferDao.upsertUploadTask(
                                currentRow.copy(
                                    uploadedBytes = progress.uploadedBytes,
                                    totalBytes = total.coerceAtLeast(currentRow.totalBytes),
                                    bytesPerSecond = progress.bytesPerSecond,
                                    uploadStage = stageNow,
                                    uploadRequestId = requestId,
                                    telegramFileId = progress.telegramFileId.takeIf { it > 0 } ?: currentRow.telegramFileId,
                                    updatedAt = nowMs
                                )
                            )
                        }
                    }

                    if (prefs.uploadNotificationsEnabled && (nowMs - lastNotifTime >= 450L || pct >= lastNotifPct + 3 || pct == 100)) {
                        lastNotifTime = nowMs
                        lastNotifPct = pct
                        val speedStr = FileUtils.formatSpeed(progress.bytesPerSecond)
                        val etaStr = FileUtils.formatEta(etaSeconds)
                        val byteSummary = "${FileUtils.formatBytes(progress.uploadedBytes)} / ${FileUtils.formatBytes(total)}"
                        runCatching {
                            setForeground(
                                buildForegroundInfo(
                                    notificationId = notifId,
                                    title = "Uploading • ${task.fileName}",
                                    subtitle = if (isDone) "100% • Finalizing Telegram transfer…" else "$pct% • $speedStr • ETA $etaStr",
                                    subText = byteSummary,
                                    progress = pct,
                                    indeterminate = false
                                )
                            )
                        }
                    }
                }
            )

            // Confirm Telegram message receipt and persist immediately BEFORE Firebase metadata sync.
            currentStage = UploadStage.TELEGRAM_CONFIRMED
            val resolvedTotalBytes = activeSizeBytes.coerceAtLeast(task.totalBytes)
            val confirmedSnapshot = transferDao.getUploadTask(taskId) ?: task
            transferDao.upsertUploadTask(
                confirmedSnapshot.copy(
                    status = TransferStatus.RUNNING.name,
                    uploadedBytes = resolvedTotalBytes,
                    totalBytes = resolvedTotalBytes,
                    bytesPerSecond = 0L,
                    sha256 = activeSha256.ifBlank { confirmedSnapshot.sha256 },
                    telegramChatId = uploadResult.chatId,
                    telegramMessageId = uploadResult.messageId,
                    telegramFileId = uploadResult.fileId,
                    telegramRemoteFileId = uploadResult.remoteFileId,
                    uploadStage = UploadStage.TELEGRAM_CONFIRMED.name,
                    failedStage = null,
                    uploadRequestId = requestId,
                    tdlibErrorCode = null,
                    tdlibErrorMessage = null,
                    messageSubmissionStarted = true,
                    telegramMessageReturned = true,
                    metadataSyncSucceeded = false,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val now = System.currentTimeMillis()
            val deviceId = preferencesDataStore.getOrCreateDeviceId()
            val thumbPath = if (task.mimeType.startsWith("image/") && activeLocalPath.isNotBlank()) {
                FileUtils.generateImageThumbnail(applicationContext, File(activeLocalPath), task.fileUuid)
            } else null

            val cloudFile = CloudFile(
                uuid = task.fileUuid,
                originalName = task.fileName,
                displayName = task.fileName,
                mimeType = task.mimeType,
                sizeBytes = resolvedTotalBytes,
                sha256 = activeSha256.ifBlank { task.sha256 },
                folderId = task.folderId,
                telegramChatId = uploadResult.chatId,
                telegramMessageId = uploadResult.messageId,
                telegramFileId = uploadResult.fileId,
                telegramRemoteFileId = uploadResult.remoteFileId,
                thumbnailPath = thumbPath,
                uploadedAt = now,
                modifiedAt = now,
                uploadedDeviceId = deviceId,
                revision = 1L,
                syncPending = true,
                uploadStatus = "UPLOADED"
            )

            finalizeAfterTelegramConfirmation(
                taskId = taskId,
                requestId = requestId,
                notifId = notifId,
                destinationLabel = destinationLabel,
                resolvedTotalBytes = resolvedTotalBytes,
                cloudFile = cloudFile,
                legacyStagedPath = legacyStagedPath,
                uploadNotificationsEnabled = prefs.uploadNotificationsEnabled
            )
        } catch (t: Throwable) {
            val latest = withContext(NonCancellable) { transferDao.getUploadTask(taskId) }
                ?: return Result.failure()

            // Never mark a confirmed Telegram message as failed because of a late exception/cancellation.
            if (latest.telegramChatId != 0L && latest.telegramMessageId != 0L && latest.telegramMessageReturned) {
                val diag = UploadDiagnosticSnapshot(
                    fileName = latest.fileName,
                    fileSize = latest.totalBytes,
                    telegramFileId = latest.telegramFileId,
                    telegramChatId = latest.telegramChatId,
                    uploadRequestId = latest.uploadRequestId.ifBlank { requestId },
                    currentStage = UploadStage.METADATA_SYNCING,
                    tdlibErrorCode = null,
                    tdlibErrorMessage = t.localizedMessage ?: t::class.java.simpleName,
                    messageSubmissionStarted = true,
                    telegramMessageId = latest.telegramMessageId,
                    telegramMessageReturned = true,
                    metadataSyncSucceeded = false
                )
                TelegramUploadService.logFailureDiagnostics(diag, t)
                diagnosticsLogger.recordFailureSnapshot(diag)
                diagnosticsLogger.recordTransition(
                    taskId = taskId,
                    fileName = latest.fileName,
                    requestId = latest.uploadRequestId.ifBlank { requestId },
                    fromStage = lastRecordedStage,
                    toStage = UploadStage.TELEGRAM_CONFIRMED.name,
                    status = TransferStatus.COMPLETED.name,
                    telegramFileId = latest.telegramFileId,
                    telegramChatId = latest.telegramChatId,
                    telegramMessageId = latest.telegramMessageId,
                    tdlibErrorMessage = t.localizedMessage ?: t::class.java.simpleName,
                    note = "Telegram confirmed; late metadata sync interruption"
                )
                withContext(NonCancellable) {
                    transferDao.upsertUploadTask(
                        latest.copy(
                            status = TransferStatus.COMPLETED.name,
                            uploadedBytes = latest.totalBytes,
                            bytesPerSecond = 0L,
                            uploadStage = UploadStage.TELEGRAM_CONFIRMED.name,
                            failedStage = UploadStage.METADATA_SYNCING.name,
                            uploadRequestId = latest.uploadRequestId.ifBlank { requestId },
                            messageSubmissionStarted = true,
                            telegramMessageReturned = true,
                            metadataSyncSucceeded = false,
                            errorMessage = "Uploaded to Telegram • Metadata sync failed: ${t.localizedMessage ?: "Retry sync"}",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                return Result.success()
            }

            val latestStage = UploadStage.fromStoredOrNull(latest.uploadStage) ?: currentStage
            if (t is CancellationException) {
                val userStopped = latest.status == TransferStatus.PAUSED.name ||
                    latest.status == TransferStatus.CANCELLED.name
                if (userStopped) {
                    if (latest.telegramFileId > 0 &&
                        latest.telegramMessageId == 0L &&
                        !latestStage.hasCompletedByteTransfer()
                    ) {
                        withContext(NonCancellable) {
                            telegramUploadService.cancelPreliminaryUpload(latest.telegramFileId)
                        }
                    }
                    return Result.success()
                }
                // WorkManager stopped/preempted the worker while status was RUNNING; requeue safely.
                withContext(NonCancellable) {
                    transferDao.upsertUploadTask(
                        latest.copy(
                            status = TransferStatus.QUEUED.name,
                            bytesPerSecond = 0L,
                            uploadStage = if (latestStage.hasCompletedByteTransfer()) latestStage.name else UploadStage.QUEUED.name,
                            uploadRequestId = requestId,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                return Result.retry()
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            val uploadEx = t as? TelegramUploadException
            val failedStage = uploadEx?.failedStage ?: latestStage.takeIf { it != UploadStage.QUEUED } ?: UploadStage.PREPARING
            val tdCode = uploadEx?.tdlibErrorCode
            val tdMessage = uploadEx?.tdlibErrorMessage ?: t.localizedMessage ?: t::class.java.simpleName
            val diagnostics = uploadEx?.diagnostics ?: UploadDiagnosticSnapshot(
                fileName = latest.fileName,
                fileSize = latest.totalBytes,
                telegramFileId = latest.telegramFileId,
                telegramChatId = latest.telegramChatId,
                uploadRequestId = latest.uploadRequestId.ifBlank { requestId },
                currentStage = failedStage,
                tdlibErrorCode = tdCode,
                tdlibErrorMessage = tdMessage,
                messageSubmissionStarted = latest.messageSubmissionStarted,
                telegramMessageId = latest.telegramMessageId,
                telegramMessageReturned = latest.telegramMessageReturned,
                metadataSyncSucceeded = false
            )
            TelegramUploadService.logFailureDiagnostics(diagnostics, t)
            diagnosticsLogger.recordFailureSnapshot(diagnostics)

            val networkBroken = !transferRepository.isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads) ||
                uploadEx?.kind == UploadFailureKind.NETWORK_INTERRUPTED

            val preservedBytes = if (failedStage.hasCompletedByteTransfer()) {
                latest.totalBytes
            } else {
                TelegramUploadService.clampInProgressBytes(
                    uploadedBytes = latest.uploadedBytes,
                    totalBytes = latest.totalBytes,
                    isCompleted = false
                )
            }

            if (networkBroken) {
                transferDao.upsertUploadTask(
                    latest.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        uploadedBytes = preservedBytes,
                        bytesPerSecond = 0L,
                        uploadStage = failedStage.name,
                        failedStage = failedStage.name,
                        uploadRequestId = requestId,
                        tdlibErrorCode = tdCode,
                        tdlibErrorMessage = tdMessage,
                        messageSubmissionStarted = diagnostics.messageSubmissionStarted,
                        telegramMessageReturned = diagnostics.telegramMessageReturned,
                        metadataSyncSucceeded = false,
                        errorMessage = "Network interrupted at ${failedStage.label}: $tdMessage",
                        updatedAt = System.currentTimeMillis()
                    )
                )
                diagnosticsLogger.recordTransition(
                    taskId = taskId,
                    fileName = latest.fileName,
                    requestId = requestId,
                    fromStage = lastRecordedStage,
                    toStage = "WAITING_FOR_NETWORK(${failedStage.name})",
                    status = TransferStatus.WAITING_FOR_NETWORK.name,
                    telegramFileId = latest.telegramFileId,
                    telegramChatId = latest.telegramChatId,
                    telegramMessageId = latest.telegramMessageId,
                    tdlibErrorCode = tdCode,
                    tdlibErrorMessage = tdMessage,
                    note = "Network interrupted; auto-retry queued"
                )
                return Result.retry()
            }

            val formattedError = buildString {
                if (tdCode != null) {
                    append('[').append(tdCode).append("] ")
                }
                append(uploadEx?.message ?: tdMessage)
            }

            transferDao.upsertUploadTask(
                latest.copy(
                    status = TransferStatus.FAILED.name,
                    uploadedBytes = preservedBytes,
                    bytesPerSecond = 0L,
                    uploadStage = failedStage.name,
                    failedStage = failedStage.name,
                    uploadRequestId = requestId,
                    tdlibErrorCode = tdCode,
                    tdlibErrorMessage = tdMessage,
                    messageSubmissionStarted = diagnostics.messageSubmissionStarted,
                    telegramMessageReturned = diagnostics.telegramMessageReturned,
                    metadataSyncSucceeded = false,
                    errorMessage = formattedError,
                    updatedAt = System.currentTimeMillis()
                )
            )
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = latest.fileName,
                requestId = requestId,
                fromStage = lastRecordedStage,
                toStage = "FAILED(${failedStage.name})",
                status = TransferStatus.FAILED.name,
                telegramFileId = latest.telegramFileId,
                telegramChatId = latest.telegramChatId,
                telegramMessageId = latest.telegramMessageId,
                tdlibErrorCode = tdCode,
                tdlibErrorMessage = tdMessage,
                note = formattedError
            )
            feedbackController.showErrorToast("Upload failed (${failedStage.label}): $formattedError")
            if (prefs.uploadNotificationsEnabled) {
                notificationHelper.showTransferFailed(
                    taskId.hashCode(),
                    "Upload failed (${failedStage.label})",
                    "${latest.fileName}: $formattedError"
                )
            }
            Result.failure()
        } finally {
            FileUtils.cleanupUploadStagingForTask(transientStagedPath)
            runCatching { transferRepository.onWorkerFinished(completedTaskId = taskId, isUpload = true) }
        }
    }

    private suspend fun finalizeAfterTelegramConfirmation(
        taskId: String,
        requestId: String,
        notifId: Int,
        destinationLabel: String,
        resolvedTotalBytes: Long,
        cloudFile: CloudFile,
        legacyStagedPath: String?,
        uploadNotificationsEnabled: Boolean
    ): Result {
        // Always save locally first so the confirmed Telegram message is never orphaned.
        runCatching { fileRepository.saveConfirmedTelegramFileLocally(cloudFile) }

        val latestBeforeSync = transferDao.getUploadTask(taskId)
        if (latestBeforeSync != null) {
            transferDao.upsertUploadTask(
                latestBeforeSync.copy(
                    status = TransferStatus.RUNNING.name,
                    uploadedBytes = resolvedTotalBytes,
                    totalBytes = resolvedTotalBytes,
                    bytesPerSecond = 0L,
                    telegramChatId = cloudFile.telegramChatId,
                    telegramMessageId = cloudFile.telegramMessageId,
                    telegramFileId = cloudFile.telegramFileId,
                    telegramRemoteFileId = cloudFile.telegramRemoteFileId,
                    uploadStage = UploadStage.METADATA_SYNCING.name,
                    failedStage = null,
                    uploadRequestId = requestId,
                    messageSubmissionStarted = true,
                    telegramMessageReturned = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        val syncResult = fileRepository.syncUploadedFileMetadata(cloudFile, destinationLabel = destinationLabel)
        val finished = transferDao.getUploadTask(taskId)

        if (syncResult.isSuccess) {
            if (finished != null) {
                transferDao.upsertUploadTask(
                    finished.copy(
                        status = TransferStatus.COMPLETED.name,
                        uploadedBytes = resolvedTotalBytes,
                        totalBytes = resolvedTotalBytes,
                        bytesPerSecond = 0L,
                        telegramChatId = cloudFile.telegramChatId,
                        telegramMessageId = cloudFile.telegramMessageId,
                        telegramFileId = cloudFile.telegramFileId,
                        telegramRemoteFileId = cloudFile.telegramRemoteFileId,
                        uploadStage = UploadStage.SUCCESS.name,
                        failedStage = null,
                        uploadRequestId = requestId,
                        tdlibErrorCode = null,
                        tdlibErrorMessage = null,
                        messageSubmissionStarted = true,
                        telegramMessageReturned = true,
                        metadataSyncSucceeded = true,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                diagnosticsLogger.recordTransition(
                    taskId = taskId,
                    fileName = cloudFile.displayName,
                    requestId = requestId,
                    fromStage = UploadStage.METADATA_SYNCING.name,
                    toStage = UploadStage.SUCCESS.name,
                    status = TransferStatus.COMPLETED.name,
                    telegramFileId = cloudFile.telegramFileId,
                    telegramChatId = cloudFile.telegramChatId,
                    telegramMessageId = cloudFile.telegramMessageId
                )
            }
            FileUtils.cleanupUploadStagingForTask(legacyStagedPath)
            feedbackController.showSuccessToast("Uploaded ${cloudFile.displayName} to $destinationLabel")
            if (uploadNotificationsEnabled) {
                notificationHelper.showTransferCompleted(
                    notifId,
                    "Upload completed • 100%",
                    "${cloudFile.displayName} (${FileUtils.formatBytes(resolvedTotalBytes)}) saved to $destinationLabel"
                )
            }
        } else {
            val syncErr = syncResult.exceptionOrNull()
            val syncMessage = syncErr?.localizedMessage ?: syncErr?.javaClass?.simpleName ?: "Metadata sync failed"
            val diag = UploadDiagnosticSnapshot(
                fileName = cloudFile.displayName,
                fileSize = resolvedTotalBytes,
                telegramFileId = cloudFile.telegramFileId,
                telegramChatId = cloudFile.telegramChatId,
                uploadRequestId = requestId,
                currentStage = UploadStage.METADATA_SYNCING,
                tdlibErrorCode = null,
                tdlibErrorMessage = syncMessage,
                messageSubmissionStarted = true,
                telegramMessageId = cloudFile.telegramMessageId,
                telegramMessageReturned = true,
                metadataSyncSucceeded = false
            )
            TelegramUploadService.logFailureDiagnostics(diag, syncErr)
            diagnosticsLogger.recordFailureSnapshot(diag)
            diagnosticsLogger.recordTransition(
                taskId = taskId,
                fileName = cloudFile.displayName,
                requestId = requestId,
                fromStage = UploadStage.METADATA_SYNCING.name,
                toStage = UploadStage.TELEGRAM_CONFIRMED.name,
                status = TransferStatus.COMPLETED.name,
                telegramFileId = cloudFile.telegramFileId,
                telegramChatId = cloudFile.telegramChatId,
                telegramMessageId = cloudFile.telegramMessageId,
                tdlibErrorMessage = syncMessage,
                note = "Metadata sync failed; Telegram message preserved"
            )
            if (finished != null) {
                transferDao.upsertUploadTask(
                    finished.copy(
                        status = TransferStatus.COMPLETED.name,
                        uploadedBytes = resolvedTotalBytes,
                        totalBytes = resolvedTotalBytes,
                        bytesPerSecond = 0L,
                        telegramChatId = cloudFile.telegramChatId,
                        telegramMessageId = cloudFile.telegramMessageId,
                        telegramFileId = cloudFile.telegramFileId,
                        telegramRemoteFileId = cloudFile.telegramRemoteFileId,
                        uploadStage = UploadStage.TELEGRAM_CONFIRMED.name,
                        failedStage = UploadStage.METADATA_SYNCING.name,
                        uploadRequestId = requestId,
                        tdlibErrorCode = null,
                        tdlibErrorMessage = syncMessage,
                        messageSubmissionStarted = true,
                        telegramMessageReturned = true,
                        metadataSyncSucceeded = false,
                        errorMessage = "Uploaded to Telegram • Metadata sync failed: $syncMessage",
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            FileUtils.cleanupUploadStagingForTask(legacyStagedPath)
            feedbackController.showInfoToast("Uploaded ${cloudFile.displayName} to Telegram (metadata sync pending)")
            if (uploadNotificationsEnabled) {
                notificationHelper.showTransferCompleted(
                    notifId,
                    "Confirmed on Telegram • Sync pending",
                    "${cloudFile.displayName} is saved in $destinationLabel; tap Retry Sync to update cloud index."
                )
            }
        }
        return Result.success()
    }

    private fun buildForegroundInfo(
        notificationId: Int,
        title: String,
        subtitle: String,
        progress: Int,
        indeterminate: Boolean,
        subText: String? = null
    ): ForegroundInfo {
        val notification = notificationHelper.buildTransferProgressNotification(
            title = title,
            subtitle = subtitle,
            subText = subText,
            progress = progress,
            indeterminate = indeterminate
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    companion object {
        const val KEY_TASK_ID = "upload_task_id"
    }
}

