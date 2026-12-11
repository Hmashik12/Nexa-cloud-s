package com.hmashik.nexacloud

import android.content.ContextWrapper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.VaultFolderEntity
import com.hmashik.nexacloud.data.local.VaultItemEntity
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.ui.screens.viewer.SiblingNavState
import com.hmashik.nexacloud.ui.theme.resolveAppStyleTokens
import com.hmashik.nexacloud.utils.FileUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NexaCloudV3PrdTest {

    private lateinit var tempRootDir: File
    private lateinit var tempFilesDir: File
    private lateinit var tempCacheDir: File
    private lateinit var testContext: ContextWrapper

    @Before
    fun setUp() {
        tempRootDir = Files.createTempDirectory("nexacloud_v3_test").toFile()
        tempFilesDir = File(tempRootDir, "files").apply { mkdirs() }
        tempCacheDir = File(tempRootDir, "cache").apply { mkdirs() }
        testContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): android.content.Context = this
            override fun getFilesDir(): File = tempFilesDir
            override fun getCacheDir(): File = tempCacheDir
            override fun getDatabasePath(name: String): File = File(tempRootDir, "databases/$name")
        }
    }

    @After
    fun tearDown() {
        tempRootDir.deleteRecursively()
    }

    @Test
    fun appStyleTokens_differentiateAllThreeUiThemesProperly() {
        val accent = Color(0xFF38BDF8)

        val nexaPremiumDark = resolveAppStyleTokens(AppUiStyle.NEXA_PREMIUM, isDark = true, primaryAccent = accent)
        assertEquals(22.dp, nexaPremiumDark.cardCornerRadius)
        assertTrue(nexaPremiumDark.useFloatingPillNav)
        assertTrue(nexaPremiumDark.useGlassSpecularHighlights)

        val material3Light = resolveAppStyleTokens(AppUiStyle.MATERIAL_3, isDark = false, primaryAccent = accent)
        assertEquals(16.dp, material3Light.cardCornerRadius)
        assertFalse(material3Light.useFloatingPillNav)
        assertFalse(material3Light.useGlassSpecularHighlights)
        assertEquals(1f, material3Light.cardSurfaceAlpha, 0.001f)

        val liquidGlassDark = resolveAppStyleTokens(AppUiStyle.LIQUID_GLASS, isDark = true, primaryAccent = accent)
        assertEquals(24.dp, liquidGlassDark.cardCornerRadius)
        assertTrue(liquidGlassDark.useFloatingPillNav)
        assertTrue(liquidGlassDark.cardSurfaceAlpha < nexaPremiumDark.cardSurfaceAlpha)

        val flatNeuLight = resolveAppStyleTokens(AppUiStyle.FLAT_NEUMORPHISM, isDark = false, primaryAccent = accent)
        assertEquals(20.dp, flatNeuLight.cardCornerRadius)
        assertTrue(flatNeuLight.useFloatingPillNav)
        assertFalse(flatNeuLight.useBackdropBlur)
        assertEquals(1f, flatNeuLight.cardSurfaceAlpha, 0.001f)

        val flutterFlatLight = resolveAppStyleTokens(AppUiStyle.FLUTTER_FLAT, isDark = false, primaryAccent = accent)
        assertEquals(16.dp, flutterFlatLight.cardCornerRadius)
        assertTrue(flutterFlatLight.useFloatingPillNav)
        assertFalse(flutterFlatLight.useBackdropBlur)
        assertEquals(0.dp, flutterFlatLight.shadowElevation)
    }

    @Test
    fun vaultEntities_defaultToLocalVaultRootAndPreserveCategory() {
        val item = VaultItemEntity(
            uuid = "vi_1",
            displayName = "passport.enc",
            originalName = "passport.pdf",
            mimeType = "application/pdf",
            sizeBytes = 4096L,
            encryptedPath = "/vault_encrypted/vi_1.nexavault",
            categoryName = FileCategory.DOCUMENTS.name
        )
        assertEquals(VaultFolderEntity.VAULT_ROOT_FOLDER_ID, item.folderId)
        assertEquals("DEVICE_IMPORT", item.sourceType)
        assertEquals(FileCategory.DOCUMENTS.name, item.categoryName)
    }

    @Test
    fun appStorageBreakdown_sumsAllCategoriesAccurately() {
        val breakdown = DeviceStorageRepository.AppStorageBreakdown(
            tdlibCacheBytes = 100L,
            coilCacheBytes = 200L,
            tempStagingBytes = 300L,
            thumbnailsBytes = 400L,
            vaultEncryptedBytes = 500L,
            offlineDownloadsBytes = 600L,
            databaseBytes = 700L,
            otherAppDataBytes = 800L
        )
        assertEquals(3600L, breakdown.totalAppDataBytes)
    }

    @Test
    fun deviceStorageRepository_measuresAndCleansCacheStagingAndUnusedThumbnailsSafely() = runTest {
        val prefs = PreferencesDataStore(testContext)
        val repo = DeviceStorageRepository(testContext, prefs)

        // Populate test staging, coil cache, vault encrypted data, and thumbnails
        val uploadStaging = File(tempCacheDir, "upload_staging").apply { mkdirs() }
        val activeFile = File(uploadStaging, "active_upload.bin").apply { writeBytes(ByteArray(256)) }
        val staleFile = File(uploadStaging, "stale_upload.bin").apply { writeBytes(ByteArray(512)) }
        val coilCache = File(tempCacheDir, "coil_image_cache").apply { mkdirs() }
        File(coilCache, "img1.cache").writeBytes(ByteArray(1024))
        val vaultDir = File(tempFilesDir, "vault_encrypted").apply { mkdirs() }
        File(vaultDir, "secret.nexavault").writeBytes(ByteArray(2048))

        val thumbsDir = File(tempFilesDir, "cloud_thumbs").apply { mkdirs() }
        val usedThumb = File(thumbsDir, "thumb_used.jpg").apply { writeBytes(ByteArray(300)) }
        val unusedThumb = File(thumbsDir, "thumb_orphan.jpg").apply { writeBytes(ByteArray(600)) }

        val breakdownBefore = repo.getDetailedAppStorageBreakdown()
        assertEquals(768L, breakdownBefore.tempStagingBytes)
        assertEquals(1024L, breakdownBefore.coilCacheBytes)
        assertEquals(900L, breakdownBefore.thumbnailsBytes)
        assertEquals(2048L, breakdownBefore.vaultEncryptedBytes)

        // Clean staging while protecting activeFile canonical path
        val freedStaging = repo.cleanTempStagingFiles(activeUploadStagingPaths = setOf(activeFile.canonicalPath))
        assertEquals(512L, freedStaging)
        assertTrue(activeFile.exists())
        assertFalse(staleFile.exists())

        // Clean unused thumbnails while keeping usedThumb
        val freedThumbs = repo.removeUnusedThumbnails(referencedThumbPaths = setOf(usedThumb.absolutePath))
        assertEquals(600L, freedThumbs)
        assertTrue(usedThumb.exists())
        assertFalse(unusedThumb.exists())

        // Clear Coil & temp caches while preserving vault_encrypted and activeFile
        val freedAllCache = repo.clearCoilAndAppCache(activeUploadStagingPaths = setOf(activeFile.canonicalPath))
        assertEquals(1024L, freedAllCache)
        assertTrue(File(vaultDir, "secret.nexavault").exists())
        assertTrue(activeFile.exists())
    }

    @Test
    fun siblingNavState_reportsPrevAndNextBoundariesCorrectly() {
        val empty = SiblingNavState()
        assertFalse(empty.hasPrevious)
        assertFalse(empty.hasNext)

        val first = SiblingNavState(currentIndex = 0, totalCount = 3)
        assertFalse(first.hasPrevious)
        assertTrue(first.hasNext)

        val middle = SiblingNavState(currentIndex = 1, totalCount = 3)
        assertTrue(middle.hasPrevious)
        assertTrue(middle.hasNext)

        val last = SiblingNavState(currentIndex = 2, totalCount = 3)
        assertTrue(last.hasPrevious)
        assertFalse(last.hasNext)
    }

    @Test
    fun sortTasksForDisplay_alwaysPlacesRunningAtTopStably() {
        val uploads = listOf(
            UploadTask("u_done", "f1", "done.bin", "application/octet-stream", 100L, 100L, 0L, TransferStatus.COMPLETED, "root", "", "", "", createdAt = 10L, updatedAt = 999L),
            UploadTask("u_queued", "f2", "queued.bin", "application/octet-stream", 100L, 0L, 0L, TransferStatus.QUEUED, "root", "", "", "", createdAt = 20L, updatedAt = 800L),
            UploadTask("u_run2", "f3", "run2.bin", "application/octet-stream", 100L, 50L, 10L, TransferStatus.RUNNING, "root", "", "", "", createdAt = 200L, updatedAt = 500L),
            UploadTask("u_paused", "f4", "paused.bin", "application/octet-stream", 100L, 20L, 0L, TransferStatus.PAUSED, "root", "", "", "", createdAt = 5L, updatedAt = 900L),
            UploadTask("u_run1", "f5", "run1.bin", "application/octet-stream", 100L, 10L, 10L, TransferStatus.RUNNING, "root", "", "", "", createdAt = 100L, updatedAt = 1000L)
        )
        val sortedUploads = TransferRepository.sortUploadTasksForDisplay(uploads)
        assertEquals(listOf("u_run1", "u_run2", "u_queued", "u_paused", "u_done"), sortedUploads.map { it.id })

        val downloads = listOf(
            DownloadTask("d_paused", "f1", "paused.bin", "application/octet-stream", 100L, 10L, 0L, TransferStatus.PAUSED, 1L, 1L, 1, "r1", createdAt = 10L, updatedAt = 900L),
            DownloadTask("d_run2", "f2", "run2.bin", "application/octet-stream", 100L, 50L, 10L, TransferStatus.RUNNING, 1L, 2L, 2, "r2", createdAt = 300L, updatedAt = 400L),
            DownloadTask("d_queued", "f3", "queued.bin", "application/octet-stream", 100L, 0L, 0L, TransferStatus.QUEUED, 1L, 3L, 3, "r3", createdAt = 10L, updatedAt = 700L),
            DownloadTask("d_run1", "f4", "run1.bin", "application/octet-stream", 100L, 20L, 10L, TransferStatus.RUNNING, 1L, 4L, 4, "r4", createdAt = 100L, updatedAt = 999L)
        )
        val sortedDownloads = TransferRepository.sortDownloadTasksForDisplay(downloads)
        assertEquals(listOf("d_run1", "d_run2", "d_queued", "d_paused"), sortedDownloads.map { it.id })
    }

    @Test
    fun preferencesDataStore_supportsCustomConcurrentLimitUpTo30() = runTest {
        val prefs = PreferencesDataStore(testContext)
        prefs.setMaxConcurrentUploads(30)
        prefs.setMaxConcurrentDownloads(18)
        var current = prefs.preferencesFlow.first()
        assertEquals(30, current.maxConcurrentUploads)
        assertEquals(18, current.maxConcurrentDownloads)

        prefs.setMaxConcurrentUploads(99)
        prefs.setMaxConcurrentDownloads(0)
        current = prefs.preferencesFlow.first()
        assertEquals(30, current.maxConcurrentUploads)
        assertEquals(1, current.maxConcurrentDownloads)
    }

    @Test
    fun cleanupUploadStagingForTask_neverDeletesOriginalUserFiles() {
        val userDir = File(tempRootDir, "DCIM/Camera").apply { mkdirs() }
        val originalVideo = File(userDir, "VID_1GB.mp4").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        FileUtils.cleanupUploadStagingForTask(originalVideo.absolutePath)
        assertTrue(originalVideo.exists())

        val stagedFile = FileUtils.createUploadStagingFile(testContext, "up_test_1", "VID_1GB.mp4").apply {
            writeBytes(byteArrayOf(5, 6, 7))
        }
        assertTrue(stagedFile.exists())
        FileUtils.cleanupUploadStagingForTask(stagedFile.absolutePath)
        assertFalse(stagedFile.exists())
    }
}
