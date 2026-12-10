package com.hmashik.nexacloud

import android.content.ContextWrapper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.data.local.PersonAlbum
import com.hmashik.nexacloud.data.local.PersonAlbumEntity
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.VaultFolderEntity
import com.hmashik.nexacloud.data.local.VaultItemEntity
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FaceDescriptor
import com.hmashik.nexacloud.data.repository.PeopleAlbumScanner
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.ui.screens.viewer.SiblingNavState
import com.hmashik.nexacloud.ui.theme.resolveAppStyleTokens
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
    }

    @Test
    fun peopleAlbumScanner_clustersSimilarDescriptorsAndSeparatesDistinctFaces() {
        val vAlice1 = floatArrayOf(1f, 0f, 0f, 0f)
        val vAlice2 = floatArrayOf(0.98f, 0.19f, 0f, 0f)
        val vBob = floatArrayOf(0f, 0f, 1f, 0f)

        assertTrue(PeopleAlbumScanner.cosineSimilarity(vAlice1, vAlice2) > 0.84f)
        assertEquals(0f, PeopleAlbumScanner.cosineSimilarity(vAlice1, vBob), 0.001f)

        val clusters = PeopleAlbumScanner.clusterFaceDescriptors(
            descriptors = listOf(
                FaceDescriptor(vAlice1, "/photos/a1.jpg"),
                FaceDescriptor(vBob, "/photos/b1.jpg"),
                FaceDescriptor(vAlice2, "/photos/a2.jpg")
            ),
            threshold = 0.84f
        )

        assertEquals(2, clusters.size)
        assertEquals(setOf("/photos/a1.jpg", "/photos/a2.jpg"), clusters[0])
        assertEquals(setOf("/photos/b1.jpg"), clusters[1])
    }

    @Test
    fun personAlbumMapping_roundTripsPathsAndHiddenFlag() {
        val domain = PersonAlbum(
            id = "person_42",
            displayName = "Alice",
            coverImageUri = "/face_thumbs/cover_42.jpg",
            matchingPaths = listOf("/photos/1.jpg", "/photos/2.jpg"),
            photoCount = 2,
            isHidden = true
        )
        val entity: PersonAlbumEntity = domain.toEntity()
        assertEquals("/photos/1.jpg;/photos/2.jpg", entity.matchingPathsCsv)

        val roundTripped = entity.toDomain()
        assertEquals(domain.id, roundTripped.id)
        assertEquals(domain.displayName, roundTripped.displayName)
        assertEquals(domain.matchingPaths, roundTripped.matchingPaths)
        assertTrue(roundTripped.isHidden)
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
}
