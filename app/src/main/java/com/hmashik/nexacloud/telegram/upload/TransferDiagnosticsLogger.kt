package com.hmashik.nexacloud.telegram.upload

import android.os.Build
import com.hmashik.nexacloud.BuildConfig
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.domain.model.UploadTask
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

data class TransferTransitionEvent(
    val timestampMs: Long,
    val taskId: String,
    val fileName: String,
    val requestId: String,
    val fromStage: String,
    val toStage: String,
    val status: String,
    val telegramFileId: Int = 0,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val tdlibErrorCode: Int? = null,
    val tdlibErrorMessage: String? = null,
    val note: String = ""
)

@Singleton
class TransferDiagnosticsLogger @Inject constructor() {

    private val lock = Any()
    private val transitions = ArrayDeque<TransferTransitionEvent>(MAX_TRANSITION_EVENTS)
    private val failureSnapshots = ArrayDeque<Pair<Long, UploadDiagnosticSnapshot>>(MAX_FAILURE_SNAPSHOTS)

    fun recordTransition(
        taskId: String,
        fileName: String,
        requestId: String = "",
        fromStage: String,
        toStage: String,
        status: String,
        telegramFileId: Int = 0,
        telegramChatId: Long = 0L,
        telegramMessageId: Long = 0L,
        tdlibErrorCode: Int? = null,
        tdlibErrorMessage: String? = null,
        note: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val event = TransferTransitionEvent(
            timestampMs = timestampMs,
            taskId = taskId,
            fileName = fileName,
            requestId = requestId,
            fromStage = fromStage,
            toStage = toStage,
            status = status,
            telegramFileId = telegramFileId,
            telegramChatId = telegramChatId,
            telegramMessageId = telegramMessageId,
            tdlibErrorCode = tdlibErrorCode,
            tdlibErrorMessage = tdlibErrorMessage,
            note = note
        )
        synchronized(lock) {
            if (transitions.size >= MAX_TRANSITION_EVENTS) {
                transitions.removeFirst()
            }
            transitions.addLast(event)
        }
    }

    fun recordFailureSnapshot(snapshot: UploadDiagnosticSnapshot, timestampMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            if (failureSnapshots.size >= MAX_FAILURE_SNAPSHOTS) {
                failureSnapshots.removeFirst()
            }
            failureSnapshots.addLast(timestampMs to snapshot)
        }
    }

    fun getTransitionsSnapshot(): List<TransferTransitionEvent> = synchronized(lock) {
        transitions.toList()
    }

    fun getFailureSnapshots(): List<Pair<Long, UploadDiagnosticSnapshot>> = synchronized(lock) {
        failureSnapshots.toList()
    }

    fun clear() {
        synchronized(lock) {
            transitions.clear()
            failureSnapshots.clear()
        }
    }

    fun buildReport(
        uploads: List<UploadTask>,
        downloads: List<DownloadTask>,
        tdlibLogs: List<String>,
        connectionStatus: String,
        wifiOnlyUploads: Boolean,
        maxConcurrentUploads: Int,
        maxConcurrentDownloads: Int,
        generatedAtMs: Long = System.currentTimeMillis()
    ): String = formatDiagnosticReport(
        uploads = uploads,
        downloads = downloads,
        transitions = getTransitionsSnapshot(),
        failureSnapshots = getFailureSnapshots(),
        tdlibLogs = tdlibLogs,
        connectionStatus = connectionStatus,
        wifiOnlyUploads = wifiOnlyUploads,
        maxConcurrentUploads = maxConcurrentUploads,
        maxConcurrentDownloads = maxConcurrentDownloads,
        generatedAtMs = generatedAtMs
    )

    companion object {
        private const val MAX_TRANSITION_EVENTS = 600
        private const val MAX_FAILURE_SNAPSHOTS = 200

        private fun formatUtc(timestampMs: Long): String {
            if (timestampMs <= 0L) return "n/a"
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS 'UTC'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(timestampMs))
        }

        fun formatTransitionLine(event: TransferTransitionEvent): String = buildString {
            append('[').append(formatUtc(event.timestampMs)).append("] ")
            append("task=").append(event.taskId)
            append(" file=\"").append(event.fileName).append('"')
            if (event.requestId.isNotBlank()) {
                append(" req=").append(event.requestId)
            }
            append(" | ").append(event.fromStage).append(" -> ").append(event.toStage)
            append(" (status=").append(event.status).append(')')
            if (event.telegramFileId > 0) append(" tdFileId=").append(event.telegramFileId)
            if (event.telegramChatId != 0L) append(" chatId=").append(event.telegramChatId)
            if (event.telegramMessageId != 0L) append(" msgId=").append(event.telegramMessageId)
            if (event.tdlibErrorCode != null || !event.tdlibErrorMessage.isNullOrBlank()) {
                append(" | tdError=[")
                append(event.tdlibErrorCode ?: "none")
                append("] ")
                append(event.tdlibErrorMessage ?: "none")
            }
            if (event.note.isNotBlank()) {
                append(" | note=").append(event.note)
            }
        }

        fun formatDiagnosticReport(
            uploads: List<UploadTask>,
            downloads: List<DownloadTask>,
            transitions: List<TransferTransitionEvent>,
            failureSnapshots: List<Pair<Long, UploadDiagnosticSnapshot>>,
            tdlibLogs: List<String>,
            connectionStatus: String,
            wifiOnlyUploads: Boolean,
            maxConcurrentUploads: Int,
            maxConcurrentDownloads: Int,
            generatedAtMs: Long = System.currentTimeMillis()
        ): String = buildString {
            appendLine("============================================================")
            appendLine("NEXACLOUD TRANSFER & TDLIB DIAGNOSTIC LOG")
            appendLine("============================================================")
            appendLine("Generated: ${formatUtc(generatedAtMs)}")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Telegram Connection: $connectionStatus")
            appendLine("Settings: wifiOnlyUploads=$wifiOnlyUploads, maxConcurrentUploads=$maxConcurrentUploads, maxConcurrentDownloads=$maxConcurrentDownloads")
            appendLine()

            val activeUploads = uploads.count {
                it.status == TransferStatus.RUNNING ||
                    it.status == TransferStatus.QUEUED ||
                    it.status == TransferStatus.WAITING_FOR_NETWORK
            }
            val failedUploads = uploads.count { it.status == TransferStatus.FAILED }
            val syncPendingUploads = uploads.count {
                it.status == TransferStatus.COMPLETED && it.isTelegramConfirmed && !it.metadataSyncSucceeded
            }
            val confirmedUploads = uploads.count { it.isConfirmedSuccess }

            appendLine("---- SUMMARY ----")
            appendLine("Uploads: total=${uploads.size}, active=$activeUploads, confirmedSuccess=$confirmedUploads, telegramConfirmedSyncPending=$syncPendingUploads, failed=$failedUploads")
            appendLine("Downloads: total=${downloads.size}, active=${downloads.count { it.status == TransferStatus.RUNNING || it.status == TransferStatus.QUEUED || it.status == TransferStatus.WAITING_FOR_NETWORK }}, failed=${downloads.count { it.status == TransferStatus.FAILED }}")
            appendLine("Recorded State Transitions: ${transitions.size}")
            appendLine("Recorded Failure Snapshots: ${failureSnapshots.size}")
            appendLine("TDLib Log Lines: ${tdlibLogs.size}")
            appendLine()

            appendLine("---- UPLOAD TASKS & DIAGNOSTICS (${uploads.size}) ----")
            if (uploads.isEmpty()) {
                appendLine("(none)")
            } else {
                uploads.forEachIndexed { idx, task ->
                    appendLine(
                        "[#${idx + 1}] id=${task.id} | file=\"${task.fileName}\" (${task.totalBytes} bytes, mime=${task.mimeType}) | " +
                            "status=${task.status.name} | stage=${task.uploadStage.name} | failedStage=${task.failedStage?.name ?: "none"}"
                    )
                    appendLine(
                        "     bytes=${task.uploadedBytes}/${task.totalBytes} | speed=${task.bytesPerSecond} B/s | " +
                            "requestId=${task.uploadRequestId.ifBlank { "none" }} | tdlibFileId=${task.telegramFileId} | " +
                            "chatId=${task.telegramChatId} | messageId=${task.telegramMessageId}"
                    )
                    appendLine(
                        "     msgSent=${task.messageSubmissionStarted} | msgReturned=${task.telegramMessageReturned} | " +
                            "metadataSyncSucceeded=${task.metadataSyncSucceeded} | tdlibErrorCode=${task.tdlibErrorCode ?: "none"} | " +
                            "tdlibErrorMessage=\"${task.tdlibErrorMessage ?: "none"}\""
                    )
                    if (!task.errorMessage.isNullOrBlank()) {
                        appendLine("     errorMessage=\"${task.errorMessage}\"")
                    }
                    appendLine("     createdAt=${formatUtc(task.createdAt)} | updatedAt=${formatUtc(task.updatedAt)}")
                }
            }
            appendLine()

            appendLine("---- FAILURE DIAGNOSTIC SNAPSHOTS (${failureSnapshots.size}) ----")
            if (failureSnapshots.isEmpty()) {
                appendLine("(none recorded in current session)")
            } else {
                failureSnapshots.forEach { (ts, snap) ->
                    appendLine("[${formatUtc(ts)}] ${TelegramUploadService.formatDiagnosticLog(snap)}")
                }
            }
            appendLine()

            appendLine("---- STATE MACHINE TRANSITIONS (${transitions.size}) ----")
            if (transitions.isEmpty()) {
                appendLine("(none recorded in current session)")
            } else {
                transitions.forEach { ev ->
                    appendLine(formatTransitionLine(ev))
                }
            }
            appendLine()

            appendLine("---- DOWNLOAD TASKS (${downloads.size}) ----")
            if (downloads.isEmpty()) {
                appendLine("(none)")
            } else {
                downloads.forEachIndexed { idx, dl ->
                    appendLine(
                        "[#${idx + 1}] id=${dl.id} | file=\"${dl.fileName}\" (${dl.downloadedBytes}/${dl.totalBytes} bytes) | " +
                            "status=${dl.status.name} | tdFileId=${dl.telegramFileId} | chatId=${dl.telegramChatId} | " +
                            "msgId=${dl.telegramMessageId} | err=\"${dl.errorMessage ?: "none"}\""
                    )
                }
            }
            appendLine()

            appendLine("---- TDLIB INTERNAL DIAGNOSTIC LOGS (${tdlibLogs.size}) ----")
            if (tdlibLogs.isEmpty()) {
                appendLine("(none captured)")
            } else {
                tdlibLogs.forEach { line -> appendLine(line) }
            }
            appendLine("============================================================")
        }
    }
}
