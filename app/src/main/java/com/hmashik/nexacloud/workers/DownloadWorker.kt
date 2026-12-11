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
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.io.File

@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transferDao: TransferDao,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val telegramDownloadService: TelegramDownloadService,
    private val notificationHelper: NotificationHelper,
    private val feedbackController: NexaFeedbackController
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        return try {
            val task = transferDao.getDownloadTask(taskId) ?: return Result.failure()
            if (task.status == TransferStatus.CANCELLED.name ||
                task.status == TransferStatus.PAUSED.name ||
                task.status == TransferStatus.COMPLETED.name
            ) {
                return Result.success()
            }

            if (!transferRepository.isValidatedOnline()) {
                transferDao.upsertDownloadTask(
                    task.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        bytesPerSecond = 0L,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return Result.retry()
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            val notifId = taskId.hashCode()
            if (prefs.downloadNotificationsEnabled) {
                runCatching {
                    setForeground(
                        buildForegroundInfo(
                            notifId,
                            "Downloading ${task.fileName}",
                            "Preparing Telegram download…",
                            0,
                            true
                        )
                    )
                }
            }

            feedbackController.showDownloadingToast("Downloading ${task.fileName}…", 0)
            transferDao.upsertDownloadTask(
                task.copy(
                    status = TransferStatus.RUNNING.name,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )

            var lastNotifTime = 0L
            var lastNotifPct = -1
            val tdDownloadedFile = telegramDownloadService.downloadFile(
                chatId = task.telegramChatId,
                messageId = task.telegramMessageId,
                remoteFileId = task.telegramRemoteFileId,
                fallbackFileId = task.telegramFileId,
                expectedSize = task.totalBytes
            ) { progress ->
                val latest = transferDao.getDownloadTask(taskId)
                if (latest != null && (latest.status == TransferStatus.PAUSED.name || latest.status == TransferStatus.CANCELLED.name)) {
                    throw kotlinx.coroutines.CancellationException("Download ${latest.status.lowercase()}")
                }
                val total = progress.totalBytes.coerceAtLeast(1L)
                val pct = ((progress.downloadedBytes * 100) / total).toInt().coerceIn(0, 100)
                val etaSeconds = if (progress.bytesPerSecond > 0L && total > progress.downloadedBytes) {
                    (total - progress.downloadedBytes) / progress.bytesPerSecond
                } else null

                feedbackController.showDownloadingToast("Downloading ${task.fileName}…", pct)
                if (latest != null) {
                    transferDao.upsertDownloadTask(
                        latest.copy(
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytes,
                            bytesPerSecond = progress.bytesPerSecond,
                            telegramFileId = progress.telegramFileId,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                val nowMs = System.currentTimeMillis()
                if (prefs.downloadNotificationsEnabled && (nowMs - lastNotifTime >= 450L || pct >= lastNotifPct + 3 || pct == 100)) {
                    lastNotifTime = nowMs
                    lastNotifPct = pct
                    val speedStr = FileUtils.formatSpeed(progress.bytesPerSecond)
                    val etaStr = FileUtils.formatEta(etaSeconds)
                    val byteSummary = "${FileUtils.formatBytes(progress.downloadedBytes)} / ${FileUtils.formatBytes(total)}"
                    runCatching {
                        setForeground(
                            buildForegroundInfo(
                                notificationId = notifId,
                                title = "Downloading • ${task.fileName}",
                                subtitle = "$pct% • $speedStr • ETA $etaStr",
                                subText = byteSummary,
                                progress = pct,
                                indeterminate = false
                            )
                        )
                    }
                }
            }

            val preSaveCheck = transferDao.getDownloadTask(taskId)
            if (preSaveCheck?.status == TransferStatus.PAUSED.name || preSaveCheck?.status == TransferStatus.CANCELLED.name) {
                return Result.success()
            }

            // Copy safely into app-private downloads folder and optional user-selected SAF URI
            val downloadsDir = File(applicationContext.filesDir, "downloads").apply { mkdirs() }
            val safeTarget = File(downloadsDir, FileUtils.sanitizeFileName(task.fileName))
            FileUtils.copyFileStreaming(tdDownloadedFile, safeTarget)

            task.destinationUri?.let { uriStr ->
                FileUtils.copyFileToUri(applicationContext, safeTarget, Uri.parse(uriStr))
            }

            fileRepository.updateLocalCachedPath(task.fileUuid, safeTarget.absolutePath)

            val latest = transferDao.getDownloadTask(taskId) ?: task
            transferDao.upsertDownloadTask(
                latest.copy(
                    status = TransferStatus.COMPLETED.name,
                    downloadedBytes = safeTarget.length(),
                    totalBytes = safeTarget.length(),
                    bytesPerSecond = 0L,
                    savedLocalPath = safeTarget.absolutePath,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
            )

            feedbackController.showSuccessToast("Downloaded ${task.fileName} for offline access")
            if (prefs.downloadNotificationsEnabled) {
                notificationHelper.showTransferCompleted(
                    notifId,
                    "Download completed • 100%",
                    "${task.fileName} (${FileUtils.formatBytes(safeTarget.length())}) is ready offline"
                )
            }
            Result.success()
        } catch (t: Throwable) {
            val latest = transferDao.getDownloadTask(taskId) ?: return Result.failure()
            if (t is kotlinx.coroutines.CancellationException ||
                latest.status == TransferStatus.PAUSED.name ||
                latest.status == TransferStatus.CANCELLED.name
            ) {
                return Result.success()
            }
            if (!transferRepository.isValidatedOnline()) {
                transferDao.upsertDownloadTask(
                    latest.copy(
                        status = TransferStatus.WAITING_FOR_NETWORK.name,
                        bytesPerSecond = 0L,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return Result.retry()
            }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val message = t.localizedMessage ?: "Download failed."
            transferDao.upsertDownloadTask(
                latest.copy(
                    status = TransferStatus.FAILED.name,
                    bytesPerSecond = 0L,
                    errorMessage = message,
                    updatedAt = System.currentTimeMillis()
                )
            )
            feedbackController.showErrorToast("Download failed: $message")
            if (prefs.downloadNotificationsEnabled) {
                notificationHelper.showTransferFailed(taskId.hashCode(), "Download failed", "${latest.fileName}: $message")
            }
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        } finally {
            runCatching { transferRepository.onWorkerFinished(completedTaskId = taskId, isUpload = false) }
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
        const val KEY_TASK_ID = "download_task_id"
    }
}
