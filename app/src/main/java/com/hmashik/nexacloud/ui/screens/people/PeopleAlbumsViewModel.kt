package com.hmashik.nexacloud.ui.screens.people

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PersonAlbum
import com.hmashik.nexacloud.data.local.PersonAlbumDao
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.PeopleAlbumScanner
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PeopleAlbumsUiState(
    val albums: List<PersonAlbum> = emptyList(),
    val hiddenCount: Int = 0,
    val peopleAlbumsEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val scanProgress: Pair<Int, Int>? = null
)

@HiltViewModel
class PeopleAlbumsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val personAlbumDao: PersonAlbumDao,
    private val peopleAlbumScanner: PeopleAlbumScanner,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val isScanningFlow = MutableStateFlow(false)
    private val scanProgressFlow = MutableStateFlow<Pair<Int, Int>?>(null)
    private val hiddenCountFlow = MutableStateFlow(0)

    init {
        refreshHiddenCount()
    }

    val uiState: StateFlow<PeopleAlbumsUiState> = combine(
        personAlbumDao.observeAllPersonAlbums(),
        hiddenCountFlow,
        preferencesDataStore.preferencesFlow,
        isScanningFlow,
        scanProgressFlow
    ) { entities, hiddenCount, prefs: UserPreferences, scanning, progress ->
        PeopleAlbumsUiState(
            albums = entities.map { it.toDomain() },
            hiddenCount = hiddenCount,
            peopleAlbumsEnabled = prefs.peopleAlbumsEnabled,
            isScanning = scanning,
            scanProgress = progress
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeopleAlbumsUiState())

    private fun refreshHiddenCount() {
        viewModelScope.launch {
            hiddenCountFlow.value = personAlbumDao.getAllAlbumsOnce().count { it.isHidden }
        }
    }

    fun rescanFaceAlbums() {
        if (isScanningFlow.value) return
        viewModelScope.launch {
            isScanningFlow.value = true
            scanProgressFlow.value = 0 to 0
            preferencesDataStore.setPeopleAlbumsEnabled(true)
            runCatching {
                val images = deviceStorageRepository.queryMediaFiles(FileCategory.IMAGES)
                if (images.isEmpty()) {
                    0
                } else {
                    val result = peopleAlbumScanner.scanAndPersistPersonAlbums(
                        context = context,
                        mediaItems = images,
                        personAlbumDao = personAlbumDao,
                        maxImagesToScan = 180,
                        onProgress = { scanned, total ->
                            scanProgressFlow.value = scanned to total
                        }
                    )
                    result.count { !it.isHidden }
                }
            }.onSuccess { count ->
                refreshHiddenCount()
                if (count > 0) {
                    feedbackController.showSuccessToast("Grouped faces into $count on-device album(s)")
                } else {
                    feedbackController.showInfoToast("No recognizable faces found in recent device photos.")
                }
            }.onFailure { err ->
                feedbackController.showErrorToast(err.localizedMessage ?: "Local face scan failed.")
            }
            isScanningFlow.value = false
            scanProgressFlow.value = null
        }
    }

    fun renamePersonAlbum(albumId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            personAlbumDao.renameAlbum(albumId, clean)
            feedbackController.showSuccessToast("Renamed to \"$clean\"")
        }
    }

    fun mergePersonAlbums(sourceId: String, targetId: String) {
        if (sourceId == targetId) return
        viewModelScope.launch {
            val source = personAlbumDao.getAlbumById(sourceId)?.toDomain() ?: return@launch
            val target = personAlbumDao.getAlbumById(targetId)?.toDomain() ?: return@launch
            val mergedPaths = (target.matchingPaths + source.matchingPaths).distinct()
            val updatedCover = target.coverImageUri?.takeIf { it.isNotBlank() } ?: source.coverImageUri
            val updated = target.copy(
                coverImageUri = updatedCover,
                matchingPaths = mergedPaths,
                photoCount = mergedPaths.size,
                updatedAt = System.currentTimeMillis()
            )
            personAlbumDao.upsert(updated.toEntity())
            personAlbumDao.deleteById(sourceId)
            refreshHiddenCount()
            feedbackController.showSuccessToast("Merged \"${source.displayName}\" into \"${target.displayName}\"")
        }
    }

    fun chooseCoverPhoto(albumId: String, photoPathOrUri: String) {
        viewModelScope.launch {
            val savedPath = peopleAlbumScanner.saveCustomCoverFromPhoto(context, albumId, photoPathOrUri)
            val finalCover = savedPath ?: photoPathOrUri
            personAlbumDao.updateCover(albumId, finalCover)
            feedbackController.showSuccessToast("Updated person album cover")
        }
    }

    fun removePhotoFromPerson(albumId: String, photoPath: String) {
        viewModelScope.launch {
            val album = personAlbumDao.getAlbumById(albumId)?.toDomain() ?: return@launch
            val remaining = album.matchingPaths.filterNot { it == photoPath }
            if (remaining.isEmpty()) {
                personAlbumDao.deleteById(albumId)
                feedbackController.showInfoToast("Removed last photo and deleted empty album")
            } else {
                val updated = album.copy(
                    matchingPaths = remaining,
                    photoCount = remaining.size,
                    updatedAt = System.currentTimeMillis()
                )
                personAlbumDao.upsert(updated.toEntity())
                feedbackController.showInfoToast("Removed photo from \"${album.displayName}\"")
            }
        }
    }

    fun hidePersonAlbum(albumId: String) {
        viewModelScope.launch {
            personAlbumDao.hideAlbum(albumId)
            refreshHiddenCount()
            feedbackController.showInfoToast("Person hidden from People Albums")
        }
    }

    fun unhideAllAlbums() {
        viewModelScope.launch {
            val hidden = personAlbumDao.getAllAlbumsOnce().filter { it.isHidden }
            if (hidden.isEmpty()) {
                feedbackController.showInfoToast("No hidden people to restore")
                return@launch
            }
            val now = System.currentTimeMillis()
            personAlbumDao.upsertAll(hidden.map { it.copy(isHidden = false, updatedAt = now) })
            refreshHiddenCount()
            feedbackController.showSuccessToast("Restored ${hidden.size} hidden person album(s)")
        }
    }

    fun disableAndDeleteAllFaceData() {
        viewModelScope.launch {
            preferencesDataStore.setPeopleAlbumsEnabled(false)
            peopleAlbumScanner.clearAllLocalThumbnails(context)
            personAlbumDao.clearAll()
            refreshHiddenCount()
            feedbackController.showDeleteToast("Disabled People Albums and deleted all local face data")
        }
    }
}
