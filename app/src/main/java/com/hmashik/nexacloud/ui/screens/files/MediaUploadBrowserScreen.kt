package com.hmashik.nexacloud.ui.screens.files

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.MoveDestinationDialog
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.utils.FileUtils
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
import java.util.Calendar
import javax.inject.Inject

enum class MediaBrowserFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    ALBUMS("Albums")
}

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
    val hasPermission: Boolean = false,
    val isLoading: Boolean = true,
    val items: List<DeviceGalleryMediaItem> = emptyList(),
    val uploadedSignatures: Set<Pair<String, Long>> = emptySet(),
    val filter: MediaBrowserFilter = MediaBrowserFilter.ALL,
    val selectedBucket: String = "All",
    val hideUploaded: Boolean = false,
    val viewMode: ViewMode = ViewMode.GRID,
    val selectedIds: Set<Long> = emptySet(),
    val targetFolderId: String = CloudFile.ROOT_FOLDER_ID,
    val folders: List<CloudFolder> = emptyList()
) {
    val buckets: List<String>
        get() {
            val priority = listOf("Camera", "Screenshots", "Downloads")
            val discovered = items.map { it.bucketName }.filter { it.isNotBlank() }.distinct()
            val ordered = priority.filter { p -> discovered.any { it.equals(p, ignoreCase = true) } } +
                discovered.filter { d -> priority.none { it.equals(d, ignoreCase = true) } }.sorted()
            return listOf("All") + ordered
        }

    val visibleItems: List<DeviceGalleryMediaItem>
        get() = items.filter { item ->
            val matchesFilter = when (filter) {
                MediaBrowserFilter.ALL -> true
                MediaBrowserFilter.PHOTOS -> !item.isVideo
                MediaBrowserFilter.VIDEOS -> item.isVideo
                MediaBrowserFilter.ALBUMS -> true
            }
            val matchesBucket = selectedBucket == "All" || item.bucketName.equals(selectedBucket, ignoreCase = true)
            val isUploaded = Pair(item.displayName.lowercase(), item.sizeBytes) in uploadedSignatures
            val matchesHideUploaded = !hideUploaded || !isUploaded
            matchesFilter && matchesBucket && matchesHideUploaded
        }

    fun isItemUploaded(item: DeviceGalleryMediaItem): Boolean =
        Pair(item.displayName.lowercase(), item.sizeBytes) in uploadedSignatures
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

    private val _hasPermission = MutableStateFlow(deviceStorageRepository.hasMediaPermissions())
    private val _isLoading = MutableStateFlow(true)
    private val _mediaItems = MutableStateFlow<List<DeviceGalleryMediaItem>>(emptyList())
    private val _filter = MutableStateFlow(MediaBrowserFilter.ALL)
    private val _selectedBucket = MutableStateFlow("All")
    private val _hideUploaded = MutableStateFlow(false)
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _targetFolderId = MutableStateFlow(CloudFile.ROOT_FOLDER_ID)

    private val uploadedSignaturesFlow = combine(
        fileRepository.observeActiveVisibleFiles(),
        fileRepository.observeHiddenFiles()
    ) { visible, hidden ->
        (visible + hidden)
            .map { Pair(it.displayName.lowercase(), it.sizeBytes) }
            .toSet()
    }

    private val filterControlFlow = combine(
        _filter,
        _selectedBucket,
        _hideUploaded,
        _selectedIds,
        _targetFolderId
    ) { filter, bucket, hideUp, selIds, targetId ->
        FilterControlTuple(filter, bucket, hideUp, selIds, targetId)
    }

    val uiState: StateFlow<MediaUploadBrowserUiState> = combine(
        _hasPermission,
        _isLoading,
        _mediaItems,
        uploadedSignaturesFlow,
        preferencesDataStore.preferencesFlow,
        fileRepository.observeAllFolders(),
        filterControlFlow
    ) { arr ->
        val hasPerm = arr[0] as Boolean
        val loading = arr[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val items = arr[2] as List<DeviceGalleryMediaItem>
        @Suppress("UNCHECKED_CAST")
        val signatures = arr[3] as Set<Pair<String, Long>>
        val prefs = arr[4] as com.hmashik.nexacloud.domain.model.UserPreferences
        @Suppress("UNCHECKED_CAST")
        val folders = arr[5] as List<CloudFolder>
        val ctrl = arr[6] as FilterControlTuple

        MediaUploadBrowserUiState(
            hasPermission = hasPerm,
            isLoading = loading,
            items = items,
            uploadedSignatures = signatures,
            filter = ctrl.filter,
            selectedBucket = ctrl.bucket,
            hideUploaded = ctrl.hideUploaded,
            viewMode = prefs.defaultViewMode,
            selectedIds = ctrl.selectedIds,
            targetFolderId = ctrl.targetFolderId,
            folders = folders
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MediaUploadBrowserUiState())

    init {
        refresh()
    }

    fun setInitialTargetFolder(folderId: String) {
        if (folderId.isNotBlank()) _targetFolderId.value = folderId
    }

    fun setTargetFolder(folderId: String) {
        _targetFolderId.value = folderId
    }

    fun setFilter(filter: MediaBrowserFilter) {
        _filter.value = filter
    }

    fun setBucket(bucket: String) {
        _selectedBucket.value = bucket
    }

    fun toggleHideUploaded() {
        val next = !_hideUploaded.value
        _hideUploaded.value = next
        if (next) {
            val uploaded = uiState.value.uploadedSignatures
            val remaining = _selectedIds.value.filter { id ->
                val item = _mediaItems.value.firstOrNull { it.id == id }
                item == null || Pair(item.displayName.lowercase(), item.sizeBytes) !in uploaded
            }.toSet()
            _selectedIds.value = remaining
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

    fun selectAllVisible() {
        val visibleIds = uiState.value.visibleItems.map { it.id }.toSet()
        _selectedIds.value = if (_selectedIds.value.containsAll(visibleIds) && visibleIds.isNotEmpty()) {
            emptySet()
        } else {
            visibleIds
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun refresh() {
        val granted = deviceStorageRepository.hasMediaPermissions()
        _hasPermission.value = granted
        if (!granted) {
            _isLoading.value = false
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _mediaItems.value = queryPhotosAndVideos()
            _isLoading.value = false
        }
    }

    fun uploadSelected(onEnqueued: () -> Unit) {
        val selected = _mediaItems.value.filter { it.id in _selectedIds.value }
        if (selected.isEmpty()) return
        val folderId = _targetFolderId.value
        viewModelScope.launch {
            feedbackController.showUploadingToast("Preparing ${selected.size} media file(s)…", 0)
            val result = transferRepository.enqueueUploads(selected.map { it.contentUri }, folderId)
            result.onSuccess { tasks ->
                _selectedIds.value = emptySet()
                feedbackController.showSuccessToast("Uploading ${tasks.size} photo/video file(s) to Telegram Cloud")
                onEnqueued()
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Failed to queue media uploads.")
            }
        }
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
                while (cursor.moveToNext() && out.size < 1200) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "photo_$id.jpg"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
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
                while (cursor.moveToNext() && out.size < 2000) {
                    val id = cursor.getLong(idIdx)
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null) ?: "video_$id.mp4"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modified = (if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L) * 1000L
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: "video/*"
                    val bucket = (if (bucketIdx >= 0) cursor.getString(bucketIdx) else null) ?: "Videos"
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    // Offset video id slightly to avoid colliding with image row _IDs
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

    private data class FilterControlTuple(
        val filter: MediaBrowserFilter,
        val bucket: String,
        val hideUploaded: Boolean,
        val selectedIds: Set<Long>,
        val targetFolderId: String
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaUploadBrowserScreen(
    targetFolderId: String = CloudFile.ROOT_FOLDER_ID,
    onBack: () -> Unit,
    onUploadsQueued: () -> Unit = onBack,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit = { _, _, _ -> },
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: MediaUploadBrowserViewModel = hiltViewModel()
) {
    LaunchedEffect(targetFolderId) {
        viewModel.setInitialTargetFolder(targetFolderId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDestinationPicker by remember { mutableStateOf(false) }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refresh() }

    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val targetFolderName = remember(state.folders, state.targetFolderId) {
        if (state.targetFolderId == CloudFile.ROOT_FOLDER_ID) "Cloud Root"
        else state.folders.firstOrNull { it.id == state.targetFolderId }?.name ?: "Cloud Root"
    }

    val groupedByDate = remember(state.visibleItems) {
        groupMediaByDateLabel(state.visibleItems)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (state.selectedIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.selectedIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "To: $targetFolderName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { showDestinationPicker = true }
                            )
                        }
                        TextButton(onClick = { viewModel.clearSelection() }) {
                            Text("Clear")
                        }
                        Button(
                            onClick = { viewModel.uploadSelected(onEnqueued = onUploadsQueued) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("gallery_upload_selected_btn")
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload (${state.selectedIds.size})", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar matching Gallery layout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gallery", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${state.visibleItems.size} items • $targetFolderName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Hide Uploaded toggle pill
                Surface(
                    shape = CircleShape,
                    color = if (state.hideUploaded) NexaSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                    border = if (state.hideUploaded) BorderStroke(1.dp, NexaSuccess) else null,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.toggleHideUploaded() }
                        .testTag("hide_uploaded_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.hideUploaded) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Hide already uploaded media",
                            tint = if (state.hideUploaded) NexaSuccess else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (state.hideUploaded) "Hidden" else "Hide uploaded",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.hideUploaded) NexaSuccess else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                ViewModeSelectorButton(
                    currentMode = state.viewMode,
                    onSelectMode = { viewModel.setViewMode(it) },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            // Segmented Filter Pills (All | Photos | Videos | Albums) + Destination Picker + Select All
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaBrowserFilter.entries.forEach { filter ->
                    val selected = state.filter == filter
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { viewModel.setFilter(filter) }
                    ) {
                        Text(
                            text = filter.label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showDestinationPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(20.dp), tint = NexaTelegramBlue)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(targetFolderName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.selectAllVisible() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Select all", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Album / Folder chips
            if (state.buckets.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.buckets.forEach { bucket ->
                        val selected = state.selectedBucket.equals(bucket, ignoreCase = true)
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary) else null,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.setBucket(bucket) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (bucket != "All") {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = bucket,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                !state.hasPermission -> {
                    NexaEmptyState(
                        icon = Icons.Outlined.PermMedia,
                        title = "Allow Photos & Videos Access",
                        subtitle = "Grant media access so NexaCloud can list your device photos and videos chronologically for selective cloud backup.",
                        actionLabel = "Grant Access",
                        onAction = { mediaPermissionsLauncher.launch(permissionsToRequest) }
                    )
                }
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.visibleItems.isEmpty() -> {
                    NexaEmptyState(
                        icon = Icons.Outlined.CloudDone,
                        title = if (state.hideUploaded) "Everything Uploaded" else "No Media Found",
                        subtitle = if (state.hideUploaded) {
                            "All matching photos and videos are already backed up to your Telegram Cloud."
                        } else {
                            "No photos or videos matched the current filter."
                        }
                    )
                }
                else -> {
                    val columns = if (state.viewMode == ViewMode.GRID) 3 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        groupedByDate.forEach { (dateLabel, groupItems) ->
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_$dateLabel") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${groupItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(groupItems, key = { it.id }) { item ->
                                val isSelected = item.id in state.selectedIds
                                val isUploaded = state.isItemUploaded(item)
                                val openPreview = {
                                    val target = item.path.takeIf { it.isNotBlank() && java.io.File(it).exists() }
                                    if (target != null) {
                                        if (item.isVideo) {
                                            onOpenInAppFileViewer(target, item.displayName, item.mimeType, "")
                                        } else {
                                            onOpenImageViewer(target, item.displayName, "")
                                        }
                                    }
                                }
                                if (state.viewMode == ViewMode.GRID) {
                                    GalleryGridTile(
                                        item = item,
                                        isSelected = isSelected,
                                        isUploaded = isUploaded,
                                        onClick = { viewModel.toggleSelect(item.id) },
                                        onLongClick = openPreview
                                    )
                                } else {
                                    GalleryListTile(
                                        item = item,
                                        isSelected = isSelected,
                                        isUploaded = isUploaded,
                                        compact = state.viewMode == ViewMode.COMPACT,
                                        showDetails = state.viewMode == ViewMode.DETAILS,
                                        onClick = { viewModel.toggleSelect(item.id) },
                                        onLongClick = openPreview
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDestinationPicker) {
        MoveDestinationDialog(
            title = "Select destination cloud folder",
            folders = state.folders,
            onDismiss = { showDestinationPicker = false },
            onSelectFolder = { folderId ->
                showDestinationPicker = false
                viewModel.setTargetFolder(folderId)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryGridTile(
    item: DeviceGalleryMediaItem,
    isSelected: Boolean,
    isUploaded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (isSelected) Modifier.border(3.dp, NexaTelegramBlue, RoundedCornerShape(14.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("gallery_media_${item.id}")
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = item.contentUri),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    if (item.durationMs > 0L) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(formatMediaDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
        if (isUploaded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(NexaSuccess),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.CloudDone, contentDescription = "Already uploaded", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (isSelected) NexaTelegramBlue else Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryListTile(
    item: DeviceGalleryMediaItem,
    isSelected: Boolean,
    isUploaded: Boolean,
    compact: Boolean,
    showDetails: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, NexaTelegramBlue) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(if (compact) 36.dp else 52.dp).clip(RoundedCornerShape(10.dp))) {
                Image(
                    painter = rememberAsyncImagePainter(model = item.contentUri),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = if (showDetails) {
                    "${FileUtils.formatBytes(item.sizeBytes)} • ${item.bucketName} • ${FileUtils.formatDateTime(item.modifiedMillis)}"
                } else {
                    "${FileUtils.formatBytes(item.sizeBytes)} • ${item.bucketName}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isUploaded) {
                Icon(
                    imageVector = Icons.Outlined.CloudDone,
                    contentDescription = "Already uploaded",
                    tint = NexaSuccess,
                    modifier = Modifier.size(18.dp).padding(end = 4.dp)
                )
            }
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = NexaTelegramBlue)
            }
        }
    }
}

private fun groupMediaByDateLabel(items: List<DeviceGalleryMediaItem>): List<Pair<String, List<DeviceGalleryMediaItem>>> {
    val todayCal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = todayCal.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L

    return items.groupBy { item ->
        when {
            item.modifiedMillis >= todayStart -> "Today"
            item.modifiedMillis >= yesterdayStart -> "Yesterday"
            else -> FileUtils.formatMonthYear(item.modifiedMillis)
        }
    }.entries.map { it.key to it.value }
}

private fun formatMediaDuration(durationMs: Long): String {
    val sec = (durationMs / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "%d:%02d".format(m, s)
}
