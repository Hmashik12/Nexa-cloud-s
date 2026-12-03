package com.hmashik.nexacloud.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.domain.model.FileCategory

data class FileVisualStyle(
    val icon: ImageVector,
    val tint: Color,
    val containerColor: Color
)

@Composable
fun rememberFileVisualStyle(mimeType: String, fileName: String): FileVisualStyle {
    val category = com.hmashik.nexacloud.domain.model.CloudFile.categorizeMimeAndName(mimeType, fileName)
    val isPdf = mimeType.contains("pdf", ignoreCase = true) || fileName.endsWith(".pdf", ignoreCase = true)
    return when {
        isPdf -> FileVisualStyle(
            icon = Icons.Outlined.PictureAsPdf,
            tint = Color(0xFFDC2626),
            containerColor = Color(0xFFFEE2E2)
        )
        category == FileCategory.IMAGES -> FileVisualStyle(
            icon = Icons.Outlined.Image,
            tint = Color(0xFF2563EB),
            containerColor = Color(0xFFDBEAFE)
        )
        category == FileCategory.VIDEOS -> FileVisualStyle(
            icon = Icons.Outlined.VideoFile,
            tint = Color(0xFF7C3AED),
            containerColor = Color(0xFFEDE9FE)
        )
        category == FileCategory.AUDIO -> FileVisualStyle(
            icon = Icons.Outlined.AudioFile,
            tint = Color(0xFF059669),
            containerColor = Color(0xFFD1FAE5)
        )
        category == FileCategory.ARCHIVES -> FileVisualStyle(
            icon = Icons.Outlined.FolderZip,
            tint = Color(0xFFD97706),
            containerColor = Color(0xFFFEF3C7)
        )
        category == FileCategory.APKS -> FileVisualStyle(
            icon = Icons.Outlined.Android,
            tint = Color(0xFF16A34A),
            containerColor = Color(0xFFDCFCE7)
        )
        category == FileCategory.DOCUMENTS -> FileVisualStyle(
            icon = Icons.Outlined.Description,
            tint = Color(0xFF0284C7),
            containerColor = Color(0xFFE0F2FE)
        )
        else -> FileVisualStyle(
            icon = Icons.Outlined.InsertDriveFile,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    }
}

@Composable
fun FileTypeBadge(
    mimeType: String,
    fileName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val style = rememberFileVisualStyle(mimeType = mimeType, fileName = fileName)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(style.containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.tint,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}
