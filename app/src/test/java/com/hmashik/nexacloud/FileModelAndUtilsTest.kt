package com.hmashik.nexacloud

import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DeviceStorageBreakdown
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import com.hmashik.nexacloud.ui.components.calculateCloudQuotaMetrics
import com.hmashik.nexacloud.ui.components.filterCloudFilesByQuery
import com.hmashik.nexacloud.ui.components.sortCloudFiles
import com.hmashik.nexacloud.ui.theme.NexaThemePresets
import com.hmashik.nexacloud.ui.theme.findThemePreset
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.analyzeStorageSuggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FileModelAndUtilsTest {

    @Test
    fun `categorizeMimeAndName classifies media documents archives and apks`() {
        assertEquals(FileCategory.IMAGES, CloudFile.categorizeMimeAndName("image/png", "photo.png"))
        assertEquals(FileCategory.VIDEOS, CloudFile.categorizeMimeAndName("application/octet-stream", "clip.mkv"))
        assertEquals(FileCategory.AUDIO, CloudFile.categorizeMimeAndName("audio/mpeg", "track.mp3"))
        assertEquals(FileCategory.DOCUMENTS, CloudFile.categorizeMimeAndName("application/pdf", "invoice.pdf"))
        assertEquals(FileCategory.ARCHIVES, CloudFile.categorizeMimeAndName("application/zip", "backup.zip"))
        assertEquals(
            FileCategory.APKS,
            CloudFile.categorizeMimeAndName("application/vnd.android.package-archive", "app.apk")
        )
    }

    @Test
    fun `sanitizeFileName strips dangerous path separators`() {
        val sanitized = FileUtils.sanitizeFileName("../bad/file:name*?.txt")
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))
        assertFalse(sanitized.contains("*"))
    }

    @Test
    fun `formatBytes formats readable units`() {
        assertEquals("0 B", FileUtils.formatBytes(0L))
        assertEquals("512 B", FileUtils.formatBytes(512L))
        assertEquals("1.0 KB", FileUtils.formatBytes(1024L))
        assertEquals("1.0 MB", FileUtils.formatBytes(1024L * 1024L))
    }

    @Test
    fun `cloudFolder retains colorHex and deviceStorageBreakdown calculates usedPercent`() {
        val folder = CloudFolder(
            id = "f1",
            name = "Projects",
            parentId = CloudFile.ROOT_FOLDER_ID,
            colorHex = "#A78BFA"
        )
        assertEquals("#A78BFA", folder.colorHex)

        val breakdown = DeviceStorageBreakdown(
            totalBytes = 1000L,
            freeBytes = 250L,
            usedBytes = 750L
        )
        assertEquals(75, breakdown.usedPercent)
    }

    @Test
    fun `computeSha256 generates deterministic 64-char hex digest`() {
        val tmp = File.createTempFile("nexa_sha", ".txt")
        try {
            tmp.writeText("NexaCloud")
            val digest = FileUtils.computeSha256(tmp)
            assertEquals(64, digest.length)
            assertTrue(digest.all { it in '0'..'9' || it in 'a'..'f' })
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `filterCloudFilesByQuery matches by file name, extension, and type`() {
        val files = listOf(
            CloudFile(uuid = "1", originalName = "vacation.jpg", displayName = "vacation.jpg", mimeType = "image/jpeg", sizeBytes = 1200L, sha256 = ""),
            CloudFile(uuid = "2", originalName = "tax_report.pdf", displayName = "tax_report.pdf", mimeType = "application/pdf", sizeBytes = 3500L, sha256 = ""),
            CloudFile(uuid = "3", originalName = "trailer.mp4", displayName = "trailer.mp4", mimeType = "video/mp4", sizeBytes = 9000L, sha256 = "")
        )

        assertEquals(listOf("1"), filterCloudFilesByQuery(files, "vacation").map { it.uuid })
        assertEquals(listOf("2"), filterCloudFilesByQuery(files, "pdf").map { it.uuid })
        assertEquals(listOf("3"), filterCloudFilesByQuery(files, "video").map { it.uuid })
        assertEquals(3, filterCloudFilesByQuery(files, "").size)
    }

    @Test
    fun `sortCloudFiles orders accurately by date, size, and file type`() {
        val img = CloudFile(uuid = "img", originalName = "a.png", displayName = "a.png", mimeType = "image/png", sizeBytes = 300L, sha256 = "", uploadedAt = 100L)
        val doc = CloudFile(uuid = "doc", originalName = "b.pdf", displayName = "b.pdf", mimeType = "application/pdf", sizeBytes = 900L, sha256 = "", uploadedAt = 300L)
        val vid = CloudFile(uuid = "vid", originalName = "c.mp4", displayName = "c.mp4", mimeType = "video/mp4", sizeBytes = 100L, sha256 = "", uploadedAt = 200L)
        val list = listOf(img, doc, vid)

        assertEquals(listOf("doc", "vid", "img"), sortCloudFiles(list, SortField.DATE, SortOrder.DESCENDING).map { it.uuid })
        assertEquals(listOf("doc", "img", "vid"), sortCloudFiles(list, SortField.SIZE, SortOrder.DESCENDING).map { it.uuid })
        assertEquals(listOf("doc", "img", "vid"), sortCloudFiles(list, SortField.TYPE, SortOrder.ASCENDING).map { it.uuid })
    }

    @Test
    fun `calculateCloudQuotaMetrics computes percentage and remaining quota accurately`() {
        val metrics = calculateCloudQuotaMetrics(usedBytes = 3L * 1024L, quotaBytes = 10L * 1024L)
        assertEquals(30, metrics.usagePercent)
        assertEquals(7L * 1024L, metrics.remainingBytes)
        assertEquals(0.3f, metrics.usageFraction, 0.001f)
    }

    @Test
    fun `viewMode contains all four expected modes`() {
        assertEquals(
            setOf(ViewMode.GRID, ViewMode.LIST, ViewMode.COMPACT, ViewMode.DETAILS),
            ViewMode.entries.toSet()
        )
    }

    @Test
    fun `theme presets define 14 unique presets with obsidian_cream fallback`() {
        assertEquals(14, NexaThemePresets.size)
        assertEquals(14, NexaThemePresets.map { it.id }.distinct().size)
        assertEquals("obsidian_cream", findThemePreset("unknown_preset_id").id)
        assertEquals("telegram_sky", findThemePreset("telegram_sky").id)
    }

    @Test
    fun `analyzeStorageSuggestions flags duplicates and large cached files near capacity`() {
        val cachedTmp = File.createTempFile("nexa_cached", ".bin")
        try {
            cachedTmp.writeBytes(ByteArray(128))
            val dup1 = CloudFile(
                uuid = "d1",
                originalName = "photo.jpg",
                displayName = "photo.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 5_000_000L,
                sha256 = "abc123",
                uploadedAt = 100L
            )
            val dup2 = dup1.copy(uuid = "d2", uploadedAt = 200L)
            val bigCached = CloudFile(
                uuid = "c1",
                originalName = "video.mp4",
                displayName = "video.mp4",
                mimeType = "video/mp4",
                sizeBytes = 20_000_000L,
                sha256 = "vid999",
                uploadedAt = 300L,
                localCachedPath = cachedTmp.absolutePath
            )
            val deleted = dup1.copy(uuid = "del", isDeleted = true)

            val suggestion = analyzeStorageSuggestions(
                cloudFiles = listOf(dup1, dup2, bigCached, deleted),
                cloudUsedBytes = 85L,
                cloudQuotaBytes = 100L,
                largeCacheThresholdBytes = 10_000_000L
            )

            assertTrue(suggestion.isNearCapacity)
            assertTrue(suggestion.shouldSuggestCleanup)
            assertEquals(1, suggestion.duplicateExtraCount)
            assertEquals(5_000_000L, suggestion.duplicateReclaimableBytes)
            assertEquals(listOf("d2"), suggestion.duplicateFilesToRemove.map { it.uuid })
            assertEquals(listOf("c1"), suggestion.largeCachedFiles.map { it.uuid })
            assertEquals(20_000_000L, suggestion.largeCachedReclaimableBytes)
            assertEquals(25_000_000L, suggestion.totalReclaimableBytes)
        } finally {
            cachedTmp.delete()
        }
    }

    @Test
    fun `isNexaCloudMessageCaption identifies NexaCloud captions and rejects unrelated text`() {
        assertTrue(TelegramDownloadService.isNexaCloudMessageCaption("backup.zip #NexaCloud"))
        assertTrue(TelegramDownloadService.isNexaCloudMessageCaption("NexaCloud • report.pdf\nUUID: 1234"))
        assertFalse(TelegramDownloadService.isNexaCloudMessageCaption(null))
        assertFalse(TelegramDownloadService.isNexaCloudMessageCaption("   "))
        assertFalse(TelegramDownloadService.isNexaCloudMessageCaption("Random forwarded photo"))
    }
}
