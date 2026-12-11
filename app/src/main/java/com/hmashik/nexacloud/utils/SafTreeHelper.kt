package com.hmashik.nexacloud.utils

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.util.ArrayDeque

data class SafTreeEntry(
    val uri: Uri,
    val relativeParentParts: List<String>,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long
)

object SafTreeHelper {

    fun getTreeDisplayName(context: Context, treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (!docId.isNullOrBlank()) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val queried = runCatching {
                context.contentResolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
            if (!queried.isNullOrBlank()) return queried
            val fallback = docId.substringAfterLast(':').substringAfterLast('/')
            if (fallback.isNotBlank()) return fallback
        }
        return "Synced Folder"
    }

    fun collectTreeEntries(
        context: Context,
        treeUri: Uri,
        maxFiles: Int = Int.MAX_VALUE
    ): List<SafTreeEntry> {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()
        val results = mutableListOf<SafTreeEntry>()
        val queue = ArrayDeque<Pair<String, List<String>>>()
        queue.add(rootDocId to emptyList())

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        while (queue.isNotEmpty() && results.size < maxFiles) {
            val (dirDocId, parentParts) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && results.size < maxFiles) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                        if (childId.isNullOrBlank() || name.isNullOrBlank()) continue
                        if (name.startsWith(".")) continue

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR || mime == "inode/directory") {
                            queue.add(childId to (parentParts + name))
                        } else {
                            val hasExplicitZeroSize = sizeIdx >= 0 && !cursor.isNull(sizeIdx) && cursor.getLong(sizeIdx) == 0L
                            if (hasExplicitZeroSize) continue
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                            val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx).coerceAtLeast(0L) else 0L
                            results += SafTreeEntry(
                                uri = fileUri,
                                relativeParentParts = parentParts,
                                displayName = name,
                                mimeType = mime ?: "application/octet-stream",
                                sizeBytes = size,
                                lastModified = mod
                            )
                        }
                    }
                }
            }
        }
        return results
    }
}
