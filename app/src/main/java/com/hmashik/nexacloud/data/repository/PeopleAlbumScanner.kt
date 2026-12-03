package com.hmashik.nexacloud.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PeopleAlbumCluster(
    val id: String,
    val label: String,
    val matchingPaths: Set<String>,
    val previewThumbnail: Bitmap? = null
)

@Singleton
class PeopleAlbumScanner @Inject constructor() {

    private var cachedSignature: Int = 0
    private var cachedClusters: List<PeopleAlbumCluster> = emptyList()

    suspend fun scanOnDevice(
        context: Context,
        mediaItems: List<DeviceFileItem>,
        maxImagesToScan: Int = 80
    ): List<PeopleAlbumCluster> = withContext(Dispatchers.IO) {
        val images = mediaItems
            .filter { !it.isDirectory && it.category == FileCategory.IMAGES }
            .take(maxImagesToScan)
        if (images.isEmpty()) return@withContext emptyList()

        val sig = images.map { it.path to it.lastModified }.hashCode()
        if (sig == cachedSignature && cachedClusters.isNotEmpty()) {
            return@withContext cachedClusters
        }

        val allPeoplePaths = linkedSetOf<String>()
        val portraitPaths = linkedSetOf<String>()
        val groupPaths = linkedSetOf<String>()
        var allPeopleThumb: Bitmap? = null
        var portraitThumb: Bitmap? = null
        var groupThumb: Bitmap? = null

        images.forEach { item ->
            val rgb565 = decodeDownsampledRgb565(context, item) ?: return@forEach
            runCatching {
                val evenWidth = rgb565.width and 1.inv()
                if (evenWidth < 32 || rgb565.height < 32) {
                    rgb565.recycle()
                    return@runCatching
                }
                val detectBmp = if (evenWidth != rgb565.width) {
                    Bitmap.createBitmap(rgb565, 0, 0, evenWidth, rgb565.height).also { rgb565.recycle() }
                } else {
                    rgb565
                }
                val faces = arrayOfNulls<FaceDetector.Face>(4)
                val count = FaceDetector(detectBmp.width, detectBmp.height, 4).findFaces(detectBmp, faces)
                val validFaces = faces.take(count).filterNotNull().filter { it.confidence() >= 0.45f }
                if (validFaces.isNotEmpty()) {
                    allPeoplePaths += item.path
                    if (allPeopleThumb == null) {
                        allPeopleThumb = cropFaceThumbnail(detectBmp, validFaces.first())
                    }
                    if (validFaces.size == 1) {
                        portraitPaths += item.path
                        if (portraitThumb == null) {
                            portraitThumb = cropFaceThumbnail(detectBmp, validFaces.first())
                        }
                    } else {
                        groupPaths += item.path
                        if (groupThumb == null) {
                            groupThumb = cropFaceThumbnail(detectBmp, validFaces.first())
                        }
                    }
                }
                detectBmp.recycle()
            }
        }

        val clusters = buildList {
            if (allPeoplePaths.isNotEmpty()) {
                add(
                    PeopleAlbumCluster(
                        id = "people_all",
                        label = "All People (${allPeoplePaths.size})",
                        matchingPaths = allPeoplePaths,
                        previewThumbnail = allPeopleThumb
                    )
                )
            }
            if (portraitPaths.isNotEmpty()) {
                add(
                    PeopleAlbumCluster(
                        id = "people_portraits",
                        label = "Portraits (${portraitPaths.size})",
                        matchingPaths = portraitPaths,
                        previewThumbnail = portraitThumb
                    )
                )
            }
            if (groupPaths.isNotEmpty()) {
                add(
                    PeopleAlbumCluster(
                        id = "people_groups",
                        label = "Groups (${groupPaths.size})",
                        matchingPaths = groupPaths,
                        previewThumbnail = groupThumb
                    )
                )
            }
        }
        cachedSignature = sig
        cachedClusters = clusters
        clusters
    }

    fun clearCache() {
        cachedSignature = 0
        cachedClusters = emptyList()
    }

    private fun decodeDownsampledRgb565(context: Context, item: DeviceFileItem): Bitmap? {
        val file = File(item.path).takeIf { it.exists() && it.canRead() }
        val uri = item.contentUri?.takeIf { it.startsWith("content://") }?.let { Uri.parse(it) }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            if (file != null) {
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            } else if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
            }
        }
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        if (maxDim <= 0) return null
        var sample = 1
        while (maxDim / sample > 360) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching {
            val decoded = if (file != null) {
                BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            } else if (uri != null) {
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
            } else null
            if (decoded != null && decoded.config != Bitmap.Config.RGB_565) {
                decoded.copy(Bitmap.Config.RGB_565, false).also { decoded.recycle() }
            } else {
                decoded
            }
        }.getOrNull()
    }

    private fun cropFaceThumbnail(bitmap: Bitmap, face: FaceDetector.Face): Bitmap? {
        return runCatching {
            val mid = PointF()
            face.getMidPoint(mid)
            val radius = (face.eyesDistance() * 2.0f).coerceAtLeast(32f)
            val left = (mid.x - radius).toInt().coerceIn(0, (bitmap.width - 2).coerceAtLeast(0))
            val top = (mid.y - radius).toInt().coerceIn(0, (bitmap.height - 2).coerceAtLeast(0))
            val right = (mid.x + radius).toInt().coerceIn(left + 1, bitmap.width)
            val bottom = (mid.y + radius).toInt().coerceIn(top + 1, bitmap.height)
            Bitmap.createBitmap(bitmap, left, top, (right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))
        }.getOrNull()
    }
}
