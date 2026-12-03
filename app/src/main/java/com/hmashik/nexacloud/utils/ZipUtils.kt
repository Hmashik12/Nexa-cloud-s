package com.hmashik.nexacloud.utils

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipOperationResult(
    val outputFile: File,
    val entryCount: Int,
    val totalBytes: Long
)

data class ExtractOperationResult(
    val outputDir: File,
    val extractedFiles: List<File>
)

object ZipUtils {
    private const val BUFFER_SIZE = 64 * 1024

    fun compressUrisToZip(
        context: Context,
        uris: List<Uri>,
        archiveName: String
    ): ZipOperationResult {
        val archivesDir = File(context.filesDir, "archives").apply { mkdirs() }
        val cleanName = FileUtils.sanitizeFileName(archiveName).let {
            if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
        }
        val outFile = File(archivesDir, cleanName)
        var count = 0
        var totalBytes = 0L
        val usedNames = mutableSetOf<String>()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            val buffer = ByteArray(BUFFER_SIZE)
            for (uri in uris) {
                var name = FileUtils.queryDisplayName(context, uri)
                if (!usedNames.add(name)) {
                    val base = name.substringBeforeLast('.')
                    val ext = name.substringAfterLast('.', "")
                    var suffix = 1
                    while (!usedNames.add(if (ext.isEmpty()) "${base}_$suffix" else "${base}_$suffix.$ext")) {
                        suffix++
                    }
                    name = if (ext.isEmpty()) "${base}_$suffix" else "${base}_$suffix.$ext"
                }

                context.contentResolver.openInputStream(uri)?.use { input ->
                    zos.putNextEntry(ZipEntry(name))
                    BufferedInputStream(input).use { bis ->
                        while (true) {
                            val read = bis.read(buffer)
                            if (read <= 0) break
                            zos.write(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                    zos.closeEntry()
                    count++
                }
            }
        }
        return ZipOperationResult(outFile, count, totalBytes)
    }

    fun extractZipUri(context: Context, zipUri: Uri): ExtractOperationResult {
        val baseDir = File(context.filesDir, "downloads/extracted_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        val canonicalBase = baseDir.canonicalPath
        val extracted = mutableListOf<File>()
        val buffer = ByteArray(BUFFER_SIZE)

        val input = context.contentResolver.openInputStream(zipUri)
            ?: throw IllegalStateException("Unable to open ZIP archive.")

        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val targetFile = File(baseDir, entry.name)
                val canonicalTarget = targetFile.canonicalPath
                // Zip-Slip path traversal protection
                if (!canonicalTarget.startsWith(canonicalBase + File.separator) && canonicalTarget != canonicalBase) {
                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                }

                if (entry.isDirectory) {
                    targetFile.mkdirs()
                } else {
                    targetFile.parentFile?.mkdirs()
                    FileOutputStream(targetFile).use { fos ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            fos.write(buffer, 0, read)
                        }
                    }
                    extracted.add(targetFile)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return ExtractOperationResult(baseDir, extracted)
    }
}
