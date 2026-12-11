package com.hmashik.nexacloud.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.domain.model.DeviceDuplicateGroup
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.DeviceFolderSize
import com.hmashik.nexacloud.domain.model.DeviceRecycleItem
import com.hmashik.nexacloud.domain.model.DeviceStorageBreakdown
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.InstalledAppInfo
import com.hmashik.nexacloud.domain.model.StorageAgeBucket
import com.hmashik.nexacloud.domain.model.StorageCacheBreakdown
import com.hmashik.nexacloud.domain.model.StorageSizeBucket
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceStorageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore
) {
    val favoritePathsFlow: Flow<Set<String>> = preferencesDataStore.deviceFavoritePathsFlow

    suspend fun toggleDeviceFavorite(path: String) {
        preferencesDataStore.toggleDeviceFavorite(path)
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasMediaPermissions(): Boolean {
        if (hasAllFilesAccess()) return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun getRootDirectory(): File = Environment.getExternalStorageDirectory()

    fun getPublicDownloadsDirectory(): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return if (pub != null && (pub.exists() || pub.mkdirs()) && pub.canWrite()) {
            pub
        } else {
            File(context.filesDir, "downloads").apply { mkdirs() }
        }
    }

    fun getRecycleBinDirectory(): File =
        File(context.filesDir, "device_trash").apply { mkdirs() }

    suspend fun getStorageBreakdown(): DeviceStorageBreakdown = withContext(Dispatchers.IO) {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes
        val freeBytes = stat.availableBytes
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val audioStats = queryMediaCategorySummary(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        val videoStats = queryMediaCategorySummary(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val imageStats = queryMediaCategorySummary(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val otherStats = queryOtherFilesSummary()

        val indexedMediaBytes = audioStats.second + videoStats.second + imageStats.second + otherStats.second
        val systemAndAppsBytes = (usedBytes - indexedMediaBytes).coerceAtLeast(0L)

        val largestFolders = if (hasAllFilesAccess()) {
            val root = getRootDirectory()
            root.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") && it.name != "Android" }
                ?.map { dir ->
                    DeviceFolderSize(
                        name = dir.name,
                        path = dir.absolutePath,
                        sizeBytes = boundedDirSize(dir, maxDepth = 4)
                    )
                }
                ?.filter { it.sizeBytes > 0L }
                ?.sortedByDescending { it.sizeBytes }
                ?.take(12)
                ?: emptyList()
        } else {
            emptyList()
        }

        val (ageBuckets, sizeBuckets) = queryAgeAndSizeBuckets()

        DeviceStorageBreakdown(
            totalBytes = totalBytes,
            usedBytes = usedBytes,
            freeBytes = freeBytes,
            audioBytes = audioStats.second,
            audioCount = audioStats.first,
            videoBytes = videoStats.second,
            videoCount = videoStats.first,
            imageBytes = imageStats.second,
            imageCount = imageStats.first,
            otherBytes = otherStats.second,
            otherCount = otherStats.first,
            systemAndAppsBytes = systemAndAppsBytes,
            largestFolders = largestFolders,
            ageBuckets = ageBuckets,
            sizeBuckets = sizeBuckets,
            hasAllFilesAccess = hasAllFilesAccess(),
            hasMediaAccess = hasMediaPermissions()
        )
    }

    suspend fun getAppCacheBreakdown(activeUploadStagingPaths: Set<String> = emptySet()): StorageCacheBreakdown =
        withContext(Dispatchers.IO) {
            val offlineDir = File(context.filesDir, "downloads")
            val offlineBytes = FileUtils.calculateDirectorySize(offlineDir)

            val stagingDir = File(context.cacheDir, "upload_staging")
            val viewerTempDir = File(context.cacheDir, "viewer_temp")
            val apkShareDir = File(context.cacheDir, "apk_share")
            val coilDir = File(context.cacheDir, "coil_image_cache")
            val oldImageCacheDir = File(context.cacheDir, "image_cache")

            val stagingBytes = FileUtils.calculateDirectorySize(stagingDir) +
                FileUtils.calculateDirectorySize(viewerTempDir) +
                FileUtils.calculateDirectorySize(apkShareDir)
            val coilBytes = FileUtils.calculateDirectorySize(coilDir) +
                FileUtils.calculateDirectorySize(oldImageCacheDir)

            val knownDirs = setOf(
                stagingDir.name,
                viewerTempDir.name,
                apkShareDir.name,
                coilDir.name,
                oldImageCacheDir.name
            )
            val otherCache = context.cacheDir.listFiles()
                ?.filter { it.name !in knownDirs }
                ?.sumOf { FileUtils.calculateDirectorySize(it) }
                ?: 0L
            val thumbsBytes = FileUtils.calculateDirectorySize(File(context.filesDir, "cloud_thumbs"))

            StorageCacheBreakdown(
                offlineCloudBytes = offlineBytes,
                stagingCacheBytes = stagingBytes,
                coilCacheBytes = coilBytes,
                otherCacheBytes = otherCache + thumbsBytes
            )
        }

    suspend fun clearTemporaryCaches(activeUploadStagingPaths: Set<String> = emptySet()): Long =
        withContext(Dispatchers.IO) {
            val before = getAppCacheBreakdown(activeUploadStagingPaths).totalTemporaryBytes
            val stagingDir = File(context.cacheDir, "upload_staging")
            if (stagingDir.exists()) {
                stagingDir.listFiles()?.forEach { child ->
                    val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                    if (canonical !in activeUploadStagingPaths) {
                        runCatching { child.deleteRecursively() }
                    }
                }
            }
            listOf("viewer_temp", "apk_share", "coil_image_cache", "image_cache").forEach { dirName ->
                val dir = File(context.cacheDir, dirName)
                if (dir.exists()) {
                    dir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
                }
            }
            val keep = setOf("upload_staging")
            context.cacheDir.listFiles()?.forEach { child ->
                if (child.name !in keep) {
                    runCatching { child.deleteRecursively() }
                }
            }
            val after = getAppCacheBreakdown(activeUploadStagingPaths).totalTemporaryBytes
            (before - after).coerceAtLeast(0L)
        }

    data class AppStorageBreakdown(
        val tdlibCacheBytes: Long = 0L,
        val coilCacheBytes: Long = 0L,
        val tempStagingBytes: Long = 0L,
        val thumbnailsBytes: Long = 0L,
        val vaultEncryptedBytes: Long = 0L,
        val offlineDownloadsBytes: Long = 0L,
        val databaseBytes: Long = 0L,
        val otherAppDataBytes: Long = 0L
    ) {
        val totalAppDataBytes: Long
            get() = tdlibCacheBytes +
                coilCacheBytes +
                tempStagingBytes +
                thumbnailsBytes +
                vaultEncryptedBytes +
                offlineDownloadsBytes +
                databaseBytes +
                otherAppDataBytes
    }

    suspend fun getDetailedAppStorageBreakdown(): AppStorageBreakdown = withContext(Dispatchers.IO) {
        val tdlibFilesSize = context.filesDir.listFiles()
            ?.filter { it.name.startsWith("tdlib") }
            ?.sumOf { FileUtils.calculateDirectorySize(it) }
            ?: 0L
        val tdlibCacheSize = context.cacheDir.listFiles()
            ?.filter { it.name.startsWith("tdlib") }
            ?.sumOf { FileUtils.calculateDirectorySize(it) }
            ?: 0L
        val tdlibTotal = tdlibFilesSize + tdlibCacheSize

        val coilTotal = FileUtils.calculateDirectorySize(File(context.cacheDir, "coil_image_cache")) +
            FileUtils.calculateDirectorySize(File(context.cacheDir, "image_cache"))

        val tempDirNames = setOf(
            "upload_staging",
            "viewer_temp",
            "apk_share",
            "vault_view",
            "vault_import_stage",
            "vault_restore_stage",
            "doc_scan_temp"
        )
        val tempTotal = tempDirNames.sumOf { name ->
            FileUtils.calculateDirectorySize(File(context.cacheDir, name))
        }

        val thumbsTotal = FileUtils.calculateDirectorySize(File(context.filesDir, "cloud_thumbs")) +
            FileUtils.calculateDirectorySize(File(context.filesDir, "face_thumbs")) +
            FileUtils.calculateDirectorySize(File(context.filesDir, "vault_thumbs"))

        val vaultTotal = FileUtils.calculateDirectorySize(File(context.filesDir, "vault_encrypted"))
        val offlineTotal = FileUtils.calculateDirectorySize(File(context.filesDir, "downloads"))

        val dbFile = context.getDatabasePath("nexacloud.db")
        val dbWal = File("${dbFile.absolutePath}-wal")
        val dbShm = File("${dbFile.absolutePath}-shm")
        val dbTotal = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (dbWal.exists()) dbWal.length() else 0L) +
            (if (dbShm.exists()) dbShm.length() else 0L)

        val knownFilesDirs = setOf("cloud_thumbs", "face_thumbs", "vault_thumbs", "vault_encrypted", "downloads")
        val knownCacheDirs = tempDirNames + setOf("coil_image_cache", "image_cache")
        val otherFiles = context.filesDir.listFiles()
            ?.filter { !it.name.startsWith("tdlib") && it.name !in knownFilesDirs }
            ?.sumOf { FileUtils.calculateDirectorySize(it) }
            ?: 0L
        val otherCache = context.cacheDir.listFiles()
            ?.filter { !it.name.startsWith("tdlib") && it.name !in knownCacheDirs }
            ?.sumOf { FileUtils.calculateDirectorySize(it) }
            ?: 0L

        AppStorageBreakdown(
            tdlibCacheBytes = tdlibTotal,
            coilCacheBytes = coilTotal,
            tempStagingBytes = tempTotal,
            thumbnailsBytes = thumbsTotal,
            vaultEncryptedBytes = vaultTotal,
            offlineDownloadsBytes = offlineTotal,
            databaseBytes = dbTotal,
            otherAppDataBytes = otherFiles + otherCache
        )
    }

    suspend fun clearCoilAndAppCache(activeUploadStagingPaths: Set<String> = emptySet()): Long =
        withContext(Dispatchers.IO) {
            val before = getDetailedAppStorageBreakdown()
            listOf("coil_image_cache", "image_cache").forEach { name ->
                File(context.cacheDir, name).takeIf { it.exists() }?.listFiles()?.forEach {
                    runCatching { it.deleteRecursively() }
                }
            }
            cleanTempStagingFiles(activeUploadStagingPaths)
            val after = getDetailedAppStorageBreakdown()
            (before.totalAppDataBytes - after.totalAppDataBytes).coerceAtLeast(0L)
        }

    suspend fun cleanTempStagingFiles(activeUploadStagingPaths: Set<String> = emptySet()): Long =
        withContext(Dispatchers.IO) {
            val before = getDetailedAppStorageBreakdown().tempStagingBytes
            val stagingDir = File(context.cacheDir, "upload_staging")
            if (stagingDir.exists()) {
                stagingDir.listFiles()?.forEach { child ->
                    val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                    if (canonical !in activeUploadStagingPaths) {
                        runCatching { child.deleteRecursively() }
                    }
                }
            }
            listOf(
                "viewer_temp",
                "apk_share",
                "vault_view",
                "vault_import_stage",
                "vault_restore_stage",
                "doc_scan_temp"
            ).forEach { dirName ->
                File(context.cacheDir, dirName).takeIf { it.exists() }?.listFiles()?.forEach {
                    runCatching { it.deleteRecursively() }
                }
            }
            val after = getDetailedAppStorageBreakdown().tempStagingBytes
            (before - after).coerceAtLeast(0L)
        }

    suspend fun removeUnusedThumbnails(referencedThumbPaths: Set<String>): Long =
        withContext(Dispatchers.IO) {
            val cloudThumbsDir = File(context.filesDir, "cloud_thumbs")
            if (!cloudThumbsDir.exists()) return@withContext 0L
            var freed = 0L
            cloudThumbsDir.listFiles()?.forEach { file ->
                val abs = file.absolutePath
                if (abs !in referencedThumbPaths) {
                    val size = file.length()
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        freed += size
                    }
                }
            }
            freed
        }

    suspend fun performDatabaseMaintenance(database: com.hmashik.nexacloud.data.local.NexaCloudDatabase): Long =
        withContext(Dispatchers.IO) {
            val before = getDetailedAppStorageBreakdown().databaseBytes
            runCatching {
                val sqlite = database.openHelper.writableDatabase
                sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                sqlite.execSQL("VACUUM")
            }
            val after = getDetailedAppStorageBreakdown().databaseBytes
            (before - after).coerceAtLeast(0L)
        }

    suspend fun listDirectory(
        directory: File,
        showHidden: Boolean = false
    ): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        if (!directory.exists() || !directory.isDirectory || !directory.canRead()) {
            return@withContext emptyList()
        }
        val children = directory.listFiles() ?: return@withContext emptyList()
        children
            .filter { showHidden || !it.name.startsWith(".") }
            .map { file ->
                val childCount = if (file.isDirectory) {
                    file.listFiles()?.count { showHidden || !it.name.startsWith(".") } ?: 0
                } else 0
                DeviceFileItem(
                    path = file.absolutePath,
                    name = file.name,
                    sizeBytes = if (file.isDirectory) 0L else file.length(),
                    lastModified = file.lastModified(),
                    mimeType = if (file.isDirectory) "inode/directory" else guessMime(file.name),
                    isDirectory = file.isDirectory,
                    childCount = childCount,
                    isHidden = file.name.startsWith(".")
                )
            }
    }

    suspend fun queryMediaFiles(
        category: FileCategory,
        limit: Int = Int.MAX_VALUE
    ): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val uri = when (category) {
            FileCategory.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val sort = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = mutableListOf<DeviceFileItem>()
        runCatching {
            context.contentResolver.query(uri, projection, null, null, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && results.size < limit) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else File(path).name
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modifiedSec = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(name)
                    if (name.isBlank()) continue
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    results += DeviceFileItem(
                        path = path.ifBlank { contentUri },
                        name = name,
                        sizeBytes = size,
                        lastModified = modifiedSec * 1000L,
                        mimeType = mime,
                        isDirectory = false,
                        contentUri = contentUri,
                        isHidden = name.startsWith(".")
                    )
                }
            }
        }
        results
    }

    suspend fun queryFilesByExtensions(
        extensions: Set<String>,
        limit: Int = 500
    ): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val cleanExts = extensions.map { it.lowercase(Locale.ROOT).trimStart('.') }.toSet()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val sort = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = mutableListOf<DeviceFileItem>()
        val seenPaths = HashSet<String>()

        runCatching {
            context.contentResolver.query(uri, projection, null, null, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && results.size < limit) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else File(path).name
                    if (name.isBlank()) continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext !in cleanExts) continue
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue
                    val modifiedSec = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(name)
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val key = path.ifBlank { contentUri }
                    if (!seenPaths.add(key)) continue
                    results += DeviceFileItem(
                        path = key,
                        name = name,
                        sizeBytes = size,
                        lastModified = modifiedSec * 1000L,
                        mimeType = mime,
                        isDirectory = false,
                        contentUri = contentUri,
                        isHidden = name.startsWith(".")
                    )
                }
            }
        }

        if (results.size < limit && hasAllFilesAccess()) {
            walkFilesBounded(getRootDirectory(), maxDepth = 5) { file ->
                if (file.isFile && results.size < limit && !file.absolutePath.contains("/Android/")) {
                    val ext = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext in cleanExts && file.length() > 0L && seenPaths.add(file.absolutePath)) {
                        results += file.toDeviceItem()
                    }
                }
            }
        }

        results.sortedByDescending { it.lastModified }
    }

    suspend fun queryVirtualDirectory(
        relativePath: String,
        showHidden: Boolean = false
    ): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val targetRel = relativePath.trim('/').trim()
        val rootPath = getRootDirectory().absolutePath.trimEnd('/')
        val uri = MediaStore.Files.getContentUri("external")
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE
            )
        }

        val folderCounts = linkedMapOf<String, Int>()
        val folderModified = linkedMapOf<String, Long>()
        val directFiles = mutableListOf<DeviceFileItem>()

        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val rawPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val name = rawName.ifBlank { File(rawPath).name }
                    if (name.isBlank()) continue
                    if (!showHidden && name.startsWith(".")) continue

                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(name)
                    if (mime == "inode/directory" || size <= 0L) continue

                    val modifiedMs = (if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L) * 1000L
                    val rawRel = if (relIdx >= 0) cursor.getString(relIdx).orEmpty() else ""
                    val resolvedRel = when {
                        rawRel.isNotBlank() -> rawRel.trim('/')
                        rawPath.startsWith("$rootPath/") -> {
                            File(rawPath).parent?.removePrefix(rootPath)?.trim('/').orEmpty()
                        }
                        else -> ""
                    }

                    if (!showHidden && resolvedRel.split('/').any { it.startsWith(".") }) continue

                    if (resolvedRel.equals(targetRel, ignoreCase = true)) {
                        val contentUri = ContentUris.withAppendedId(uri, id).toString()
                        directFiles += DeviceFileItem(
                            path = rawPath.ifBlank { contentUri },
                            name = name,
                            sizeBytes = size,
                            lastModified = modifiedMs,
                            mimeType = mime,
                            isDirectory = false,
                            contentUri = contentUri,
                            isHidden = name.startsWith(".")
                        )
                    } else {
                        val subName = when {
                            targetRel.isEmpty() && resolvedRel.isNotEmpty() -> resolvedRel.substringBefore('/')
                            targetRel.isNotEmpty() && resolvedRel.startsWith("$targetRel/", ignoreCase = true) ->
                                resolvedRel.substring(targetRel.length + 1).substringBefore('/')
                            else -> ""
                        }
                        if (subName.isNotBlank()) {
                            folderCounts[subName] = (folderCounts[subName] ?: 0) + 1
                            val prevMod = folderModified[subName] ?: 0L
                            if (modifiedMs > prevMod) folderModified[subName] = modifiedMs
                        }
                    }
                }
            }
        }

        val dirs = folderCounts.entries.map { (folderName, count) ->
            val relChild = if (targetRel.isEmpty()) folderName else "$targetRel/$folderName"
            DeviceFileItem(
                path = "$rootPath/$relChild",
                name = folderName,
                sizeBytes = 0L,
                lastModified = folderModified[folderName] ?: 0L,
                mimeType = "inode/directory",
                isDirectory = true,
                childCount = count,
                contentUri = "",
                isHidden = folderName.startsWith(".")
            )
        }.sortedBy { it.name.lowercase(Locale.ROOT) }

        val files = directFiles.sortedBy { it.name.lowercase(Locale.ROOT) }
        dirs + files
    }

    suspend fun queryVirtualFolderFilesRecursive(relativePath: String): List<Pair<String, DeviceFileItem>> =
        withContext(Dispatchers.IO) {
            val targetRel = relativePath.trim('/').trim()
            val rootPath = getRootDirectory().absolutePath.trimEnd('/')
            val uri = MediaStore.Files.getContentUri("external")
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATA,
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.DATE_MODIFIED,
                    MediaStore.MediaColumns.MIME_TYPE
                )
            } else {
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATA,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.DATE_MODIFIED,
                    MediaStore.MediaColumns.MIME_TYPE
                )
            }
            val out = mutableListOf<Pair<String, DeviceFileItem>>()
            runCatching {
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                    } else -1
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idIdx)
                        val rawPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                        val name = (if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "").ifBlank { File(rawPath).name }
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(name)
                        if (name.isBlank() || mime == "inode/directory" || size <= 0L) continue
                        val rawRel = if (relIdx >= 0) cursor.getString(relIdx).orEmpty() else ""
                        val resolvedRel = when {
                            rawRel.isNotBlank() -> rawRel.trim('/')
                            rawPath.startsWith("$rootPath/") -> {
                                File(rawPath).parent?.removePrefix(rootPath)?.trim('/').orEmpty()
                            }
                            else -> ""
                        }
                        val matches = if (targetRel.isEmpty()) true else {
                            resolvedRel.equals(targetRel, ignoreCase = true) ||
                                resolvedRel.startsWith("$targetRel/", ignoreCase = true)
                        }
                        if (!matches) continue
                        val subRel = when {
                            targetRel.isEmpty() -> resolvedRel
                            resolvedRel.equals(targetRel, ignoreCase = true) -> ""
                            else -> resolvedRel.substring(targetRel.length + 1)
                        }
                        val contentUri = ContentUris.withAppendedId(uri, id).toString()
                        val modifiedMs = (if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L) * 1000L
                        out += subRel to DeviceFileItem(
                            path = rawPath.ifBlank { contentUri },
                            name = name,
                            sizeBytes = size,
                            lastModified = modifiedMs,
                            mimeType = mime,
                            isDirectory = false,
                            contentUri = contentUri,
                            isHidden = name.startsWith(".")
                        )
                    }
                }
            }
            out
        }

    suspend fun searchDeviceFiles(query: String, category: FileCategory): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val clean = query.trim().lowercase(Locale.ROOT)
        val pool = when (category) {
            FileCategory.IMAGES -> queryMediaFiles(FileCategory.IMAGES)
            FileCategory.VIDEOS -> queryMediaFiles(FileCategory.VIDEOS)
            FileCategory.AUDIO -> queryMediaFiles(FileCategory.AUDIO)
            else -> {
                val media = (queryMediaFiles(FileCategory.IMAGES) +
                    queryMediaFiles(FileCategory.VIDEOS) +
                    queryMediaFiles(FileCategory.AUDIO))
                val docs = if (hasAllFilesAccess()) scanDocumentsAndAll(limit = 300) else emptyList()
                (media + docs).distinctBy { it.path }
            }
        }
        pool.filter { item ->
            val matchesCat = category == FileCategory.ALL || item.category == category
            val matchesQuery = clean.isBlank() || item.name.lowercase(Locale.ROOT).contains(clean)
            matchesCat && matchesQuery
        }.sortedByDescending { it.lastModified }
    }

    suspend fun findLargeFiles(minBytes: Long = 50L * 1024L * 1024L): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<DeviceFileItem>()
        if (hasAllFilesAccess()) {
            walkFilesBounded(getRootDirectory(), maxDepth = 6) { file ->
                if (file.isFile && file.length() >= minBytes) {
                    results += file.toDeviceItem()
                }
            }
        } else {
            val uri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE
            )
            runCatching {
                context.contentResolver.query(
                    uri,
                    projection,
                    "${MediaStore.MediaColumns.SIZE} >= ?",
                    arrayOf(minBytes.toString()),
                    "${MediaStore.MediaColumns.SIZE} DESC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    while (cursor.moveToNext() && results.size < 200) {
                        val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else File(path).name
                        val contentUri = ContentUris.withAppendedId(uri, cursor.getLong(idIdx)).toString()
                        results += DeviceFileItem(
                            path = path.ifBlank { contentUri },
                            name = name,
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                            lastModified = if (dateIdx >= 0) cursor.getLong(dateIdx) * 1000L else 0L,
                            mimeType = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(name),
                            isDirectory = false,
                            contentUri = contentUri
                        )
                    }
                }
            }
        }
        results.sortedByDescending { it.sizeBytes }
    }

    suspend fun findDuplicateFiles(): List<DeviceDuplicateGroup> = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<File>()
        if (hasAllFilesAccess()) {
            walkFilesBounded(getRootDirectory(), maxDepth = 5) { file ->
                if (file.isFile && file.length() > 1024L && !file.absolutePath.contains("/Android/")) {
                    candidates += file
                }
            }
        } else {
            (queryMediaFiles(FileCategory.IMAGES) + queryMediaFiles(FileCategory.VIDEOS))
                .mapNotNull { item -> File(item.path).takeIf { it.exists() && it.isFile } }
                .let { candidates.addAll(it) }
        }

        val sizeGroups = candidates.groupBy { it.length() }.values.filter { it.size > 1 }
        val hashGroups = mutableMapOf<String, MutableList<DeviceFileItem>>()
        for (sameSize in sizeGroups) {
            if (hashGroups.size > 80) break
            for (file in sameSize) {
                val sha = runCatching { FileUtils.computeSha256(file) }.getOrNull().orEmpty()
                if (sha.isNotBlank()) {
                    hashGroups.getOrPut(sha) { mutableListOf() }.add(file.toDeviceItem())
                }
            }
        }
        hashGroups.entries
            .filter { it.value.size > 1 }
            .map { (sha, files) ->
                DeviceDuplicateGroup(
                    sha256 = sha,
                    sizeBytes = files.first().sizeBytes,
                    files = files.sortedByDescending { it.lastModified }
                )
            }
            .sortedByDescending { it.sizeBytes * it.files.size }
    }

    suspend fun findHiddenFiles(): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<DeviceFileItem>()
        if (hasAllFilesAccess()) {
            walkFilesBounded(getRootDirectory(), maxDepth = 5, includeHiddenDirs = true) { file ->
                if (file.name.startsWith(".") && file.name != "." && file.name != "..") {
                    results += file.toDeviceItem(childCount = if (file.isDirectory) file.listFiles()?.size ?: 0 else 0)
                }
            }
        }
        results.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    suspend fun listDownloads(): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<DeviceFileItem>()
        val publicDl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (publicDl != null && publicDl.exists() && publicDl.canRead()) {
            publicDl.listFiles()?.forEach { f ->
                items += f.toDeviceItem(childCount = if (f.isDirectory) f.listFiles()?.size ?: 0 else 0)
            }
        }
        val appDl = File(context.filesDir, "downloads")
        if (appDl.exists()) {
            appDl.listFiles()?.forEach { f ->
                items += f.toDeviceItem(childCount = if (f.isDirectory) f.listFiles()?.size ?: 0 else 0)
            }
        }
        items.distinctBy { it.path }.sortedByDescending { it.lastModified }
    }

    suspend fun moveToRecycleBin(file: File): Result<DeviceRecycleItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists()) { "File not found." }
            val binDir = getRecycleBinDirectory()
            val stampedName = "${System.currentTimeMillis()}__${file.name}"
            val trashed = File(binDir, stampedName)
            File(binDir, "$stampedName.meta").writeText(file.absolutePath)
            if (file.isDirectory) {
                file.copyRecursively(trashed, overwrite = true)
                file.deleteRecursively()
            } else {
                FileUtils.copyFileStreaming(file, trashed)
                file.delete()
            }
            DeviceRecycleItem(
                trashedPath = trashed.absolutePath,
                originalPath = file.absolutePath,
                name = file.name,
                sizeBytes = FileUtils.calculateDirectorySize(trashed),
                trashedAt = trashed.lastModified()
            )
        }
    }

    suspend fun listRecycleBin(): List<DeviceRecycleItem> = withContext(Dispatchers.IO) {
        val binDir = getRecycleBinDirectory()
        binDir.listFiles()
            ?.filter { !it.name.endsWith(".meta") }
            ?.map { file ->
                val metaFile = File(binDir, "${file.name}.meta")
                val originalPath = if (metaFile.exists()) metaFile.readText().trim() else ""
                val displayName = file.name.substringAfter("__", file.name)
                DeviceRecycleItem(
                    trashedPath = file.absolutePath,
                    originalPath = originalPath,
                    name = displayName,
                    sizeBytes = FileUtils.calculateDirectorySize(file),
                    trashedAt = file.lastModified()
                )
            }
            ?.sortedByDescending { it.trashedAt }
            ?: emptyList()
    }

    suspend fun restoreFromRecycleBin(item: DeviceRecycleItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trashed = File(item.trashedPath)
            require(trashed.exists()) { "Trashed item no longer exists." }
            val target = if (item.originalPath.isNotBlank()) {
                File(item.originalPath)
            } else {
                File(getPublicDownloadsDirectory(), item.name)
            }
            target.parentFile?.mkdirs()
            if (trashed.isDirectory) {
                trashed.copyRecursively(target, overwrite = true)
                trashed.deleteRecursively()
            } else {
                FileUtils.copyFileStreaming(trashed, target)
                trashed.delete()
            }
            File(trashed.parentFile, "${trashed.name}.meta").delete()
            target
        }
    }

    suspend fun deletePermanentlyFromRecycleBin(item: DeviceRecycleItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trashed = File(item.trashedPath)
            File(trashed.parentFile, "${trashed.name}.meta").delete()
            if (trashed.isDirectory) trashed.deleteRecursively() else trashed.delete()
            Unit
        }
    }

    suspend fun renameFile(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = FileUtils.sanitizeFileName(newName)
            val target = File(file.parentFile, clean)
            require(!target.exists()) { "A file named \"$clean\" already exists." }
            check(file.renameTo(target)) { "Unable to rename file. Grant All Files Access in Settings." }
            target
        }
    }

    suspend fun compressFilesToDownloads(files: List<File>, archiveName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(files.isNotEmpty()) { "Select at least one file to compress." }
            val clean = FileUtils.sanitizeFileName(archiveName).let {
                if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
            }
            val outFile = File(getPublicDownloadsDirectory(), clean)
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                val buf = ByteArray(64 * 1024)
                for (f in files) {
                    addFileToZip(zos, f, f.name, buf)
                }
            }
            outFile
        }
    }

    suspend fun compressUrisToDownloads(uris: List<Uri>, archiveName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(uris.isNotEmpty()) { "Select at least one file to compress." }
            val clean = FileUtils.sanitizeFileName(archiveName).let {
                if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
            }
            val outFile = File(getPublicDownloadsDirectory(), clean)
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                val buf = ByteArray(64 * 1024)
                val used = mutableSetOf<String>()
                for (uri in uris) {
                    var name = FileUtils.queryDisplayName(context, uri)
                    while (!used.add(name)) {
                        name = "${System.currentTimeMillis()}_$name"
                    }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        zos.putNextEntry(ZipEntry(name))
                        BufferedInputStream(input).use { bis ->
                            while (true) {
                                val read = bis.read(buf)
                                if (read <= 0) break
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
            }
            outFile
        }
    }

    suspend fun extractZipToDownloads(zipUri: Uri): Result<Pair<File, List<File>>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = FileUtils.queryDisplayName(context, zipUri).substringBeforeLast('.')
            val outDir = File(getPublicDownloadsDirectory(), "${FileUtils.sanitizeFileName(baseName)}_${System.currentTimeMillis() % 10000}").apply {
                mkdirs()
            }
            val canonicalBase = outDir.canonicalPath
            val extracted = mutableListOf<File>()
            val buf = ByteArray(64 * 1024)
            val input = context.contentResolver.openInputStream(zipUri)
                ?: throw IllegalStateException("Cannot read selected archive.")
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val target = File(outDir, entry.name)
                    val canonicalTarget = target.canonicalPath
                    if (!canonicalTarget.startsWith(canonicalBase + File.separator) && canonicalTarget != canonicalBase) {
                        throw SecurityException("Blocked unsafe entry: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { fos ->
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                fos.write(buf, 0, read)
                            }
                        }
                        extracted.add(target)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            outDir to extracted
        }
    }

    suspend fun listInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(0)
        }
        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val apkFile = File(appInfo.publicSourceDir ?: appInfo.sourceDir ?: return@mapNotNull null)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = appInfo.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg.packageName
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkg.longVersionCode else @Suppress("DEPRECATION") pkg.versionCode.toLong()
            InstalledAppInfo(
                packageName = pkg.packageName,
                appName = label,
                versionName = pkg.versionName ?: "1.0",
                versionCode = vCode,
                apkSizeBytes = if (apkFile.exists()) apkFile.length() else 0L,
                apkSourcePath = apkFile.absolutePath,
                isSystemApp = isSystem,
                iconDrawable = runCatching { appInfo.loadIcon(pm) }.getOrNull()
            )
        }.sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    suspend fun prepareApkForSharing(app: InstalledAppInfo): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(app.apkSourcePath)
            require(src.exists() && src.canRead()) { "APK source is protected or unreadable." }
            val dir = File(context.cacheDir, "apk_share").apply { mkdirs() }
            val dest = File(dir, "${FileUtils.sanitizeFileName(app.appName)}_v${app.versionName}.apk")
            FileUtils.copyFileStreaming(src, dest)
            dest
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String, buf: ByteArray) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                addFileToZip(zos, child, "$entryName/${child.name}", buf)
            }
        } else if (file.isFile) {
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(file.inputStream()).use { bis ->
                while (true) {
                    val read = bis.read(buf)
                    if (read <= 0) break
                    zos.write(buf, 0, read)
                }
            }
            zos.closeEntry()
        }
    }

    private fun scanDocumentsAndAll(limit: Int): List<DeviceFileItem> {
        val out = mutableListOf<DeviceFileItem>()
        walkFilesBounded(getRootDirectory(), maxDepth = 4) { file ->
            if (file.isFile && out.size < limit && !file.absolutePath.contains("/Android/")) {
                out += file.toDeviceItem()
            }
        }
        return out
    }

    private fun walkFilesBounded(
        dir: File,
        maxDepth: Int,
        depth: Int = 0,
        includeHiddenDirs: Boolean = false,
        onFile: (File) -> Unit
    ) {
        if (depth > maxDepth || !dir.exists() || !dir.canRead()) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (!includeHiddenDirs && child.name.startsWith(".")) {
                if (depth > 0) continue
            }
            onFile(child)
            if (child.isDirectory && child.name != "Android") {
                walkFilesBounded(child, maxDepth, depth + 1, includeHiddenDirs, onFile)
            }
        }
    }

    private fun boundedDirSize(dir: File, maxDepth: Int, depth: Int = 0): Long {
        if (depth > maxDepth || !dir.exists() || !dir.canRead()) return 0L
        if (dir.isFile) return dir.length()
        var sum = 0L
        dir.listFiles()?.forEach { child ->
            sum += if (child.isDirectory) boundedDirSize(child, maxDepth, depth + 1) else child.length()
        }
        return sum
    }

    private fun queryMediaCategorySummary(uri: Uri): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        val projection = arrayOf(MediaStore.MediaColumns.SIZE)
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    count++
                    if (sizeIdx >= 0) bytes += cursor.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }
        }
        return count to bytes
    }

    private fun queryOtherFilesSummary(): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.MIME_TYPE)
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                while (cursor.moveToNext()) {
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (!mime.startsWith("image/") && !mime.startsWith("video/") && !mime.startsWith("audio/")) {
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                        if (size > 0L) {
                            count++
                            bytes += size
                        }
                    }
                }
            }
        }
        return count to bytes
    }

    private fun queryAgeAndSizeBuckets(): Pair<List<StorageAgeBucket>, List<StorageSizeBucket>> {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        val weekCutoff = now - 7L * dayMs
        val monthCutoff = now - 30L * dayMs
        val sixMonthCutoff = now - 180L * dayMs

        val ageCounts = IntArray(4)
        val ageBytes = LongArray(4)
        val sizeCounts = IntArray(4)
        val sizeBytes = LongArray(4)

        fun accumulate(size: Long, modifiedMs: Long) {
            if (size <= 0L) return
            when {
                modifiedMs >= weekCutoff -> {
                    ageCounts[0]++; ageBytes[0] += size
                }
                modifiedMs >= monthCutoff -> {
                    ageCounts[1]++; ageBytes[1] += size
                }
                modifiedMs >= sixMonthCutoff -> {
                    ageCounts[2]++; ageBytes[2] += size
                }
                else -> {
                    ageCounts[3]++; ageBytes[3] += size
                }
            }
            val oneMb = 1024L * 1024L
            val tenMb = 10L * oneMb
            val hundredMb = 100L * oneMb
            when {
                size < oneMb -> {
                    sizeCounts[0]++; sizeBytes[0] += size
                }
                size < tenMb -> {
                    sizeCounts[1]++; sizeBytes[1] += size
                }
                size < hundredMb -> {
                    sizeCounts[2]++; sizeBytes[2] += size
                }
                else -> {
                    sizeCounts[3]++; sizeBytes[3] += size
                }
            }
        }

        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED)
        var scannedCount = 0
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                while (cursor.moveToNext() && scannedCount < 15000) {
                    val sz = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                    val dt = if (dateIdx >= 0) cursor.getLong(dateIdx).coerceAtLeast(0L) * 1000L else 0L
                    accumulate(sz, dt)
                    scannedCount++
                }
            }
        }

        if (scannedCount == 0 && hasAllFilesAccess()) {
            walkFilesBounded(getRootDirectory(), maxDepth = 4) { f ->
                if (f.isFile && scannedCount < 15000) {
                    accumulate(f.length(), f.lastModified())
                    scannedCount++
                }
            }
        }

        val ages = listOf(
            StorageAgeBucket("Last 7 days", ageCounts[0], ageBytes[0]),
            StorageAgeBucket("7 – 30 days", ageCounts[1], ageBytes[1]),
            StorageAgeBucket("1 – 6 months", ageCounts[2], ageBytes[2]),
            StorageAgeBucket("Older than 6 months", ageCounts[3], ageBytes[3])
        )
        val sizes = listOf(
            StorageSizeBucket("< 1 MB", sizeCounts[0], sizeBytes[0]),
            StorageSizeBucket("1 – 10 MB", sizeCounts[1], sizeBytes[1]),
            StorageSizeBucket("10 – 100 MB", sizeCounts[2], sizeBytes[2]),
            StorageSizeBucket("> 100 MB", sizeCounts[3], sizeBytes[3])
        )
        return ages to sizes
    }

    private fun File.toDeviceItem(childCount: Int = 0): DeviceFileItem = DeviceFileItem(
        path = absolutePath,
        name = name,
        sizeBytes = if (isDirectory) 0L else length(),
        lastModified = lastModified(),
        mimeType = if (isDirectory) "inode/directory" else guessMime(name),
        isDirectory = isDirectory,
        childCount = childCount,
        isHidden = name.startsWith(".")
    )

    private fun guessMime(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }
}
