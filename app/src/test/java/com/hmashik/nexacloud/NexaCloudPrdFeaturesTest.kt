package com.hmashik.nexacloud

import androidx.compose.ui.graphics.Color
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CountryCodes
import com.hmashik.nexacloud.domain.model.StorageDestinationType
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.ui.components.FeedbackToastType
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.theme.NexaDarkBackground
import com.hmashik.nexacloud.ui.theme.NexaLightBorder
import com.hmashik.nexacloud.ui.theme.NexaLightCardBackground
import com.hmashik.nexacloud.ui.theme.NexaLightDisabledText
import com.hmashik.nexacloud.ui.theme.NexaLightElevatedSurface
import com.hmashik.nexacloud.ui.theme.NexaLightInputBackground
import com.hmashik.nexacloud.ui.theme.NexaLightMainBackground
import com.hmashik.nexacloud.ui.theme.NexaLightPrimaryText
import com.hmashik.nexacloud.ui.theme.NexaLightSecondaryBackground
import com.hmashik.nexacloud.ui.theme.NexaLightSecondaryText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NexaCloudPrdFeaturesTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun storageDestinationDefaults_useNexaCloudStorageGroups() {
        val prefs = UserPreferences()
        assertEquals(0L, prefs.storageDestinationChatId)
        assertEquals("NexaCloud Storage", prefs.storageDestinationTitle)
        assertEquals(StorageDestinationType.OWN_GROUP.name, prefs.storageDestinationType)
        assertNull(prefs.storageDestinationUsername)
        assertEquals("nexa_premium", prefs.appUiStyle)

        assertEquals(
            StorageDestinationType.OWN_CHANNEL,
            StorageDestinationType.fromStored("own_channel")
        )
        assertEquals(
            StorageDestinationType.PUBLIC_GROUP,
            StorageDestinationType.fromStored("PUBLIC_GROUP")
        )
        assertEquals(
            StorageDestinationType.SAVED_MESSAGES,
            StorageDestinationType.fromStored("invalid_type")
        )
        assertEquals(
            StorageDestinationType.SAVED_MESSAGES,
            StorageDestinationType.fromStored(null)
        )
    }

    @Test
    fun captionMetadataParser_extractsNexaCloudV1AndLegacyFormats() {
        val v1Caption = """
            #NEXACLOUD_FILE v1
            id:file-uuid-123
            folder:fld_personal_99
            parent:root
            name:Vacation.jpg
            type:image/jpeg
            size:204800
            sha256:deadbeef
            time:1764000000000
            Folder: Personal
        """.trimIndent()

        assertTrue(com.hmashik.nexacloud.telegram.download.TelegramDownloadService.isNexaCloudMessageCaption(v1Caption))
        val meta = com.hmashik.nexacloud.telegram.download.TelegramDownloadService.extractCaptionMetadata(v1Caption)
        assertEquals("file-uuid-123", meta.fileUuid)
        assertEquals("fld_personal_99", meta.folderId)
        assertEquals("root", meta.parentFolderId)
        assertEquals("Vacation.jpg", meta.fileName)
        assertEquals("image/jpeg", meta.mimeType)
        assertEquals("deadbeef", meta.sha256)
        assertEquals("Personal", meta.folderPath)

        val legacyCaption = "#NexaCloud • report.pdf\nFolder: Work/Q4\nUUID:legacy-1\nSHA-256:cafe"
        assertTrue(com.hmashik.nexacloud.telegram.download.TelegramDownloadService.isNexaCloudMessageCaption(legacyCaption))
        val legacyMeta = com.hmashik.nexacloud.telegram.download.TelegramDownloadService.extractCaptionMetadata(legacyCaption)
        assertEquals("legacy-1", legacyMeta.fileUuid)
        assertEquals("Work/Q4", legacyMeta.folderPath)
        assertEquals("cafe", legacyMeta.sha256)
    }

    @Test
    fun appUiStyle_resolvesAllSixThemesWithNexaPremiumDefault() {
        assertEquals(6, com.hmashik.nexacloud.domain.model.AppUiStyle.entries.size)
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.NEXA_PREMIUM,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId(null)
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.MATERIAL_3,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId("material_3")
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.LIQUID_GLASS,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId("liquid_glass")
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.FLAT_NEUMORPHISM,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId("flat_neumorphism")
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.FLUTTER_FLAT,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId("flutter_flat")
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppUiStyle.FULL_GLASSMORPHISM,
            com.hmashik.nexacloud.domain.model.AppUiStyle.fromId("full_glassmorphism")
        )
    }

    @Test
    fun appIconPack_providesTwentyDistinctPacks() {
        val entries = com.hmashik.nexacloud.domain.model.AppIconPack.entries
        assertEquals(20, entries.size)
        assertEquals(20, entries.map { it.id }.toSet().size)
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppIconPack.CHISEL_PRO,
            com.hmashik.nexacloud.domain.model.AppIconPack.fromId("missing_pack_id")
        )
        assertEquals(
            com.hmashik.nexacloud.domain.model.AppIconPack.FLUTTER_CUPS,
            com.hmashik.nexacloud.domain.model.AppIconPack.fromId("flutter_cups")
        )
    }

    @Test
    fun cloudFile_isNexaCloudMapped_requiresChatMessageAndFileReference() {
        val validWithFileId = CloudFile(
            uuid = "file-1",
            originalName = "doc.pdf",
            displayName = "doc.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1024L,
            sha256 = "abc",
            telegramChatId = 1001L,
            telegramMessageId = 2002L,
            telegramFileId = 42,
            telegramRemoteFileId = ""
        )
        assertTrue(validWithFileId.isNexaCloudMapped())
        assertEquals("UPLOADED", validWithFileId.uploadStatus)

        val validWithRemoteId = validWithFileId.copy(
            telegramFileId = 0,
            telegramRemoteFileId = "BQACAgIAAxkBA"
        )
        assertTrue(validWithRemoteId.isNexaCloudMapped())

        assertFalse(validWithFileId.copy(uuid = " ").isNexaCloudMapped())
        assertFalse(validWithFileId.copy(telegramChatId = 0L).isNexaCloudMapped())
        assertFalse(validWithFileId.copy(telegramMessageId = 0L).isNexaCloudMapped())
        assertFalse(
            validWithFileId.copy(telegramFileId = 0, telegramRemoteFileId = "").isNexaCloudMapped()
        )
    }

    @Test
    fun feedbackController_supportsAll10ToastTypesDeduplicatesAndRespectsMinDurations() = runTest(testDispatcher) {
        var fakeNow = 10_000L
        val controller = NexaFeedbackController().apply {
            clockMs = { fakeNow }
        }

        assertEquals(1200L, NexaFeedbackController.DEDUPE_WINDOW_MS)
        assertEquals(4500L, NexaFeedbackController.ERROR_DURATION_MS)
        assertEquals(3500L, NexaFeedbackController.WARNING_DURATION_MS)
        assertEquals(10, FeedbackToastType.entries.size)

        controller.showSuccessToast("Saved")
        assertEquals(FeedbackToastType.SUCCESS, controller.toast.value?.type)

        controller.showUploadingToast("Uploading report.pdf", 45)
        assertEquals(FeedbackToastType.UPLOADING, controller.toast.value?.type)
        assertEquals(45, controller.toast.value?.progressPercent)

        controller.showDownloadingToast("Downloading video.mp4", 70)
        assertEquals(FeedbackToastType.DOWNLOADING, controller.toast.value?.type)
        assertEquals(70, controller.toast.value?.progressPercent)

        controller.showSyncToast("Synced")
        assertEquals(FeedbackToastType.SYNC, controller.toast.value?.type)

        controller.showNetworkToast("Back online")
        assertEquals(FeedbackToastType.NETWORK, controller.toast.value?.type)

        controller.showDeleteToast("Deleted")
        assertEquals(FeedbackToastType.DELETE, controller.toast.value?.type)

        controller.showRestoreToast("Restored")
        assertEquals(FeedbackToastType.RESTORE, controller.toast.value?.type)

        controller.showInfoToast("Info notice")
        assertEquals(FeedbackToastType.INFO, controller.toast.value?.type)
        val firstId = controller.toast.value?.id

        // Duplicate identical toast within 1200ms should be ignored (id unchanged)
        fakeNow += 500L
        advanceTimeBy(500L)
        controller.showInfoToast("Info notice")
        assertEquals(firstId, controller.toast.value?.id)

        // Same toast after > 1200ms should emit a new toast id
        fakeNow += 800L
        advanceTimeBy(800L)
        controller.showInfoToast("Info notice")
        assertNotEquals(firstId, controller.toast.value?.id)

        // Warning minimum duration >= 3500ms
        controller.showWarningToast("Low battery", durationMs = 500L)
        assertEquals(FeedbackToastType.WARNING, controller.toast.value?.type)
        advanceTimeBy(3000L)
        assertEquals(FeedbackToastType.WARNING, controller.toast.value?.type)
        advanceTimeBy(600L)
        assertNull(controller.toast.value)

        // Error minimum duration >= 4500ms
        controller.showErrorToast("Upload failed", durationMs = 500L)
        assertEquals(FeedbackToastType.ERROR, controller.toast.value?.type)
        advanceTimeBy(4000L)
        assertEquals(FeedbackToastType.ERROR, controller.toast.value?.type)
        advanceTimeBy(600L)
        assertNull(controller.toast.value)

        controller.showInfoToast("Dismiss me")
        assertEquals(FeedbackToastType.INFO, controller.toast.value?.type)
        controller.dismissToast()
        assertNull(controller.toast.value)
    }

    @Test
    fun softGrayLightThemeAndDarkThemeColors_matchSpecification() {
        assertEquals(Color(0xFFF1F2F5), NexaLightMainBackground)
        assertEquals(Color(0xFFE9EBF0), NexaLightSecondaryBackground)
        assertEquals(Color(0xFFF7F8FA), NexaLightCardBackground)
        assertEquals(Color(0xFFF4F5F8), NexaLightElevatedSurface)
        assertEquals(Color(0xFFECEEF3), NexaLightInputBackground)
        assertEquals(Color(0xFFD5D9E2), NexaLightBorder)
        assertEquals(Color(0xFF202531), NexaLightPrimaryText)
        assertEquals(Color(0xFF687080), NexaLightSecondaryText)
        assertEquals(Color(0xFF9AA1AE), NexaLightDisabledText)
        assertEquals(Color(0xFF12151C), NexaDarkBackground)
    }

    @Test
    fun countryCodes_haveValidMetadataAndSplitPhoneHintsProperly() {
        assertTrue(CountryCodes.all.isNotEmpty())
        CountryCodes.all.forEach { country ->
            assertTrue(country.iso.length == 2)
            assertTrue(country.name.isNotBlank())
            assertTrue(country.dialCode.startsWith("+"))
            assertTrue(country.flagEmoji.isNotBlank())
        }

        val bd = CountryCodes.all.first { it.iso == "BD" }
        val (country, localNumber) = CountryCodes.splitPhoneHint("+8801712345678", bd)
        assertEquals("BD", country.iso)
        assertEquals("1712345678", localNumber)
    }
}
