package com.hmashik.nexacloud.utils

import com.hmashik.nexacloud.domain.model.CloudFile
import java.io.File
import kotlin.math.roundToInt

data class StorageCleanupSuggestion(
    val cloudUsagePercent: Int,
    val deviceUsagePercent: Int,
    val duplicateExtraCount: Int,
    val duplicateReclaimableBytes: Long,
    val duplicateFilesToRemove: List<CloudFile>,
    val largeCachedFiles: List<CloudFile>,
    val largeCachedReclaimableBytes: Long
) {
    val totalReclaimableBytes: Long
        get() = duplicateReclaimableBytes + largeCachedReclaimableBytes

    val isNearCapacity: Boolean
        get() = cloudUsagePercent >= 80 || deviceUsagePercent >= 85

    val shouldSuggestCleanup: Boolean
        get() = isNearCapacity && totalReclaimableBytes > 0L
}

fun analyzeStorageSuggestions(
    cloudFiles: List<CloudFile>,
    cloudUsedBytes: Long,
    cloudQuotaBytes: Long,
    deviceUsedPercent: Int = 0,
    largeCacheThresholdBytes: Long = 10L * 1024L * 1024L
): StorageCleanupSuggestion {
    val safeQuota = cloudQuotaBytes.coerceAtLeast(1L)
    val cloudPct = ((cloudUsedBytes.toDouble() / safeQuota.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

    val active = cloudFiles.filter { !it.isDeleted }
    val groupsByHash = active
        .groupBy { file ->
            if (file.sha256.isNotBlank()) "sha:${file.sha256}"
            else "meta:${file.displayName.lowercase()}:${file.sizeBytes}"
        }
        .filter { it.value.size > 1 }

    val extraCopies = mutableListOf<CloudFile>()
    var dupBytes = 0L
    groupsByHash.values.forEach { group ->
        val sorted = group.sortedBy { it.uploadedAt }
        val extras = sorted.drop(1)
        extraCopies += extras
        dupBytes += extras.sumOf { it.sizeBytes }
    }

    val largeCached = active.filter { file ->
        val path = file.localCachedPath
        !path.isNullOrBlank() && File(path).exists() && file.sizeBytes >= largeCacheThresholdBytes
    }.sortedByDescending { it.sizeBytes }
    val largeCachedBytes = largeCached.sumOf { it.sizeBytes }

    return StorageCleanupSuggestion(
        cloudUsagePercent = cloudPct,
        deviceUsagePercent = deviceUsedPercent.coerceIn(0, 100),
        duplicateExtraCount = extraCopies.size,
        duplicateReclaimableBytes = dupBytes,
        duplicateFilesToRemove = extraCopies,
        largeCachedFiles = largeCached,
        largeCachedReclaimableBytes = largeCachedBytes
    )
}
