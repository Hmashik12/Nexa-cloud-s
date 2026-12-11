package com.hmashik.nexacloud.di

import android.content.Context
import android.net.ConnectivityManager
import androidx.room.Room
import androidx.work.WorkManager
import com.hmashik.nexacloud.data.local.ActivityDao
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.DeviceDao
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.FileVersionDao
import com.hmashik.nexacloud.data.local.FolderDao
import com.hmashik.nexacloud.data.local.LinkedChatDao
import com.hmashik.nexacloud.data.local.LoginActivityDao
import com.hmashik.nexacloud.data.local.NexaCloudDatabase
import com.hmashik.nexacloud.data.local.SearchHistoryDao
import com.hmashik.nexacloud.data.local.SyncQueueDao
import com.hmashik.nexacloud.data.local.TelegramAccountDao
import com.hmashik.nexacloud.data.local.TransferDao
import com.hmashik.nexacloud.data.local.VaultDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NexaCloudDatabase {
        val migration1To2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN thumbnailPath TEXT")
                db.execSQL("ALTER TABLE folders ADD COLUMN colorHex TEXT NOT NULL DEFAULT '#3B82F6'")
            }
        }
        val migration2To3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE files ADD COLUMN versionCount INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE files ADD COLUMN isVaultEncrypted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE files ADD COLUMN vaultEncryptedPath TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS file_versions (
                        id TEXT NOT NULL PRIMARY KEY,
                        fileUuid TEXT NOT NULL,
                        versionNumber INTEGER NOT NULL,
                        displayName TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        sha256 TEXT NOT NULL,
                        telegramFileId INTEGER NOT NULL,
                        telegramRemoteFileId TEXT NOT NULL,
                        telegramMessageId INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_file_versions_fileUuid ON file_versions(fileUuid)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS telegram_accounts (
                        accountId INTEGER NOT NULL PRIMARY KEY,
                        phoneNumber TEXT NOT NULL,
                        fullName TEXT NOT NULL,
                        username TEXT,
                        dbDirectoryName TEXT NOT NULL,
                        isActive INTEGER NOT NULL,
                        lastUsedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS linked_chats (
                        chatId INTEGER NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        chatType TEXT NOT NULL,
                        isProtected INTEGER NOT NULL,
                        memberCount INTEGER NOT NULL,
                        unreadCount INTEGER NOT NULL,
                        linkedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS automation_rules (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        ruleType TEXT NOT NULL,
                        sourceUri TEXT NOT NULL,
                        targetFolderId TEXT NOT NULL,
                        wifiOnly INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        lastRunAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS login_activity (
                        id TEXT NOT NULL PRIMARY KEY,
                        provider TEXT NOT NULL,
                        accountLabel TEXT NOT NULL,
                        deviceName TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        isSuspicious INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
        val migration3To4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN iconName TEXT NOT NULL DEFAULT 'default'")
            }
        }
        val migration4To5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE files ADD COLUMN uploadStatus TEXT NOT NULL DEFAULT 'UPLOADED'")
            }
        }
        val migration5To6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN telegramChatId INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS person_albums (
                        id TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        coverImageUri TEXT,
                        matchingPathsCsv TEXT NOT NULL,
                        photoCount INTEGER NOT NULL,
                        isHidden INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
        val migration6To7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vault_folders (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        parentId TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        modifiedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vault_items (
                        uuid TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        originalName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        encryptedPath TEXT NOT NULL,
                        thumbnailPath TEXT,
                        categoryName TEXT NOT NULL,
                        folderId TEXT NOT NULL,
                        originalPath TEXT,
                        sourceType TEXT NOT NULL,
                        addedAt INTEGER NOT NULL,
                        modifiedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vault_items_folderId ON vault_items(folderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vault_items_categoryName ON vault_items(categoryName)")
            }
        }
        val migration7To8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS person_albums")
            }
        }
        val migration8To9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN uploadStage TEXT NOT NULL DEFAULT 'QUEUED'")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN failedStage TEXT")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN uploadRequestId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN tdlibErrorCode INTEGER")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN tdlibErrorMessage TEXT")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN messageSubmissionStarted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN telegramMessageReturned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE upload_tasks ADD COLUMN metadataSyncSucceeded INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE upload_tasks SET uploadStage = 'SUCCESS', telegramMessageReturned = 1, metadataSyncSucceeded = 1 WHERE status = 'COMPLETED'")
                db.execSQL("UPDATE upload_tasks SET uploadStage = 'UPLOADING' WHERE status IN ('RUNNING', 'PAUSED', 'FAILED', 'CANCELLED')")
            }
        }
        return Room.databaseBuilder(
            context,
            NexaCloudDatabase::class.java,
            "nexacloud.db"
        )
            .addMigrations(migration1To2, migration2To3, migration3To4, migration4To5, migration5To6, migration6To7, migration7To8, migration8To9)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()
    }

    @Provides fun provideFileDao(db: NexaCloudDatabase): FileDao = db.fileDao()
    @Provides fun provideFolderDao(db: NexaCloudDatabase): FolderDao = db.folderDao()
    @Provides fun provideTransferDao(db: NexaCloudDatabase): TransferDao = db.transferDao()
    @Provides fun provideSyncQueueDao(db: NexaCloudDatabase): SyncQueueDao = db.syncQueueDao()
    @Provides fun provideSearchHistoryDao(db: NexaCloudDatabase): SearchHistoryDao = db.searchHistoryDao()
    @Provides fun provideDeviceDao(db: NexaCloudDatabase): DeviceDao = db.deviceDao()
    @Provides fun provideActivityDao(db: NexaCloudDatabase): ActivityDao = db.activityDao()
    @Provides fun provideFileVersionDao(db: NexaCloudDatabase): FileVersionDao = db.fileVersionDao()
    @Provides fun provideTelegramAccountDao(db: NexaCloudDatabase): TelegramAccountDao = db.telegramAccountDao()
    @Provides fun provideLinkedChatDao(db: NexaCloudDatabase): LinkedChatDao = db.linkedChatDao()
    @Provides fun provideAutomationRuleDao(db: NexaCloudDatabase): AutomationRuleDao = db.automationRuleDao()
    @Provides fun provideLoginActivityDao(db: NexaCloudDatabase): LoginActivityDao = db.loginActivityDao()
    @Provides fun provideVaultDao(db: NexaCloudDatabase): VaultDao = db.vaultDao()

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager {
        return WorkManager.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideConnectivityManager(@ApplicationContext context: Context): ConnectivityManager {
        return context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
}
