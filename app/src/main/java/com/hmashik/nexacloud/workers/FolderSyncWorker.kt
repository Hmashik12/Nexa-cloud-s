package com.hmashik.nexacloud.workers

import android.content.Context
import android.net.Uri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.data.repository.SyncRepository
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class FolderSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val preferencesDataStore: PreferencesDataStore,
    private val transferRepository: TransferRepository,
    private val automationRuleDao: AutomationRuleDao,
    private val syncRepository: SyncRepository,
    private val feedbackController: NexaFeedbackController
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = preferencesDataStore.preferencesFlow.first()
        var totalQueued = 0

        val uriStr = prefs.syncedFolderUri?.takeIf { it.isNotBlank() }
        if (uriStr != null) {
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull()
            if (uri != null) {
                transferRepository.enqueueFolderTreeUpload(
                    treeUri = uri,
                    targetParentFolderId = prefs.syncedTargetCloudFolderId,
                    skipExistingCloudFiles = true
                ).onSuccess { count ->
                    totalQueued += count
                    preferencesDataStore.updateLastFolderSyncAt(System.currentTimeMillis())
                }.onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Folder sync failed.")
                    return Result.retry()
                }
            }
        }

        // Execute enabled Automation Rules
        val enabledRules = automationRuleDao.getEnabledRulesOnce()
        val isWifi = syncRepository.isOnUnmeteredWifi()
        for (rule in enabledRules) {
            if (rule.wifiOnly && !isWifi) continue
            val ruleUri = runCatching { Uri.parse(rule.sourceUri) }.getOrNull() ?: continue
            transferRepository.enqueueFolderTreeUpload(
                treeUri = ruleUri,
                targetParentFolderId = rule.targetFolderId,
                skipExistingCloudFiles = true
            ).onSuccess { count ->
                totalQueued += count
                automationRuleDao.upsert(rule.copy(lastRunAt = System.currentTimeMillis()))
            }
        }

        if (totalQueued > 0) {
            feedbackController.showUploadingToast(
                "Auto-backup queued $totalQueued new file(s)…",
                0
            )
        }
        return Result.success()
    }
}
