package com.hmashik.nexacloud.domain.model

import android.graphics.drawable.Drawable

data class DeviceFileItem(
    val path: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val isHidden: Boolean = false,
    val contentUri: String? = null,
    val category: FileCategory = CloudFile.categorizeMimeAndName(mimeType, name),
    val isFavorite: Boolean = false,
    val childCount: Int = 0
)

data class DeviceFolderSize(
    val name: String,
    val path: String,
    val sizeBytes: Long
)

data class StorageAgeBucket(
    val label: String,
    val fileCount: Int,
    val sizeBytes: Long
)

data class StorageSizeBucket(
    val label: String,
    val fileCount: Int,
    val sizeBytes: Long
)

data class DeviceStorageBreakdown(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val audioCount: Int = 0,
    val audioBytes: Long = 0L,
    val videoCount: Int = 0,
    val videoBytes: Long = 0L,
    val imageCount: Int = 0,
    val imageBytes: Long = 0L,
    val otherCount: Int = 0,
    val otherBytes: Long = 0L,
    val systemAndAppsBytes: Long = 0L,
    val largestFolders: List<DeviceFolderSize> = emptyList(),
    val ageBuckets: List<StorageAgeBucket> = emptyList(),
    val sizeBuckets: List<StorageSizeBucket> = emptyList(),
    val hasAllFilesAccess: Boolean = false,
    val hasMediaAccess: Boolean = false
) {
    val usedPercent: Int
        get() = if (totalBytes > 0L) ((usedBytes * 100.0) / totalBytes).toInt().coerceIn(0, 100) else 0
}

data class DeviceDuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<DeviceFileItem>
) {
    val reclaimableBytes: Long
        get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

data class DeviceRecycleItem(
    val trashedPath: String,
    val originalPath: String,
    val name: String,
    val sizeBytes: Long,
    val trashedAt: Long
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val apkSizeBytes: Long,
    val apkSourcePath: String,
    val isSystemApp: Boolean,
    val iconDrawable: Drawable? = null
)

data class StorageCacheBreakdown(
    val offlineCloudBytes: Long = 0L,
    val stagingCacheBytes: Long = 0L,
    val coilCacheBytes: Long = 0L,
    val otherCacheBytes: Long = 0L
) {
    val totalTemporaryBytes: Long
        get() = stagingCacheBytes + coilCacheBytes + otherCacheBytes
}

