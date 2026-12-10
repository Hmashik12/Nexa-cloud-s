package com.hmashik.nexacloud.ui.screens.viewer

import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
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

data class ImageMetadataInfo(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val sizeBytes: Long = 0L,
    val modifiedAtMs: Long = 0L,
    val mimeType: String = "",
    val cameraModel: String? = null,
    val dateTaken: String? = null,
    val exposureSummary: String? = null
)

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

    private val _imageMetadata = MutableStateFlow<ImageMetadataInfo?>(null)
    val imageMetadata: StateFlow<ImageMetadataInfo?> = _imageMetadata.asStateFlow()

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
                launch {
                    deviceStorageRepository.favoritePathsFlow.collect { favs ->
                        _isDeviceFavorite.value = filePath in favs
                    }
                }
            }
            _imageMetadata.value = withContext(Dispatchers.IO) {
                extractImageMetadata(filePath)
            }
        }
    }

    private fun extractImageMetadata(filePath: String): ImageMetadataInfo {
        val isContentUri = filePath.startsWith("content://")
        val uri = if (isContentUri) Uri.parse(filePath) else null
        val file = if (isContentUri) null else File(filePath)
        val sizeBytes = FileUtils.resolveLength(context, filePath)
        val modifiedAtMs = file?.takeIf { it.exists() }?.lastModified() ?: _cloudFile.value?.modifiedAt ?: 0L

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            } else if (file?.exists() == true) {
                BitmapFactory.decodeFile(file.absolutePath, bounds)
            }
        }

        val mimeType = _cloudFile.value?.mimeType?.takeIf { it.isNotBlank() }
            ?: bounds.outMimeType
            ?: FileUtils.resolveMimeType(context, uri ?: Uri.fromFile(file ?: File(filePath)), file?.name ?: "")

        var cameraModel: String? = null
        var dateTaken: String? = null
        var exposureSummary: String? = null
        runCatching {
            val exif = if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
            } else if (file?.exists() == true) {
                ExifInterface(file.absolutePath)
            } else {
                null
            }
            if (exif != null) {
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                cameraModel = listOf(make, model).filter { it.isNotBlank() }.distinct().joinToString(" ").ifBlank { null }
                dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.takeIf { it.isNotBlank() }
                val fNum = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.takeIf { it.isNotBlank() }?.let { "f/$it" }
                val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.takeIf { it.isNotBlank() }?.let { raw ->
                    val parts = raw.split('/')
                    if (parts.size == 2) {
                        val n = parts[0].toDoubleOrNull()
                        val d = parts[1].toDoubleOrNull()
                        if (n != null && d != null && d > 0.0) "${(n / d).toInt()}mm" else "${raw}mm"
                    } else "${raw}mm"
                }
                val exp = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                    if (sec > 0.0 && sec < 1.0) "1/${(1.0 / sec).toInt()}s" else "${sec}s"
                }
                exposureSummary = listOfNotNull(focal, fNum, exp).joinToString(" • ").ifBlank { null }
            }
        }

        return ImageMetadataInfo(
            widthPx = bounds.outWidth.coerceAtLeast(0),
            heightPx = bounds.outHeight.coerceAtLeast(0),
            sizeBytes = sizeBytes,
            modifiedAtMs = modifiedAtMs,
            mimeType = mimeType,
            cameraModel = cameraModel,
            dateTaken = dateTaken,
            exposureSummary = exposureSummary
        )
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
