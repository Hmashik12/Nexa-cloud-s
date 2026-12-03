package com.hmashik.nexacloud.ui.screens.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.ImageEditSpec
import com.hmashik.nexacloud.utils.ImageEditUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ImageViewerViewModel @Inject constructor(
    @ApplicationContext private val context: android.content.Context,
    private val fileDao: FileDao,
    private val fileRepository: FileRepository,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val transferRepository: TransferRepository,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val _cloudFile = MutableStateFlow<CloudFile?>(null)
    val cloudFile: StateFlow<CloudFile?> = _cloudFile.asStateFlow()

    private val _isDeviceFavorite = MutableStateFlow(false)
    val isDeviceFavorite: StateFlow<Boolean> = _isDeviceFavorite.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun saveToNexaCloudFolder(filePath: String, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!FileUtils.isPathOrUriReadable(context, filePath)) {
                feedbackController.showErrorToast("Image file not available locally.")
                return@launch
            }
            val saved = FileUtils.savePathOrUriToNexaCloudMediaStore(
                context = context,
                pathOrUri = filePath,
                displayName = displayName,
                category = com.hmashik.nexacloud.domain.model.FileCategory.IMAGES
            )
            if (saved != null) {
                feedbackController.showSuccessToast("Saved to ${saved.relativeDisplayPath}")
            } else {
                feedbackController.showErrorToast("Failed to save to device folder.")
            }
        }
    }

    fun loadContext(filePath: String, cloudFileUuid: String) {
        viewModelScope.launch {
            if (cloudFileUuid.isNotBlank()) {
                _cloudFile.value = fileDao.getFileByUuid(cloudFileUuid)?.toDomain()
            } else {
                deviceStorageRepository.favoritePathsFlow.collect { favs ->
                    _isDeviceFavorite.value = filePath in favs
                }
            }
        }
    }

    fun toggleFavorite(filePath: String) {
        viewModelScope.launch {
            val cf = _cloudFile.value
            if (cf != null) {
                fileRepository.toggleFavorite(cf)
                _cloudFile.value = fileDao.getFileByUuid(cf.uuid)?.toDomain()
            } else {
                deviceStorageRepository.toggleDeviceFavorite(filePath)
            }
        }
    }

    fun saveEditedImage(
        sourcePath: String,
        spec: ImageEditSpec,
        uploadEditedCopyToCloud: Boolean,
        onSaved: (File) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            runCatching {
                val savedFile = withContext(Dispatchers.IO) {
                    ImageEditUtils.saveEditedBitmap(context, sourcePath, spec)
                }
                val cf = _cloudFile.value
                if (cf != null) {
                    val thumb = FileUtils.generateImageThumbnail(context, savedFile, cf.uuid)
                    val existing = fileDao.getFileByUuid(cf.uuid)
                    if (existing != null) {
                        fileDao.upsert(existing.copy(thumbnailPath = thumb ?: existing.thumbnailPath))
                        _cloudFile.value = fileDao.getFileByUuid(cf.uuid)?.toDomain()
                    }
                    if (uploadEditedCopyToCloud) {
                        val editedCopy = File(
                            savedFile.parentFile,
                            "${savedFile.nameWithoutExtension}_edited.${savedFile.extension.ifBlank { "jpg" }}"
                        )
                        FileUtils.copyFileStreaming(savedFile, editedCopy)
                        transferRepository.enqueueUploadLocalFile(editedCopy, cf.folderId)
                    }
                }
                savedFile
            }.onSuccess { saved ->
                _isSaving.value = false
                feedbackController.showSuccessToast(
                    if (uploadEditedCopyToCloud) "Saved offline & queued edited upload" else "Image changes saved offline"
                )
                onSaved(saved)
            }.onFailure { err ->
                _isSaving.value = false
                feedbackController.showErrorToast(err.localizedMessage ?: "Failed to save edited image.")
            }
        }
    }

    fun deleteImage(
        filePath: String,
        removeCloudMetadata: Boolean,
        onDeleted: () -> Unit
    ) {
        viewModelScope.launch {
            val cf = _cloudFile.value
            if (cf != null) {
                if (removeCloudMetadata) {
                    fileRepository.deleteLocalOfflineCopy(cf)
                    fileRepository.moveToRecycleBin(cf)
                    feedbackController.showSuccessToast("Removed offline copy & moved to Recycle Bin")
                } else {
                    fileRepository.deleteLocalOfflineCopy(cf)
                    feedbackController.showInfoToast("Removed offline downloaded copy")
                }
                onDeleted()
            } else if (filePath.startsWith("content://")) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.delete(android.net.Uri.parse(filePath), null, null) > 0
                    }
                }.onSuccess { deleted ->
                    if (deleted) {
                        feedbackController.showSuccessToast("Removed image from device")
                        onDeleted()
                    } else {
                        feedbackController.showErrorToast("Unable to delete MediaStore image without permission.")
                    }
                }.onFailure {
                    feedbackController.showErrorToast(it.localizedMessage ?: "Unable to delete file.")
                }
            } else if (filePath.startsWith("content://")) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.delete(android.net.Uri.parse(filePath), null, null) > 0
                    }
                }.onSuccess { deleted ->
                    if (deleted) {
                        feedbackController.showSuccessToast("Removed image from device")
                        onDeleted()
                    } else {
                        feedbackController.showErrorToast("Unable to delete MediaStore image without permission.")
                    }
                }.onFailure {
                    feedbackController.showErrorToast(it.localizedMessage ?: "Unable to delete file.")
                }
            } else {
                deviceStorageRepository.moveToRecycleBin(File(filePath))
                    .onSuccess {
                        feedbackController.showSuccessToast("Moved image to device Recycle Bin")
                        onDeleted()
                    }
                    .onFailure {
                        feedbackController.showErrorToast(it.localizedMessage ?: "Unable to delete file.")
                    }
            }
        }
    }
}
