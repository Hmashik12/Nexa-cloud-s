package com.hmashik.nexacloud.telegram.download

import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.client.TdLibException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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

    suspend fun fetchRecentSavedMessagesFiles(limit: Int = 0): List<DiscoveredSavedMessageFile> {
        val chatId = clientManager.ensureSavedMessagesChatId()
        return fetchRecentChatFiles(chatId, limit)
    }

    suspend fun fetchRecentChatFiles(chatId: Long, limit: Int = 0): List<DiscoveredSavedMessageFile> {
        if (chatId == 0L) return emptyList()
        val rawMessages = paginateChatHistory(
            maxMessages = limit,
            pageSize = 100,
            fetchPage = { fromMessageId, pageSize ->
                try {
                    clientManager.sendSuspend(
                        TdApi.GetChatHistory(chatId, fromMessageId, 0, pageSize, false)
                    )
                } catch (e: TdLibException) {
                    if (e.code == 429 || e.message.contains("FLOOD_WAIT", ignoreCase = true) || e.message.contains("rate limit", ignoreCase = true)) {
                        throw e
                    }
                    null
                }
            }
        )
        if (rawMessages.isEmpty()) return emptyList()

        val discovered = mutableListOf<DiscoveredSavedMessageFile>()
        rawMessages.forEach { msg ->
            when (val content = msg.content) {
                is TdApi.MessageDocument -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val meta = extractCaptionMetadata(caption)
                    val doc = content.document
                    val file = doc?.document ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = meta.fileName.ifBlank { doc.fileName?.takeIf { it.isNotBlank() } ?: "Document_${msg.id}" },
                        mimeType = meta.mimeType.ifBlank { doc.mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream" },
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = meta.folderPath,
                        fileUuid = meta.fileUuid,
                        folderId = meta.folderId,
                        parentFolderId = meta.parentFolderId,
                        sha256 = meta.sha256
                    )
                }
                is TdApi.MessagePhoto -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val meta = extractCaptionMetadata(caption)
                    val best = content.photo?.sizes?.lastOrNull()?.photo ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = best.id,
                        remoteFileId = best.remote?.id.orEmpty(),
                        fileName = meta.fileName.ifBlank { "Photo_${msg.id}.jpg" },
                        mimeType = meta.mimeType.ifBlank { "image/jpeg" },
                        sizeBytes = best.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = meta.folderPath,
                        fileUuid = meta.fileUuid,
                        folderId = meta.folderId,
                        parentFolderId = meta.parentFolderId,
                        sha256 = meta.sha256
                    )
                }
                is TdApi.MessageVideo -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val meta = extractCaptionMetadata(caption)
                    val vid = content.video
                    val file = vid?.video ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = meta.fileName.ifBlank { vid.fileName?.takeIf { it.isNotBlank() } ?: "Video_${msg.id}.mp4" },
                        mimeType = meta.mimeType.ifBlank { vid.mimeType?.takeIf { it.isNotBlank() } ?: "video/mp4" },
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = meta.folderPath,
                        fileUuid = meta.fileUuid,
                        folderId = meta.folderId,
                        parentFolderId = meta.parentFolderId,
                        sha256 = meta.sha256
                    )
                }
                is TdApi.MessageAudio -> {
                    val caption = content.caption?.text.orEmpty()
                    if (!isNexaCloudMessageCaption(caption)) return@forEach
                    val meta = extractCaptionMetadata(caption)
                    val aud = content.audio
                    val file = aud?.audio ?: return@forEach
                    discovered += DiscoveredSavedMessageFile(
                        chatId = chatId,
                        messageId = msg.id,
                        fileId = file.id,
                        remoteFileId = file.remote?.id.orEmpty(),
                        fileName = meta.fileName.ifBlank { aud.fileName?.takeIf { it.isNotBlank() } ?: "Audio_${msg.id}.mp3" },
                        mimeType = meta.mimeType.ifBlank { aud.mimeType?.takeIf { it.isNotBlank() } ?: "audio/mpeg" },
                        sizeBytes = file.size,
                        timestampMs = msg.date.toLong() * 1000L,
                        folderPath = meta.folderPath,
                        fileUuid = meta.fileUuid,
                        folderId = meta.folderId,
                        parentFolderId = meta.parentFolderId,
                        sha256 = meta.sha256
                    )
                }
                else -> Unit
            }
        }
        return discovered
    }

    companion object {
        suspend fun paginateChatHistory(
            maxMessages: Int = 0,
            pageSize: Int = 100,
            delayBetweenPagesMs: Long = 30L,
            fetchPage: suspend (fromMessageId: Long, pageSize: Int) -> TdApi.Messages?
        ): List<TdApi.Message> {
            val effectivePageSize = pageSize.coerceIn(1, 100)
            val collected = mutableListOf<TdApi.Message>()
            val seenIds = HashSet<Long>()
            var fromMessageId = 0L
            var pageIndex = 0
            val maxPages = 500

            while (pageIndex < maxPages) {
                val requestSize = if (maxMessages > 0) {
                    minOf(effectivePageSize, (maxMessages - collected.size).coerceAtLeast(1))
                } else {
                    effectivePageSize
                }
                var page: TdApi.Messages? = null
                var floodRetried = false
                while (true) {
                    try {
                        page = fetchPage(fromMessageId, requestSize)
                        break
                    } catch (e: TdLibException) {
                        val isFlood = e.code == 429 ||
                            e.message.contains("FLOOD_WAIT", ignoreCase = true) ||
                            e.message.contains("rate limit", ignoreCase = true)
                        if (isFlood && !floodRetried) {
                            floodRetried = true
                            val seconds = Regex("(\\d+)")
                                .find(e.message)
                                ?.groupValues
                                ?.getOrNull(1)
                                ?.toLongOrNull()
                                ?.coerceIn(1L, 15L) ?: 2L
                            delay(seconds * 1000L)
                        } else {
                            page = null
                            break
                        }
                    } catch (_: Throwable) {
                        page = null
                        break
                    }
                }

                val messages = page?.messages ?: break
                if (messages.isEmpty()) break

                var newAdded = 0
                var minId = Long.MAX_VALUE
                for (msg in messages) {
                    if (msg.id < minId) {
                        minId = msg.id
                    }
                    if (seenIds.add(msg.id)) {
                        collected.add(msg)
                        newAdded++
                        if (maxMessages > 0 && collected.size >= maxMessages) {
                            break
                        }
                    }
                }

                if (maxMessages > 0 && collected.size >= maxMessages) break
                if (newAdded == 0 || minId == Long.MAX_VALUE || minId == 0L || minId == fromMessageId) break

                fromMessageId = minId
                pageIndex++
                if (delayBetweenPagesMs > 0L && pageIndex >= 2) {
                    delay(delayBetweenPagesMs)
                }
            }
            return collected
        }

        fun isNexaCloudMessageCaption(caption: String?): Boolean {
            if (caption.isNullOrBlank()) return false
            return caption.contains("#NEXACLOUD_FILE", ignoreCase = true) ||
                caption.contains("#NEXAFILE", ignoreCase = true) ||
                caption.contains("#NexaCloud", ignoreCase = true) ||
                (caption.contains("NexaCloud", ignoreCase = true) && caption.contains("UUID:", ignoreCase = true)) ||
                (caption.contains("UUID:", ignoreCase = true) && caption.contains("SHA-256:", ignoreCase = true))
        }

        fun extractCaptionMetadata(caption: String?): CaptionMetadata {
            if (caption.isNullOrBlank()) return CaptionMetadata()
            val lines = caption.lineSequence().map { it.trim() }.toList()
            var fileUuid = ""
            var folderId = ""
            var parentFolderId = ""
            var fileName = ""
            var mimeType = ""
            var sha256 = ""
            var folderPath = ""

            for (line in lines) {
                val lower = line.lowercase()
                when {
                    lower.startsWith("id:") -> fileUuid = line.substringAfter(':').trim()
                    lower.startsWith("uuid:") -> fileUuid = line.substringAfter(':').trim()
                    lower.startsWith("folder:") -> {
                        val value = line.substringAfter(':').trim()
                        if (value.startsWith("fld_") || value == "root") {
                            folderId = value
                        } else {
                            folderPath = value
                        }
                    }
                    lower.startsWith("parent:") -> parentFolderId = line.substringAfter(':').trim()
                    lower.startsWith("name:") -> fileName = line.substringAfter(':').trim()
                    lower.startsWith("type:") -> mimeType = line.substringAfter(':').trim()
                    lower.startsWith("sha256:") -> sha256 = line.substringAfter(':').trim()
                    lower.startsWith("sha-256:") -> sha256 = line.substringAfter(':').trim()
                }
            }
            if (fileUuid.isBlank() && caption.contains("#NEXAFILE", ignoreCase = true)) {
                val parts = caption.split("\\s+".toRegex())
                for (part in parts) {
                    if (part.startsWith("id:")) fileUuid = part.removePrefix("id:")
                    if (part.startsWith("p:")) folderPath = part.removePrefix("p:")
                    if (part.startsWith("s:")) sha256 = part.removePrefix("s:")
                }
            }

            return CaptionMetadata(
                fileUuid = fileUuid,
                folderId = folderId,
                parentFolderId = parentFolderId,
                fileName = fileName,
                mimeType = mimeType,
                sha256 = sha256,
                folderPath = folderPath
            )
        }

        fun parseFolderPathFromCaption(caption: String?): String =
            extractCaptionMetadata(caption).folderPath
    }
}

data class CaptionMetadata(
    val fileUuid: String = "",
    val folderId: String = "",
    val parentFolderId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sha256: String = "",
    val folderPath: String = ""
)

data class DiscoveredSavedMessageFile(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteFileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val timestampMs: Long,
    val folderPath: String = "",
    val fileUuid: String = "",
    val folderId: String = "",
    val parentFolderId: String = "",
    val sha256: String = ""
)
