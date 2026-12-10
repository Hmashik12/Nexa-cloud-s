package com.hmashik.nexacloud.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FileEntity::class,
        FolderEntity::class,
        UploadTaskEntity::class,
        DownloadTaskEntity::class,
        SyncQueueEntity::class,
        SearchHistoryEntity::class,
        DeviceEntity::class,
        ActivityEntity::class,
        FileVersionEntity::class,
        TelegramAccountEntity::class,
        LinkedChatEntity::class,
        AutomationRuleEntity::class,
        LoginActivityEntity::class,
        PersonAlbumEntity::class,
        VaultFolderEntity::class,
        VaultItemEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class NexaCloudDatabase : RoomDatabase() {
    abstract fun fileDao(): FileDao
    abstract fun folderDao(): FolderDao
    abstract fun transferDao(): TransferDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun deviceDao(): DeviceDao
    abstract fun activityDao(): ActivityDao
    abstract fun fileVersionDao(): FileVersionDao
    abstract fun telegramAccountDao(): TelegramAccountDao
    abstract fun linkedChatDao(): LinkedChatDao
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun loginActivityDao(): LoginActivityDao
    abstract fun personAlbumDao(): PersonAlbumDao
    abstract fun vaultDao(): VaultDao
}
