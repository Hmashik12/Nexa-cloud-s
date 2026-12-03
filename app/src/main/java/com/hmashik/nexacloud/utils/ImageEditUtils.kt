package com.hmashik.nexacloud.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

enum class ImageFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    BW("B&W")
}

data class ImageEditSpec(
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val filter: ImageFilterPreset = ImageFilterPreset.ORIGINAL,
    val brightness: Float = 0f, // -100..100
    val contrast: Float = 1f    // 0.5..1.8
)

object ImageEditUtils {

    fun loadDisplayBitmap(context: Context, pathOrUri: String, maxDimension: Int = 2048): Bitmap? {
        if (pathOrUri.startsWith("content://")) {
            val uri = Uri.parse(pathOrUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null
            var sample = 1
            while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
                sample *= 2
            }
            return context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
        return loadDisplayBitmap(pathOrUri, maxDimension)
    }

    fun loadDisplayBitmap(filePath: String, maxDimension: Int = 2048): Bitmap? {
        val file = File(filePath)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
            sample *= 2
        }
        return BitmapFactory.decodeFile(
            filePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    fun applyEdits(source: Bitmap, spec: ImageEditSpec): Bitmap {
        val matrix = Matrix().apply {
            if (spec.flipHorizontal) {
                postScale(-1f, 1f)
            }
            if (spec.rotationDegrees % 360 != 0) {
                postRotate((spec.rotationDegrees % 360).toFloat())
            }
        }
        val transformed = if (spec.flipHorizontal || spec.rotationDegrees % 360 != 0) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val colorMatrix = buildColorMatrix(spec)
        if (colorMatrix == null) return transformed

        val output = Bitmap.createBitmap(
            transformed.width,
            transformed.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(transformed, 0f, 0f, paint)
        if (transformed != source) transformed.recycle()
        return output
    }

    fun buildColorMatrix(spec: ImageEditSpec): ColorMatrix? {
        val hasTone = spec.brightness != 0f || spec.contrast != 1f
        val hasPreset = spec.filter != ImageFilterPreset.ORIGINAL
        if (!hasTone && !hasPreset) return null

        val result = ColorMatrix()
        when (spec.filter) {
            ImageFilterPreset.ORIGINAL -> Unit
            ImageFilterPreset.BW -> result.setSaturation(0f)
            ImageFilterPreset.VIVID -> result.setSaturation(1.45f)
            ImageFilterPreset.WARM -> result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.12f, 0f, 0f, 0f, 8f,
                        0f, 1.03f, 0f, 0f, 2f,
                        0f, 0f, 0.90f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            ImageFilterPreset.COOL -> result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.92f, 0f, 0f, 0f, 0f,
                        0f, 1.02f, 0f, 0f, 2f,
                        0f, 0f, 1.14f, 0f, 8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        if (hasTone) {
            val c = spec.contrast
            val translate = (-0.5f * c + 0.5f) * 255f + spec.brightness
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, translate,
                        0f, c, 0f, 0f, translate,
                        0f, 0f, c, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        return result
    }

    fun saveEditedBitmap(
        context: Context,
        sourcePathOrUri: String,
        spec: ImageEditSpec,
        outputFile: File? = null
    ): File {
        val original = loadDisplayBitmap(context, sourcePathOrUri, 4096)
            ?: throw IllegalStateException("Unable to decode image for editing.")
        val edited = applyEdits(original, spec)
        val target = outputFile ?: if (sourcePathOrUri.startsWith("content://")) {
            val dir = File(context.filesDir, "edited_images").apply { mkdirs() }
            File(dir, "edited_${System.currentTimeMillis()}.jpg")
        } else {
            File(sourcePathOrUri)
        }
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { out ->
            val fmt = if (target.extension.equals("png", ignoreCase = true)) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            edited.compress(fmt, 92, out)
        }
        if (edited != original) edited.recycle()
        original.recycle()
        return target
    }

    fun saveEditedBitmap(sourcePath: String, spec: ImageEditSpec, outputFile: File? = null): File {
        val original = loadDisplayBitmap(sourcePath, 4096)
            ?: throw IllegalStateException("Unable to decode image for editing.")
        val edited = applyEdits(original, spec)
        val target = outputFile ?: File(sourcePath)
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { out ->
            val fmt = if (target.extension.equals("png", ignoreCase = true)) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            edited.compress(fmt, 92, out)
        }
        if (edited != original) edited.recycle()
        original.recycle()
        return target
    }
}
