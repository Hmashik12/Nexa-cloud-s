package com.hmashik.nexacloud.workers

import android.content.Context
import android.content.pm.ServiceInfo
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
import com.hmashik.nexacloud.telegram.upload.TelegramUploadResult
import com.hmashik.nexacloud.telegram.upload.TelegramUploadService
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.NotificationHelper
import android.net.Uri
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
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
    private val notificationHelper: NotificationHelper,
    private val feedbackController: NexaFeedbackController
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        return try {
            val task = transferDao.getUploadTask(taskId) ?: return Result.failure()
            if (task.status == TransferStatus.CANCELLED.name ||
                task.status == TransferStatus.PAUSED.name ||
                task.status == TransferStatus.COMPLETED.name
            ) {
                return Result.success()
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            if (!transferRepository.isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                transferDao.upsertUploadTask(
                    task.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        bytesPerSecond = 0L,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return Result.retry()
            }

            val folderObj = runCatching { fileRepository.getFolderById(task.folderId) }.getOrNull()
            val destinationLabel = folderObj?.name
                ?: prefs.storageDestinationTitle.ifBlank { com.hmashik.nexacloud.domain.model.UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE }
            val notifId = taskId.hashCode()
            if (prefs.uploadNotificationsEnabled) {
                runCatching {
                    setForeground(
                        buildForegroundInfo(
                            notifId,
                            "Uploading ${task.fileName}",
                            "Connecting to $destinationLabel…",
                            0,
                            true
                        )
                    )
                }
            }

            feedbackController.showUploadingToast("Uploading ${task.fileName}…", 0)
            transferDao.upsertUploadTask(
                task.copy(
                    status = TransferStatus.RUNNING.name,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )

            var activeLocalPath = task.localTempPath
            var activeSha256 = task.sha256
            var activeSizeBytes = task.totalBytes
            val currentTempFile = activeLocalPath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (currentTempFile == null || !currentTempFile.exists() || currentTempFile.length() <= 0L) {
                val src = task.sourceUri
                if (src.isNotBlank()) {
                    val restaged = runCatching {
                        if (src.startsWith("content://")) {
                            FileUtils.stageUriToTempFile(applicationContext, Uri.parse(src), taskId)
                        } else {
                            val rawPath = if (src.startsWith("file://")) Uri.parse(src).path ?: src else src
                            val srcFile = File(rawPath)
                            if (srcFile.exists() && srcFile.isFile && srcFile.length() > 0L) {
                                val dest = FileUtils.createUploadStagingFile(applicationContext, taskId, srcFile.name)
                                FileUtils.copyFileStreaming(srcFile, dest)
                                com.hmashik.nexacloud.utils.StagedLocalFile(
                                    fileName = srcFile.name,
                                    mimeType = task.mimeType,
                                    sizeBytes = dest.length(),
                                    sha256 = FileUtils.computeSha256(dest),
                                    stagedFile = dest
                                )
                            } else null
                        }
                    }.getOrNull()
                    if (restaged != null && restaged.stagedFile.exists() && restaged.stagedFile.length() > 0L) {
                        activeLocalPath = restaged.stagedFile.absolutePath
                        activeSha256 = restaged.sha256
                        activeSizeBytes = restaged.sizeBytes
                        transferDao.upsertUploadTask(
                            task.copy(
                                localTempPath = activeLocalPath,
                                sha256 = activeSha256,
                                totalBytes = activeSizeBytes,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }

            // Prevent duplicate Telegram uploads if prior attempt succeeded on Telegram before local metadata commit
            val uploadResult = if (task.telegramChatId != 0L && task.telegramMessageId != 0L) {
                TelegramUploadResult(
                    chatId = task.telegramChatId,
                    messageId = task.telegramMessageId,
                    fileId = task.telegramFileId,
                    remoteFileId = task.telegramRemoteFileId
                )
            } else {
                var lastNotifTime = 0L
                var lastNotifPct = -1
                val resolvedChatId = if (task.folderId == CloudFile.ROOT_FOLDER_ID && prefs.storageDestinationChatId != 0L) {
                    prefs.storageDestinationChatId
                } else {
                    fileRepository.getOrInitializeFolderTelegramChat(task.folderId)
                        .takeIf { it != 0L }
                        ?: prefs.storageDestinationChatId.takeIf { it != 0L }
                }

                val parentFolderId = folderObj?.parentId ?: CloudFile.ROOT_FOLDER_ID

                val res = telegramUploadService.uploadToDestination(
                    targetChatId = resolvedChatId,
                    localFilePath = activeLocalPath,
                    displayName = task.fileName,
                    fileUuid = task.fileUuid,
                    sha256 = activeSha256,
                    folderPath = runCatching { fileRepository.folderPathFor(task.folderId) }.getOrDefault(""),
                    folderId = task.folderId,
                    parentFolderId = parentFolderId,
                    mimeType = task.mimeType
                ) { progress ->
                    val latest = transferDao.getUploadTask(taskId)
                    if (latest != null && (latest.status == TransferStatus.PAUSED.name || latest.status == TransferStatus.CANCELLED.name)) {
                        throw kotlinx.coroutines.CancellationException("Upload ${latest.status.lowercase()}")
                    }
                    val total = progress.totalBytes.coerceAtLeast(1L)
                    val pct = ((progress.uploadedBytes * 100) / total).toInt().coerceIn(0, 100)
                    val etaSeconds = if (progress.bytesPerSecond > 0L && total > progress.uploadedBytes) {
                        (total - progress.uploadedBytes) / progress.bytesPerSecond
                    } else null

                    feedbackController.showUploadingToast("Uploading ${task.fileName}…", pct)
                    if (latest != null) {
                        transferDao.upsertUploadTask(
                            latest.copy(
                                uploadedBytes = progress.uploadedBytes,
                                bytesPerSecond = progress.bytesPerSecond,
                                telegramFileId = progress.telegramFileId,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    val nowMs = System.currentTimeMillis()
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
                                    subtitle = "$pct% • $speedStr • ETA $etaStr",
                                    subText = byteSummary,
                                    progress = pct,
                                    indeterminate = false
                                )
                            )
                        }
                    }
                }
                // Persist Telegram references immediately before metadata sync
                transferDao.upsertUploadTask(
                    task.copy(
                        uploadedBytes = task.totalBytes,
                        telegramChatId = res.chatId,
                        telegramMessageId = res.messageId,
                        telegramFileId = res.fileId,
                        telegramRemoteFileId = res.remoteFileId,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                res
            }

            val preSaveCheck = transferDao.getUploadTask(taskId)
            if (preSaveCheck?.status == TransferStatus.PAUSED.name || preSaveCheck?.status == TransferStatus.CANCELLED.name) {
                return Result.success()
            }

            val now = System.currentTimeMillis()
            val deviceId = preferencesDataStore.getOrCreateDeviceId()
            val thumbPath = if (task.mimeType.startsWith("image/")) {
                FileUtils.generateImageThumbnail(applicationContext, File(task.localTempPath), task.fileUuid)
            } else null

            val cloudFile = CloudFile(
                uuid = task.fileUuid,
                originalName = task.fileName,
                displayName = task.fileName,
                mimeType = task.mimeType,
                sizeBytes = task.totalBytes,
                sha256 = task.sha256,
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
            fileRepository.registerUploadedFile(cloudFile, destinationLabel = destinationLabel)

            val finished = transferDao.getUploadTask(taskId) ?: task
            transferDao.upsertUploadTask(
                finished.copy(
                    status = TransferStatus.COMPLETED.name,
                    uploadedBytes = finished.totalBytes,
                    bytesPerSecond = 0L,
                    telegramChatId = uploadResult.chatId,
                    telegramMessageId = uploadResult.messageId,
                    telegramFileId = uploadResult.fileId,
                    telegramRemoteFileId = uploadResult.remoteFileId,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            FileUtils.cleanupUploadStagingForTask(task.localTempPath)
            feedbackController.showSuccessToast("Uploaded ${task.fileName} to $destinationLabel")

            if (prefs.uploadNotificationsEnabled) {
                notificationHelper.showTransferCompleted(
                    notifId,
                    "Upload completed • 100%",
                    "${task.fileName} (${FileUtils.formatBytes(task.totalBytes)}) saved to $destinationLabel"
                )
            }
            Result.success()
        } catch (t: Throwable) {
            val latest = transferDao.getUploadTask(taskId)
            if (latest == null) return Result.failure()
            if (t is kotlinx.coroutines.CancellationException ||
                latest.status == TransferStatus.PAUSED.name ||
                latest.status == TransferStatus.CANCELLED.name
            ) {
                return Result.success()
            }
            val prefs = preferencesDataStore.preferencesFlow.first()
            if (!transferRepository.isNetworkSatisfiedForUploads(prefs.wifiOnlyUploads)) {
                transferDao.upsertUploadTask(
                    latest.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        bytesPerSecond = 0L,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return Result.retry()
            }
            val message = t.localizedMessage ?: "Upload failed."
            transferDao.upsertUploadTask(
                latest.copy(
                    status = TransferStatus.FAILED.name,
                    bytesPerSecond = 0L,
                    errorMessage = message,
                    updatedAt = System.currentTimeMillis()
                )
            )
            feedbackController.showErrorToast("Upload failed: $message")
            if (prefs.uploadNotificationsEnabled) {
                notificationHelper.showTransferFailed(taskId.hashCode(), "Upload failed", "${latest.fileName}: $message")
            }
            val isPermanentFailure = t is IllegalArgumentException ||
                message.contains("missing or empty", ignoreCase = true) ||
                message.contains("empty (0 bytes)", ignoreCase = true) ||
                message.contains("exceeds Telegram", ignoreCase = true) ||
                message.contains("not readable", ignoreCase = true) ||
                message.contains("Permission Denial", ignoreCase = true) ||
                t is SecurityException
            if (!isPermanentFailure && runAttemptCount < 2) Result.retry() else Result.failure()
        } finally {
            runCatching { transferRepository.onWorkerFinished(completedTaskId = taskId, isUpload = true) }
        }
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
