package com.hmashik.nexacloud.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.utils.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncRepository: SyncRepository,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ok = syncRepository.flushOfflineQueue()
        return if (ok) {
            notificationHelper.showSyncNotification(
                SYNC_NOTIF_ID,
                "Metadata synced",
                "Offline NexaCloud changes are now synchronized."
            )
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        private const val SYNC_NOTIF_ID = 9001
    }
}
