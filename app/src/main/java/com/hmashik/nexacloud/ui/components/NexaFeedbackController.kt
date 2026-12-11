package com.hmashik.nexacloud.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

enum class FeedbackToastType {
    SUCCESS,
    ERROR,
    WARNING,
    INFO,
    UPLOADING,
    DOWNLOADING,
    SYNC,
    NETWORK,
    DELETE,
    RESTORE
}

data class FeedbackToastState(
    val id: String = UUID.randomUUID().toString(),
    val type: FeedbackToastType,
    val message: String,
    val progressPercent: Int? = null
)

data class FeedbackSuccessDialogState(
    val title: String,
    val message: String
)

data class FeedbackAlertDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String = "OK",
    val isDestructive: Boolean = false,
    val onConfirm: (() -> Unit)? = null
)

data class FeedbackSyncDialogState(
    val stats: com.hmashik.nexacloud.domain.model.CloudSyncStats,
    val onRetry: (() -> Unit)? = null
)

data class OperationProgressState(
    val title: String,
    val subject: String,
    val processedItems: Int,
    val totalItems: Int,
    val currentItemName: String,
    val isDestructive: Boolean = false
)

@Singleton
class NexaFeedbackController @Inject constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _toast = MutableStateFlow<FeedbackToastState?>(null)
    val toast: StateFlow<FeedbackToastState?> = _toast.asStateFlow()

    private val _successDialog = MutableStateFlow<FeedbackSuccessDialogState?>(null)
    val successDialog: StateFlow<FeedbackSuccessDialogState?> = _successDialog.asStateFlow()

    private val _alertDialog = MutableStateFlow<FeedbackAlertDialogState?>(null)
    val alertDialog: StateFlow<FeedbackAlertDialogState?> = _alertDialog.asStateFlow()

    private val _syncDialog = MutableStateFlow<FeedbackSyncDialogState?>(null)
    val syncDialog: StateFlow<FeedbackSyncDialogState?> = _syncDialog.asStateFlow()

    private val _operationProgress = MutableStateFlow<OperationProgressState?>(null)
    val operationProgress: StateFlow<OperationProgressState?> = _operationProgress.asStateFlow()

    private var dismissJob: Job? = null
    private var lastToastSignature: String? = null
    private var lastToastTimestampMs: Long = 0L
    internal var clockMs: () -> Long = { System.currentTimeMillis() }

    fun showUploadingToast(message: String = "Uploading…", progressPercent: Int? = null) {
        showProgressToast(FeedbackToastType.UPLOADING, message, progressPercent)
    }

    fun showUploadToast(message: String = "Uploading…", progressPercent: Int? = null) {
        showUploadingToast(message, progressPercent)
    }

    fun showDownloadingToast(message: String = "Downloading…", progressPercent: Int? = null) {
        showProgressToast(FeedbackToastType.DOWNLOADING, message, progressPercent)
    }

    fun showDownloadToast(message: String = "Downloading…", progressPercent: Int? = null) {
        showDownloadingToast(message, progressPercent)
    }

    private fun showProgressToast(
        type: FeedbackToastType,
        message: String,
        progressPercent: Int?
    ) {
        dismissJob?.cancel()
        val clean = message.trim()
        if (clean.isEmpty()) return
        lastToastSignature = "${type.name}:$clean"
        lastToastTimestampMs = clockMs()
        _toast.value = FeedbackToastState(
            id = _toast.value?.takeIf { it.type == type && it.message == clean }?.id ?: UUID.randomUUID().toString(),
            type = type,
            message = clean,
            progressPercent = progressPercent
        )
    }

    fun showSuccessToast(message: String, durationMs: Long = 2800L) {
        showAutoDismissToast(FeedbackToastType.SUCCESS, message, durationMs)
    }

    fun showErrorToast(message: String, durationMs: Long = ERROR_DURATION_MS) {
        showAutoDismissToast(FeedbackToastType.ERROR, message, maxOf(durationMs, ERROR_DURATION_MS))
    }

    fun showWarningToast(message: String, durationMs: Long = WARNING_DURATION_MS) {
        showAutoDismissToast(FeedbackToastType.WARNING, message, maxOf(durationMs, WARNING_DURATION_MS))
    }

    fun showInfoToast(message: String, durationMs: Long = 2800L) {
        showAutoDismissToast(FeedbackToastType.INFO, message, durationMs)
    }

    fun showSyncToast(message: String, progressPercent: Int? = null, durationMs: Long = 2800L) {
        if (progressPercent != null) {
            showProgressToast(FeedbackToastType.SYNC, message, progressPercent)
        } else {
            showAutoDismissToast(FeedbackToastType.SYNC, message, durationMs)
        }
    }

    fun showOperationProgress(
        title: String,
        subject: String,
        processedItems: Int,
        totalItems: Int,
        currentItemName: String,
        isDestructive: Boolean = false
    ) {
        _operationProgress.value = OperationProgressState(
            title = title,
            subject = subject,
            processedItems = processedItems.coerceAtLeast(0),
            totalItems = totalItems.coerceAtLeast(1),
            currentItemName = currentItemName,
            isDestructive = isDestructive
        )
    }

    fun dismissOperationProgress() {
        _operationProgress.value = null
    }

    fun showNetworkToast(message: String, durationMs: Long = 3200L) {
        showAutoDismissToast(FeedbackToastType.NETWORK, message, durationMs)
    }

    fun showDeleteToast(message: String, durationMs: Long = 3000L) {
        showAutoDismissToast(FeedbackToastType.DELETE, message, durationMs)
    }

    fun showRestoreToast(message: String, durationMs: Long = 2800L) {
        showAutoDismissToast(FeedbackToastType.RESTORE, message, durationMs)
    }

    private fun showAutoDismissToast(
        type: FeedbackToastType,
        message: String,
        durationMs: Long
    ) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        val signature = "${type.name}:$clean"
        val now = clockMs()
        if (signature == lastToastSignature && (now - lastToastTimestampMs) < DEDUPE_WINDOW_MS && _toast.value != null) {
            return
        }
        lastToastSignature = signature
        lastToastTimestampMs = now

        dismissJob?.cancel()
        val id = UUID.randomUUID().toString()
        _toast.value = FeedbackToastState(id = id, type = type, message = clean)
        dismissJob = scope.launch {
            delay(durationMs)
            if (_toast.value?.id == id) {
                _toast.value = null
            }
        }
    }

    fun dismissToast() {
        dismissJob?.cancel()
        _toast.value = null
    }

    fun showSuccessDialog(title: String, message: String) {
        _successDialog.value = FeedbackSuccessDialogState(title, message)
    }

    fun dismissSuccessDialog() {
        _successDialog.value = null
    }

    fun showAlertDialog(
        title: String,
        message: String,
        confirmLabel: String = "OK",
        isDestructive: Boolean = false,
        onConfirm: (() -> Unit)? = null
    ) {
        _alertDialog.value = FeedbackAlertDialogState(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            isDestructive = isDestructive,
            onConfirm = onConfirm
        )
    }

    fun dismissAlertDialog() {
        _alertDialog.value = null
    }

    fun showSyncSuccessDialog(
        stats: com.hmashik.nexacloud.domain.model.CloudSyncStats,
        onRetry: (() -> Unit)? = null
    ) {
        _syncDialog.value = FeedbackSyncDialogState(stats = stats, onRetry = onRetry)
    }

    fun dismissSyncDialog() {
        _syncDialog.value = null
    }

    companion object {
        const val DEDUPE_WINDOW_MS = 1200L
        const val ERROR_DURATION_MS = 4500L
        const val WARNING_DURATION_MS = 3500L
    }
}
