package com.hmashik.nexacloud

import com.hmashik.nexacloud.data.local.FileVersionEntity
import com.hmashik.nexacloud.data.repository.BackupFileRecord
import com.hmashik.nexacloud.data.repository.BackupFolderRecord
import com.hmashik.nexacloud.data.repository.BackupRuleRecord
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.NexaMetadataBackupSnapshot
import com.hmashik.nexacloud.ui.i18n.SupportedLanguage
import com.hmashik.nexacloud.ui.screens.settings.calculateAgeFromDob
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class NexaCloudLogicTest {

    @Test
    fun calculateAgeFromDob_accountsForBirthdayBeforeAndAfterFeb21() {
        val beforeBirthday = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 20, 12, 0, 0)
        }
        val onBirthday = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 21, 12, 0, 0)
        }
        val laterInYear = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 25, 12, 0, 0)
        }

        assertEquals(21, calculateAgeFromDob(now = beforeBirthday))
        assertEquals(22, calculateAgeFromDob(now = onBirthday))
        assertEquals(22, calculateAgeFromDob(now = laterInYear))
    }

    @Test
    fun versionRetention_keepsLast5VersionsAndDropsOldest() {
        val versions = (1..7).map { ver ->
            FileVersionEntity(
                id = "ver_$ver",
                fileUuid = "file-1",
                versionNumber = ver,
                displayName = "report_v$ver.pdf",
                sizeBytes = 1024L * ver,
                sha256 = "hash_$ver",
                telegramFileId = ver,
                telegramRemoteFileId = "remote_$ver",
                telegramMessageId = 100L + ver,
                createdAt = 1000L * ver
            )
        }

        val prunedIds = FileRepository.idsBeyondVersionRetention(versions, keepCount = 5)
        assertEquals(listOf("ver_2", "ver_1"), prunedIds)
    }

    @Test
    fun normalizeTags_deduplicatesCaseInsensitivelyAndTrims() {
        val normalized = FileRepository.normalizeTags(
            listOf(" Work ", "personal", "WORK", "", "   ", "Important", "Personal")
        )
        assertEquals(listOf("Work", "personal", "Important"), normalized)
    }

    @Test
    fun backupSnapshot_roundTripsThroughKotlinxSerialization() {
        val json = Json { ignoreUnknownKeys = true }
        val original = NexaMetadataBackupSnapshot(
            exportedAt = 1_764_000_000_000L,
            folders = listOf(
                BackupFolderRecord(
                    id = "fld-1",
                    name = "Work Docs",
                    parentId = "root",
                    colorHex = "#3B82F6",
                    createdAt = 100L,
                    modifiedAt = 200L
                )
            ),
            files = listOf(
                BackupFileRecord(
                    uuid = "uuid-1",
                    originalName = "invoice.pdf",
                    displayName = "invoice.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 4096L,
                    sha256 = "abc123",
                    folderId = "fld-1",
                    telegramChatId = 10L,
                    telegramMessageId = 20L,
                    telegramFileId = 30,
                    telegramRemoteFileId = "rem-1",
                    uploadedAt = 300L,
                    modifiedAt = 300L,
                    isFavorite = true,
                    isHidden = false,
                    tags = listOf("Work", "Important")
                )
            ),
            automationRules = listOf(
                BackupRuleRecord(
                    id = "rule-1",
                    name = "Camera Roll",
                    ruleType = "FOLDER_BACKUP",
                    sourceUri = "content://tree/1",
                    targetFolderId = "fld-1",
                    wifiOnly = true,
                    enabled = true
                )
            )
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<NexaMetadataBackupSnapshot>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun supportedLanguage_mapsCodesWithEnglishFallback() {
        assertEquals(SupportedLanguage.BENGALI, SupportedLanguage.fromCode("bn"))
        assertEquals(SupportedLanguage.ARABIC, SupportedLanguage.fromCode("AR"))
        assertEquals(SupportedLanguage.HINDI, SupportedLanguage.fromCode("hi"))
        assertEquals(SupportedLanguage.URDU, SupportedLanguage.fromCode("ur"))
        assertEquals(SupportedLanguage.ENGLISH, SupportedLanguage.fromCode("fr"))
    }
}
