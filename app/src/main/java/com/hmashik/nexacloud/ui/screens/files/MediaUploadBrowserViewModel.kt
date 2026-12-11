package com.hmashik.nexacloud.ui.screens.files

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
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
import com.hmashik.nexacloud.domain.model.InstalledAppInfo
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject

enum class UploadBrowserMode(val label: String) {
    GALLERY("Gallery"),
    FILE_MANAGER("File Manager")
}

enum class MediaBrowserFilter(val label: String) {
    ALL("All"),
    PHOTOS("Images"),
    VIDEOS("Videos"),
    AUDIOS("Audios"),
    APPS("Apps"),
    DOCUMENTS("Docs"),
    PDF("PDF"),
    ARCHIVES("Archives")
}

data class GalleryAlbumInfo(
    val name: String,
    val itemCount: Int,
    val coverUri: Uri?
)

data class DeviceGalleryMediaItem(
    val id: Long,
    val contentUri: Uri,
    val path: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val bucketName: String,
    val durationMs: Long,
    val isVideo: Boolean
)

data class MediaUploadBrowserUiState(
    val browserMode: UploadBrowserMode = UploadBrowserMode.GALLERY,
    val hasPermission: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val isLoading: Boolean = true,
    val isFileManagerLoading: Boolean = false,
    val items: List<DeviceGalleryMediaItem> = emptyList(),
    val categoryItemsMap: Map<MediaBrowserFilter, List<DeviceGalleryMediaItem>> = emptyMap(),
    val loadingCategoryFilter: MediaBrowserFilter? = null,
    val fileManagerEntries: List<DeviceFileItem> = emptyList(),
    val currentDirPath: String = "",
    val canNavigateUpFileManager: Boolean = false,
    val fileManagerTitle: String = "Internal Storage",
    val fileManagerBreadcrumbs: List<Pair<String, String>> = emptyList(),
    val uploadedSignatures: Set<Pair<String, Long>> = emptySet(),
    val filter: MediaBrowserFilter = MediaBrowserFilter.ALL,
    val selectedBucket: String = "All",
    val hideUploaded: Boolean = false,
    val viewMode: ViewMode = ViewMode.GRID,
    val selectedIds: Set<Long> = emptySet(),
    val selectedFmPaths: Set<String> = emptySet(),
    val targetFolderId: String = CloudFile.ROOT_FOLDER_ID,
    val folders: List<CloudFolder> = emptyList()
) {
    val isVisualMediaFilter: Boolean
        get() = filter == MediaBrowserFilter.ALL ||
            filter == MediaBrowserFilter.PHOTOS ||
            filter == MediaBrowserFilter.VIDEOS

    val isActiveCategoryLoading: Boolean
        get() = if (isVisualMediaFilter) isLoading else loadingCategoryFilter == filter

    private val itemsMatchingHideAndFilter: List<DeviceGalleryMediaItem>
        get() {
            val source = if (isVisualMediaFilter) {
                items.filter { item ->
                    when (filter) {
                        MediaBrowserFilter.PHOTOS -> !item.isVideo
                        MediaBrowserFilter.VIDEOS -> item.isVideo
                        else -> true
                    }
                }
            } else {
                categoryItemsMap[filter].orEmpty()
            }
            return source.filter { item ->
                val isUploaded = Pair(item.displayName.lowercase(Locale.ROOT), item.sizeBytes) in uploadedSignatures
                !hideUploaded || !isUploaded
            }
        }

    val albums: List<GalleryAlbumInfo>
        get() {
            val base = itemsMatchingHideAndFilter
            val allEntry = GalleryAlbumInfo(
                name = "All",
                itemCount = base.size,
                coverUri = base.firstOrNull()?.takeIf { it.mimeType.startsWith("image/") || it.isVideo }?.contentUri
            )
            val priority = listOf("Camera", "Screenshots", "Download", "Downloads", "Pictures", "Movies")
            val grouped = base
                .filter { it.bucketName.isNotBlank() }
                .groupBy { it.bucketName }
                .map { (bucket, list) ->
                    GalleryAlbumInfo(
                        name = bucket,
                        itemCount = list.size,
                        coverUri = list.firstOrNull()?.takeIf { it.mimeType.startsWith("image/") || it.isVideo }?.contentUri
                    )
                }
            val prioritized = priority.mapNotNull { p ->
                grouped.firstOrNull { it.name.equals(p, ignoreCase = true) }
            }
            val prioritizedNames = prioritized.map { it.name.lowercase(Locale.ROOT) }.toSet()
            val rest = grouped
                .filter { it.name.lowercase(Locale.ROOT) !in prioritizedNames }
                .sortedByDescending { it.itemCount }
            return listOf(allEntry) + prioritized + rest
        }

    val visibleItems: List<DeviceGalleryMediaItem>
        get() = itemsMatchingHideAndFilter.filter { item ->
            !isVisualMediaFilter || selectedBucket == "All" || item.bucketName.equals(selectedBucket, ignoreCase = true)
        }

    val visibleFileEntries: List<DeviceFileItem>
        get() = fileManagerEntries
            .filter { entry ->
                entry.isDirectory || !hideUploaded || !isFileEntryUploaded(entry)
            }
            .sortedWith(
                compareByDescending<DeviceFileItem> { it.isDirectory }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )

    val activeSelectionCount: Int
        get() = if (browserMode == UploadBrowserMode.GALLERY) selectedIds.size else selectedFmPaths.size

    fun isItemUploaded(item: DeviceGalleryMediaItem): Boolean =
        Pair(item.displayName.lowercase(Locale.ROOT), item.sizeBytes) in uploadedSignatures

    fun isFileEntryUploaded(entry: DeviceFileItem): Boolean =
        !entry.isDirectory && Pair(entry.name.lowercase(Locale.ROOT), entry.sizeBytes) in uploadedSignatures
}

@HiltViewModel
class MediaUploadBrowserViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceStorageRepository: DeviceStorageRepository,
    fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val rootDir: File = deviceStorageRepository.getRootDirectory()
    private val rootAbsPath: String = rootDir.absolutePath.trimEnd('/')

    private val _browserMode = MutableStateFlow(UploadBrowserMode.GALLERY)
    private val _hasPermission = MutableStateFlow(deviceStorageRepository.hasMediaPermissions())
    private val _hasAllFilesAccess = MutableStateFlow(deviceStorageRepository.hasAllFilesAccess())
    private val _isLoading = MutableStateFlow(true)
    private val _isFileManagerLoading = MutableStateFlow(false)
    private val _mediaItems = MutableStateFlow<List<DeviceGalleryMediaItem>>(emptyList())
    private val _categoryItemsMap = MutableStateFlow<Map<MediaBrowserFilter, List<DeviceGalleryMediaItem>>>(emptyMap())
    private val _loadingCategoryFilter = MutableStateFlow<MediaBrowserFilter?>(null)
    private val _installedAppsByItemId = mutableMapOf<Long, InstalledAppInfo>()
    private val _fileManagerEntries = MutableStateFlow<List<DeviceFileItem>>(emptyList())
    private val _currentFmPath = MutableStateFlow(
        if (deviceStorageRepository.hasAllFilesAccess()) rootAbsPath else ""
    )
    private val _filter = MutableStateFlow(MediaBrowserFilter.ALL)
    private val _selectedBucket = MutableStateFlow("All")
    private val _hideUploaded = MutableStateFlow(false)
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _selectedFmItems = MutableStateFlow<Map<String, DeviceFileItem>>(emptyMap())
    private val _targetFolderId = MutableStateFlow(CloudFile.ROOT_FOLDER_ID)
    private var appliedLaunchArgs = false

    private val uploadedSignaturesFlow = combine(
        fileRepository.observeActiveVisibleFiles(),
        fileRepository.observeHiddenFiles(),
        _targetFolderId
    ) { visible, hidden, targetFolder ->
        (visible + hidden)
            .filter {
                it.folderId == targetFolder &&
                    (it.telegramMessageId != 0L || it.uploadStatus.equals("UPLOADED", ignoreCase = true))
            }
            .flatMap { f ->
                listOf(
                    Pair(f.displayName.lowercase(Locale.ROOT), f.sizeBytes),
                    Pair(f.originalName.lowercase(Locale.ROOT), f.sizeBytes)
                )
            }
            .toSet()
    }

    private val fmStateFlow = combine(
        _hasAllFilesAccess,
        _isFileManagerLoading,
        _fileManagerEntries,
        _currentFmPath,
        _selectedFmItems
    ) { allFiles, fmLoading, entries, dirPath, selectedMap ->
        FileManagerTuple(allFiles, fmLoading, entries, dirPath, selectedMap)
    }

    private val categoryStateFlow = combine(
        _categoryItemsMap,
        _loadingCategoryFilter
    ) { map, loadingFilter ->
        map to loadingFilter
    }

    private val filterControlFlow = combine(
        _browserMode,
        _filter,
        _selectedBucket,
        _hideUploaded,
        combine(_selectedIds, _targetFolderId) { ids, target -> ids to target }
    ) { mode, filter, bucket, hideUp, idTarget ->
        FilterControlTuple(mode, filter, bucket, hideUp, idTarget.first, idTarget.second)
    }

    val uiState: StateFlow<MediaUploadBrowserUiState> = combine(
        combine(_hasPermission, _isLoading, _mediaItems) { p, l, m -> Triple(p, l, m) },
        uploadedSignaturesFlow,
        preferencesDataStore.preferencesFlow,
        fileRepository.observeAllFolders(),
        filterControlFlow,
        fmStateFlow,
        categoryStateFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val mediaTriple = arr[0] as Triple<Boolean, Boolean, List<DeviceGalleryMediaItem>>
        @Suppress("UNCHECKED_CAST")
        val signatures = arr[1] as Set<Pair<String, Long>>
        val prefs = arr[2] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val folders = arr[3] as List<CloudFolder>
        val ctrl = arr[4] as FilterControlTuple
        val fm = arr[5] as FileManagerTuple
        @Suppress("UNCHECKED_CAST")
        val catPair = arr[6] as Pair<Map<MediaBrowserFilter, List<DeviceGalleryMediaItem>>, MediaBrowserFilter?>

        val relPath = toRelativeFmPath(fm.currentPath)
        val canNavUp = relPath.isNotEmpty()
        val fmTitle = if (relPath.isEmpty()) "Internal Storage" else relPath.substringAfterLast('/')
        val breadcrumbs = buildBreadcrumbs(relPath)

        MediaUploadBrowserUiState(
            browserMode = ctrl.mode,
            hasPermission = mediaTriple.first,
            hasAllFilesAccess = fm.hasAllFilesAccess,
            isLoading = mediaTriple.second,
            isFileManagerLoading = fm.isLoading,
            items = mediaTriple.third,
            categoryItemsMap = catPair.first,
            loadingCategoryFilter = catPair.second,
            fileManagerEntries = fm.entries,
            currentDirPath = fm.currentPath,
            canNavigateUpFileManager = canNavUp,
            fileManagerTitle = fmTitle,
            fileManagerBreadcrumbs = breadcrumbs,
            uploadedSignatures = signatures,
            filter = ctrl.filter,
            selectedBucket = ctrl.bucket,
            hideUploaded = ctrl.hideUploaded,
            viewMode = prefs.defaultViewMode,
            selectedIds = ctrl.selectedIds,
            selectedFmPaths = fm.selectedItems.keys,
            targetFolderId = ctrl.targetFolderId,
            folders = folders
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MediaUploadBrowserUiState())

    init {
        refresh()
    }

    fun applyLaunchArgs(
        targetFolderId: String,
        initialMode: String = "GALLERY",
        initialFilter: String = "ALL"
    ) {
        if (targetFolderId.isNotBlank()) _targetFolderId.value = targetFolderId
        if (appliedLaunchArgs) return
        appliedLaunchArgs = true

        val parsedMode = if (initialMode.equals("FILE_MANAGER", ignoreCase = true)) {
            UploadBrowserMode.FILE_MANAGER
        } else {
            UploadBrowserMode.GALLERY
        }
        setBrowserMode(parsedMode)

        val parsedFilter = MediaBrowserFilter.entries.firstOrNull {
            it.name.equals(initialFilter, ignoreCase = true)
        } ?: MediaBrowserFilter.ALL
        setFilter(parsedFilter)
    }

    fun setTargetFolder(folderId: String) {
        _targetFolderId.value = folderId
    }

    fun setBrowserMode(mode: UploadBrowserMode) {
        _browserMode.value = mode
        if (mode == UploadBrowserMode.FILE_MANAGER && _fileManagerEntries.value.isEmpty()) {
            loadFileManagerDirectory(_currentFmPath.value)
        }
    }

    fun setFilter(filter: MediaBrowserFilter) {
        _filter.value = filter
        if (filter !in setOf(MediaBrowserFilter.ALL, MediaBrowserFilter.PHOTOS, MediaBrowserFilter.VIDEOS)) {
            loadCategoryIfNeeded(filter, force = false)
        }
    }

    fun setBucket(bucket: String) {
        _selectedBucket.value = bucket
    }

    fun toggleHideUploaded() {
        val next = !_hideUploaded.value
        _hideUploaded.value = next
        if (next) {
            val uploaded = uiState.value.uploadedSignatures
            val allKnown = (_mediaItems.value + _categoryItemsMap.value.values.flatten()).associateBy { it.id }
            _selectedIds.value = _selectedIds.value.filter { id ->
                val item = allKnown[id]
                item == null || Pair(item.displayName.lowercase(Locale.ROOT), item.sizeBytes) !in uploaded
            }.toSet()
            _selectedFmItems.value = _selectedFmItems.value.filterValues { entry ->
                entry.isDirectory || Pair(entry.name.lowercase(Locale.ROOT), entry.sizeBytes) !in uploaded
            }
        }
    }

    fun setViewMode(mode: ViewMode) {
        viewModelScope.launch { preferencesDataStore.setDefaultViewMode(mode) }
    }

    fun toggleSelect(id: Long) {
        val current = _selectedIds.value.toMutableSet()
        if (!current.add(id)) current.remove(id)
        _selectedIds.value = current
    }

    fun toggleSelectFileManagerEntry(entry: DeviceFileItem) {
        val current = _selectedFmItems.value.toMutableMap()
        if (current.containsKey(entry.path)) {
            current.remove(entry.path)
        } else {
            current[entry.path] = entry
        }
        _selectedFmItems.value = current
    }

    fun openFileManagerFolder(entry: DeviceFileItem) {
        if (!entry.isDirectory) return
        val nextPath = if (deviceStorageRepository.hasAllFilesAccess()) {
            entry.path
        } else {
            toRelativeFmPath(entry.path)
        }
        loadFileManagerDirectory(nextPath)
    }

    fun navigateToBreadcrumb(targetPath: String) {
        val resolved = if (deviceStorageRepository.hasAllFilesAccess()) {
            if (targetPath.isBlank()) rootAbsPath else "$rootAbsPath/$targetPath"
        } else {
            targetPath
        }
        loadFileManagerDirectory(resolved)
    }

    fun navigateUpFileManager(): Boolean {
        val rel = toRelativeFmPath(_currentFmPath.value)
        if (rel.isEmpty()) return false
        val parentRel = if ('/' in rel) rel.substringBeforeLast('/') else ""
        val target = if (deviceStorageRepository.hasAllFilesAccess()) {
            if (parentRel.isEmpty()) rootAbsPath else "$rootAbsPath/$parentRel"
        } else {
            parentRel
        }
        loadFileManagerDirectory(target)
        return true
    }

    fun selectAllVisible() {
        val state = uiState.value
        if (state.browserMode == UploadBrowserMode.GALLERY) {
            val visibleIds = state.visibleItems.map { it.id }.toSet()
            _selectedIds.value = if (_selectedIds.value.containsAll(visibleIds) && visibleIds.isNotEmpty()) {
                emptySet()
            } else {
                visibleIds
            }
        } else {
            val visible = state.visibleFileEntries
            if (visible.isEmpty()) return
            val current = _selectedFmItems.value.toMutableMap()
            val allSelected = visible.all { current.containsKey(it.path) }
            if (allSelected) {
                visible.forEach { current.remove(it.path) }
            } else {
                visible.forEach { current[it.path] = it }
            }
            _selectedFmItems.value = current
        }
    }

    fun selectAllInCurrentView() {
        val state = uiState.value
        if (state.browserMode == UploadBrowserMode.GALLERY) {
            _selectedIds.value = state.visibleItems.map { it.id }.toSet()
        } else {
            val visible = state.visibleFileEntries
            val current = _selectedFmItems.value.toMutableMap()
            visible.forEach { current[it.path] = it }
            _selectedFmItems.value = current
        }
    }

    fun selectFilesOnlyInFileManager() {
        val state = uiState.value
        val fileEntries = state.visibleFileEntries.filter { !it.isDirectory }
        if (fileEntries.isEmpty()) {
            feedbackController.showInfoToast("No files found in this folder.")
            return
        }
        val current = _selectedFmItems.value.toMutableMap()
        fileEntries.forEach { current[it.path] = it }
        _selectedFmItems.value = current
    }

    fun clearSelection() {
        if (_browserMode.value == UploadBrowserMode.GALLERY) {
            _selectedIds.value = emptySet()
        } else {
            _selectedFmItems.value = emptyMap()
        }
    }

    fun refresh() {
        val mediaGranted = deviceStorageRepository.hasMediaPermissions()
        val allFiles = deviceStorageRepository.hasAllFilesAccess()
        _hasPermission.value = mediaGranted
        _hasAllFilesAccess.value = allFiles

        if (allFiles && !_currentFmPath.value.startsWith(rootAbsPath)) {
            val rel = _currentFmPath.value.trim('/')
            _currentFmPath.value = if (rel.isEmpty()) rootAbsPath else "$rootAbsPath/$rel"
        }

        val activeFilter = _filter.value
        if (activeFilter !in setOf(MediaBrowserFilter.ALL, MediaBrowserFilter.PHOTOS, MediaBrowserFilter.VIDEOS)) {
            loadCategoryIfNeeded(activeFilter, force = true)
        }

        if (!mediaGranted && !allFiles) {
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _mediaItems.value = queryPhotosAndVideos()
            _isLoading.value = false
        }
        loadFileManagerDirectory(_currentFmPath.value)
    }

    private fun loadCategoryIfNeeded(filter: MediaBrowserFilter, force: Boolean = false) {
        if (!force && _categoryItemsMap.value.containsKey(filter)) return
        viewModelScope.launch {
            _loadingCategoryFilter.value = filter
            val loaded = withContext(Dispatchers.IO) {
                when (filter) {
                    MediaBrowserFilter.AUDIOS -> {
                        deviceStorageRepository.queryMediaFiles(FileCategory.AUDIO)
                            .mapIndexed { idx, item -> item.toCategoryItem(id = -(1_000_000L + idx)) }
                    }
                    MediaBrowserFilter.APPS -> {
                        val apkFiles = deviceStorageRepository.queryFilesByExtensions(setOf("apk", "xapk", "apks"))
                            .mapIndexed { idx, item -> item.toCategoryItem(id = -(2_000_000L + idx), fallbackBucket = "APK Files") }
                        val installedApps = deviceStorageRepository.listInstalledApps()
                            .filter { !it.isSystemApp && it.apkSizeBytes > 0L }
                            .mapIndexed { idx, app ->
                                val itemId = -(2_500_000L + idx)
                                _installedAppsByItemId[itemId] = app
                                DeviceGalleryMediaItem(
                                    id = itemId,
                                    contentUri = Uri.fromFile(File(app.apkSourcePath)),
                                    path = app.apkSourcePath,
                                    displayName = "${app.appName}_v${app.versionName}.apk",
                                    mimeType = "application/vnd.android.package-archive",
                                    sizeBytes = app.apkSizeBytes,
                                    modifiedMillis = File(app.apkSourcePath).lastModified(),
                                    bucketName = "Installed Apps",
                                    durationMs = 0L,
                                    isVideo = false
                                )
                            }
                        apkFiles + installedApps
                    }
                    MediaBrowserFilter.DOCUMENTS -> {
                        deviceStorageRepository.queryFilesByExtensions(
                            setOf("pdf", "doc", "docx", "txt", "rtf", "odt", "xls", "xlsx", "csv", "ppt", "pptx", "md", "json", "xml", "html", "epub")
                        ).mapIndexed { idx, item -> item.toCategoryItem(id = -(3_000_000L + idx)) }
                    }
                    MediaBrowserFilter.PDF -> {
                        deviceStorageRepository.queryFilesByExtensions(setOf("pdf"))
                            .mapIndexed { idx, item -> item.toCategoryItem(id = -(4_000_000L + idx)) }
                    }
                    MediaBrowserFilter.ARCHIVES -> {
                        deviceStorageRepository.queryFilesByExtensions(
                            setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso")
                        ).mapIndexed { idx, item -> item.toCategoryItem(id = -(5_000_000L + idx)) }
                    }
                    else -> emptyList()
                }
            }
            _categoryItemsMap.value = _categoryItemsMap.value + (filter to loaded)
            if (_loadingCategoryFilter.value == filter) {
                _loadingCategoryFilter.value = null
            }
        }
    }

    private fun DeviceFileItem.toCategoryItem(
        id: Long,
        fallbackBucket: String = "Device"
    ): DeviceGalleryMediaItem {
        val parentName = File(path).parentFile?.name?.takeIf { it.isNotBlank() } ?: fallbackBucket
        val resolvedUri = contentUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
            ?: Uri.fromFile(File(path))
        return DeviceGalleryMediaItem(
            id = id,
            contentUri = resolvedUri,
            path = path,
            displayName = name,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            modifiedMillis = lastModified,
            bucketName = parentName,
            durationMs = 0L,
            isVideo = false
        )
    }

    private fun loadFileManagerDirectory(pathOrRel: String) {
        val allFiles = deviceStorageRepository.hasAllFilesAccess()
        _hasAllFilesAccess.value = allFiles
        val normalized = if (allFiles) {
            if (pathOrRel.isBlank() || !pathOrRel.startsWith(rootAbsPath)) {
                val rel = pathOrRel.trim('/')
                if (rel.isEmpty()) rootAbsPath else "$rootAbsPath/$rel"
            } else {
                pathOrRel
            }
        } else {
            toRelativeFmPath(pathOrRel)
        }
        _currentFmPath.value = normalized

        viewModelScope.launch {
            _isFileManagerLoading.value = true
            val entries = if (allFiles) {
                val dir = File(normalized)
                if (dir.exists() && dir.canRead()) {
                    deviceStorageRepository.listDirectory(dir, showHidden = false)
                } else {
                    deviceStorageRepository.queryVirtualDirectory(toRelativeFmPath(normalized), showHidden = false)
                }
            } else {
                deviceStorageRepository.queryVirtualDirectory(normalized, showHidden = false)
            }
            _fileManagerEntries.value = entries
            _isFileManagerLoading.value = false
        }
    }

    fun uploadSelected(onEnqueued: () -> Unit) {
        val folderId = _targetFolderId.value
        val skipDupes = true
        if (_browserMode.value == UploadBrowserMode.GALLERY) {
            val pool = _mediaItems.value + _categoryItemsMap.value.values.flatten()
            val selected = pool.filter { it.id in _selectedIds.value }.distinctBy { it.id }
            if (selected.isEmpty()) return
            viewModelScope.launch {
                val showModal = selected.size >= 4
                if (showModal) {
                    feedbackController.showOperationProgress(
                        title = "Preparing Uploads",
                        subject = "Checking direct files",
                        processedItems = 0,
                        totalItems = selected.size,
                        currentItemName = "Preparing ${selected.size} file(s)…"
                    )
                } else {
                    feedbackController.showUploadingToast("Preparing ${selected.size} file(s)…", 0)
                }
                var totalQueued = 0
                var lastError: Throwable? = null
                try {
                    val contentUris = mutableListOf<Uri>()
                    val localFiles = mutableListOf<File>()
                    val uploadedSigs = uiState.value.uploadedSignatures

                    for (item in selected) {
                        val installedApp = _installedAppsByItemId[item.id]
                        if (installedApp != null) {
                            val isDup = Pair(item.displayName.lowercase(Locale.ROOT), item.sizeBytes) in uploadedSigs
                            if (!isDup) {
                                deviceStorageRepository.prepareApkForSharing(installedApp)
                                    .onSuccess { stagedApk ->
                                        transferRepository.enqueueUploadLocalFile(stagedApk, folderId)
                                            .onSuccess { totalQueued++ }
                                            .onFailure { err ->
                                                if (err !is com.hmashik.nexacloud.data.repository.DuplicateFileInFolderException) {
                                                    lastError = err
                                                }
                                            }
                                    }
                                    .onFailure { lastError = it }
                            }
                        } else {
                            val directFile = item.path.takeIf { it.isNotBlank() }?.let { File(it) }
                                ?.takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
                            if (directFile != null) {
                                localFiles += directFile
                            } else if (item.contentUri.scheme == "content") {
                                contentUris += item.contentUri
                            }
                        }
                    }

                    if (contentUris.isNotEmpty()) {
                        if (showModal) {
                            feedbackController.showOperationProgress(
                                title = "Preparing Uploads",
                                subject = "Checking media",
                                processedItems = totalQueued.coerceAtMost(selected.size),
                                totalItems = selected.size,
                                currentItemName = "Preparing ${contentUris.size} item(s)…"
                            )
                        }
                        transferRepository.enqueueUploads(
                            uris = contentUris,
                            folderId = folderId,
                            skipDuplicatesAgainstCloud = skipDupes
                        ).onSuccess { tasks -> totalQueued += tasks.size }
                            .onFailure { lastError = it }
                    }

                    if (localFiles.isNotEmpty()) {
                        if (showModal) {
                            feedbackController.showOperationProgress(
                                title = "Preparing Uploads",
                                subject = "Checking direct files",
                                processedItems = totalQueued.coerceAtMost(selected.size),
                                totalItems = selected.size,
                                currentItemName = "Preparing ${localFiles.size} file(s)…"
                            )
                        }
                        transferRepository.enqueueLocalEntriesUpload(
                            entries = localFiles,
                            targetParentFolderId = folderId,
                            skipDuplicatesAgainstCloud = skipDupes
                        ).onSuccess { count -> totalQueued += count }
                            .onFailure { lastError = it }
                    }
                } finally {
                    if (showModal) feedbackController.dismissOperationProgress()
                }

                _selectedIds.value = emptySet()
                val skippedCount = (selected.size - totalQueued).coerceAtLeast(0)
                if (totalQueued > 0) {
                    val msg = if (skippedCount > 0) {
                        "Uploading $totalQueued file(s) ($skippedCount duplicate(s) in folder skipped)"
                    } else {
                        "Uploading $totalQueued file(s) to Telegram Cloud"
                    }
                    feedbackController.showSuccessToast(msg)
                    onEnqueued()
                } else if (lastError != null) {
                    feedbackController.showErrorToast(lastError?.localizedMessage ?: "Failed to queue uploads.")
                } else {
                    feedbackController.showInfoToast("Skipped: selected file(s) already exist in this folder.")
                }
            }
        } else {
            val selectedEntries = _selectedFmItems.value.values.toList()
            if (selectedEntries.isEmpty()) return
            viewModelScope.launch {
                val hasFolders = selectedEntries.any { it.isDirectory }
                val showModal = hasFolders || selectedEntries.size >= 4
                if (showModal) {
                    feedbackController.showOperationProgress(
                        title = "Preparing File Manager Uploads",
                        subject = "${selectedEntries.size} selection(s)",
                        processedItems = 0,
                        totalItems = selectedEntries.size.coerceAtLeast(1),
                        currentItemName = selectedEntries.firstOrNull()?.name ?: "Scanning files…"
                    )
                } else {
                    feedbackController.showUploadingToast("Preparing ${selectedEntries.size} selected item(s)…", 0)
                }
                var totalQueued = 0
                var lastError: Throwable? = null
                try {
                    val directFsEntries = mutableListOf<File>()
                    val virtualDirs = mutableListOf<DeviceFileItem>()
                    val virtualFileUris = mutableListOf<Uri>()

                    for (entry in selectedEntries) {
                        val file = File(entry.path)
                        val canReadReal = file.exists() && file.canRead() &&
                            ((entry.isDirectory && file.isDirectory && file.listFiles() != null) ||
                                (!entry.isDirectory && file.isFile && file.length() > 0L))
                        when {
                            canReadReal -> directFsEntries += file
                            entry.isDirectory -> virtualDirs += entry
                            else -> {
                                val uriStr = entry.contentUri?.takeIf { it.isNotBlank() } ?: entry.path
                                runCatching { Uri.parse(uriStr) }.getOrNull()?.let { virtualFileUris += it }
                            }
                        }
                    }

                    if (directFsEntries.isNotEmpty()) {
                        if (showModal) {
                            feedbackController.showOperationProgress(
                                title = "Preparing File Manager Uploads",
                                subject = "Scanning folders & files",
                                processedItems = 0,
                                totalItems = selectedEntries.size.coerceAtLeast(1),
                                currentItemName = directFsEntries.first().name
                            )
                        }
                        transferRepository.enqueueLocalEntriesUpload(
                            entries = directFsEntries,
                            targetParentFolderId = folderId,
                            skipDuplicatesAgainstCloud = skipDupes
                        ).onSuccess { count -> totalQueued += count }
                            .onFailure { err -> lastError = err }
                    }

                    if (virtualFileUris.isNotEmpty()) {
                        transferRepository.enqueueUploads(
                            uris = virtualFileUris,
                            folderId = folderId,
                            skipDuplicatesAgainstCloud = skipDupes
                        ).onSuccess { tasks -> totalQueued += tasks.size }
                            .onFailure { err -> lastError = err }
                    }

                    virtualDirs.forEachIndexed { idx, dirItem ->
                        if (showModal) {
                            feedbackController.showOperationProgress(
                                title = "Preparing Folder Uploads",
                                subject = dirItem.name,
                                processedItems = idx,
                                totalItems = virtualDirs.size.coerceAtLeast(1),
                                currentItemName = "Scanning ${dirItem.name}…"
                            )
                        }
                        val rel = toRelativeFmPath(dirItem.path)
                        val virtualEntries = deviceStorageRepository.queryVirtualFolderFilesRecursive(rel)
                        if (virtualEntries.isNotEmpty()) {
                            transferRepository.enqueueVirtualFolderEntries(
                                rootFolderName = dirItem.name,
                                entries = virtualEntries.mapNotNull { (subRel, item) ->
                                    val uri = item.contentUri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                    subRel to Uri.parse(uri)
                                },
                                targetParentFolderId = folderId,
                                skipDuplicatesAgainstCloud = skipDupes
                            ).onSuccess { count -> totalQueued += count }
                                .onFailure { err -> lastError = err }
                        }
                    }
                } finally {
                    if (showModal) feedbackController.dismissOperationProgress()
                }

                _selectedFmItems.value = emptyMap()
                if (totalQueued > 0) {
                    feedbackController.showSuccessToast("Uploading $totalQueued file(s) to Telegram Cloud")
                    onEnqueued()
                } else if (lastError != null) {
                    feedbackController.showErrorToast(lastError?.localizedMessage ?: "Failed to queue uploads.")
                } else {
                    feedbackController.showInfoToast("No non-duplicate files found to upload in this folder.")
                }
            }
        }
    }

    private fun toRelativeFmPath(pathOrRel: String): String {
        val trimmed = pathOrRel.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed == rootAbsPath -> ""
            trimmed.startsWith("$rootAbsPath/") -> trimmed.removePrefix("$rootAbsPath/").trim('/')
            else -> trimmed.trim('/')
        }
    }

    private fun buildBreadcrumbs(relPath: String): List<Pair<String, String>> {
        val list = mutableListOf("Storage" to "")
        if (relPath.isBlank()) return list
        val acc = StringBuilder()
        for (segment in relPath.split('/').filter { it.isNotBlank() }) {
            if (acc.isNotEmpty()) acc.append('/')
            acc.append(segment)
            list += segment to acc.toString()
        }
        return list
    }

    private suspend fun queryPhotosAndVideos(): List<DeviceGalleryMediaItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<DeviceGalleryMediaItem>()
        val imgProjection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                imgProjection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val bucketIdx = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "photo_$id.jpg"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue
                    val modified = (if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L) * 1000L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: "image/*"
                    val bucket = (if (bucketIdx >= 0) cursor.getString(bucketIdx) else null) ?: "Gallery"
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    out += DeviceGalleryMediaItem(
                        id = id,
                        contentUri = uri,
                        path = path,
                        displayName = name,
                        mimeType = mime,
                        sizeBytes = size,
                        modifiedMillis = modified,
                        bucketName = bucket,
                        durationMs = 0L,
                        isVideo = false
                    )
                }
            }
        }

        val vidProjection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                vidProjection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val bucketIdx = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "video_$id.mp4"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue
                    val modified = (if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L) * 1000L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: "video/*"
                    val bucket = (if (bucketIdx >= 0) cursor.getString(bucketIdx) else null) ?: "Videos"
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    out += DeviceGalleryMediaItem(
                        id = -id - 1L,
                        contentUri = uri,
                        path = path,
                        displayName = name,
                        mimeType = mime,
                        sizeBytes = size,
                        modifiedMillis = modified,
                        bucketName = bucket,
                        durationMs = duration,
                        isVideo = true
                    )
                }
            }
        }

        out.sortedByDescending { it.modifiedMillis }
    }

    private data class FileManagerTuple(
        val hasAllFilesAccess: Boolean,
        val isLoading: Boolean,
        val entries: List<DeviceFileItem>,
        val currentPath: String,
        val selectedItems: Map<String, DeviceFileItem>
    )

    private data class FilterControlTuple(
        val mode: UploadBrowserMode,
        val filter: MediaBrowserFilter,
        val bucket: String,
        val hideUploaded: Boolean,
        val selectedIds: Set<Long>,
        val targetFolderId: String
    )
}
