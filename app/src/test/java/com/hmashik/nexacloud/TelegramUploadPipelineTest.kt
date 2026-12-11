package com.hmashik.nexacloud

import com.hmashik.nexacloud.data.local.UploadTaskEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.telegram.client.TdLibException
import com.hmashik.nexacloud.telegram.upload.TelegramUploadException
import com.hmashik.nexacloud.telegram.upload.TelegramUploadService
import com.hmashik.nexacloud.telegram.upload.TransferDiagnosticsLogger
import com.hmashik.nexacloud.telegram.upload.UploadDiagnosticSnapshot
import com.hmashik.nexacloud.telegram.upload.UploadFailureKind
import com.hmashik.nexacloud.ui.components.SpeedHistoryTracker
import com.hmashik.nexacloud.ui.components.ThroughputSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramUploadPipelineTest {

    @Test
    fun sizeLimitValidation_enforcesAccountTierForSmallMediumAndLargeFiles() {
        val smallBytes = 128L * 1024L // 128 KB
        val mediumBytes = 50L * 1024L * 1024L // 50 MB
        val under2Gb = 1800L * 1024L * 1024L // 1800 MiB
        val between2And4Gb = 2500L * 1024L * 1024L // 2500 MiB
        val under4Gb = 3900L * 1024L * 1024L // 3900 MiB
        val over4Gb = 4500L * 1024L * 1024L // 4500 MiB

        assertTrue(TelegramUploadService.validateFileSizeForAccount(smallBytes, isPremium = false).allowed)
        assertTrue(TelegramUploadService.validateFileSizeForAccount(mediumBytes, isPremium = false).allowed)
        assertTrue(TelegramUploadService.validateFileSizeForAccount(under2Gb, isPremium = false).allowed)

        val standardOver2Gb = TelegramUploadService.validateFileSizeForAccount(between2And4Gb, isPremium = false)
        assertFalse(standardOver2Gb.allowed)
        assertTrue(standardOver2Gb.message.orEmpty().contains("2 GB"))

        assertTrue(TelegramUploadService.validateFileSizeForAccount(between2And4Gb, isPremium = true).allowed)
        assertTrue(TelegramUploadService.validateFileSizeForAccount(under4Gb, isPremium = true).allowed)

        val premiumOver4Gb = TelegramUploadService.validateFileSizeForAccount(over4Gb, isPremium = true)
        assertFalse(premiumOver4Gb.allowed)
        assertTrue(premiumOver4Gb.message.orEmpty().contains("4 GB"))
    }

    @Test
    fun clampInProgressBytes_preventsPremature100PercentUntilCompletedFlagIsTrue() {
        val total = 500_000_000L
        assertEquals(total - 1L, TelegramUploadService.clampInProgressBytes(total, total, isCompleted = false))
        assertEquals(total - 1L, TelegramUploadService.clampInProgressBytes(total + 1024L, total, isCompleted = false))
        assertEquals(0L, TelegramUploadService.clampInProgressBytes(1L, 1L, isCompleted = false))
        assertEquals(total, TelegramUploadService.clampInProgressBytes(total, total, isCompleted = true))
    }

    @Test
    fun uploadStageStateMachine_distinguishesUploadCompleteFromConfirmedSuccess() {
        val ordered = listOf(
            UploadStage.QUEUED,
            UploadStage.PREPARING,
            UploadStage.UPLOADING,
            UploadStage.UPLOAD_COMPLETE,
            UploadStage.SENDING_TELEGRAM_MESSAGE,
            UploadStage.TELEGRAM_CONFIRMED,
            UploadStage.METADATA_SYNCING,
            UploadStage.SUCCESS
        )
        assertEquals(ordered, UploadStage.entries)

        assertFalse(UploadStage.QUEUED.hasCompletedByteTransfer())
        assertFalse(UploadStage.PREPARING.hasCompletedByteTransfer())
        assertFalse(UploadStage.UPLOADING.hasCompletedByteTransfer())
        assertTrue(UploadStage.UPLOAD_COMPLETE.hasCompletedByteTransfer())
        assertTrue(UploadStage.SENDING_TELEGRAM_MESSAGE.hasCompletedByteTransfer())
        assertTrue(UploadStage.TELEGRAM_CONFIRMED.hasCompletedByteTransfer())
        assertTrue(UploadStage.METADATA_SYNCING.hasCompletedByteTransfer())
        assertTrue(UploadStage.SUCCESS.hasCompletedByteTransfer())

        // Reached 100% bytes (UPLOAD_COMPLETE) and started SendMessage, then failed before confirmation
        val bytesCompleteFailedAtMessage = UploadTask(
            id = "up_1",
            fileUuid = "uuid_1",
            fileName = "archive.zip",
            mimeType = "application/zip",
            totalBytes = 10_000L,
            uploadedBytes = 10_000L,
            bytesPerSecond = 0L,
            status = TransferStatus.FAILED,
            folderId = "root",
            sourceUri = "/tmp/archive.zip",
            localTempPath = "",
            sha256 = "abc",
            telegramFileId = 42,
            telegramChatId = 777L,
            telegramMessageId = 0L,
            uploadStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            tdlibErrorCode = 403,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            messageSubmissionStarted = true,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false
        )
        assertTrue(bytesCompleteFailedAtMessage.isUploadBytesComplete)
        assertFalse(bytesCompleteFailedAtMessage.isTelegramConfirmed)
        assertFalse(bytesCompleteFailedAtMessage.isConfirmedSuccess)
        assertNull(bytesCompleteFailedAtMessage.etaSeconds)

        // Confirmed on Telegram, metadata sync failed -> NOT marked failed, confirmed on Telegram, not full SUCCESS yet
        val metadataSyncPendingTask = bytesCompleteFailedAtMessage.copy(
            status = TransferStatus.COMPLETED,
            telegramMessageId = 999L,
            uploadStage = UploadStage.TELEGRAM_CONFIRMED,
            failedStage = UploadStage.METADATA_SYNCING,
            telegramMessageReturned = true,
            metadataSyncSucceeded = false
        )
        assertTrue(metadataSyncPendingTask.isTelegramConfirmed)
        assertFalse(metadataSyncPendingTask.isConfirmedSuccess)

        // Active UPLOADING computes ETA; UPLOAD_COMPLETE does not
        val uploadingTask = bytesCompleteFailedAtMessage.copy(
            status = TransferStatus.RUNNING,
            uploadedBytes = 5_000L,
            bytesPerSecond = 1_000L,
            uploadStage = UploadStage.UPLOADING,
            failedStage = null
        )
        assertEquals(5L, uploadingTask.etaSeconds)
        assertNull(uploadingTask.copy(uploadStage = UploadStage.UPLOAD_COMPLETE).etaSeconds)
    }

    @Test
    fun buildNexaFileCaption_neverExceedsTelegram1024LimitAndPreservesUuid() {
        val longName = "VeryLongDocumentName_" + "x".repeat(400) + ".pdf"
        val longPath = (1..40).joinToString("/") { "SubFolder_$it" }
        val caption = TelegramUploadService.buildNexaFileCaption(
            fileUuid = "uuid-test-1234",
            folderId = "folder_abc",
            parentFolderId = "root",
            displayName = longName,
            mimeType = "application/pdf",
            sizeBytes = 123_456_789L,
            sha256 = "deadbeef",
            folderPath = longPath,
            timestampMs = 1700000000000L
        )
        assertTrue(caption.length <= TelegramUploadService.MAX_CAPTION_LENGTH)
        assertTrue(caption.startsWith("#NEXACLOUD_FILE v1"))
        assertTrue(caption.contains("id:uuid-test-1234"))
    }

    @Test
    fun tdlibErrorClassification_separatesFloodWaitTimeoutNetworkAuthAndApiErrors() {
        assertEquals(UploadFailureKind.FLOOD_WAIT, TelegramUploadService.classifyTdLibError(429, "FLOOD_WAIT_35"))
        assertEquals(UploadFailureKind.TIMEOUT, TelegramUploadService.classifyTdLibError(408, "Request timeout"))
        assertEquals(UploadFailureKind.NETWORK_INTERRUPTED, TelegramUploadService.classifyTdLibError(-1, "Connection reset by peer"))
        assertEquals(UploadFailureKind.AUTH_ERROR, TelegramUploadService.classifyTdLibError(401, "UNAUTHORIZED"))
        assertEquals(UploadFailureKind.FILE_TOO_LARGE, TelegramUploadService.classifyTdLibError(413, "FILE_TOO_BIG"))
        assertEquals(UploadFailureKind.TELEGRAM_API_ERROR, TelegramUploadService.classifyTdLibError(400, "CHAT_WRITE_FORBIDDEN"))

        val floodMsg = TelegramUploadService.formatUserFacingTdError(429, "FLOOD_WAIT_35")
        assertTrue(floodMsg.contains("FLOOD_WAIT_35"))
        assertTrue(floodMsg.contains("35s"))

        assertEquals(
            UploadFailureKind.FLOOD_WAIT,
            TelegramUploadService.classifyThrowable(TdLibException(429, "FLOOD_WAIT_12", "FLOOD_WAIT_12"))
        )
        assertEquals(
            UploadFailureKind.LOCAL_FILE_ERROR,
            TelegramUploadService.classifyThrowable(SecurityException("Permission denied"))
        )
        val diag = UploadDiagnosticSnapshot(
            fileName = "clip.mp4",
            fileSize = 1024L,
            telegramFileId = 7,
            telegramChatId = 1L,
            uploadRequestId = "r1",
            currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            tdlibErrorCode = 408,
            tdlibErrorMessage = "TIMEOUT",
            messageSubmissionStarted = true,
            telegramMessageId = 0L,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false
        )
        assertEquals(
            UploadFailureKind.TIMEOUT,
            TelegramUploadService.classifyThrowable(
                TelegramUploadException(
                    kind = UploadFailureKind.TIMEOUT,
                    failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
                    tdlibErrorCode = 408,
                    tdlibErrorMessage = "TIMEOUT",
                    diagnostics = diag,
                    message = "Timed out"
                )
            )
        )
    }

    @Test
    fun diagnosticLog_includesAllRequiredFieldsAndPreservesOriginalTdLibError() {
        val snapshot = UploadDiagnosticSnapshot(
            fileName = "backup_video.mp4",
            fileSize = 734_003_200L,
            telegramFileId = 8123,
            telegramChatId = -1001234567890L,
            uploadRequestId = "req_ab12cd34",
            currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            tdlibErrorCode = 400,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            messageSubmissionStarted = true,
            telegramMessageId = 0L,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false
        )
        val logged = TelegramUploadService.formatDiagnosticLog(snapshot)
        assertTrue(logged.contains("backup_video.mp4"))
        assertTrue(logged.contains("734003200"))
        assertTrue(logged.contains("tdlibFileId=8123"))
        assertTrue(logged.contains("telegramChatId=-1001234567890"))
        assertTrue(logged.contains("req_ab12cd34"))
        assertTrue(logged.contains("SENDING_TELEGRAM_MESSAGE"))
        assertTrue(logged.contains("tdlibErrorCode=400"))
        assertTrue(logged.contains("CHAT_WRITE_FORBIDDEN"))
        assertTrue(logged.contains("messageSubmissionStarted=true"))
        assertTrue(logged.contains("telegramMessageReturned=false"))
        assertTrue(logged.contains("telegramMessageId=0"))
        assertTrue(logged.contains("metadataSyncSucceeded=false"))
        assertFalse(logged.contains("Telegram stopped uploading"))
    }

    @Test
    fun prepareTaskForRetry_handlesUploadingFailureMessageFailureAndMetadataFailureSafely() {
        val base = UploadTaskEntity(
            id = "up_retry",
            fileUuid = "uuid_retry",
            fileName = "dataset.tar",
            mimeType = "application/x-tar",
            totalBytes = 1_000_000L,
            uploadedBytes = 400_000L,
            bytesPerSecond = 0L,
            status = TransferStatus.FAILED.name,
            folderId = "folder1",
            sourceUri = "/tmp/dataset.tar",
            localTempPath = "",
            sha256 = "sha",
            telegramFileId = 999,
            telegramRemoteFileId = "remote_old",
            telegramChatId = -10055L,
            telegramMessageId = 0L,
            errorMessage = "Network dropped",
            uploadStage = UploadStage.UPLOADING.name,
            failedStage = UploadStage.UPLOADING.name,
            tdlibErrorCode = -1,
            tdlibErrorMessage = "Connection lost",
            messageSubmissionStarted = false,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false,
            createdAt = 1000L,
            updatedAt = 2000L
        )

        // Case A: Failed mid-transfer -> clear invalid TDLib fileId and reset bytes so retry starts clean.
        val retriedEarly = TransferRepository.prepareTaskForRetry(base, TransferStatus.QUEUED, now = 5000L)
        assertEquals(TransferStatus.QUEUED.name, retriedEarly.status)
        assertEquals(0, retriedEarly.telegramFileId)
        assertEquals("", retriedEarly.telegramRemoteFileId)
        assertEquals(0L, retriedEarly.uploadedBytes)
        assertEquals(UploadStage.QUEUED.name, retriedEarly.uploadStage)
        assertNull(retriedEarly.failedStage)
        assertNull(retriedEarly.tdlibErrorCode)

        // Case B: Bytes finished (UPLOAD_COMPLETE) but SendMessage failed -> preserve fileId + submission flag.
        val failedAtSend = base.copy(
            uploadedBytes = 1_000_000L,
            uploadStage = UploadStage.SENDING_TELEGRAM_MESSAGE.name,
            failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE.name,
            tdlibErrorCode = 429,
            tdlibErrorMessage = "FLOOD_WAIT_10",
            messageSubmissionStarted = true
        )
        val retriedSend = TransferRepository.prepareTaskForRetry(failedAtSend, TransferStatus.QUEUED, now = 6000L)
        assertEquals(TransferStatus.QUEUED.name, retriedSend.status)
        assertEquals(999, retriedSend.telegramFileId)
        assertEquals(1_000_000L, retriedSend.uploadedBytes)
        assertEquals(UploadStage.UPLOAD_COMPLETE.name, retriedSend.uploadStage)
        assertTrue(retriedSend.messageSubmissionStarted)

        // Case C: Telegram confirmed message, Firebase sync failed -> keep chatId/messageId and retry only sync.
        val confirmedSyncPending = base.copy(
            status = TransferStatus.COMPLETED.name,
            uploadedBytes = 1_000_000L,
            telegramMessageId = 55123L,
            uploadStage = UploadStage.TELEGRAM_CONFIRMED.name,
            failedStage = UploadStage.METADATA_SYNCING.name,
            messageSubmissionStarted = true,
            telegramMessageReturned = true,
            metadataSyncSucceeded = false
        )
        val retriedSync = TransferRepository.prepareTaskForRetry(confirmedSyncPending, TransferStatus.QUEUED, now = 7000L)
        assertEquals(TransferStatus.QUEUED.name, retriedSync.status)
        assertEquals(-10055L, retriedSync.telegramChatId)
        assertEquals(55123L, retriedSync.telegramMessageId)
        assertTrue(retriedSync.telegramMessageReturned)
        assertEquals(UploadStage.TELEGRAM_CONFIRMED.name, retriedSync.uploadStage)
    }

    @Test
    fun activeCounters_excludeFailedPausedCancelledAndCompletedTasks() {
        val sampleFailed = List(58) { idx ->
            UploadTask(
                id = "failed_$idx",
                fileUuid = "u_$idx",
                fileName = "f_$idx.bin",
                mimeType = "application/octet-stream",
                totalBytes = 10_000L,
                uploadedBytes = 9_999L,
                bytesPerSecond = 0L,
                status = TransferStatus.FAILED,
                folderId = "root",
                sourceUri = "/tmp/f_$idx.bin",
                localTempPath = "",
                sha256 = "s_$idx",
                failedStage = UploadStage.UPLOADING
            )
        }
        assertEquals(0, TransferRepository.countActiveUploads(sampleFailed))

        val mixed = sampleFailed + listOf(
            sampleFailed.first().copy(id = "r1", status = TransferStatus.RUNNING),
            sampleFailed.first().copy(id = "q1", status = TransferStatus.QUEUED),
            sampleFailed.first().copy(id = "w1", status = TransferStatus.WAITING_FOR_NETWORK),
            sampleFailed.first().copy(id = "p1", status = TransferStatus.PAUSED),
            sampleFailed.first().copy(id = "c1", status = TransferStatus.COMPLETED)
        )
        assertEquals(3, TransferRepository.countActiveUploads(mixed))

        val downloads = listOf(
            DownloadTask("d1", "u1", "a", "image/png", 100L, 100L, 0L, TransferStatus.FAILED, 1L, 1L, 1, "r1"),
            DownloadTask("d2", "u2", "b", "image/png", 100L, 50L, 10L, TransferStatus.RUNNING, 1L, 2L, 2, "r2")
        )
        assertEquals(1, TransferRepository.countActiveDownloads(downloads))
    }

    @Test
    fun entityDomainMapping_roundTripsUploadStageAndDiagnosticFields() {
        val original = UploadTask(
            id = "up_db_1",
            fileUuid = "uuid_db_1",
            fileName = "report.pdf",
            mimeType = "application/pdf",
            totalBytes = 25_000L,
            uploadedBytes = 24_999L,
            bytesPerSecond = 0L,
            status = TransferStatus.FAILED,
            folderId = "root",
            sourceUri = "/tmp/report.pdf",
            localTempPath = "",
            sha256 = "sha256",
            telegramFileId = 321,
            telegramRemoteFileId = "",
            telegramChatId = -100999L,
            telegramMessageId = 0L,
            errorMessage = "[400] CHAT_WRITE_FORBIDDEN",
            createdAt = 1000L,
            updatedAt = 2000L,
            uploadStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            uploadRequestId = "req_db_test",
            tdlibErrorCode = 400,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            messageSubmissionStarted = true,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false
        )
        val roundTripped = original.toEntity().toDomain()

        assertEquals(UploadStage.SENDING_TELEGRAM_MESSAGE, roundTripped.uploadStage)
        assertEquals(UploadStage.SENDING_TELEGRAM_MESSAGE, roundTripped.failedStage)
        assertEquals("req_db_test", roundTripped.uploadRequestId)
        assertEquals(400, roundTripped.tdlibErrorCode)
        assertEquals("CHAT_WRITE_FORBIDDEN", roundTripped.tdlibErrorMessage)
        assertTrue(roundTripped.messageSubmissionStarted)
        assertFalse(roundTripped.telegramMessageReturned)
        assertFalse(roundTripped.metadataSyncSucceeded)
    }

    @Test
    fun transferDiagnosticsLogger_recordsTransitionsAndBuildsExportableTxtReport() {
        val logger = TransferDiagnosticsLogger()
        logger.recordTransition(
            taskId = "up_diag_1",
            fileName = "backup.tar.gz",
            requestId = "req_900",
            fromStage = "NONE",
            toStage = UploadStage.QUEUED.name,
            status = TransferStatus.QUEUED.name,
            note = "Enqueued upload",
            timestampMs = 1_700_000_000_000L
        )
        logger.recordTransition(
            taskId = "up_diag_1",
            fileName = "backup.tar.gz",
            requestId = "req_900",
            fromStage = UploadStage.UPLOADING.name,
            toStage = UploadStage.UPLOAD_COMPLETE.name,
            status = TransferStatus.RUNNING.name,
            telegramFileId = 445,
            telegramChatId = -100777L,
            timestampMs = 1_700_000_001_000L
        )
        logger.recordTransition(
            taskId = "up_diag_1",
            fileName = "backup.tar.gz",
            requestId = "req_900",
            fromStage = UploadStage.SENDING_TELEGRAM_MESSAGE.name,
            toStage = "FAILED(SENDING_TELEGRAM_MESSAGE)",
            status = TransferStatus.FAILED.name,
            telegramFileId = 445,
            telegramChatId = -100777L,
            tdlibErrorCode = 403,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            note = "[403] CHAT_WRITE_FORBIDDEN",
            timestampMs = 1_700_000_002_000L
        )

        val snap = UploadDiagnosticSnapshot(
            fileName = "backup.tar.gz",
            fileSize = 20_480_000L,
            telegramFileId = 445,
            telegramChatId = -100777L,
            uploadRequestId = "req_900",
            currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            tdlibErrorCode = 403,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            messageSubmissionStarted = true,
            telegramMessageId = 0L,
            telegramMessageReturned = false,
            metadataSyncSucceeded = false
        )
        logger.recordFailureSnapshot(snap, timestampMs = 1_700_000_002_050L)

        val failedTask = UploadTask(
            id = "up_diag_1",
            fileUuid = "uuid_diag_1",
            fileName = "backup.tar.gz",
            mimeType = "application/gzip",
            totalBytes = 20_480_000L,
            uploadedBytes = 20_480_000L,
            bytesPerSecond = 0L,
            status = TransferStatus.FAILED,
            folderId = "root",
            sourceUri = "/tmp/backup.tar.gz",
            localTempPath = "",
            sha256 = "sha",
            telegramFileId = 445,
            telegramChatId = -100777L,
            uploadStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
            uploadRequestId = "req_900",
            tdlibErrorCode = 403,
            tdlibErrorMessage = "CHAT_WRITE_FORBIDDEN",
            messageSubmissionStarted = true,
            errorMessage = "[403] CHAT_WRITE_FORBIDDEN"
        )

        val report = logger.buildReport(
            uploads = listOf(failedTask),
            downloads = emptyList(),
            tdlibLogs = listOf("[12:00:01.000 UTC][v1] sendMessage failed: 403 CHAT_WRITE_FORBIDDEN"),
            connectionStatus = "Ready",
            wifiOnlyUploads = false,
            maxConcurrentUploads = 5,
            maxConcurrentDownloads = 5,
            generatedAtMs = 1_700_000_003_000L
        )

        assertTrue(report.contains("NEXACLOUD TRANSFER & TDLIB DIAGNOSTIC LOG"))
        assertTrue(report.contains("Recorded State Transitions: 3"))
        assertTrue(report.contains("Recorded Failure Snapshots: 1"))
        assertTrue(report.contains("UPLOADING -> UPLOAD_COMPLETE"))
        assertTrue(report.contains("SENDING_TELEGRAM_MESSAGE -> FAILED(SENDING_TELEGRAM_MESSAGE)"))
        assertTrue(report.contains("tdlibErrorCode=403"))
        assertTrue(report.contains("CHAT_WRITE_FORBIDDEN"))
        assertTrue(report.contains("sendMessage failed: 403 CHAT_WRITE_FORBIDDEN"))
    }

    @Test
    fun speedHistoryTracker_maintainsRollingWindowAndComputesNiceCeiling() {
        val tracker = SpeedHistoryTracker(maxSamples = 30)
        for (i in 1..35) {
            tracker.append(
                ThroughputSample(
                    timestampMs = i * 1000L,
                    uploadBytesPerSec = i * 100_000L,
                    downloadBytesPerSec = (i % 5) * 200_000L
                )
            )
        }
        val window = tracker.samples()
        assertEquals(30, window.size)
        assertEquals(6_000L, window.first().timestampMs)
        assertEquals(35_000L, window.last().timestampMs)
        assertEquals(3_500_000L, tracker.peakUploadBps())
        assertEquals(800_000L, tracker.peakDownloadBps())
        assertTrue(tracker.avgUploadBps() > 0L)

        assertEquals(100L * 1024L, SpeedHistoryTracker.computeNiceAxisCeiling(0L))
        assertEquals(500L * 1024L, SpeedHistoryTracker.computeNiceAxisCeiling(450L * 1024L))
        assertEquals(5L * 1024L * 1024L, SpeedHistoryTracker.computeNiceAxisCeiling(3_500_000L))
    }
}
