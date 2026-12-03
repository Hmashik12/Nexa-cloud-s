package com.hmashik.nexacloud.ui.screens.search

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class SearchScope {
    ALL,
    CLOUD,
    DEVICE
}

sealed interface UnifiedSearchItem {
    val key: String
    val name: String
    val sizeBytes: Long
    val timestampMs: Long
    val mimeType: String
    val isFavorite: Boolean

    data class Cloud(val file: CloudFile) : UnifiedSearchItem {
        override val key: String = "cloud_${file.uuid}"
        override val name: String = file.displayName
        override val sizeBytes: Long = file.sizeBytes
        override val timestampMs: Long = file.uploadedAt
        override val mimeType: String = file.mimeType
        override val isFavorite: Boolean = file.isFavorite
    }

    data class Device(
        val item: DeviceFileItem,
        override val isFavorite: Boolean
    ) : UnifiedSearchItem {
        override val key: String = "dev_${item.path}"
        override val name: String = item.name
        override val sizeBytes: Long = item.sizeBytes
        override val timestampMs: Long = item.lastModified
        override val mimeType: String = item.mimeType
    }
}

data class SearchUiState(
    val query: String = "",
    val selectedCategory: FileCategory = FileCategory.ALL,
    val selectedScope: SearchScope = SearchScope.ALL,
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val cloudOnly: Boolean = false,
    val showFileExtensions: Boolean = true,
    val searchHistory: List<String> = emptyList(),
    val matchingFolders: List<CloudFolder> = emptyList(),
    val results: List<UnifiedSearchItem> = emptyList(),
    val isSearching: Boolean = false
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fileRepository: FileRepository,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val categoryFlow = MutableStateFlow(FileCategory.ALL)
    private val scopeFlow = MutableStateFlow(SearchScope.ALL)
    private val sortFieldFlow = MutableStateFlow(SortField.DATE)
    private val sortOrderFlow = MutableStateFlow(SortOrder.DESCENDING)
    private val cloudOnlyFlow = MutableStateFlow(false)
    private val isSearchingFlow = MutableStateFlow(false)

    private val deviceResultsFlow = combine(
        queryFlow.debounce(200),
        categoryFlow,
        cloudOnlyFlow,
        scopeFlow
    ) { q, cat, cloudOnly, scope -> QuadSearchParams(q, cat, cloudOnly, scope) }
        .flatMapLatest { (q, cat, cloudOnly, scope) ->
            flow {
                if (cloudOnly || scope == SearchScope.CLOUD) {
                    isSearchingFlow.value = false
                    emit(emptyList())
                } else {
                    isSearchingFlow.value = true
                    val found = deviceStorageRepository.searchDeviceFiles(q, cat)
                    emit(if (q.isBlank() && cat == FileCategory.ALL) found.take(60) else found)
                    isSearchingFlow.value = false
                }
            }
        }

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        categoryFlow,
        scopeFlow,
        sortFieldFlow,
        sortOrderFlow,
        cloudOnlyFlow,
        fileRepository.observeActiveVisibleFiles(),
        fileRepository.observeAllFolders(),
        fileRepository.observeSearchHistory(),
        deviceResultsFlow,
        deviceStorageRepository.favoritePathsFlow,
        preferencesDataStore.preferencesFlow,
        isSearchingFlow
    ) { arr ->
        val q = arr[0] as String
        val cat = arr[1] as FileCategory
        val rawScope = arr[2] as SearchScope
        val sortField = arr[3] as SortField
        val sortOrder = arr[4] as SortOrder
        val cloudOnly = arr[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val cloudFiles = arr[6] as List<CloudFile>
        @Suppress("UNCHECKED_CAST")
        val cloudFolders = arr[7] as List<CloudFolder>
        @Suppress("UNCHECKED_CAST")
        val history = arr[8] as List<String>
        @Suppress("UNCHECKED_CAST")
        val deviceFiles = arr[9] as List<DeviceFileItem>
        @Suppress("UNCHECKED_CAST")
        val favPaths = arr[10] as Set<String>
        val prefs = arr[11] as UserPreferences
        val searching = arr[12] as Boolean

        val effectiveScope = if (cloudOnly) SearchScope.CLOUD else rawScope
        val clean = q.trim().lowercase()

        val matchedFolders = if (effectiveScope == SearchScope.DEVICE || cat != FileCategory.ALL) {
            emptyList()
        } else if (clean.isBlank()) {
            cloudFolders.filter { !it.isDeleted }.sortedByDescending { it.modifiedAt }.take(8)
        } else {
            cloudFolders.filter { !it.isDeleted && it.name.lowercase().contains(clean) }
        }

        val matchedCloud = if (effectiveScope == SearchScope.DEVICE) {
            emptyList()
        } else {
            val filtered = cloudFiles.filter { file ->
                val catOk = cat == FileCategory.ALL || file.category == cat
                val qOk = clean.isBlank() ||
                    file.displayName.lowercase().contains(clean) ||
                    file.mimeType.lowercase().contains(clean) ||
                    file.category.label.lowercase().contains(clean) ||
                    file.tags.any { it.lowercase().contains(clean) }
                catOk && qOk
            }
            val bounded = if (clean.isBlank() && cat == FileCategory.ALL) {
                filtered.sortedByDescending { it.uploadedAt }.take(60)
            } else {
                filtered
            }
            bounded.map { UnifiedSearchItem.Cloud(it) }
        }

        val matchedDevice = if (cloudOnly || effectiveScope == SearchScope.CLOUD) {
            emptyList()
        } else {
            deviceFiles.map { UnifiedSearchItem.Device(it, it.path in favPaths) }
        }

        val combined = sortSearchResults(matchedCloud + matchedDevice, sortField, sortOrder)

        SearchUiState(
            query = q,
            selectedCategory = cat,
            selectedScope = effectiveScope,
            sortField = sortField,
            sortOrder = sortOrder,
            cloudOnly = cloudOnly,
            showFileExtensions = prefs.showFileExtensions,
            searchHistory = history,
            matchingFolders = matchedFolders,
            results = combined,
            isSearching = searching
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    private fun sortSearchResults(
        items: List<UnifiedSearchItem>,
        field: SortField,
        order: SortOrder
    ): List<UnifiedSearchItem> {
        val comparator = when (field) {
            SortField.NAME -> compareBy<UnifiedSearchItem> { it.name.lowercase() }
            SortField.SIZE -> compareBy<UnifiedSearchItem> { it.sizeBytes }
            SortField.DATE -> compareBy<UnifiedSearchItem> { it.timestampMs }
            SortField.TYPE -> compareBy<UnifiedSearchItem> { it.mimeType.lowercase() }.thenBy { it.name.lowercase() }
        }
        return if (order == SortOrder.ASCENDING) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }
    }

    fun setQuery(q: String) {
        queryFlow.value = q
    }

    fun submitSearchQuery(q: String) {
        val trimmed = q.trim()
        queryFlow.value = q
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { fileRepository.saveSearchQuery(trimmed) }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { fileRepository.removeSearchQuery(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { fileRepository.clearSearchHistory() }
    }

    fun selectCategory(category: FileCategory) {
        categoryFlow.value = category
    }

    fun setSearchScope(scope: SearchScope) {
        scopeFlow.value = scope
    }

    fun setSortField(field: SortField) {
        if (sortFieldFlow.value == field) {
            sortOrderFlow.value = if (sortOrderFlow.value == SortOrder.DESCENDING) {
                SortOrder.ASCENDING
            } else {
                SortOrder.DESCENDING
            }
        } else {
            sortFieldFlow.value = field
            sortOrderFlow.value = if (field == SortField.NAME || field == SortField.TYPE) {
                SortOrder.ASCENDING
            } else {
                SortOrder.DESCENDING
            }
        }
    }

    fun setCloudOnly(cloudOnly: Boolean) {
        cloudOnlyFlow.value = cloudOnly
        if (cloudOnly) {
            scopeFlow.value = SearchScope.CLOUD
        }
    }

    fun toggleFavorite(item: UnifiedSearchItem) {
        viewModelScope.launch {
            when (item) {
                is UnifiedSearchItem.Cloud -> fileRepository.toggleFavorite(item.file)
                is UnifiedSearchItem.Device -> deviceStorageRepository.toggleDeviceFavorite(item.item.path)
            }
        }
    }

    fun downloadCloudFile(file: CloudFile) {
        viewModelScope.launch {
            transferRepository.enqueueDownload(file)
            feedbackController.showDownloadingToast("Downloading ${file.displayName}…", 0)
        }
    }

    fun resolveDevicePathForViewing(item: DeviceFileItem, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val direct = File(item.path)
            if (direct.exists() && direct.canRead()) {
                onReady(direct.absolutePath)
                return@launch
            }
            val uriStr = item.contentUri ?: item.path
            if (uriStr.startsWith("content://")) {
                val isApk = ApkInstallerHelper.isApkFile(item.name, item.mimeType)
                if (!isApk) {
                    onReady(uriStr)
                    return@launch
                }
                val staged = withContext(Dispatchers.IO) {
                    runCatching {
                        FileUtils.stageUriToCacheSubdir(
                            context,
                            Uri.parse(uriStr),
                            "viewer_temp",
                            "search_${System.currentTimeMillis()}"
                        ).stagedFile.absolutePath
                    }.getOrNull()
                }
                if (staged != null) {
                    onReady(staged)
                    return@launch
                }
            }
            feedbackController.showErrorToast("Cannot read ${item.name} on this device.")
        }
    }

    private data class QuadSearchParams(
        val query: String,
        val category: FileCategory,
        val cloudOnly: Boolean,
        val scope: SearchScope
    )
}

