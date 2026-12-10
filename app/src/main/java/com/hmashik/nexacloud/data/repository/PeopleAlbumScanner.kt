package com.hmashik.nexacloud.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import com.hmashik.nexacloud.data.local.PersonAlbum
import com.hmashik.nexacloud.data.local.PersonAlbumDao
import com.hmashik.nexacloud.data.local.toDomain
import com.hmashik.nexacloud.data.local.toEntity
import com.hmashik.nexacloud.domain.model.DeviceFileItem
import com.hmashik.nexacloud.domain.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

data class PeopleAlbumCluster(
    val id: String,
    val label: String,
    val matchingPaths: Set<String>,
    val previewThumbnail: Bitmap? = null
)

internal data class FaceDescriptor(
    val vector: FloatArray,
    val photoPath: String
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

    /**
     * Scans device images completely locally, groups detected faces into persistent PersonAlbumEntity
     * clusters stored in Room (never uploaded to Firebase or Telegram), preserves user renames/covers/hidden flags.
     */
    suspend fun scanAndPersistPersonAlbums(
        context: Context,
        mediaItems: List<DeviceFileItem>,
        personAlbumDao: PersonAlbumDao,
        maxImagesToScan: Int = 180,
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> }
    ): List<PersonAlbum> = withContext(Dispatchers.IO) {
        val images = mediaItems
            .filter { !it.isDirectory && it.category == FileCategory.IMAGES }
            .take(maxImagesToScan)
        val total = images.size
        if (total == 0) {
            onProgress(0, 0)
            return@withContext personAlbumDao.getAllAlbumsOnce().map { it.toDomain() }
        }

        val existingAlbums = personAlbumDao.getAllAlbumsOnce().map { it.toDomain() }
        val faceThumbsDir = File(context.filesDir, "face_thumbs").apply {
            mkdirs()
            File(this, ".nomedia").apply { if (!exists()) createNewFile() }
        }

        val descriptors = mutableListOf<FaceDescriptor>()
        val firstFaceThumbByPath = HashMap<String, File>()

        images.forEachIndexed { idx, item ->
            onProgress(idx + 1, total)
            val rgb565 = decodeDownsampledRgb565(context, item) ?: return@forEachIndexed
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
                val validFaces = faces.take(count).filterNotNull().filter { it.confidence() >= 0.48f }
                validFaces.forEachIndexed { faceIdx, face ->
                    val cropped = cropFaceThumbnail(detectBmp, face)
                    if (cropped != null) {
                        val vector = extractFaceFeatureVector(cropped)
                        val key = item.contentUri?.takeIf { !File(item.path).exists() } ?: item.path
                        descriptors += FaceDescriptor(vector = vector, photoPath = key)
                        if (faceIdx == 0 && key !in firstFaceThumbByPath) {
                            val hashName = key.hashCode().toUInt().toString(16)
                            val thumbFile = File(faceThumbsDir, "face_$hashName.jpg")
                            runCatching {
                                FileOutputStream(thumbFile).use { out ->
                                    cropped.compress(Bitmap.CompressFormat.JPEG, 82, out)
                                }
                                firstFaceThumbByPath[key] = thumbFile
                            }
                        }
                        cropped.recycle()
                    }
                }
                detectBmp.recycle()
            }
        }

        if (descriptors.isEmpty()) {
            return@withContext existingAlbums
        }

        val rawBuckets = clusterFaceDescriptors(descriptors, threshold = 0.84f)
        val now = System.currentTimeMillis()
        val updatedAlbums = mutableListOf<PersonAlbum>()
        val usedExistingIds = mutableSetOf<String>()

        rawBuckets.forEachIndexed { index, pathsSet ->
            val matchedExisting = existingAlbums.firstOrNull { album ->
                album.id !in usedExistingIds && album.matchingPaths.any { it in pathsSet }
            }
            if (matchedExisting != null) {
                usedExistingIds += matchedExisting.id
                val mergedPaths = (matchedExisting.matchingPaths + pathsSet).distinct()
                val existingCoverOk = matchedExisting.coverImageUri?.let {
                    it.startsWith("content://") || File(it).exists()
                } == true
                val cover = if (existingCoverOk) {
                    matchedExisting.coverImageUri
                } else {
                    mergedPaths.firstNotNullOfOrNull { firstFaceThumbByPath[it]?.absolutePath } ?: mergedPaths.firstOrNull()
                }
                updatedAlbums += matchedExisting.copy(
                    coverImageUri = cover,
                    matchingPaths = mergedPaths,
                    photoCount = mergedPaths.size,
                    updatedAt = now
                )
            } else {
                val id = "person_${UUID.randomUUID().toString().take(8)}"
                val distinctPaths = pathsSet.toList()
                val cover = distinctPaths.firstNotNullOfOrNull { firstFaceThumbByPath[it]?.absolutePath }
                    ?: distinctPaths.firstOrNull()
                updatedAlbums += PersonAlbum(
                    id = id,
                    displayName = "Person ${existingAlbums.size + index + 1}",
                    coverImageUri = cover,
                    matchingPaths = distinctPaths,
                    photoCount = distinctPaths.size,
                    isHidden = false,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }

        // Preserve any existing user albums that didn't overlap current subset
        existingAlbums.filter { it.id !in usedExistingIds }.forEach { untouched ->
            updatedAlbums += untouched
        }

        personAlbumDao.upsertAll(updatedAlbums.map { it.toEntity() })
        updatedAlbums
    }

    suspend fun saveCustomCoverFromPhoto(
        context: Context,
        albumId: String,
        photoPathOrUri: String
    ): String? = withContext(Dispatchers.IO) {
        val faceThumbsDir = File(context.filesDir, "face_thumbs").apply {
            mkdirs()
            File(this, ".nomedia").apply { if (!exists()) createNewFile() }
        }
        val item = DeviceFileItem(
            path = photoPathOrUri,
            name = "cover.jpg",
            sizeBytes = 0L,
            lastModified = 0L,
            mimeType = "image/jpeg",
            isDirectory = false,
            contentUri = photoPathOrUri.takeIf { it.startsWith("content://") }
        )
        val bmp = decodeDownsampledRgb565(context, item) ?: return@withContext null
        val outFile = File(faceThumbsDir, "cover_${albumId}.jpg")
        return@withContext runCatching {
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    fun clearAllLocalThumbnails(context: Context) {
        runCatching { File(context.filesDir, "face_thumbs").deleteRecursively() }
        clearCache()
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

    companion object {
        /**
         * Extracts a refined 8x8 grid normalized face luminance and color descriptor (192 floats).
         */
        internal fun extractFaceFeatureVector(faceBitmap: Bitmap): FloatArray {
            val scaled = Bitmap.createScaledBitmap(faceBitmap, 8, 8, true)
            val vec = FloatArray(192)
            var sumSq = 0f
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val px = scaled.getPixel(x, y)
                    val r = ((px shr 16) and 0xFF) / 255f
                    val g = ((px shr 8) and 0xFF) / 255f
                    val b = (px and 0xFF) / 255f
                    val luma = 0.299f * r + 0.587f * g + 0.114f * b
                    val idx = (y * 8 + x) * 3
                    vec[idx] = r * 0.7f + luma * 0.3f
                    vec[idx + 1] = g * 0.7f + luma * 0.3f
                    vec[idx + 2] = b * 0.7f + luma * 0.3f
                    sumSq += vec[idx] * vec[idx] + vec[idx + 1] * vec[idx + 1] + vec[idx + 2] * vec[idx + 2]
                }
            }
            if (scaled != faceBitmap) scaled.recycle()
            val norm = sqrt(sumSq).coerceAtLeast(1e-5f)
            for (i in vec.indices) vec[i] /= norm
            return vec
        }

        internal fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size || a.isEmpty()) return 0f
            var dot = 0f
            for (i in a.indices) dot += a[i] * b[i]
            return dot.coerceIn(-1f, 1f)
        }

        internal fun clusterFaceDescriptors(
            descriptors: List<FaceDescriptor>,
            threshold: Float = 0.72f
        ): List<Set<String>> {
            val centroids = mutableListOf<FloatArray>()
            val counts = mutableListOf<Int>()
            val buckets = mutableListOf<LinkedHashSet<String>>()

            descriptors.forEach { d ->
                var bestIdx = -1
                var bestSim = threshold
                centroids.forEachIndexed { idx, centroid ->
                    val sim = cosineSimilarity(d.vector, centroid)
                    if (sim >= bestSim) {
                        bestSim = sim
                        bestIdx = idx
                    }
                }
                if (bestIdx >= 0) {
                    buckets[bestIdx].add(d.photoPath)
                    val c = counts[bestIdx]
                    val nextCount = c + 1
                    val centroid = centroids[bestIdx]
                    var sq = 0f
                    for (i in centroid.indices) {
                        val avg = (centroid[i] * c + d.vector[i]) / nextCount
                        centroid[i] = avg
                        sq += avg * avg
                    }
                    val norm = sqrt(sq).coerceAtLeast(1e-5f)
                    for (i in centroid.indices) centroid[i] /= norm
                    counts[bestIdx] = nextCount
                } else {
                    centroids.add(d.vector.copyOf())
                    counts.add(1)
                    buckets.add(linkedSetOf(d.photoPath))
                }
            }
            return buckets.sortedByDescending { it.size }
        }
    }
}
