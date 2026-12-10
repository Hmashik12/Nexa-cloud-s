package com.hmashik.nexacloud.telegram.upload

import com.hmashik.nexacloud.telegram.client.MessageSendEvent
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File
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

@Singleton
class TelegramUploadService @Inject constructor(
    private val clientManager: TdLibClientManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Uploads a local file to the configured Telegram storage destination (Saved Messages by default)
     * using TdApi.SendMessage + InputMessageDocument to preserve exact original file bytes,
     * name, and MIME type without compression.
     */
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
        onProgress: suspend (UploadProgressInfo) -> Unit
    ): TelegramUploadResult {
        val file = File(localFilePath)
        require(file.exists() && file.length() > 0L) {
            "Local upload file is missing or empty."
        }
        // Standard Telegram file limit guard (2 GiB standard; TDLib enforces account-specific 4 GiB premium limit)
        val fourGiB = 4L * 1024L * 1024L * 1024L
        require(file.length() <= fourGiB) {
            "File exceeds Telegram's maximum single-file upload size."
        }

        val chatId = if (targetChatId == null || targetChatId == 0L) {
            runCatching { clientManager.getOrCreateRootStorageGroup().getOrThrow() }
                .getOrElse { clientManager.ensureSavedMessagesChatId() }
        } else {
            runCatching { clientManager.sendSuspend(TdApi.GetChat(targetChatId)) }
                .onFailure {
                    throw IllegalStateException("Selected Telegram storage destination is unavailable (${it.localizedMessage ?: "chat inaccessible"}).")
                }
            targetChatId
        }

        val safeName = displayName.replace("\n", " ").trim()
        val safeFolder = folderId.ifBlank { "root" }
        val safeParent = parentFolderId.ifBlank { "root" }
        val now = System.currentTimeMillis()
        val captionText = buildString {
            append("#NEXACLOUD_FILE v1\n")
            append("id:").append(fileUuid).append("\n")
            append("folder:").append(safeFolder).append("\n")
            append("parent:").append(safeParent).append("\n")
            append("name:").append(safeName).append("\n")
            append("type:").append(mimeType).append("\n")
            append("size:").append(file.length()).append("\n")
            append("sha256:").append(sha256).append("\n")
            append("time:").append(now)
            val cleanPath = folderPath.trim().trim('/')
            if (cleanPath.isNotBlank()) {
                append("\nFolder: ").append(cleanPath)
            }
        }

        val thumbnail = if (file.length() in 1..(35L * 1024L * 1024L) &&
            (mimeType.startsWith("image/") || mimeType.startsWith("video/"))
        ) {
            TdApi.InputThumbnail(TdApi.InputFileLocal(file.absolutePath), 320, 320)
        } else null

        val inputContent = TdApi.InputMessageDocument(
            TdApi.InputFileLocal(file.absolutePath),
            thumbnail,
            true,
            TdApi.FormattedText(captionText, emptyArray())
        )

        val preliminaryMsg = clientManager.sendSuspend(
            TdApi.SendMessage(
                chatId,
                null,
                null,
                null,
                null,
                inputContent
            )
        )

        val oldMessageId = preliminaryMsg.id
        val initialDocFile = extractDocumentFile(preliminaryMsg)
        val trackedFileId = initialDocFile?.id ?: 0

        val sendResultDeferred = CompletableDeferred<TelegramUploadResult>()

        var lastBytes = 0L
        var lastTimestamp = System.currentTimeMillis()
        var smoothedBps = 0L

        val fileJob: Job = scope.launch {
            if (trackedFileId <= 0) return@launch
            clientManager.fileUpdates
                .filter { it.id == trackedFileId }
                .collect { tdFile ->
                    val uploaded = tdFile.remote?.uploadedSize ?: 0L
                    val total = tdFile.size.takeIf { it > 0 } ?: file.length()
                    val now = System.currentTimeMillis()
                    val elapsedMs = (now - lastTimestamp).coerceAtLeast(1L)
                    if (elapsedMs >= 300L && uploaded >= lastBytes) {
                        val deltaBytes = uploaded - lastBytes
                        val instantBps = (deltaBytes * 1000L) / elapsedMs
                        smoothedBps = if (smoothedBps == 0L) instantBps else (smoothedBps * 7 + instantBps * 3) / 10
                        lastBytes = uploaded
                        lastTimestamp = now
                    }
                    onProgress(
                        UploadProgressInfo(
                            uploadedBytes = uploaded.coerceAtMost(total),
                            totalBytes = total,
                            bytesPerSecond = smoothedBps,
                            telegramFileId = trackedFileId
                        )
                    )
                }
        }

        val sendJob: Job = scope.launch {
            clientManager.messageSendEvents
                .filter { event ->
                    when (event) {
                        is MessageSendEvent.Succeeded -> event.oldMessageId == oldMessageId
                        is MessageSendEvent.Failed -> event.oldMessageId == oldMessageId
                    }
                }
                .collect { event ->
                    when (event) {
                        is MessageSendEvent.Succeeded -> {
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
                        is MessageSendEvent.Failed -> {
                            sendResultDeferred.completeExceptionally(
                                IllegalStateException("Telegram upload failed: ${event.errorMessage}")
                            )
                        }
                    }
                }
        }

        return try {
            sendResultDeferred.await()
        } finally {
            fileJob.cancel()
            sendJob.cancel()
        }
    }

    suspend fun cancelPendingUpload(chatId: Long, messageId: Long) {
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
}
