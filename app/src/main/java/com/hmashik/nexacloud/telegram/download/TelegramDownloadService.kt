package com.hmashik.nexacloud.telegram.download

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

data class DownloadProgressInfo(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val telegramFileId: Int
)

@Singleton
class TelegramDownloadService @Inject constructor(
    private val clientManager: TdLibClientManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Downloads a file from Telegram using real TDLib DownloadFile updates.
     * Resolves the file ID first from the Saved Messages message (preferred) or remoteFileId.
     */
    suspend fun downloadFile(
        chatId: Long,
        messageId: Long,
        remoteFileId: String,
        fallbackFileId: Int,
        expectedSize: Long,
        onProgress: suspend (DownloadProgressInfo) -> Unit
    ): File {
        val tdFile = resolveTdFile(chatId, messageId, remoteFileId, fallbackFileId)
        val existingPath = tdFile.local?.path
        if (tdFile.local?.isDownloadingCompleted == true && !existingPath.isNullOrBlank()) {
            val existingFile = File(existingPath)
            if (existingFile.exists() && existingFile.length() > 0L) {
                onProgress(
                    DownloadProgressInfo(
                        downloadedBytes = existingFile.length(),
                        totalBytes = existingFile.length(),
                        bytesPerSecond = 0L,
                        telegramFileId = tdFile.id
                    )
                )
                return existingFile
            }
        }

        val targetFileId = tdFile.id
        val completedDeferred = CompletableDeferred<File>()

        var lastBytes = tdFile.local?.downloadedSize ?: 0L
        var lastTimestamp = System.currentTimeMillis()
        var smoothedBps = 0L

        val job: Job = scope.launch {
            clientManager.fileUpdates
                .filter { it.id == targetFileId }
                .collect { updated ->
                    val local = updated.local
                    val downloaded = local?.downloadedSize ?: 0L
                    val total = updated.size.takeIf { it > 0L } ?: expectedSize.coerceAtLeast(1L)
                    val now = System.currentTimeMillis()
                    val elapsedMs = (now - lastTimestamp).coerceAtLeast(1L)
                    if (elapsedMs >= 300L && downloaded >= lastBytes) {
                        val deltaBytes = downloaded - lastBytes
                        val instantBps = (deltaBytes * 1000L) / elapsedMs
                        smoothedBps = if (smoothedBps == 0L) instantBps else (smoothedBps * 7 + instantBps * 3) / 10
                        lastBytes = downloaded
                        lastTimestamp = now
                    }
                    onProgress(
                        DownloadProgressInfo(
                            downloadedBytes = downloaded.coerceAtMost(total),
                            totalBytes = total,
                            bytesPerSecond = smoothedBps,
                            telegramFileId = targetFileId
                        )
                    )
                    if (local?.isDownloadingCompleted == true && !local.path.isNullOrBlank()) {
                        val resultFile = File(local.path)
                        if (resultFile.exists()) {
                            completedDeferred.complete(resultFile)
                        } else {
                            completedDeferred.completeExceptionally(
                                IllegalStateException("Downloaded file missing from TDLib cache.")
                            )
                        }
                    }
                }
        }

        return try {
            val started = clientManager.sendSuspend(
                TdApi.DownloadFile(targetFileId, 32, 0L, 0L, false)
            )
            if (started.local?.isDownloadingCompleted == true && !started.local.path.isNullOrBlank()) {
                val f = File(started.local.path)
                if (f.exists()) return f
            }
            completedDeferred.await()
        } finally {
            job.cancel()
        }
    }

    suspend fun cancelDownload(fileId: Int) {
        if (fileId > 0) {
            runCatching {
                clientManager.sendSuspend(TdApi.CancelDownloadFile(fileId, false))
            }
        }
    }

    private suspend fun resolveTdFile(
        chatId: Long,
        messageId: Long,
        remoteFileId: String,
        fallbackFileId: Int
    ): TdApi.File {
        if (chatId != 0L && messageId != 0L) {
            val messageResult = runCatching {
                clientManager.sendSuspend(TdApi.GetMessage(chatId, messageId))
            }.getOrNull()
            val msgFile = messageResult?.let { msg ->
                when (val content = msg.content) {
                    is TdApi.MessageDocument -> content.document?.document
                    is TdApi.MessageVideo -> content.video?.video
                    is TdApi.MessageAudio -> content.audio?.audio
                    is TdApi.MessagePhoto -> content.photo?.sizes?.lastOrNull()?.photo
                    else -> null
                }
            }
            if (msgFile != null) return msgFile
        }
        if (remoteFileId.isNotBlank()) {
            return clientManager.sendSuspend(
                TdApi.GetRemoteFile(remoteFileId, TdApi.FileTypeDocument())
            )
        }
        if (fallbackFileId > 0) {
            return clientManager.sendSuspend(TdApi.GetFile(fallbackFileId))
        }
        throw IllegalStateException("Missing Telegram file reference. Sync metadata or check Saved Messages.")
    }

    suspend fun fetchRecentSavedMessagesFiles(limit: Int = 50): List<DiscoveredSavedMessageFile> {
        val chatId = clientManager.ensureSavedMessagesChatId()
        val messages = clientManager.sendSuspend(
            TdApi.GetChatHistory(chatId, 0L, 0, limit, false)
        )
        val discovered = mutableListOf<DiscoveredSavedMessageFile>()
        messages.messages?.forEach { msg ->
            when (val content = msg.content) {
                is TdApi.MessageDocument -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val doc = content.document
                    val file = doc?.document ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = doc.fileName?.takeIf { it.isNotBlank() } ?: "Document_${msg.id}",
                        mimeType = doc.mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = parseFolderPathFromCaption(caption)
                    )
                }
                is TdApi.MessagePhoto -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val best = content.photo?.sizes?.lastOrNull()?.photo ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = best.id,
                        remoteFileId = best.remote?.id.orEmpty(),
                        fileName = "Photo_${msg.id}.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = best.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = parseFolderPathFromCaption(caption)
                    )
                }
                is TdApi.MessageVideo -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val vid = content.video
                    val file = vid?.video ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = vid.fileName?.takeIf { it.isNotBlank() } ?: "Video_${msg.id}.mp4",
                        mimeType = vid.mimeType?.takeIf { it.isNotBlank() } ?: "video/mp4",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = parseFolderPathFromCaption(caption)
                    )
                }
                is TdApi.MessageAudio -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val aud = content.audio
                    val file = aud?.audio ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = aud.fileName?.takeIf { it.isNotBlank() } ?: "Audio_${msg.id}.mp3",
                        mimeType = aud.mimeType?.takeIf { it.isNotBlank() } ?: "audio/mpeg",
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = parseFolderPathFromCaption(caption)
                    )
                }
                else -> Unit
            }
        }
        return discovered
    }

    companion object {
        fun isNexaCloudMessageCaption(caption: String?): Boolean {
            if (caption.isNullOrBlank()) return false
            return caption.contains("#NexaCloud") ||
                (caption.contains("NexaCloud •") && caption.contains("UUID:"))
        }

        /**
         * Extracts the "Folder: A/B/C" path that NexaCloud embeds in its upload captions so a
         * synced file can be recreated inside its original folder tree instead of at the root.
         * Returns an empty string for legacy uploads (or root-level files) that carry no path.
         */
        fun parseFolderPathFromCaption(caption: String?): String {
            if (caption.isNullOrBlank()) return ""
            return caption.lineSequence()
                .firstOrNull { it.trim().startsWith("Folder:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.trim('/')
                ?.takeIf { it.isNotBlank() }
                ?: ""
        }
    }
}

data class DiscoveredSavedMessageFile(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteFileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val timestampMs: Long,
    val folderPath: String = ""
)
