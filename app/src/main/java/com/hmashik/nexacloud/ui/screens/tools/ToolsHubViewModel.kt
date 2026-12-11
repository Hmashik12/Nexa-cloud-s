package com.hmashik.nexacloud.ui.screens.tools

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.DeviceDuplicateGroup
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.DeviceRecycleItem
import com.hmashik.nexacloud.domain.model.DeviceStorageBreakdown
import com.hmashik.nexacloud.domain.model.DownloadTask
import com.hmashik.nexacloud.domain.model.DuplicateGroup
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.InstalledAppInfo
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UploadTask
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.upload.TransferDiagnosticsLogger
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.SpeedHistoryTracker
import com.hmashik.nexacloud.ui.components.ThroughputSample
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class DiagnosticLogStats(
    val transitionCount: Int,
    val failureSnapshotCount: Int,
    val tdlibLogCount: Int,
    val uploadTaskCount: Int,
    val downloadTaskCount: Int
)

@HiltViewModel
class ToolsHubViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController,
    private val tdLibClientManager: TdLibClientManager,
    private val diagnosticsLogger: TransferDiagnosticsLogger
) : ViewModel() {

    private val _deviceBreakdown = MutableStateFlow(DeviceStorageBreakdown())
    val deviceBreakdown: StateFlow<DeviceStorageBreakdown> = _deviceBreakdown.asStateFlow()

    private val _largeFiles = MutableStateFlow<List<DeviceFileItem>>(emptyList())
    val largeFiles: StateFlow<List<DeviceFileItem>> = _largeFiles.asStateFlow()

    private val _duplicateGroups = MutableStateFlow<List<DeviceDuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<DeviceDuplicateGroup>> = _duplicateGroups.asStateFlow()

    private val _hiddenFiles = MutableStateFlow<List<DeviceFileItem>>(emptyList())
    val hiddenFiles: StateFlow<List<DeviceFileItem>> = _hiddenFiles.asStateFlow()

    private val _recycleBinItems = MutableStateFlow<List<DeviceRecycleItem>>(emptyList())
    val recycleBinItems: StateFlow<List<DeviceRecycleItem>> = _recycleBinItems.asStateFlow()

    private val _downloadsList = MutableStateFlow<List<DeviceFileItem>>(emptyList())
    val downloadsList: StateFlow<List<DeviceFileItem>> = _downloadsList.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastZipSummary = MutableStateFlow<String?>(null)
    val lastZipSummary: StateFlow<String?> = _lastZipSummary.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val favoritePaths: StateFlow<Set<String>> = deviceStorageRepository.favoritePathsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val uploadTasks: StateFlow<List<UploadTask>> = transferRepository.observeUploadTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadTasks: StateFlow<List<DownloadTask>> = transferRepository.observeDownloadTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudDuplicateGroups: StateFlow<List<DuplicateGroup>> = fileRepository.observeDuplicateGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudRecycleBinFiles: StateFlow<List<CloudFile>> = fileRepository.observeRecycleBinFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedBinKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedBinKeys: StateFlow<Set<String>> = _selectedBinKeys.asStateFlow()

    private val speedTracker = SpeedHistoryTracker(maxSamples = 30)
    private val _throughputHistory = MutableStateFlow<List<ThroughputSample>>(emptyList())
    val throughputHistory: StateFlow<List<ThroughputSample>> = _throughputHistory.asStateFlow()

    init {
        refreshStorageBreakdown()
        viewModelScope.launch {
            while (isActive) {
                val upSpeed = uploadTasks.value
                    .filter { it.status == TransferStatus.RUNNING }
                    .sumOf { it.bytesPerSecond }
                val dlSpeed = downloadTasks.value
                    .filter { it.status == TransferStatus.RUNNING }
                    .sumOf { it.bytesPerSecond }
                _throughputHistory.value = speedTracker.append(
                    ThroughputSample(
                        timestampMs = System.currentTimeMillis(),
                        uploadBytesPerSec = upSpeed,
                        downloadBytesPerSec = dlSpeed
                    )
                )
                delay(1000L)
            }
        }
    }

    fun hasAllFilesAccess(): Boolean = deviceStorageRepository.hasAllFilesAccess()

    fun setDefaultViewMode(mode: ViewMode) {
        viewModelScope.launch { preferencesDataStore.setDefaultViewMode(mode) }
    }

    fun refreshStorageBreakdown() {
        viewModelScope.launch {
            _isBusy.value = true
            _deviceBreakdown.value = deviceStorageRepository.getStorageBreakdown()
            _isBusy.value = false
        }
    }

    fun loadLargeFiles() {
        viewModelScope.launch {
            _isBusy.value = true
            _largeFiles.value = deviceStorageRepository.findLargeFiles()
            _isBusy.value = false
        }
    }

    fun loadDuplicates() {
        viewModelScope.launch {
            _isBusy.value = true
            _duplicateGroups.value = deviceStorageRepository.findDuplicateFiles()
            _isBusy.value = false
        }
    }

    fun loadHiddenFiles() {
        viewModelScope.launch {
            _isBusy.value = true
            _hiddenFiles.value = deviceStorageRepository.findHiddenFiles()
            _isBusy.value = false
        }
    }

    fun loadRecycleBin() {
        viewModelScope.launch {
            _isBusy.value = true
            _recycleBinItems.value = deviceStorageRepository.listRecycleBin()
            _isBusy.value = false
        }
    }

    fun loadDownloads() {
        viewModelScope.launch {
            _isBusy.value = true
            _downloadsList.value = deviceStorageRepository.listDownloads()
            _isBusy.value = false
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isBusy.value = true
            _installedApps.value = deviceStorageRepository.listInstalledApps()
            _isBusy.value = false
        }
    }

    fun toggleDeviceFavorite(path: String) {
        viewModelScope.launch { deviceStorageRepository.toggleDeviceFavorite(path) }
    }

    fun moveDeviceFileToRecycleBin(path: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val file = File(path)
            if (prefs.useRecycleBin) {
                deviceStorageRepository.moveToRecycleBin(file)
                    .onSuccess {
                        feedbackController.showSuccessToast("Moved ${it.name} to Recycle Bin")
                        onDone()
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Delete failed.")
                    }
            } else {
                val deleted = withContext(Dispatchers.IO) {
                    if (file.isDirectory) file.deleteRecursively() else file.delete()
                }
                if (deleted) {
                    feedbackController.showSuccessToast("Deleted ${file.name}")
                    onDone()
                } else {
                    feedbackController.showErrorToast("Unable to delete ${file.name}.")
                }
            }
        }
    }

    fun deleteExtraDuplicates(group: DeviceDuplicateGroup) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val extras = group.files.drop(1)
            var count = 0
            extras.forEach { item ->
                val f = File(item.path)
                val ok = if (prefs.useRecycleBin) {
                    deviceStorageRepository.moveToRecycleBin(f).isSuccess
                } else {
                    withContext(Dispatchers.IO) { f.delete() }
                }
                if (ok) count++
            }
            feedbackController.showSuccessToast(
                if (prefs.useRecycleBin) "Moved $count duplicate(s) to Recycle Bin"
                else "Deleted $count duplicate(s)"
            )
            loadDuplicates()
        }
    }

    fun deleteAllExtraDuplicates() {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            var count = 0
            _duplicateGroups.value.forEach { group ->
                group.files.drop(1).forEach { item ->
                    val f = File(item.path)
                    val ok = if (prefs.useRecycleBin) {
                        deviceStorageRepository.moveToRecycleBin(f).isSuccess
                    } else {
                        withContext(Dispatchers.IO) { f.delete() }
                    }
                    if (ok) count++
                }
            }
            feedbackController.showSuccessToast(
                if (prefs.useRecycleBin) "Moved $count extra copy(ies) to Recycle Bin"
                else "Deleted $count extra copy(ies)"
            )
            loadDuplicates()
        }
    }

    fun deleteSingleDuplicateFile(path: String) {
        moveDeviceFileToRecycleBin(path) { loadDuplicates() }
    }

    fun deleteExtraCloudDuplicates(group: DuplicateGroup) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val extras = group.files.drop(1)
            var removed = 0
            var lastError: String? = null
            extras.forEach { file ->
                if (prefs.useRecycleBin) {
                    fileRepository.deleteLocalOfflineCopy(file)
                    fileRepository.moveToRecycleBin(file)
                    removed++
                } else {
                    val res = fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    if (res.isSuccess) removed++ else lastError = res.exceptionOrNull()?.localizedMessage
                }
            }
            if (lastError != null && removed == 0) {
                feedbackController.showErrorToast(lastError ?: "Failed to remove duplicates.")
            } else if (lastError != null) {
                feedbackController.showWarningToast("Removed $removed duplicate(s). $lastError")
            } else {
                feedbackController.showDeleteToast("Cleaned $removed duplicate cloud file(s)")
            }
        }
    }

    fun deleteAllExtraCloudDuplicates() {
        val groups = cloudDuplicateGroups.value
        if (groups.isEmpty()) return
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            var count = 0
            var lastError: String? = null
            groups.forEach { g ->
                g.files.drop(1).forEach { file ->
                    if (prefs.useRecycleBin) {
                        fileRepository.deleteLocalOfflineCopy(file)
                        fileRepository.moveToRecycleBin(file)
                        count++
                    } else {
                        val res = fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                        if (res.isSuccess) count++ else lastError = res.exceptionOrNull()?.localizedMessage
                    }
                }
            }
            if (lastError != null && count == 0) {
                feedbackController.showErrorToast(lastError ?: "Failed to remove duplicates.")
            } else if (lastError != null) {
                feedbackController.showWarningToast("Cleaned $count duplicate(s). $lastError")
            } else {
                feedbackController.showDeleteToast("Cleaned $count duplicate cloud file(s)")
            }
        }
    }

    fun deleteSingleCloudDuplicate(file: CloudFile) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            if (prefs.useRecycleBin) {
                fileRepository.deleteLocalOfflineCopy(file)
                fileRepository.moveToRecycleBin(file)
                feedbackController.showDeleteToast("Moved ${file.displayName} to Recycle Bin")
            } else {
                fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    .onSuccess {
                        feedbackController.showDeleteToast("Permanently deleted ${file.displayName}")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Failed to delete ${file.displayName}.")
                    }
            }
        }
    }

    fun setWifiOnlyUploads(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setWifiOnlyUploads(enabled)
            feedbackController.showInfoToast(
                if (enabled) "Uploads restricted to Wi-Fi only" else "Mobile & Wi-Fi uploads allowed"
            )
        }
    }

    fun setMaxConcurrentUploads(limit: Int) {
        viewModelScope.launch {
            preferencesDataStore.setMaxConcurrentUploads(limit.coerceIn(1, 30))
        }
    }

    fun setMaxConcurrentDownloads(limit: Int) {
        viewModelScope.launch {
            preferencesDataStore.setMaxConcurrentDownloads(limit.coerceIn(1, 30))
        }
    }

    fun restoreFromRecycleBin(item: DeviceRecycleItem) {
        viewModelScope.launch {
            feedbackController.showOperationProgress(
                title = "Restoring File",
                subject = "Recycle Bin",
                processedItems = 0,
                totalItems = 1,
                currentItemName = item.name
            )
            try {
                deviceStorageRepository.restoreFromRecycleBin(item)
                    .onSuccess {
                        feedbackController.showRestoreToast("Restored ${item.name}")
                        loadRecycleBin()
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Restore failed.")
                    }
            } finally {
                feedbackController.dismissOperationProgress()
            }
        }
    }

    fun deletePermanently(item: DeviceRecycleItem) {
        viewModelScope.launch {
            feedbackController.showOperationProgress(
                title = "Deleting Permanently",
                subject = "Recycle Bin",
                processedItems = 0,
                totalItems = 1,
                currentItemName = item.name,
                isDestructive = true
            )
            try {
                deviceStorageRepository.deletePermanentlyFromRecycleBin(item)
                    .onSuccess {
                        feedbackController.showDeleteToast("Permanently deleted ${item.name}")
                        loadRecycleBin()
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Delete failed.")
                    }
            } finally {
                feedbackController.dismissOperationProgress()
            }
        }
    }

    fun restoreCloudFileFromRecycleBin(file: CloudFile) {
        viewModelScope.launch {
            feedbackController.showOperationProgress(
                title = "Restoring Cloud File",
                subject = "Cloud Recycle Bin",
                processedItems = 0,
                totalItems = 1,
                currentItemName = file.displayName
            )
            try {
                fileRepository.restoreFromRecycleBin(file)
                feedbackController.showRestoreToast("Restored ${file.displayName} to Cloud")
            } finally {
                feedbackController.dismissOperationProgress()
            }
        }
    }

    fun deleteCloudFilePermanently(file: CloudFile) {
        viewModelScope.launch {
            _isBusy.value = true
            feedbackController.showOperationProgress(
                title = "Deleting Permanently",
                subject = "Telegram & Cloud",
                processedItems = 0,
                totalItems = 1,
                currentItemName = file.displayName,
                isDestructive = true
            )
            try {
                fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    .onSuccess {
                        feedbackController.showDeleteToast("Permanently deleted ${file.displayName} from Telegram & Cloud")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Failed to delete ${file.displayName} from Telegram.")
                    }
            } finally {
                feedbackController.dismissOperationProgress()
                _isBusy.value = false
            }
        }
    }

    // ---- Recycle bin multi-select ----

    fun toggleBinSelection(key: String) {
        val next = _selectedBinKeys.value.toMutableSet()
        if (!next.add(key)) next.remove(key)
        _selectedBinKeys.value = next
    }

    fun clearBinSelection() {
        _selectedBinKeys.value = emptySet()
    }

    fun selectAllBinItems(keys: Collection<String>) {
        val all = keys.toSet()
        _selectedBinKeys.value =
            if (all.isNotEmpty() && _selectedBinKeys.value.containsAll(all)) emptySet() else all
    }

    fun restoreSelectedBinItems() {
        val selected = _selectedBinKeys.value
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var restored = 0
            var failed = 0
            var firstError: String? = null
            val deviceMatches = _recycleBinItems.value.filter { "d:${it.trashedPath}" in selected }
            val cloudMatches = cloudRecycleBinFiles.value.filter { "c:${it.uuid}" in selected }
            val total = (deviceMatches.size + cloudMatches.size).coerceAtLeast(1)
            var processed = 0
            try {
                deviceMatches.forEach { item ->
                    feedbackController.showOperationProgress(
                        title = "Restoring Items",
                        subject = "Recycle Bin",
                        processedItems = processed,
                        totalItems = total,
                        currentItemName = item.name
                    )
                    deviceStorageRepository.restoreFromRecycleBin(item)
                        .onSuccess { restored++ }
                        .onFailure { err ->
                            failed++
                            if (firstError == null) firstError = err.localizedMessage ?: "Restore failed for ${item.name}"
                        }
                    processed++
                }
                cloudMatches.forEach { file ->
                    feedbackController.showOperationProgress(
                        title = "Restoring Items",
                        subject = "Cloud Recycle Bin",
                        processedItems = processed,
                        totalItems = total,
                        currentItemName = file.displayName
                    )
                    runCatching { fileRepository.restoreFromRecycleBin(file) }
                        .onSuccess { restored++ }
                        .onFailure { err ->
                            failed++
                            if (firstError == null) firstError = err.localizedMessage ?: "Restore failed for ${file.displayName}"
                        }
                    processed++
                }
            } finally {
                feedbackController.dismissOperationProgress()
            }
            _selectedBinKeys.value = emptySet()
            _isBusy.value = false
            when {
                failed == 0 && restored > 0 ->
                    feedbackController.showRestoreToast("Restored $restored item(s) from Recycle Bin")
                restored > 0 && failed > 0 ->
                    feedbackController.showWarningToast(
                        "Restored $restored item(s), $failed failed${firstError?.let { ": $it" } ?: ""}"
                    )
                failed > 0 ->
                    feedbackController.showErrorToast(
                        "Failed to restore $failed item(s)${firstError?.let { ": $it" } ?: ""}"
                    )
                else -> feedbackController.showInfoToast("No matching items were restored.")
            }
            loadRecycleBin()
        }
    }

    fun deleteSelectedBinItemsPermanently() {
        val selected = _selectedBinKeys.value
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var erased = 0
            var failed = 0
            var firstError: String? = null
            val deviceMatches = _recycleBinItems.value.filter { "d:${it.trashedPath}" in selected }
            val cloudMatches = cloudRecycleBinFiles.value.filter { "c:${it.uuid}" in selected }
            val total = (deviceMatches.size + cloudMatches.size).coerceAtLeast(1)
            var processed = 0
            try {
                deviceMatches.forEach { item ->
                    feedbackController.showOperationProgress(
                        title = "Deleting Permanently",
                        subject = "Recycle Bin",
                        processedItems = processed,
                        totalItems = total,
                        currentItemName = item.name,
                        isDestructive = true
                    )
                    deviceStorageRepository.deletePermanentlyFromRecycleBin(item)
                        .onSuccess { erased++ }
                        .onFailure { err ->
                            failed++
                            if (firstError == null) firstError = err.localizedMessage ?: "Delete failed for ${item.name}"
                        }
                    processed++
                }
                cloudMatches.forEach { file ->
                    feedbackController.showOperationProgress(
                        title = "Deleting Permanently",
                        subject = "Telegram & Cloud",
                        processedItems = processed,
                        totalItems = total,
                        currentItemName = file.displayName,
                        isDestructive = true
                    )
                    fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                        .onSuccess { erased++ }
                        .onFailure { err ->
                            failed++
                            if (firstError == null) {
                                firstError = err.localizedMessage ?: "Failed to delete ${file.displayName} from Telegram"
                            }
                        }
                    processed++
                }
            } finally {
                feedbackController.dismissOperationProgress()
            }
            _selectedBinKeys.value = emptySet()
            _isBusy.value = false
            when {
                failed == 0 && erased > 0 ->
                    feedbackController.showDeleteToast("Permanently deleted $erased item(s)")
                erased > 0 && failed > 0 ->
                    feedbackController.showWarningToast(
                        "Deleted $erased item(s), $failed failed${firstError?.let { ": $it" } ?: ""}"
                    )
                failed > 0 ->
                    feedbackController.showErrorToast(
                        "Failed to delete $failed item(s)${firstError?.let { ": $it" } ?: ""}"
                    )
                else -> feedbackController.showInfoToast("Nothing was deleted.")
            }
            loadRecycleBin()
        }
    }

    fun emptyCurrentBin(isCloudTab: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            var erased = 0
            var failed = 0
            var firstError: String? = null
            try {
                if (isCloudTab) {
                    val targets = cloudRecycleBinFiles.value
                    val total = targets.size.coerceAtLeast(1)
                    targets.forEachIndexed { idx, file ->
                        feedbackController.showOperationProgress(
                            title = "Emptying Cloud Bin",
                            subject = "Cloud Recycle Bin",
                            processedItems = idx,
                            totalItems = total,
                            currentItemName = file.displayName,
                            isDestructive = true
                        )
                        fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                            .onSuccess { erased++ }
                            .onFailure { err ->
                                failed++
                                if (firstError == null) firstError = err.localizedMessage ?: "Failed to delete ${file.displayName}"
                            }
                    }
                } else {
                    val targets = _recycleBinItems.value
                    val total = targets.size.coerceAtLeast(1)
                    targets.forEachIndexed { idx, item ->
                        feedbackController.showOperationProgress(
                            title = "Emptying Recycle Bin",
                            subject = "Device Recycle Bin",
                            processedItems = idx,
                            totalItems = total,
                            currentItemName = item.name,
                            isDestructive = true
                        )
                        deviceStorageRepository.deletePermanentlyFromRecycleBin(item)
                            .onSuccess { erased++ }
                            .onFailure { err ->
                                failed++
                                if (firstError == null) firstError = err.localizedMessage ?: "Failed to delete ${item.name}"
                            }
                    }
                }
            } finally {
                feedbackController.dismissOperationProgress()
            }
            _selectedBinKeys.value = emptySet()
            _isBusy.value = false
            when {
                failed == 0 && erased > 0 ->
                    feedbackController.showDeleteToast("Emptied Recycle Bin ($erased item(s) deleted)")
                erased > 0 && failed > 0 ->
                    feedbackController.showWarningToast(
                        "Deleted $erased item(s), $failed failed${firstError?.let { ": $it" } ?: ""}"
                    )
                failed > 0 ->
                    feedbackController.showErrorToast(
                        "Failed to empty bin${firstError?.let { ": $it" } ?: ""}"
                    )
                else -> feedbackController.showInfoToast("Recycle Bin is already empty.")
            }
            loadRecycleBin()
        }
    }

    fun compressToDownloads(uris: List<Uri>, archiveName: String) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            feedbackController.showOperationProgress(
                title = "Compressing Archive",
                subject = archiveName,
                processedItems = 0,
                totalItems = uris.size.coerceAtLeast(1),
                currentItemName = "Creating ZIP in Downloads…"
            )
            try {
                deviceStorageRepository.compressUrisToDownloads(uris, archiveName)
                    .onSuccess { zip ->
                        _lastZipSummary.value = "Saved ${zip.name} into Downloads"
                        feedbackController.showSuccessDialog("Archive Created", "${zip.name} saved to your Downloads folder.")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Compression failed.")
                    }
            } finally {
                feedbackController.dismissOperationProgress()
                _isBusy.value = false
            }
        }
    }

    fun extractArchiveToDownloads(zipUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            feedbackController.showOperationProgress(
                title = "Extracting Archive",
                subject = "ZIP Archive",
                processedItems = 0,
                totalItems = 1,
                currentItemName = "Extracting files to Downloads…"
            )
            try {
                deviceStorageRepository.extractZipToDownloads(zipUri)
                    .onSuccess { (dir, files) ->
                        _lastZipSummary.value = "Extracted ${files.size} file(s) into Downloads/${dir.name}"
                        feedbackController.showSuccessDialog("Extraction Complete", "Extracted ${files.size} file(s) into Downloads/${dir.name}.")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Extraction failed.")
                    }
            } finally {
                feedbackController.dismissOperationProgress()
                _isBusy.value = false
            }
        }
    }

    fun prepareApkShare(app: InstalledAppInfo, onReady: (File) -> Unit) {
        viewModelScope.launch {
            deviceStorageRepository.prepareApkForSharing(app)
                .onSuccess(onReady)
                .onFailure { err ->
                    feedbackController.showErrorToast(err.localizedMessage ?: "Unable to export APK.")
                }
        }
    }

    // Transfer manager actions with category Pause/Resume
    fun pauseUpload(taskId: String) {
        viewModelScope.launch { transferRepository.pauseUpload(taskId) }
    }

    fun resumeUpload(taskId: String) {
        viewModelScope.launch { transferRepository.resumeUpload(taskId) }
    }

    fun pauseUploadsByCategory(category: FileCategory?) {
        viewModelScope.launch {
            val count = transferRepository.pauseUploadsByCategory(category)
            val label = category?.label?.lowercase() ?: "all"
            feedbackController.showInfoToast("Paused $count $label upload(s)")
        }
    }

    fun resumeUploadsByCategory(category: FileCategory?) {
        viewModelScope.launch {
            val count = transferRepository.resumeUploadsByCategory(category)
            val label = category?.label?.lowercase() ?: "all"
            feedbackController.showInfoToast("Resumed $count $label upload(s)")
        }
    }

    fun retryUpload(taskId: String) {
        viewModelScope.launch { transferRepository.retryUpload(taskId) }
    }

    fun cancelUpload(taskId: String) {
        viewModelScope.launch { transferRepository.cancelUpload(taskId) }
    }

    fun clearFinishedUploads() {
        viewModelScope.launch { transferRepository.clearFinishedUploads() }
    }

    fun clearAllUploads() {
        viewModelScope.launch {
            transferRepository.clearAllUploads()
            feedbackController.showInfoToast("Cleared all uploads")
        }
    }

    fun pauseDownload(taskId: String) {
        viewModelScope.launch { transferRepository.pauseDownload(taskId) }
    }

    fun resumeDownload(taskId: String) {
        viewModelScope.launch { transferRepository.resumeDownload(taskId) }
    }

    fun pauseDownloadsByCategory(category: FileCategory?) {
        viewModelScope.launch {
            val count = transferRepository.pauseDownloadsByCategory(category)
            val label = category?.label?.lowercase() ?: "all"
            feedbackController.showInfoToast("Paused $count $label download(s)")
        }
    }

    fun resumeDownloadsByCategory(category: FileCategory?) {
        viewModelScope.launch {
            val count = transferRepository.resumeDownloadsByCategory(category)
            val label = category?.label?.lowercase() ?: "all"
            feedbackController.showInfoToast("Resumed $count $label download(s)")
        }
    }

    fun retryDownload(taskId: String) {
        viewModelScope.launch { transferRepository.retryDownload(taskId) }
    }

    fun cancelDownload(taskId: String) {
        viewModelScope.launch { transferRepository.cancelDownload(taskId) }
    }

    fun clearFinishedDownloads() {
        viewModelScope.launch { transferRepository.clearFinishedDownloads() }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            transferRepository.clearAllDownloads()
            feedbackController.showInfoToast("Cleared all downloads")
        }
    }

    fun getDiagnosticLogStats(): DiagnosticLogStats = DiagnosticLogStats(
        transitionCount = diagnosticsLogger.getTransitionsSnapshot().size,
        failureSnapshotCount = diagnosticsLogger.getFailureSnapshots().size,
        tdlibLogCount = tdLibClientManager.getRecentTdLibDiagnosticLogs().size,
        uploadTaskCount = uploadTasks.value.size,
        downloadTaskCount = downloadTasks.value.size
    )

    fun buildDiagnosticReportText(): String {
        val prefsSnapshot = preferences.value
        val connName = tdLibClientManager.connectionStatus.value::class.simpleName ?: "Unknown"
        return diagnosticsLogger.buildReport(
            uploads = uploadTasks.value,
            downloads = downloadTasks.value,
            tdlibLogs = tdLibClientManager.getRecentTdLibDiagnosticLogs(),
            connectionStatus = connName,
            wifiOnlyUploads = prefsSnapshot.wifiOnlyUploads,
            maxConcurrentUploads = prefsSnapshot.maxConcurrentUploads,
            maxConcurrentDownloads = prefsSnapshot.maxConcurrentDownloads
        )
    }

    fun exportDiagnosticLogsToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val reportText = buildDiagnosticReportText()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                        writer.write(reportText)
                    } ?: error("Unable to open destination file for writing.")
                }
            }.onSuccess {
                feedbackController.showSuccessToast("Diagnostic log exported as .txt")
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Failed to export diagnostic logs.")
            }
        }
    }

    fun prepareDiagnosticLogsShareFile(onReady: (File) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val reportText = buildDiagnosticReportText()
                withContext(Dispatchers.IO) {
                    val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = File(shareDir, "nexacloud_diagnostics_${System.currentTimeMillis()}.txt")
                    file.writeText(reportText, Charsets.UTF_8)
                    file
                }
            }.onSuccess { file ->
                onReady(file)
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Failed to prepare diagnostic log file.")
            }
        }
    }
}
