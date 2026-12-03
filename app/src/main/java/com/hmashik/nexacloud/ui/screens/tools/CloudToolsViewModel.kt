package com.hmashik.nexacloud.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.AutomationRuleDao
import com.hmashik.nexacloud.data.local.AutomationRuleEntity
import com.hmashik.nexacloud.data.local.LoginActivityDao
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.CloudReconciliationReport
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.ActivityEvent
import com.hmashik.nexacloud.domain.model.AutomationRule
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.LoginActivityItem
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CloudToolsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val automationRuleDao: AutomationRuleDao,
    private val loginActivityDao: LoginActivityDao,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    val allCloudFiles: StateFlow<List<CloudFile>> = fileRepository.observeActiveVisibleFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFolders: StateFlow<List<CloudFolder>> = fileRepository.observeAllFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityTimeline: StateFlow<List<ActivityEvent>> = fileRepository.observeActivityTimeline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationRules: StateFlow<List<AutomationRule>> = automationRuleDao.observeRules()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val loginActivity: StateFlow<List<LoginActivityItem>> = loginActivityDao.observeLoginActivity()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _reconciliationReport = MutableStateFlow<CloudReconciliationReport?>(null)
    val reconciliationReport: StateFlow<CloudReconciliationReport?> = _reconciliationReport.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun downloadFile(file: CloudFile) {
        viewModelScope.launch {
            runCatching {
                transferRepository.enqueueDownload(file)
            }.onSuccess {
                feedbackController.showInfoToast("Queued download for ${file.displayName}")
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Download could not be queued.")
            }
        }
    }

    fun createAutomationRule(
        name: String,
        sourceUri: String,
        targetFolderId: String,
        wifiOnly: Boolean
    ) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { "Auto Backup Rule" }
            runCatching {
                val uri = Uri.parse(sourceUri)
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            automationRuleDao.upsert(
                AutomationRuleEntity(
                    id = "rule_${UUID.randomUUID()}",
                    name = cleanName,
                    ruleType = "FOLDER_BACKUP",
                    sourceUri = sourceUri,
                    targetFolderId = targetFolderId,
                    wifiOnly = wifiOnly,
                    enabled = true,
                    lastRunAt = 0L
                )
            )
            feedbackController.showSuccessToast("Automation rule \"$cleanName\" created.")
        }
    }

    fun toggleAutomationRule(rule: AutomationRule) {
        viewModelScope.launch {
            automationRuleDao.upsert(
                AutomationRuleEntity(
                    id = rule.id,
                    name = rule.name,
                    ruleType = rule.ruleType,
                    sourceUri = rule.sourceUri,
                    targetFolderId = rule.targetFolderId,
                    wifiOnly = rule.wifiOnly,
                    enabled = !rule.enabled,
                    lastRunAt = rule.lastRunAt
                )
            )
        }
    }

    fun deleteAutomationRule(rule: AutomationRule) {
        viewModelScope.launch {
            automationRuleDao.deleteById(rule.id)
            feedbackController.showInfoToast("Removed rule \"${rule.name}\".")
        }
    }

    fun runAutomationNow() {
        transferRepository.triggerFolderSyncNow()
        feedbackController.showInfoToast("Running enabled backup rules in background…")
    }

    fun reconcileCloud() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                fileRepository.reconcileCloudWithSavedMessages(limit = 100)
            }.onSuccess { report ->
                _reconciliationReport.value = report
                feedbackController.showSuccessToast(
                    "Checked ${report.checkedTelegramCount} Telegram message(s) • ${report.restoredCount} restored."
                )
            }.onFailure { err ->
                feedbackController.showErrorToast(
                    err.localizedMessage ?: "Connect Telegram first to reconcile Cloud storage."
                )
            }
            _isBusy.value = false
        }
    }

    fun removeOrphanedMetadata(files: List<CloudFile>) {
        if (files.isEmpty() || _isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                files.forEach { file ->
                    fileRepository.deleteMetadataPermanently(file)
                }
            }.onSuccess {
                _reconciliationReport.value = _reconciliationReport.value?.copy(
                    orphanedLocalFiles = emptyList()
                )
                feedbackController.showSuccessToast("Removed ${files.size} orphaned metadata record(s).")
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Cleanup failed.")
            }
            _isBusy.value = false
        }
    }

    fun exportBackupToUri(uri: Uri) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val jsonPayload = fileRepository.exportMetadataJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonPayload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file.")
                }
            }.onSuccess {
                feedbackController.showSuccessToast("Metadata JSON backup exported.")
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Backup export failed.")
            }
            _isBusy.value = false
        }
    }

    fun importBackupFromUri(uri: Uri) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Unable to read backup file.")
                }
                fileRepository.importMetadataJson(raw)
            }.onSuccess { restoredCount ->
                feedbackController.showSuccessDialog(
                    title = "Backup Imported",
                    message = "Restored $restoredCount folder, file, and rule record(s) into NexaCloud."
                )
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Invalid backup JSON.")
            }
            _isBusy.value = false
        }
    }

    fun clearLoginActivity() {
        viewModelScope.launch {
            loginActivityDao.clearAll()
            feedbackController.showInfoToast("Security login log cleared.")
        }
    }
}
