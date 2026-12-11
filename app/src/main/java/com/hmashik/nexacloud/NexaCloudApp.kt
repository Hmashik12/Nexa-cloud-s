package com.hmashik.nexacloud

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.utils.NotificationHelper
import com.hmashik.nexacloud.workers.BackupReminderWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class NexaCloudApp : Application(), Configuration.Provider, ImageLoaderFactory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var syncRepository: SyncRepository
    @Inject lateinit var telegramAuthManager: TelegramAuthManager
    @Inject lateinit var tdLibClientManager: TdLibClientManager
    @Inject lateinit var fileRepository: FileRepository
    @Inject lateinit var preferencesDataStore: PreferencesDataStore
    @Inject lateinit var transferRepository: TransferRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val accountSyncMutex = Mutex()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setExecutor(java.util.concurrent.Executors.newFixedThreadPool(36))
            .setTaskExecutor(java.util.concurrent.Executors.newCachedThreadPool())
            .setMaxSchedulerLimit(50)
            .build()

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_image_cache"))
                    .maxSizeBytes(40L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.createChannels()
        BackupReminderWorker.ensureNotificationChannel(this)
        appScope.launch {
            runCatching { transferRepository.cleanupOrphanedCaches() }
            val prefs = runCatching { preferencesDataStore.preferencesFlow.first() }.getOrNull()
            BackupReminderWorker.schedule(
                context = this@NexaCloudApp,
                enabled = prefs?.backupRemindersEnabled ?: true,
                intervalHours = prefs?.backupReminderIntervalHours ?: 12L
            )
        }
        appScope.launch {
            tdLibClientManager.accountActivatedEvents.collect {
                accountSyncMutex.withLock {
                    if (tdLibClientManager.authorizationState.value !is TdApi.AuthorizationStateReady) {
                        delay(400L)
                    }
                    if (tdLibClientManager.authorizationState.value is TdApi.AuthorizationStateReady) {
                        runCatching {
                            fileRepository.performFolderAwareCloudSync(limitPerChat = 0)
                        }
                    }
                }
            }
        }
        syncRepository.startObserving()
        telegramAuthManager.start()
    }
}
