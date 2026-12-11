package com.hmashik.nexacloud.telegram.upload

import android.util.Log
import com.hmashik.nexacloud.domain.model.UploadStage
import com.hmashik.nexacloud.telegram.client.MessageSendEvent
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.client.TdLibException
import com.hmashik.nexacloud.telegram.client.TelegramConnectionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

data class TelegramUploadResult(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteFileId: String
)

data class UploadProgressInfo(
    val uploadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val telegramFileId: Int
)

data class UploadStageUpdate(
    val stage: UploadStage,
    val telegramFileId: Int = 0,
    val telegramRemoteFileId: String = "",
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val messageSubmissionStarted: Boolean = false,
    val telegramMessageReturned: Boolean = false
)

enum class UploadFailureKind {
    FILE_TOO_LARGE,
    LOCAL_FILE_ERROR,
    NETWORK_INTERRUPTED,
    TIMEOUT,
    FLOOD_WAIT,
    AUTH_ERROR,
    TELEGRAM_API_ERROR,
    METADATA_SYNC_ERROR,
    CANCELLED
}

data class UploadDiagnosticSnapshot(
    val fileName: String,
    val fileSize: Long,
    val telegramFileId: Int,
    val telegramChatId: Long,
    val uploadRequestId: String,
    val currentStage: UploadStage,
    val tdlibErrorCode: Int?,
    val tdlibErrorMessage: String?,
    val messageSubmissionStarted: Boolean,
    val telegramMessageId: Long,
    val telegramMessageReturned: Boolean,
    val metadataSyncSucceeded: Boolean
)

class TelegramUploadException(
    val kind: UploadFailureKind,
    val failedStage: UploadStage,
    val tdlibErrorCode: Int? = null,
    val tdlibErrorMessage: String? = null,
    val diagnostics: UploadDiagnosticSnapshot,
    override val message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

data class SizeLimitValidationResult(
    val allowed: Boolean,
    val maxAllowedBytes: Long,
    val isPremium: Boolean,
    val message: String? = null
)

@Singleton
class TelegramUploadService @Inject constructor(
    private val clientManager: TdLibClientManager,
    private val diagnosticsLogger: TransferDiagnosticsLogger
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun uploadToSavedMessages(
        localFilePath: String,
        displayName: String,
        fileUuid: String,
        sha256: String,
        folderPath: String = "",
        onProgress: suspend (UploadProgressInfo) -> Unit
    ): TelegramUploadResult = uploadToDestination(
        targetChatId = null,
        localFilePath = localFilePath,
        displayName = displayName,
        fileUuid = fileUuid,
        sha256 = sha256,
        folderPath = folderPath,
        onProgress = onProgress
    )

    suspend fun uploadToDestination(
        targetChatId: Long?,
        localFilePath: String,
        displayName: String,
        fileUuid: String,
        sha256: String,
        folderPath: String = "",
        folderId: String = "root",
        parentFolderId: String = "root",
        mimeType: String = "application/octet-stream",
        uploadRequestId: String = "",
        existingTelegramFileId: Int = 0,
        previousMessageSubmissionStarted: Boolean = false,
        onStageUpdate: suspend (UploadStageUpdate) -> Unit = {},
        onProgress: suspend (UploadProgressInfo) -> Unit
    ): TelegramUploadResult {
        val safeName = displayName.replace("\n", " ").trim().ifBlank { "file" }
        val requestId = uploadRequestId.ifBlank { "req_${fileUuid.take(8)}_${System.currentTimeMillis()}" }

        var currentStage = UploadStage.PREPARING
        var trackedFileId = 0
        var resolvedChatId = targetChatId ?: 0L
        var messageSubmissionStarted = previousMessageSubmissionStarted
        var telegramMessageId = 0L
        var telegramMessageReturned = false

        fun snapshot(errorCode: Int? = null, errorMessage: String? = null): UploadDiagnosticSnapshot =
            UploadDiagnosticSnapshot(
                fileName = safeName,
                fileSize = runCatching { File(localFilePath).length() }.getOrDefault(0L),
                telegramFileId = trackedFileId,
                telegramChatId = resolvedChatId,
                uploadRequestId = requestId,
                currentStage = currentStage,
                tdlibErrorCode = errorCode,
                tdlibErrorMessage = errorMessage,
                messageSubmissionStarted = messageSubmissionStarted,
                telegramMessageId = telegramMessageId,
                telegramMessageReturned = telegramMessageReturned,
                metadataSyncSucceeded = false
            )

        fun recordFailure(snap: UploadDiagnosticSnapshot, cause: Throwable? = null) {
            diagnosticsLogger.recordFailureSnapshot(snap)
            logFailureDiagnostics(snap, cause)
        }

        onStageUpdate(UploadStageUpdate(stage = UploadStage.PREPARING))

        val file = File(localFilePath)
        if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
            val reason = if (!file.exists()) {
                "Local upload file no longer exists at \"$localFilePath\"."
            } else if (!file.canRead()) {
                "Local upload file is not readable (permission lost or unmounted)."
            } else {
                "Local upload file is empty (0 bytes)."
            }
            val snap = snapshot(errorCode = 400, errorMessage = reason)
            recordFailure(snap)
            throw TelegramUploadException(
                kind = UploadFailureKind.LOCAL_FILE_ERROR,
                failedStage = UploadStage.PREPARING,
                tdlibErrorCode = 400,
                tdlibErrorMessage = reason,
                diagnostics = snap,
                message = reason
            )
        }
        val fileLength = file.length()

        if (!clientManager.ensureInitialized()) {
            val errMsg = clientManager.clientInitError.value ?: "TDLib client is not initialized."
            val snap = snapshot(errorCode = 500, errorMessage = errMsg)
            recordFailure(snap)
            throw TelegramUploadException(
                kind = UploadFailureKind.AUTH_ERROR,
                failedStage = UploadStage.PREPARING,
                tdlibErrorCode = 500,
                tdlibErrorMessage = errMsg,
                diagnostics = snap,
                message = errMsg
            )
        }

        val authState = clientManager.authorizationState.value
        if (authState != null && authState !is TdApi.AuthorizationStateReady) {
            val authMsg = "Telegram session is not ready (${authState.javaClass.simpleName})."
            val snap = snapshot(errorCode = 401, errorMessage = authMsg)
            recordFailure(snap)
            throw TelegramUploadException(
                kind = UploadFailureKind.AUTH_ERROR,
                failedStage = UploadStage.PREPARING,
                tdlibErrorCode = 401,
                tdlibErrorMessage = authMsg,
                diagnostics = snap,
                message = authMsg
            )
        }

        // Check account-specific Telegram file size limit before starting upload (2000 MiB vs 4000 MiB Premium)
        val isPremium = clientManager.isCurrentUserPremium()
        val limitCheck = validateFileSizeForAccount(fileLength, isPremium)
        if (!limitCheck.allowed) {
            val msg = limitCheck.message ?: "File exceeds Telegram account single-file limit."
            val snap = snapshot(errorCode = 413, errorMessage = msg)
            recordFailure(snap)
            throw TelegramUploadException(
                kind = UploadFailureKind.FILE_TOO_LARGE,
                failedStage = UploadStage.PREPARING,
                tdlibErrorCode = 413,
                tdlibErrorMessage = msg,
                diagnostics = snap,
                message = msg
            )
        }

        resolvedChatId = if (targetChatId == null || targetChatId == 0L) {
            try {
                clientManager.getOrCreateRootStorageGroup().getOrElse {
                    clientManager.ensureSavedMessagesChatId()
                }
            } catch (t: Throwable) {
                val tdEx = t as? TdLibException
                val kind = classifyThrowable(t)
                val msg = tdEx?.rawMessage?.ifBlank { tdEx.message } ?: t.localizedMessage ?: "Failed to resolve Telegram storage chat."
                val snap = snapshot(errorCode = tdEx?.code, errorMessage = msg)
                recordFailure(snap, t)
                throw TelegramUploadException(
                    kind = kind,
                    failedStage = UploadStage.PREPARING,
                    tdlibErrorCode = tdEx?.code,
                    tdlibErrorMessage = msg,
                    diagnostics = snap,
                    message = tdEx?.let { formatUserFacingTdError(it.code, msg) } ?: msg,
                    cause = t
                )
            }
        } else {
            try {
                clientManager.sendSuspend(TdApi.GetChat(targetChatId))
                targetChatId
            } catch (t: Throwable) {
                val tdEx = t as? TdLibException
                val kind = classifyThrowable(t)
                val raw = tdEx?.rawMessage ?: t.localizedMessage ?: "Target Telegram chat inaccessible"
                val msg = "Selected Telegram storage chat ($targetChatId) unavailable: $raw"
                val snap = snapshot(errorCode = tdEx?.code, errorMessage = raw)
                recordFailure(snap, t)
                throw TelegramUploadException(
                    kind = kind,
                    failedStage = UploadStage.PREPARING,
                    tdlibErrorCode = tdEx?.code,
                    tdlibErrorMessage = raw,
                    diagnostics = snap,
                    message = msg,
                    cause = t
                )
            }
        }

        // Duplicate-message guard on retry: if a previous submission actually landed on Telegram, recover cleanly!
        if (previousMessageSubmissionStarted) {
            val alreadySentMsg = clientManager.findUploadedFileMessageInChat(resolvedChatId, fileUuid)
            if (alreadySentMsg != null && alreadySentMsg.id != 0L) {
                val existingDoc = extractDocumentFile(alreadySentMsg)
                trackedFileId = existingDoc?.id ?: existingTelegramFileId
                telegramMessageId = alreadySentMsg.id
                telegramMessageReturned = true
                currentStage = UploadStage.TELEGRAM_CONFIRMED
                onStageUpdate(
                    UploadStageUpdate(
                        stage = UploadStage.TELEGRAM_CONFIRMED,
                        telegramFileId = trackedFileId,
                        telegramRemoteFileId = existingDoc?.remote?.id.orEmpty(),
                        telegramChatId = alreadySentMsg.chatId,
                        telegramMessageId = alreadySentMsg.id,
                        messageSubmissionStarted = true,
                        telegramMessageReturned = true
                    )
                )
                return TelegramUploadResult(
                    chatId = alreadySentMsg.chatId,
                    messageId = alreadySentMsg.id,
                    fileId = trackedFileId,
                    remoteFileId = existingDoc?.remote?.id.orEmpty()
                )
            }
        }

        val captionText = buildNexaFileCaption(
            fileUuid = fileUuid,
            folderId = folderId,
            parentFolderId = parentFolderId,
            displayName = safeName,
            mimeType = mimeType,
            sizeBytes = fileLength,
            sha256 = sha256,
            folderPath = folderPath
        )

        currentStage = UploadStage.UPLOADING
        onStageUpdate(
            UploadStageUpdate(
                stage = UploadStage.UPLOADING,
                telegramChatId = resolvedChatId
            )
        )

        var phase1Completed = false
        var verifiedRemoteFileId = ""
        var useDirectMessageFallback = false

        // Validate whether an existing telegramFileId from a previous UPLOAD_COMPLETE attempt is still valid
        if (existingTelegramFileId > 0) {
            val verifiedExisting = runCatching {
                clientManager.sendSuspend(TdApi.GetFile(existingTelegramFileId))
            }.getOrNull()
            val matchesLocal = verifiedExisting != null &&
                (verifiedExisting.size == fileLength || verifiedExisting.local?.path == file.absolutePath)
            if (matchesLocal && verifiedExisting?.remote?.isUploadingCompleted == true) {
                trackedFileId = verifiedExisting.id
                verifiedRemoteFileId = verifiedExisting.remote?.id.orEmpty()
                phase1Completed = true
                currentStage = UploadStage.UPLOAD_COMPLETE
                onProgress(
                    UploadProgressInfo(
                        uploadedBytes = fileLength,
                        totalBytes = fileLength,
                        bytesPerSecond = 0L,
                        telegramFileId = trackedFileId
                    )
                )
                onStageUpdate(
                    UploadStageUpdate(
                        stage = UploadStage.UPLOAD_COMPLETE,
                        telegramFileId = trackedFileId,
                        telegramRemoteFileId = verifiedRemoteFileId,
                        telegramChatId = resolvedChatId
                    )
                )
            }
        }

        if (!phase1Completed) {
            val preFile = try {
                clientManager.sendSuspend(
                    TdApi.PreliminaryUploadFile(
                        TdApi.InputFileLocal(file.absolutePath),
                        TdApi.FileTypeDocument(),
                        32
                    )
                )
            } catch (t: Throwable) {
                val tdEx = t as? TdLibException
                val kind = classifyThrowable(t)
                val raw = tdEx?.rawMessage ?: t.localizedMessage ?: "Failed to start Telegram file upload"
                val snap = snapshot(errorCode = tdEx?.code, errorMessage = raw)
                recordFailure(snap, t)
                throw TelegramUploadException(
                    kind = kind,
                    failedStage = UploadStage.UPLOADING,
                    tdlibErrorCode = tdEx?.code,
                    tdlibErrorMessage = raw,
                    diagnostics = snap,
                    message = tdEx?.let { formatUserFacingTdError(it.code, raw) } ?: raw,
                    cause = t
                )
            }

            trackedFileId = preFile.id
            val fileChannel = if (trackedFileId > 0) clientManager.registerFileChannel(trackedFileId) else null
            phase1Completed = preFile.remote?.isUploadingCompleted == true
            if (phase1Completed) {
                verifiedRemoteFileId = preFile.remote?.id.orEmpty()
            }

            try {
                if (!phase1Completed && trackedFileId > 0 && fileChannel != null) {
                    var lastBytes = preFile.remote?.uploadedSize ?: 0L
                    var lastTimestamp = System.currentTimeMillis()
                    var lastEmitTime = 0L
                    var smoothedBps = 0L
                    var lastUpdateAt = System.currentTimeMillis()
                    var inactiveReadyChecks = 0
                    var offlineWaitChecks = 0

                    onProgress(
                        UploadProgressInfo(
                            uploadedBytes = clampInProgressBytes(lastBytes, fileLength, false),
                            totalBytes = fileLength,
                            bytesPerSecond = 0L,
                            telegramFileId = trackedFileId
                        )
                    )

                    val immediateCheck = runCatching {
                        clientManager.sendSuspend(TdApi.GetFile(trackedFileId))
                    }.getOrNull()
                    if (immediateCheck != null) {
                        fileChannel.trySend(immediateCheck)
                    }

                    while (true) {
                        if (!currentCoroutineContext().isActive) {
                            throw kotlinx.coroutines.CancellationException("Upload cancelled")
                        }
                        if (!file.exists() || !file.canRead()) {
                            val localErr = "Source file became inaccessible during upload."
                            val snap = snapshot(errorCode = 400, errorMessage = localErr)
                            recordFailure(snap)
                            throw TelegramUploadException(
                                kind = UploadFailureKind.LOCAL_FILE_ERROR,
                                failedStage = UploadStage.UPLOADING,
                                tdlibErrorCode = 400,
                                tdlibErrorMessage = localErr,
                                diagnostics = snap,
                                message = localErr
                            )
                        }

                        val received = withTimeoutOrNull(2500L) {
                            val r = fileChannel.receiveCatching()
                            if (r.isClosed) null else r.getOrNull()
                        }

                        val tdFile = received ?: runCatching {
                            clientManager.sendSuspend(TdApi.GetFile(trackedFileId))
                        }.getOrElse { err ->
                            val tdEx = err as? TdLibException
                            val raw = tdEx?.rawMessage ?: err.localizedMessage ?: "Failed polling upload state"
                            val snap = snapshot(errorCode = tdEx?.code, errorMessage = raw)
                            recordFailure(snap, err)
                            throw TelegramUploadException(
                                kind = classifyThrowable(err),
                                failedStage = UploadStage.UPLOADING,
                                tdlibErrorCode = tdEx?.code,
                                tdlibErrorMessage = raw,
                                diagnostics = snap,
                                message = tdEx?.let { formatUserFacingTdError(it.code, raw) } ?: raw,
                                cause = err
                            )
                        }

                        val remote = tdFile.remote
                        val uploaded = remote?.uploadedSize ?: 0L
                        val total = tdFile.size.takeIf { it > 0L } ?: fileLength
                        val completed = remote?.isUploadingCompleted == true
                        val nowMs = System.currentTimeMillis()
                        if (received != null || uploaded > lastBytes || completed) {
                            lastUpdateAt = nowMs
                        }

                        val elapsedMs = (nowMs - lastTimestamp).coerceAtLeast(1L)
                        if (elapsedMs >= 300L && uploaded >= lastBytes) {
                            val deltaBytes = uploaded - lastBytes
                            val instantBps = (deltaBytes * 1000L) / elapsedMs
                            smoothedBps = if (smoothedBps == 0L) instantBps else (smoothedBps * 7 + instantBps * 3) / 10
                            lastBytes = uploaded
                            lastTimestamp = nowMs
                        }

                        if (completed || nowMs - lastEmitTime >= 200L) {
                            lastEmitTime = nowMs
                            onProgress(
                                UploadProgressInfo(
                                    uploadedBytes = clampInProgressBytes(uploaded, total, completed),
                                    totalBytes = total,
                                    bytesPerSecond = if (completed) 0L else smoothedBps,
                                    telegramFileId = trackedFileId
                                )
                            )
                        }

                        if (completed) {
                            phase1Completed = true
                            verifiedRemoteFileId = remote?.id.orEmpty()
                            currentStage = UploadStage.UPLOAD_COMPLETE
                            onStageUpdate(
                                UploadStageUpdate(
                                    stage = UploadStage.UPLOAD_COMPLETE,
                                    telegramFileId = trackedFileId,
                                    telegramRemoteFileId = verifiedRemoteFileId,
                                    telegramChatId = resolvedChatId
                                )
                            )
                            break
                        }

                        val connStatus = clientManager.connectionStatus.value
                        val currentAuth = clientManager.authorizationState.value
                        if (currentAuth != null && currentAuth !is TdApi.AuthorizationStateReady) {
                            val authErr = "Telegram authorization lost during upload (${currentAuth.javaClass.simpleName})."
                            val snap = snapshot(errorCode = 401, errorMessage = authErr)
                            recordFailure(snap)
                            throw TelegramUploadException(
                                kind = UploadFailureKind.AUTH_ERROR,
                                failedStage = UploadStage.UPLOADING,
                                tdlibErrorCode = 401,
                                tdlibErrorMessage = authErr,
                                diagnostics = snap,
                                message = authErr
                            )
                        }

                        if (remote != null && !remote.isUploadingActive && !remote.isUploadingCompleted) {
                            if (connStatus == TelegramConnectionStatus.WaitingForNetwork ||
                                connStatus == TelegramConnectionStatus.Connecting ||
                                connStatus == TelegramConnectionStatus.ConnectingToProxy ||
                                connStatus == TelegramConnectionStatus.Updating
                            ) {
                                offlineWaitChecks++
                                delay(1500L)
                                if (offlineWaitChecks >= 15) {
                                    val netErr = "Network connection interrupted during upload (connection state: $connStatus)."
                                    val snap = snapshot(errorCode = -1, errorMessage = netErr)
                                    recordFailure(snap)
                                    throw TelegramUploadException(
                                        kind = UploadFailureKind.NETWORK_INTERRUPTED,
                                        failedStage = UploadStage.UPLOADING,
                                        tdlibErrorCode = -1,
                                        tdlibErrorMessage = netErr,
                                        diagnostics = snap,
                                        message = netErr
                                    )
                                }
                                continue
                            }

                            // TDLib is connected, yet preliminary upload went inactive (brief scheduler pause or finalizing at 100%):
                            // Poll with generous grace window before falling back to SendMessage(InputFileLocal)
                            inactiveReadyChecks++
                            delay(if (uploaded >= total) 1200L else 900L)
                            val verify = runCatching {
                                clientManager.sendSuspend(TdApi.GetFile(trackedFileId))
                            }.getOrNull()
                            if (verify?.remote?.isUploadingCompleted == true) {
                                onProgress(
                                    UploadProgressInfo(
                                        uploadedBytes = total,
                                        totalBytes = total,
                                        bytesPerSecond = 0L,
                                        telegramFileId = trackedFileId
                                    )
                                )
                                phase1Completed = true
                                verifiedRemoteFileId = verify.remote?.id.orEmpty()
                                currentStage = UploadStage.UPLOAD_COMPLETE
                                onStageUpdate(
                                    UploadStageUpdate(
                                        stage = UploadStage.UPLOAD_COMPLETE,
                                        telegramFileId = trackedFileId,
                                        telegramRemoteFileId = verifiedRemoteFileId,
                                        telegramChatId = resolvedChatId
                                    )
                                )
                                break
                            }
                            if (verify?.remote?.isUploadingActive == true) {
                                inactiveReadyChecks = 0
                                offlineWaitChecks = 0
                                continue
                            }
                            val maxChecksBeforeFallback = if (uploaded >= total) 10 else 6
                            if (inactiveReadyChecks >= maxChecksBeforeFallback) {
                                // PreliminaryUploadFile did not surface an explicit TdApi.Error;
                                // fall back to direct SendMessage(InputFileLocal) which handles completion OR emits UpdateMessageSendFailed with real error code/message.
                                useDirectMessageFallback = true
                                break
                            }
                        } else {
                            inactiveReadyChecks = 0
                            offlineWaitChecks = 0
                            // Guard against silent indefinite stall with zero updates for 90s while active
                            if (nowMs - lastUpdateAt >= 90_000L) {
                                val recentLog = clientManager.getRecentTdLibDiagnosticLogs().lastOrNull()
                                val timeoutMsg = buildString {
                                    append("Upload stalled with no progress for 90s at ")
                                    append(uploaded).append('/').append(total).append(" bytes.")
                                    if (!recentLog.isNullOrBlank()) append(" TDLib log: ").append(recentLog)
                                }
                                val snap = snapshot(errorCode = 408, errorMessage = timeoutMsg)
                                recordFailure(snap)
                                throw TelegramUploadException(
                                    kind = UploadFailureKind.TIMEOUT,
                                    failedStage = UploadStage.UPLOADING,
                                    tdlibErrorCode = 408,
                                    tdlibErrorMessage = timeoutMsg,
                                    diagnostics = snap,
                                    message = timeoutMsg
                                )
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                if (!phase1Completed && trackedFileId > 0) {
                    withContext(NonCancellable) {
                        cancelPreliminaryUpload(trackedFileId)
                    }
                }
                throw t
            } finally {
                if (trackedFileId > 0) {
                    clientManager.unregisterFileChannel(trackedFileId, fileChannel)
                }
            }

            if (useDirectMessageFallback && !phase1Completed && trackedFileId > 0) {
                withContext(NonCancellable) {
                    cancelPreliminaryUpload(trackedFileId)
                }
            }
        }

        // Only attach thumbnail for lightweight standard JPEG/PNG images to prevent TDLib image-decode failures
        val lowerMime = mimeType.lowercase()
        val thumbnail = if (fileLength in 1..(5L * 1024L * 1024L) &&
            (lowerMime == "image/jpeg" || lowerMime == "image/jpg" || lowerMime == "image/png")
        ) {
            TdApi.InputThumbnail(TdApi.InputFileLocal(file.absolutePath), 320, 320)
        } else null

        val inputFile: TdApi.InputFile = if (trackedFileId > 0 && phase1Completed) {
            TdApi.InputFileId(trackedFileId)
        } else {
            TdApi.InputFileLocal(file.absolutePath)
        }

        val inputContent = TdApi.InputMessageDocument(
            inputFile,
            thumbnail,
            true,
            TdApi.FormattedText(captionText, emptyArray())
        )

        // Phase 2: Submit Telegram message and confirm messageId + chatId
        if (phase1Completed) {
            currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE
            messageSubmissionStarted = true
            onStageUpdate(
                UploadStageUpdate(
                    stage = UploadStage.SENDING_TELEGRAM_MESSAGE,
                    telegramFileId = trackedFileId,
                    telegramRemoteFileId = verifiedRemoteFileId,
                    telegramChatId = resolvedChatId,
                    messageSubmissionStarted = true
                )
            )
        } else {
            // Direct SendMessage fallback uploads and commits together; stay in UPLOADING until message is confirmed
            messageSubmissionStarted = true
        }

        val oldMsgIdRef = AtomicLong(0L)
        val pendingEvents = Collections.synchronizedList(mutableListOf<MessageSendEvent>())
        val sendResultDeferred = CompletableDeferred<TelegramUploadResult>()
        val fallbackFileIdRef = AtomicLong(0L)

        fun processSendEvent(event: MessageSendEvent, targetOldId: Long) {
            when (event) {
                is MessageSendEvent.Succeeded -> {
                    if (event.oldMessageId == targetOldId) {
                        val finalFile = extractDocumentFile(event.message)
                        sendResultDeferred.complete(
                            TelegramUploadResult(
                                chatId = event.message.chatId,
                                messageId = event.message.id,
                                fileId = finalFile?.id ?: trackedFileId,
                                remoteFileId = finalFile?.remote?.id.orEmpty()
                            )
                        )
                    }
                }
                is MessageSendEvent.Failed -> {
                    if (event.oldMessageId == targetOldId) {
                        val raw = event.rawErrorMessage.ifBlank { event.errorMessage }
                        val kind = classifyTdLibError(event.errorCode, raw)
                        val failedAtStage = if (phase1Completed) UploadStage.SENDING_TELEGRAM_MESSAGE else UploadStage.UPLOADING
                        val snap = snapshot(errorCode = event.errorCode, errorMessage = raw).copy(
                            currentStage = failedAtStage,
                            messageSubmissionStarted = true
                        )
                        recordFailure(snap)
                        sendResultDeferred.completeExceptionally(
                            TelegramUploadException(
                                kind = kind,
                                failedStage = failedAtStage,
                                tdlibErrorCode = event.errorCode,
                                tdlibErrorMessage = raw,
                                diagnostics = snap,
                                message = "TDLib [${event.errorCode}] ${formatUserFacingTdError(event.errorCode, raw)}"
                            )
                        )
                    }
                }
            }
        }

        val sendJob: Job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            clientManager.messageSendEvents.collect { event ->
                val targetId = oldMsgIdRef.get()
                if (targetId == 0L) {
                    pendingEvents.add(event)
                } else {
                    processSendEvent(event, targetId)
                }
            }
        }

        val fileProgressJob: Job? = if (!phase1Completed) {
            scope.launch {
                clientManager.fileUpdates.collect { updatedFile ->
                    val targetFileId = fallbackFileIdRef.get().toInt()
                    if (targetFileId > 0 && updatedFile.id == targetFileId) {
                        val total = updatedFile.size.takeIf { it > 0L } ?: fileLength
                        val uploaded = updatedFile.remote?.uploadedSize ?: 0L
                        val completed = updatedFile.remote?.isUploadingCompleted == true
                        onProgress(
                            UploadProgressInfo(
                                uploadedBytes = clampInProgressBytes(uploaded, total, completed),
                                totalBytes = total,
                                bytesPerSecond = 0L,
                                telegramFileId = targetFileId
                            )
                        )
                        if (completed && currentStage == UploadStage.UPLOADING) {
                            currentStage = UploadStage.UPLOAD_COMPLETE
                            onStageUpdate(
                                UploadStageUpdate(
                                    stage = UploadStage.UPLOAD_COMPLETE,
                                    telegramFileId = targetFileId,
                                    telegramRemoteFileId = updatedFile.remote?.id.orEmpty(),
                                    telegramChatId = resolvedChatId,
                                    messageSubmissionStarted = true
                                )
                            )
                            currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE
                            onStageUpdate(
                                UploadStageUpdate(
                                    stage = UploadStage.SENDING_TELEGRAM_MESSAGE,
                                    telegramFileId = targetFileId,
                                    telegramRemoteFileId = updatedFile.remote?.id.orEmpty(),
                                    telegramChatId = resolvedChatId,
                                    messageSubmissionStarted = true
                                )
                            )
                        }
                    }
                }
            }
        } else null

        return try {
            val preliminaryMsg = try {
                clientManager.sendSuspend(
                    TdApi.SendMessage(
                        resolvedChatId,
                        null,
                        null,
                        null,
                        null,
                        inputContent
                    )
                )
            } catch (t: Throwable) {
                val tdEx = t as? TdLibException
                val raw = tdEx?.rawMessage ?: t.localizedMessage ?: "SendMessage failed"
                val failedAt = if (phase1Completed) UploadStage.SENDING_TELEGRAM_MESSAGE else UploadStage.UPLOADING
                val snap = snapshot(errorCode = tdEx?.code, errorMessage = raw).copy(currentStage = failedAt)
                recordFailure(snap, t)
                throw TelegramUploadException(
                    kind = classifyThrowable(t),
                    failedStage = failedAt,
                    tdlibErrorCode = tdEx?.code,
                    tdlibErrorMessage = raw,
                    diagnostics = snap,
                    message = tdEx?.let { "TDLib [${it.code}] ${formatUserFacingTdError(it.code, raw)}" } ?: raw,
                    cause = t
                )
            }

            extractDocumentFile(preliminaryMsg)?.id?.takeIf { it > 0 }?.let { msgFileId ->
                if (!phase1Completed) {
                    trackedFileId = msgFileId
                    fallbackFileIdRef.set(msgFileId.toLong())
                }
            }

            oldMsgIdRef.set(preliminaryMsg.id)
            if (preliminaryMsg.sendingState == null && preliminaryMsg.id != 0L) {
                val finalFile = extractDocumentFile(preliminaryMsg)
                sendResultDeferred.complete(
                    TelegramUploadResult(
                        chatId = preliminaryMsg.chatId,
                        messageId = preliminaryMsg.id,
                        fileId = finalFile?.id ?: trackedFileId,
                        remoteFileId = finalFile?.remote?.id.orEmpty()
                    )
                )
            } else {
                synchronized(pendingEvents) {
                    pendingEvents.forEach { ev -> processSendEvent(ev, preliminaryMsg.id) }
                    pendingEvents.clear()
                }
            }

            val awaitTimeoutMs = if (phase1Completed) 180_000L else 1_800_000L
            val result = withTimeoutOrNull(awaitTimeoutMs) {
                sendResultDeferred.await()
            } ?: run {
                // Before failing on timeout, check whether Telegram actually committed the message to chat history
                val recoveredMsg = clientManager.findUploadedFileMessageInChat(resolvedChatId, fileUuid)
                if (recoveredMsg != null && recoveredMsg.id != 0L) {
                    val docFile = extractDocumentFile(recoveredMsg)
                    TelegramUploadResult(
                        chatId = recoveredMsg.chatId,
                        messageId = recoveredMsg.id,
                        fileId = docFile?.id ?: trackedFileId,
                        remoteFileId = docFile?.remote?.id.orEmpty()
                    )
                } else {
                    val timeoutStage = if (phase1Completed) UploadStage.SENDING_TELEGRAM_MESSAGE else UploadStage.UPLOADING
                    val recentLog = clientManager.getRecentTdLibDiagnosticLogs().lastOrNull()
                    val timeoutErr = buildString {
                        append("Timed out awaiting Telegram message confirmation after ")
                        append(awaitTimeoutMs / 1000L).append("s (oldMessageId=").append(preliminaryMsg.id).append(").")
                        if (!recentLog.isNullOrBlank()) append(" TDLib log: ").append(recentLog)
                    }
                    val snap = snapshot(errorCode = 408, errorMessage = timeoutErr).copy(currentStage = timeoutStage)
                    recordFailure(snap)
                    throw TelegramUploadException(
                        kind = UploadFailureKind.TIMEOUT,
                        failedStage = timeoutStage,
                        tdlibErrorCode = 408,
                        tdlibErrorMessage = timeoutErr,
                        diagnostics = snap,
                        message = timeoutErr
                    )
                }
            }

            if (result.chatId == 0L || result.messageId == 0L) {
                val invalidErr = "Telegram did not return a valid chatId/messageId for sent document."
                val snap = snapshot(errorCode = 500, errorMessage = invalidErr).copy(
                    currentStage = UploadStage.SENDING_TELEGRAM_MESSAGE
                )
                recordFailure(snap)
                throw TelegramUploadException(
                    kind = UploadFailureKind.TELEGRAM_API_ERROR,
                    failedStage = UploadStage.SENDING_TELEGRAM_MESSAGE,
                    tdlibErrorCode = 500,
                    tdlibErrorMessage = invalidErr,
                    diagnostics = snap,
                    message = invalidErr
                )
            }

            if (!phase1Completed) {
                onProgress(
                    UploadProgressInfo(
                        uploadedBytes = fileLength,
                        totalBytes = fileLength,
                        bytesPerSecond = 0L,
                        telegramFileId = result.fileId
                    )
                )
                onStageUpdate(
                    UploadStageUpdate(
                        stage = UploadStage.UPLOAD_COMPLETE,
                        telegramFileId = result.fileId,
                        telegramRemoteFileId = result.remoteFileId,
                        telegramChatId = result.chatId,
                        messageSubmissionStarted = true
                    )
                )
            }

            currentStage = UploadStage.TELEGRAM_CONFIRMED
            telegramMessageId = result.messageId
            telegramMessageReturned = true
            onStageUpdate(
                UploadStageUpdate(
                    stage = UploadStage.TELEGRAM_CONFIRMED,
                    telegramFileId = result.fileId,
                    telegramRemoteFileId = result.remoteFileId,
                    telegramChatId = result.chatId,
                    telegramMessageId = result.messageId,
                    messageSubmissionStarted = true,
                    telegramMessageReturned = true
                )
            )
            result
        } finally {
            sendJob.cancel()
            fileProgressJob?.cancel()
        }
    }

    suspend fun verifyCompletedUploadFile(fileId: Int, expectedSizeBytes: Long, expectedPath: String? = null): Boolean {
        if (fileId <= 0) return false
        val tdFile = runCatching { clientManager.sendSuspend(TdApi.GetFile(fileId)) }.getOrNull() ?: return false
        val remoteDone = tdFile.remote?.isUploadingCompleted == true && !tdFile.remote?.id.isNullOrBlank()
        val sizeMatches = expectedSizeBytes <= 0L || tdFile.size == expectedSizeBytes
        val pathMatches = expectedPath.isNullOrBlank() || tdFile.local?.path.isNullOrBlank() || tdFile.local?.path == expectedPath
        return remoteDone && sizeMatches && pathMatches
    }

    suspend fun cancelPreliminaryUpload(fileId: Int) {
        if (fileId > 0) {
            runCatching {
                clientManager.sendSuspend(TdApi.CancelPreliminaryUploadFile(fileId))
            }
        }
    }

    suspend fun cancelPendingUpload(chatId: Long, messageId: Long, fileId: Int = 0) {
        if (fileId > 0 && messageId == 0L) {
            cancelPreliminaryUpload(fileId)
        }
        if (chatId != 0L && messageId != 0L) {
            runCatching {
                clientManager.sendSuspend(TdApi.DeleteMessages(chatId, longArrayOf(messageId), true))
            }
        }
    }

    private fun extractDocumentFile(message: TdApi.Message): TdApi.File? {
        return when (val content = message.content) {
            is TdApi.MessageDocument -> content.document?.document
            is TdApi.MessageVideo -> content.video?.video
            is TdApi.MessageAudio -> content.audio?.audio
            is TdApi.MessagePhoto -> content.photo?.sizes?.lastOrNull()?.photo
            else -> null
        }
    }

    companion object {
        private const val TAG = "NexaCloudUpload"
        const val STANDARD_MAX_FILE_BYTES: Long = 2000L * 1024L * 1024L // 2,097,152,000 bytes (standard 2 GB limit)
        const val PREMIUM_MAX_FILE_BYTES: Long = 4000L * 1024L * 1024L  // 4,194,304,000 bytes (Premium 4 GB limit)
        const val MAX_CAPTION_LENGTH = 1024

        fun maxFileSizeForAccount(isPremium: Boolean): Long =
            if (isPremium) PREMIUM_MAX_FILE_BYTES else STANDARD_MAX_FILE_BYTES

        fun validateFileSizeForAccount(fileSizeBytes: Long, isPremium: Boolean): SizeLimitValidationResult {
            val maxAllowed = maxFileSizeForAccount(isPremium)
            if (fileSizeBytes <= 0L) {
                return SizeLimitValidationResult(
                    allowed = false,
                    maxAllowedBytes = maxAllowed,
                    isPremium = isPremium,
                    message = "Local upload file is empty (0 bytes)."
                )
            }
            if (fileSizeBytes > maxAllowed) {
                val tierLabel = if (isPremium) "Telegram Premium (4 GB)" else "standard Telegram (2 GB)"
                return SizeLimitValidationResult(
                    allowed = false,
                    maxAllowedBytes = maxAllowed,
                    isPremium = isPremium,
                    message = "File exceeds your $tierLabel single-file upload limit ($fileSizeBytes bytes > $maxAllowed bytes)."
                )
            }
            return SizeLimitValidationResult(allowed = true, maxAllowedBytes = maxAllowed, isPremium = isPremium)
        }

        fun clampInProgressBytes(uploadedBytes: Long, totalBytes: Long, isCompleted: Boolean): Long {
            val safeTotal = totalBytes.coerceAtLeast(0L)
            if (isCompleted) return safeTotal
            if (safeTotal <= 1L) return 0L
            return uploadedBytes.coerceIn(0L, safeTotal - 1L)
        }

        fun buildNexaFileCaption(
            fileUuid: String,
            folderId: String,
            parentFolderId: String,
            displayName: String,
            mimeType: String,
            sizeBytes: Long,
            sha256: String,
            folderPath: String = "",
            timestampMs: Long = System.currentTimeMillis()
        ): String {
            val safeFolder = folderId.ifBlank { "root" }
            val safeParent = parentFolderId.ifBlank { "root" }
            val cleanName = displayName.replace("\n", " ").trim().take(180)
            val base = buildString {
                append("#NEXACLOUD_FILE v1\n")
                append("id:").append(fileUuid).append("\n")
                append("folder:").append(safeFolder).append("\n")
                append("parent:").append(safeParent).append("\n")
                append("name:").append(cleanName).append("\n")
                append("type:").append(mimeType.take(80)).append("\n")
                append("size:").append(sizeBytes).append("\n")
                append("sha256:").append(sha256).append("\n")
                append("time:").append(timestampMs)
            }
            val cleanPath = folderPath.trim().trim('/')
            if (cleanPath.isBlank()) return base.take(MAX_CAPTION_LENGTH)
            val available = (MAX_CAPTION_LENGTH - base.length - "\nFolder: ".length).coerceAtLeast(0)
            if (available <= 0) return base.take(MAX_CAPTION_LENGTH)
            return base + "\nFolder: " + cleanPath.take(available)
        }

        fun classifyTdLibError(code: Int?, rawMessage: String?): UploadFailureKind {
            val msg = rawMessage.orEmpty().uppercase()
            return when {
                code == 429 || msg.contains("FLOOD_WAIT") || msg.contains("TOO MANY REQUESTS") ->
                    UploadFailureKind.FLOOD_WAIT
                code == 401 || msg.contains("AUTH_KEY") || msg.contains("UNAUTHORIZED") || msg.contains("SESSION_") ->
                    UploadFailureKind.AUTH_ERROR
                code == 413 || msg.contains("ENTITY_TOO_LARGE") || msg.contains("FILE_TOO_BIG") || msg.contains("EXCEEDS") ->
                    UploadFailureKind.FILE_TOO_LARGE
                code == 408 || msg.contains("TIMEOUT") || msg.contains("TIMED OUT") ->
                    UploadFailureKind.TIMEOUT
                code == -1 || msg.contains("NETWORK") || msg.contains("CONNECTION") ||
                    msg.contains("BROKEN PIPE") || msg.contains("RESET") || msg.contains("UNREACHABLE") ->
                    UploadFailureKind.NETWORK_INTERRUPTED
                else -> UploadFailureKind.TELEGRAM_API_ERROR
            }
        }

        fun classifyThrowable(t: Throwable): UploadFailureKind {
            return when (t) {
                is TelegramUploadException -> t.kind
                is TdLibException -> classifyTdLibError(t.code, t.rawMessage.ifBlank { t.message })
                is SecurityException -> UploadFailureKind.LOCAL_FILE_ERROR
                else -> classifyTdLibError(null, t.message)
            }
        }

        fun formatUserFacingTdError(code: Int, rawMessage: String): String {
            val upper = rawMessage.uppercase()
            if (upper.startsWith("FLOOD_WAIT_")) {
                val secs = upper.removePrefix("FLOOD_WAIT_").toIntOrNull()
                return if (secs != null) {
                    "Telegram flood wait ($rawMessage): retry after ${secs}s."
                } else {
                    "Telegram rate limit ($rawMessage). Please wait and retry."
                }
            }
            return when {
                upper.contains("CHAT_WRITE_FORBIDDEN") ->
                    "No permission to send files to this Telegram chat ($rawMessage)."
                upper.contains("FILE_PARTS_INVALID") || upper.contains("FILE_PART_") ->
                    "Telegram rejected file chunk state ($rawMessage). Retry will upload cleanly."
                upper.contains("MEDIA_CAPTION_TOO_LONG") ->
                    "Telegram caption length exceeded limit ($rawMessage)."
                else -> rawMessage.ifBlank { "Telegram API error (code $code)." }
            }
        }

        fun formatDiagnosticLog(snapshot: UploadDiagnosticSnapshot): String = buildString {
            append("UploadFailureDiagnostic{")
            append("fileName=").append('"').append(snapshot.fileName).append('"')
            append(", fileSize=").append(snapshot.fileSize)
            append(", tdlibFileId=").append(snapshot.telegramFileId)
            append(", telegramChatId=").append(snapshot.telegramChatId)
            append(", uploadRequestId=").append('"').append(snapshot.uploadRequestId).append('"')
            append(", currentState=").append(snapshot.currentStage.name)
            append(", tdlibErrorCode=").append(snapshot.tdlibErrorCode ?: "none")
            append(", tdlibErrorMessage=").append('"').append(snapshot.tdlibErrorMessage ?: "none").append('"')
            append(", messageSubmissionStarted=").append(snapshot.messageSubmissionStarted)
            append(", telegramMessageReturned=").append(snapshot.telegramMessageReturned)
            append(", telegramMessageId=").append(snapshot.telegramMessageId)
            append(", metadataSyncSucceeded=").append(snapshot.metadataSyncSucceeded)
            append('}')
        }

        fun logFailureDiagnostics(snapshot: UploadDiagnosticSnapshot, cause: Throwable? = null) {
            val formatted = formatDiagnosticLog(snapshot)
            runCatching {
                if (cause != null) {
                    Log.e(TAG, formatted, cause)
                } else {
                    Log.e(TAG, formatted)
                }
            }
        }
    }
}
