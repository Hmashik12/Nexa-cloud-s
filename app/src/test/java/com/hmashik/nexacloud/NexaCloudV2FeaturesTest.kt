package com.hmashik.nexacloud

import com.hmashik.nexacloud.domain.model.StorageCacheBreakdown
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.ui.i18n.SupportedLanguage
import com.hmashik.nexacloud.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexaCloudV2FeaturesTest {

    @Test
    fun userPreferencesDefaults_haveSafeConcurrencyAndLockSettings() {
        val prefs = UserPreferences()
        assertEquals(2, prefs.maxConcurrentUploads)
        assertEquals(2, prefs.maxConcurrentDownloads)
        assertEquals(0L, prefs.appLockTimeoutSeconds)
        assertFalse(prefs.peopleAlbumsEnabled)
        assertEquals("en", prefs.languageCode)
    }

    @Test
    fun storageCacheBreakdown_computesTemporaryBytesWithoutOfflineCopies() {
        val breakdown = StorageCacheBreakdown(
            offlineCloudBytes = 10_000_000L,
            stagingCacheBytes = 500_000L,
            coilCacheBytes = 2_000_000L,
            otherCacheBytes = 250_000L
        )
        assertEquals(2_750_000L, breakdown.totalTemporaryBytes)
    }

    @Test
    fun transferStatus_includesWaitingForNetworkState() {
        assertTrue(TransferStatus.entries.contains(TransferStatus.WAITING_FOR_NETWORK))
    }

    @Test
    fun localization_providesNonEmptyBreadcrumbsAndLabelsForAllLanguages() {
        SupportedLanguage.entries.forEach { lang ->
            val strings = stringsFor(lang.code)
            assertTrue(strings.rootBreadcrumb.isNotBlank())
            assertTrue(strings.storageBreadcrumb.isNotBlank())
            assertTrue(strings.waitingForNetwork.isNotBlank())
            assertTrue(strings.navHome.isNotBlank())
            assertTrue(strings.navCloud.isNotBlank())
            assertTrue(strings.navFiles.isNotBlank())
        }
    }

    @Test
    fun transferSpeedAndEta_areFormattedAccurately() {
        assertEquals("0 B/s", com.hmashik.nexacloud.utils.FileUtils.formatSpeed(0L))
        assertEquals("1.0 MB/s", com.hmashik.nexacloud.utils.FileUtils.formatSpeed(1024 * 1024L))
        assertEquals("--", com.hmashik.nexacloud.utils.FileUtils.formatEta(null))
        assertEquals("45s", com.hmashik.nexacloud.utils.FileUtils.formatEta(45L))
        assertEquals("2m 15s", com.hmashik.nexacloud.utils.FileUtils.formatEta(135L))
        assertEquals("1h 10m", com.hmashik.nexacloud.utils.FileUtils.formatEta(4200L))
    }
}
