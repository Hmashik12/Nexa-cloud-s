package com.hmashik.nexacloud.workers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hmashik.nexacloud.MainActivity
import com.hmashik.nexacloud.R
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class ReminderPrompt(
    val title: String,
    val message: String
)

@HiltWorker
class BackupReminderWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val preferencesDataStore: PreferencesDataStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesDataStore.preferencesFlow.first()
        if (!prefs.backupRemindersEnabled) {
            return Result.success()
        }

        postRandomReminderNotification(appContext)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "nexacloud_backup_reminder_work"
        const val CHANNEL_ID = "nexacloud_reminders_channel"
        const val NOTIFICATION_ID = 40401

        private val PROMPTS = listOf(
            ReminderPrompt(
                title = "Backup Today's Photos 📸",
                message = "Keep your memories secure forever. Upload new photos to your unlimited Telegram cloud."
            ),
            ReminderPrompt(
                title = "Free Up Phone Storage ⚡",
                message = "Running low on device space? Upload heavy videos and documents to NexaCloud to free up room."
            ),
            ReminderPrompt(
                title = "All Your Files, Everywhere 🌐",
                message = "Your Telegram cloud is synced and ready. Access your notes, APKs, and documents anytime."
            ),
            ReminderPrompt(
                title = "Protect Private Documents 🔒",
                message = "Move sensitive receipts and IDs into your biometric Private Vault inside NexaCloud."
            ),
            ReminderPrompt(
                title = "Clean Duplicates with 1 Tap 🧹",
                message = "Storage Analyzer found files you can optimize. Tap to review duplicate detection."
            ),
            ReminderPrompt(
                title = "NexaCloud Sync Reminder",
                message = "Sync your cloud folders to stay up-to-date with your latest Telegram Cloud files."
            ),
            ReminderPrompt(
                title = "Tag & Organize Important Files",
                message = "Keep work PDFs, receipts, and personal photos easy to find using Tags & Smart Categories."
            ),
            ReminderPrompt(
                title = "Open NexaCloud & Check Transfers",
                message = "Your personal Telegram cloud is ready. Tap to browse your recent files or start a quick backup."
            )
        )

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Backup & Activity Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Reminders to backup photos, organize files, and review storage status."
                    enableVibration(true)
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.createNotificationChannel(channel)
            }
        }

        fun postRandomReminderNotification(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }

            ensureNotificationChannel(context)
            val prompt = PROMPTS[Random.nextInt(PROMPTS.size)]

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(prompt.title)
                .setContentText(prompt.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(prompt.message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            return runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, notification)
                true
            }.getOrDefault(false)
        }

        fun schedule(context: Context, enabled: Boolean, intervalHours: Long = 12L) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(WORK_NAME)
                return
            }

            val safeInterval = intervalHours.coerceIn(1L, 168L)
            val request = PeriodicWorkRequestBuilder<BackupReminderWorker>(safeInterval, TimeUnit.HOURS)
                .addTag("reminder")
                .build()

            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
