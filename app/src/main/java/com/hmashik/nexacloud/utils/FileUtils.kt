package com.hmashik.nexacloud.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

data class StagedLocalFile(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val stagedFile: File
)

data class DirectUploadSourceInfo(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val directFile: File?
)

object FileUtils {
    private const val STREAM_BUFFER_SIZE = 64 * 1024 // 64 KB streaming chunks

    fun queryDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            val fName = uri.path?.let { File(it).name }
            if (!fName.isNullOrBlank()) return sanitizeFileName(fName)
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return sanitizeFileName(name)
                    }
                }
            }
        }
        val lastSeg = uri.lastPathSegment?.substringAfterLast('/') ?: "file_${System.currentTimeMillis()}"
        return sanitizeFileName(lastSeg)
    }

    fun queryFileSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            if (f != null && f.exists()) return f.length()
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        return cursor.getLong(idx)
                    }
                }
            }
        }
        return -1L
    }

    fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val resolved = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!resolved.isNullOrBlank() && resolved != "application/octet-stream") return resolved
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    /**
     * Resolves a Uri (file:// or MediaStore/ExternalStorage content://) to a directly readable
     * local File path when the app process has read access, avoiding any temporary file copy.
     */
    fun resolveDirectReadableFile(context: Context, uri: Uri): File? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return File(path).takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
        }
        if (uri.scheme != "content") return null

        // 1. Check DocumentsContract external storage / downloads raw path
        if (runCatching { DocumentsContract.isDocumentUri(context, uri) }.getOrDefault(false)) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (!docId.isNullOrBlank()) {
                when (uri.authority) {
                    "com.android.externalstorage.documents" -> {
                        val split = docId.split(":", limit = 2)
                        if (split.size == 2 && split[0].equals("primary", ignoreCase = true)) {
                            @Suppress("DEPRECATION")
                            val candidate = File(Environment.getExternalStorageDirectory(), split[1])
                            if (candidate.exists() && candidate.isFile && candidate.canRead() && candidate.length() > 0L) {
                                return candidate
                            }
                        }
                    }
                    "com.android.providers.downloads.documents" -> {
                        if (docId.startsWith("raw:")) {
                            val candidate = File(docId.removePrefix("raw:"))
                            if (candidate.exists() && candidate.isFile && candidate.canRead() && candidate.length() > 0L) {
                                return candidate
                            }
                        }
                    }
                }
            }
        }

        // 2. Query MediaStore _data column
        @Suppress("DEPRECATION")
        val dataColumn = MediaStore.MediaColumns.DATA
        runCatching {
            context.contentResolver.query(uri, arrayOf(dataColumn), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(dataColumn)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val path = cursor.getString(idx)
                        if (!path.isNullOrBlank()) {
                            val candidate = File(path)
                            if (candidate.exists() && candidate.isFile && candidate.canRead() && candidate.length() > 0L) {
                                return candidate
                            }
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Computes metadata and SHA-256 directly from the source File or ContentResolver stream
     * using a fixed 64 KB buffer — writing zero temporary bytes to storage.
     */
    fun inspectUriForDirectUpload(context: Context, uri: Uri): DirectUploadSourceInfo {
        val directFile = resolveDirectReadableFile(context, uri)
        val fileName = if (directFile != null) {
            sanitizeFileName(directFile.name)
        } else {
            queryDisplayName(context, uri)
        }
        val mimeType = resolveMimeType(context, uri, fileName)

        if (directFile != null) {
            val sizeBytes = directFile.length()
            if (sizeBytes <= 0L) {
                throw IllegalStateException("Selected file is empty (0 bytes).")
            }
            val sha = computeSha256(directFile)
            return DirectUploadSourceInfo(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                sha256 = sha,
                directFile = directFile
            )
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open selected file stream.")
        input.use { stream ->
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                totalBytes += read
            }
        }
        if (totalBytes <= 0L) {
            throw IllegalStateException("Selected file is empty (0 bytes).")
        }
        val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
        return DirectUploadSourceInfo(
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = totalBytes,
            sha256 = shaHex,
            directFile = null
        )
    }

    /**
     * Safely streams a SAF Uri into a temporary staging file in app-private cache/upload_staging
     * while computing SHA-256 without loading the file into memory.
     */
    fun stageUriToTempFile(context: Context, uri: Uri, targetId: String): StagedLocalFile =
        stageUriToCacheSubdir(context, uri, "upload_staging", targetId)

    fun createUploadStagingFile(context: Context, taskId: String, originalName: String): File {
        val taskDir = File(File(context.cacheDir, "upload_staging"), taskId).apply { mkdirs() }
        return File(taskDir, sanitizeFileName(originalName))
    }

    /**
     * Deletes a task's staging file/directory ONLY if it actually lives inside cacheDir/upload_staging.
     * Never deletes original device files.
     */
    fun cleanupUploadStagingForTask(localTempPath: String?) {
        if (localTempPath.isNullOrBlank()) return
        val file = File(localTempPath)
        val parent = file.parentFile
        val isStagingFile = parent?.parentFile?.name == "upload_staging" || parent?.name == "upload_staging"
        if (!isStagingFile) return
        runCatching { file.delete() }
        if (parent != null && parent.parentFile?.name == "upload_staging") {
            runCatching { parent.deleteRecursively() }
        }
    }

    /**
     * Safely streams a SAF/MediaStore Uri into a specified subdirectory under app cacheDir.
     * For upload_staging, places the file inside a task-scoped subfolder so the filename itself
     * remains the exact original filename for Telegram upload.
     */
    fun stageUriToCacheSubdir(
        context: Context,
        uri: Uri,
        subdirName: String,
        targetId: String
    ): StagedLocalFile {
        val fileName = queryDisplayName(context, uri)
        val mimeType = resolveMimeType(context, uri, fileName)
        val tempFile = if (subdirName == "upload_staging") {
            createUploadStagingFile(context, targetId, fileName)
        } else {
            val targetDir = File(context.cacheDir, subdirName).apply { mkdirs() }
            File(targetDir, "${targetId}_$fileName")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to open selected file stream.")

            input.use { stream ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                        totalBytes += read
                    }
                    out.flush()
                }
            }
            if (totalBytes <= 0L) {
                cleanupUploadStagingForTask(tempFile.absolutePath)
                throw IllegalStateException("Selected file is empty (0 bytes).")
            }
        } catch (t: Throwable) {
            cleanupUploadStagingForTask(tempFile.absolutePath)
            throw t
        }

        val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
        return StagedLocalFile(
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = totalBytes,
            sha256 = shaHex,
            stagedFile = tempFile
        )
    }

    fun isPathOrUriReadable(context: Context, pathOrUri: String): Boolean {
        if (pathOrUri.isBlank()) return false
        if (pathOrUri.startsWith("content://")) {
            return runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(pathOrUri), "r")?.use { true } ?: false
            }.getOrDefault(false)
        }
        val f = File(pathOrUri)
        return f.exists() && f.canRead()
    }

    fun resolveLength(context: Context, pathOrUri: String): Long {
        if (pathOrUri.isBlank()) return 0L
        if (pathOrUri.startsWith("content://")) {
            val queried = queryFileSize(context, Uri.parse(pathOrUri))
            if (queried >= 0L) return queried
            return runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(pathOrUri), "r")?.use {
                    it.length.coerceAtLeast(0L)
                } ?: 0L
            }.getOrDefault(0L)
        }
        return File(pathOrUri).let { if (it.exists()) it.length() else 0L }
    }

    fun copyFileToUri(context: Context, source: File, destUri: Uri) {
        val out = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("Unable to open destination URI for writing.")
        source.inputStream().use { input ->
            out.use { output ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
    }

    fun copyFileStreaming(source: File, dest: File) {
        dest.parentFile?.mkdirs()
        source.inputStream().use { input ->
            FileOutputStream(dest).use { output ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
    }

    fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_").trim().ifEmpty { "unnamed_file" }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceAtMost(units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds < 0) return "--"
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
        }
    }

    fun formatDateTime(timestamp: Long): String {
        if (timestamp <= 0L) return "Never"
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatShortDate(timestamp: Long): String {
        if (timestamp <= 0L) return ""
        val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatRelativeTime(timestamp: Long): String {
        if (timestamp <= 0L) return "Just now"
        val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} ago"
            hours < 24 -> "$hours ${if (hours == 1L) "hour" else "hours"} ago"
            days < 7 -> "$days ${if (days == 1L) "day" else "days"} ago"
            else -> formatShortDate(timestamp)
        }
    }

    fun formatMonthYear(timestamp: Long): String {
        if (timestamp <= 0L) return "Recent"
        val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun generateImageThumbnail(context: Context, sourceFile: File, fileUuid: String): String? {
        if (!sourceFile.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            val maxDim = 420
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null
            val ratio = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                ).also { if (it != decoded) decoded.recycle() }
            } else {
                decoded
            }
            val thumbDir = File(context.filesDir, "cloud_thumbs").apply { mkdirs() }
            val thumbFile = File(thumbDir, "$fileUuid.jpg")
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            scaled.recycle()
            thumbFile.absolutePath
        }.getOrNull()
    }

    fun computeSha256(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { calculateDirectorySize(it) } ?: 0L
    }

    data class SavedDeviceExport(
        val folderName: String,
        val relativeDisplayPath: String,
        val file: File? = null,
        val uri: Uri? = null
    )

    fun saveFileToNexaCloudMediaStore(
        context: Context,
        sourceFile: File,
        displayName: String,
        category: com.hmashik.nexacloud.domain.model.FileCategory
    ): SavedDeviceExport? {
        if (!sourceFile.exists()) return null
        return runCatching {
            val subDirName = when (category) {
                com.hmashik.nexacloud.domain.model.FileCategory.IMAGES -> "Images"
                com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS -> "Videos"
                com.hmashik.nexacloud.domain.model.FileCategory.AUDIO -> "Audio"
                com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS -> "Documents"
                com.hmashik.nexacloud.domain.model.FileCategory.ARCHIVES -> "Archives"
                com.hmashik.nexacloud.domain.model.FileCategory.APKS -> "Apps"
                com.hmashik.nexacloud.domain.model.FileCategory.OTHER,
                com.hmashik.nexacloud.domain.model.FileCategory.ALL -> "Others"
            }
            val cleanName = sanitizeFileName(displayName.ifBlank { sourceFile.name })
            val mimeType = resolveMimeType(context, Uri.fromFile(sourceFile), cleanName)

            val hasAllFiles = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                android.os.Environment.isExternalStorageManager()
            } else {
                android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q
            }

            if (hasAllFiles) {
                @Suppress("DEPRECATION")
                val rootDir = android.os.Environment.getExternalStorageDirectory()
                val targetDir = File(rootDir, "NexaCloud/$subDirName").apply { mkdirs() }
                if (targetDir.exists() && targetDir.canWrite()) {
                    var targetFile = File(targetDir, cleanName)
                    if (targetFile.exists()) {
                        val base = targetFile.nameWithoutExtension
                        val ext = targetFile.extension
                        val suffix = System.currentTimeMillis().toString().takeLast(5)
                        targetFile = File(targetDir, if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix")
                    }
                    copyFileStreaming(sourceFile, targetFile)
                    android.media.MediaScannerConnection.scanFile(
                        context,
                        arrayOf(targetFile.absolutePath),
                        arrayOf(mimeType)
                    ) { _, _ -> }
                    return@runCatching SavedDeviceExport(
                        folderName = subDirName,
                        relativeDisplayPath = "NexaCloud/$subDirName/${targetFile.name}",
                        file = targetFile,
                        uri = Uri.fromFile(targetFile)
                    )
                }
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val (collectionUri, basePublicDir) = when (category) {
                    com.hmashik.nexacloud.domain.model.FileCategory.IMAGES ->
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_PICTURES
                    com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS ->
                        android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_MOVIES
                    com.hmashik.nexacloud.domain.model.FileCategory.AUDIO ->
                        android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_MUSIC
                    com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS ->
                        android.provider.MediaStore.Files.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY) to android.os.Environment.DIRECTORY_DOCUMENTS
                    else ->
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_DOWNLOADS
                }
                val relativePath = "$basePublicDir/NexaCloud/$subDirName"
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val insertedUri = resolver.insert(collectionUri, values)
                    ?: throw IllegalStateException("MediaStore failed to allocate destination.")
                try {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            val buffer = ByteArray(STREAM_BUFFER_SIZE)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                            out.flush()
                        }
                    } ?: throw IllegalStateException("Unable to write exported file stream.")

                    val complete = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, complete, null, null)
                } catch (t: Throwable) {
                    runCatching { resolver.delete(insertedUri, null, null) }
                    throw t
                }
                SavedDeviceExport(
                    folderName = subDirName,
                    relativeDisplayPath = "$relativePath/$cleanName",
                    file = null,
                    uri = insertedUri
                )
            } else {
                @Suppress("DEPRECATION")
                val publicBase = when (category) {
                    com.hmashik.nexacloud.domain.model.FileCategory.IMAGES -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES)
                    com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES)
                    com.hmashik.nexacloud.domain.model.FileCategory.AUDIO -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC)
                    com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS)
                    else -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                }
                val targetDir = File(publicBase, "NexaCloud/$subDirName").apply { mkdirs() }
                val targetFile = File(targetDir, cleanName)
                copyFileStreaming(sourceFile, targetFile)
                android.media.MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetFile.absolutePath),
                    arrayOf(mimeType)
                ) { _, _ -> }
                SavedDeviceExport(
                    folderName = subDirName,
                    relativeDisplayPath = "NexaCloud/$subDirName/$cleanName",
                    file = targetFile,
                    uri = Uri.fromFile(targetFile)
                )
            }
        }.getOrNull()
    }

    fun savePathOrUriToNexaCloudMediaStore(
        context: Context,
        pathOrUri: String,
        displayName: String,
        category: com.hmashik.nexacloud.domain.model.FileCategory,
        mimeTypeHint: String = ""
    ): SavedDeviceExport? {
        if (pathOrUri.startsWith("content://")) {
            return saveUriToNexaCloudMediaStore(
                context = context,
                sourceUri = Uri.parse(pathOrUri),
                displayName = displayName,
                category = category,
                mimeTypeHint = mimeTypeHint
            )
        }
        return saveFileToNexaCloudMediaStore(context, File(pathOrUri), displayName, category)
    }

    fun saveUriToNexaCloudMediaStore(
        context: Context,
        sourceUri: Uri,
        displayName: String,
        category: com.hmashik.nexacloud.domain.model.FileCategory,
        mimeTypeHint: String = ""
    ): SavedDeviceExport? {
        return runCatching {
            val cleanName = sanitizeFileName(displayName.ifBlank { queryDisplayName(context, sourceUri) })
            val mimeType = mimeTypeHint.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: resolveMimeType(context, sourceUri, cleanName)
            val subDirName = subDirNameForCategory(category)
            val streamCopy: (java.io.OutputStream) -> Unit = { out ->
                val input = context.contentResolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Unable to read source URI stream.")
                input.use { src ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        val read = src.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            exportStreamToNexaCloudMediaStore(context, cleanName, mimeType, category, subDirName, streamCopy)
        }.getOrNull()
    }

    private fun subDirNameForCategory(category: com.hmashik.nexacloud.domain.model.FileCategory): String = when (category) {
        com.hmashik.nexacloud.domain.model.FileCategory.IMAGES -> "Images"
        com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS -> "Videos"
        com.hmashik.nexacloud.domain.model.FileCategory.AUDIO -> "Audio"
        com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS -> "Documents"
        com.hmashik.nexacloud.domain.model.FileCategory.ARCHIVES -> "Archives"
        com.hmashik.nexacloud.domain.model.FileCategory.APKS -> "Apps"
        com.hmashik.nexacloud.domain.model.FileCategory.OTHER,
        com.hmashik.nexacloud.domain.model.FileCategory.ALL -> "Others"
    }

    private fun exportStreamToNexaCloudMediaStore(
        context: Context,
        cleanName: String,
        mimeType: String,
        category: com.hmashik.nexacloud.domain.model.FileCategory,
        subDirName: String,
        writeTo: (java.io.OutputStream) -> Unit
    ): SavedDeviceExport {
        val hasAllFiles = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q
        }

        if (hasAllFiles) {
            @Suppress("DEPRECATION")
            val rootDir = android.os.Environment.getExternalStorageDirectory()
            val targetDir = File(rootDir, "NexaCloud/$subDirName").apply { mkdirs() }
            if (targetDir.exists() && targetDir.canWrite()) {
                var targetFile = File(targetDir, cleanName)
                if (targetFile.exists()) {
                    val base = targetFile.nameWithoutExtension
                    val ext = targetFile.extension
                    val suffix = System.currentTimeMillis().toString().takeLast(5)
                    targetFile = File(targetDir, if (ext.isNotEmpty()) "${base}_$suffix.$ext" else "${base}_$suffix")
                }
                FileOutputStream(targetFile).use { writeTo(it) }
                android.media.MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetFile.absolutePath),
                    arrayOf(mimeType)
                ) { _, _ -> }
                return SavedDeviceExport(
                    folderName = subDirName,
                    relativeDisplayPath = "NexaCloud/$subDirName/${targetFile.name}",
                    file = targetFile,
                    uri = Uri.fromFile(targetFile)
                )
            }
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val (collectionUri, basePublicDir) = when (category) {
                com.hmashik.nexacloud.domain.model.FileCategory.IMAGES ->
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_PICTURES
                com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS ->
                    android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_MOVIES
                com.hmashik.nexacloud.domain.model.FileCategory.AUDIO ->
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_MUSIC
                com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS ->
                    android.provider.MediaStore.Files.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY) to android.os.Environment.DIRECTORY_DOCUMENTS
                else ->
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI to android.os.Environment.DIRECTORY_DOWNLOADS
            }
            val relativePath = "$basePublicDir/NexaCloud/$subDirName"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(collectionUri, values)
                ?: throw IllegalStateException("MediaStore failed to allocate destination.")
            try {
                resolver.openOutputStream(insertedUri)?.use { out -> writeTo(out) }
                    ?: throw IllegalStateException("Unable to write exported file stream.")

                val complete = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(insertedUri, complete, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(insertedUri, null, null) }
                throw t
            }
            return SavedDeviceExport(
                folderName = subDirName,
                relativeDisplayPath = "$relativePath/$cleanName",
                file = null,
                uri = insertedUri
            )
        }

        @Suppress("DEPRECATION")
        val publicBase = when (category) {
            com.hmashik.nexacloud.domain.model.FileCategory.IMAGES -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES)
            com.hmashik.nexacloud.domain.model.FileCategory.VIDEOS -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES)
            com.hmashik.nexacloud.domain.model.FileCategory.AUDIO -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC)
            com.hmashik.nexacloud.domain.model.FileCategory.DOCUMENTS -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS)
            else -> android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        }
        val targetDir = File(publicBase, "NexaCloud/$subDirName").apply { mkdirs() }
        val targetFile = File(targetDir, cleanName)
        FileOutputStream(targetFile).use { writeTo(it) }
        android.media.MediaScannerConnection.scanFile(
            context,
            arrayOf(targetFile.absolutePath),
            arrayOf(mimeType)
        ) { _, _ -> }
        return SavedDeviceExport(
            folderName = subDirName,
            relativeDisplayPath = "NexaCloud/$subDirName/$cleanName",
            file = targetFile,
            uri = Uri.fromFile(targetFile)
        )
    }

    /**
     * Legacy convenience wrapper that exports to NexaCloud/<Category> and returns the File if direct path was written.
     */
    fun saveFileToNexaCloudFolder(
        context: Context,
        sourceFile: File,
        displayName: String,
        category: com.hmashik.nexacloud.domain.model.FileCategory
    ): File? = saveFileToNexaCloudMediaStore(context, sourceFile, displayName, category)?.file

    /**
     * Directly launches the native Android package installer for an APK file.
     */
    fun installApk(context: Context, apkFile: File): Boolean {
        return ApkInstallerHelper.installApk(context, apkFile) is ApkInstallLaunchResult.LaunchedInstaller
    }
}
