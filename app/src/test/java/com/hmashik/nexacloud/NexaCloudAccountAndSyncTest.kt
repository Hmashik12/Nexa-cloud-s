package com.hmashik.nexacloud

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.WorkManager
import com.hmashik.nexacloud.data.local.FileEntity
import com.hmashik.nexacloud.data.local.FolderEntity
import com.hmashik.nexacloud.data.local.LinkedChatEntity
import com.hmashik.nexacloud.data.local.NexaCloudDatabase
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.UploadTaskEntity
import com.hmashik.nexacloud.data.repository.AccountSessionIsolationManager
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.telegram.download.TelegramDownloadService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.drinkless.tdlib.TdApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [34])
class NexaCloudAccountAndSyncTest {

    private lateinit var context: Context
    private lateinit var database: NexaCloudDatabase
    private lateinit var prefs: PreferencesDataStore
    private lateinit var isolationManager: AccountSessionIsolationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runCatching {
            WorkManager.initialize(
                context,
                Configuration.Builder().build()
            )
        }
        database = Room.inMemoryDatabaseBuilder(context, NexaCloudDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesDataStore(context)
        isolationManager = AccountSessionIsolationManager(
            context = context,
            database = database,
            fileDao = database.fileDao(),
            folderDao = database.folderDao(),
            fileVersionDao = database.fileVersionDao(),
            transferDao = database.transferDao(),
            linkedChatDao = database.linkedChatDao(),
            syncQueueDao = database.syncQueueDao(),
            activityDao = database.activityDao(),
            searchHistoryDao = database.searchHistoryDao(),
            automationRuleDao = database.automationRuleDao(),
            preferencesDataStore = prefs,
            workManager = WorkManager.getInstance(context),
            json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        )
    }

    @After
    fun tearDown() {
        runBlocking {
            prefs.setCatalogOwnerAccountId(0L)
            prefs.setActiveTelegramAccountId(0L)
        }
        database.close()
    }

    @Test
    fun paginateChatHistory_collectsAll650PlusMessagesAcrossPartialAndFullPages() = runTest {
        // 650 messages ordered descending by messageId (650 down to 1)
        val allMessages = (650L downTo 1L).map { id ->
            TdApi.Message().apply { this.id = id }
        }
        var callCount = 0

        val collected = TelegramDownloadService.paginateChatHistory(
            maxMessages = 0,
            pageSize = 100,
            delayBetweenPagesMs = 0L
        ) { fromMessageId, pageSize ->
            callCount++
            if (fromMessageId == 0L) {
                // Simulate TDLib returning a small cached head batch (15 items < pageSize)
                TdApi.Messages(650, allMessages.take(15).toTypedArray())
            } else {
                // Subsequent calls advance strictly older (< fromMessageId) up to pageSize
                val older = allMessages.filter { it.id < fromMessageId }.take(pageSize)
                TdApi.Messages(older.size, older.toTypedArray())
            }
        }

        assertEquals(650, collected.size)
        assertEquals(650, collected.map { it.id }.toSet().size)
        assertTrue(callCount >= 7)
    }

    @Test
    fun accountSessionIsolation_isolatesCatalogAndPreferencesPerAccount() = runTest {
        val accountA = 1001L
        val accountB = 2002L

        // Account A starts with its own folders, files, linked chat, upload task, and destination pref
        isolationManager.switchToAccountCatalog(targetAccountId = accountA)
        prefs.setActiveTelegramAccountId(accountA)
        prefs.setStorageDestination(chatId = -9001L, title = "Account A Vault Group", type = "OWN_GROUP", username = null)
        database.folderDao().upsert(
            FolderEntity(
                id = "fld_a1",
                name = "Account A Movies",
                parentId = "root",
                createdAt = 10L,
                modifiedAt = 10L,
                revision = 1L,
                isDeleted = false,
                syncPending = false,
                telegramChatId = -8001L
            )
        )
        database.fileDao().upsert(
            FileEntity(
                uuid = "file_a1",
                originalName = "a_video.mp4",
                displayName = "a_video.mp4",
                mimeType = "video/mp4",
                sizeBytes = 500_000_000L,
                sha256 = "aaa111",
                folderId = "fld_a1",
                telegramChatId = -8001L,
                telegramMessageId = 11L,
                telegramFileId = 1,
                telegramRemoteFileId = "rem_a1",
                uploadedAt = 100L,
                modifiedAt = 100L,
                uploadedDeviceId = "dev_1",
                isFavorite = false,
                isHidden = false,
                isDeleted = false,
                deletedAt = null,
                revision = 1L,
                syncPending = false,
                localCachedPath = null
            )
        )
        database.linkedChatDao().upsert(
            LinkedChatEntity(
                chatId = -7001L,
                title = "Account A Chat",
                chatType = "GROUPS",
                isProtected = false,
                memberCount = 5,
                unreadCount = 0,
                linkedAt = 50L
            )
        )
        database.transferDao().upsertUploadTask(
            UploadTaskEntity(
                id = "up_a1",
                fileUuid = "file_a2",
                fileName = "pending_a.mp4",
                mimeType = "video/mp4",
                totalBytes = 1000L,
                uploadedBytes = 100L,
                bytesPerSecond = 0L,
                status = "QUEUED",
                folderId = "root",
                sourceUri = "",
                localTempPath = "",
                sha256 = "pending_sha",
                telegramFileId = 0,
                telegramRemoteFileId = "",
                telegramChatId = 0L,
                telegramMessageId = 0L,
                errorMessage = null,
                createdAt = 10L,
                updatedAt = 10L
            )
        )

        // Switch to fresh Account B -> Account A's data MUST be completely absent
        val switchToB = isolationManager.switchToAccountCatalog(
            targetAccountId = accountB,
            previousAccountIdHint = accountA
        )
        assertTrue(switchToB.switched)
        assertFalse(switchToB.restoredFromSnapshot)
        assertEquals(0, database.fileDao().getAllNonDeletedFilesOnce().size)
        assertEquals(0, database.folderDao().getAllFoldersOnce().size)
        assertEquals(0, database.linkedChatDao().getLinkedChatsOnce().size)
        assertEquals(0, database.transferDao().observeUploadTasks().first().size)
        val prefsUnderB = prefs.preferencesFlow.first()
        assertEquals(0L, prefsUnderB.storageDestinationChatId)
        assertEquals(UserPreferences.DEFAULT_STORAGE_DESTINATION_TITLE, prefsUnderB.storageDestinationTitle)

        // Populate Account B with its own data
        prefs.setActiveTelegramAccountId(accountB)
        database.folderDao().upsert(
            FolderEntity(
                id = "fld_b1",
                name = "Account B Docs",
                parentId = "root",
                createdAt = 20L,
                modifiedAt = 20L,
                revision = 1L,
                isDeleted = false,
                syncPending = false,
                telegramChatId = -8002L
            )
        )
        database.fileDao().upsert(
            FileEntity(
                uuid = "file_b1",
                originalName = "b_doc.pdf",
                displayName = "b_doc.pdf",
                mimeType = "application/pdf",
                sizeBytes = 2048L,
                sha256 = "bbb222",
                folderId = "fld_b1",
                telegramChatId = -8002L,
                telegramMessageId = 22L,
                telegramFileId = 2,
                telegramRemoteFileId = "rem_b1",
                uploadedAt = 200L,
                modifiedAt = 200L,
                uploadedDeviceId = "dev_1",
                isFavorite = true,
                isHidden = false,
                isDeleted = false,
                deletedAt = null,
                revision = 1L,
                syncPending = false,
                localCachedPath = null
            )
        )

        // Switch back to Account A -> Account A's catalog and prefs restore cleanly without Account B leaking
        val switchBackToA = isolationManager.switchToAccountCatalog(
            targetAccountId = accountA,
            previousAccountIdHint = accountB
        )
        assertTrue(switchBackToA.switched)
        assertTrue(switchBackToA.restoredFromSnapshot)
        assertEquals(listOf("file_a1"), database.fileDao().getAllNonDeletedFilesOnce().map { it.uuid })
        assertEquals(listOf("fld_a1"), database.folderDao().getAllFoldersOnce().map { it.id })
        assertEquals(listOf(-7001L), database.linkedChatDao().getLinkedChatsOnce().map { it.chatId })
        val restoredPrefsA = prefs.preferencesFlow.first()
        assertEquals(-9001L, restoredPrefsA.storageDestinationChatId)
        assertEquals("Account A Vault Group", restoredPrefsA.storageDestinationTitle)

        // Logout clears active catalog immediately
        isolationManager.clearOnLogout(accountA)
        assertEquals(0, database.fileDao().getAllNonDeletedFilesOnce().size)
        assertEquals(0, database.folderDao().getAllFoldersOnce().size)
        assertEquals(0L, prefs.getCatalogOwnerAccountId())
    }
}
