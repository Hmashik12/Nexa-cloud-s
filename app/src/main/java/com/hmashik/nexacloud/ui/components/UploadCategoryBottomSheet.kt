package com.hmashik.nexacloud.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue

private data class UploadCategoryCardItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadCategoryBottomSheet(
    destinationTitle: String = "Telegram Cloud",
    onDismiss: () -> Unit,
    onSelectCategory: (mode: String, filter: String) -> Unit,
    onPickSystemFiles: () -> Unit,
    onPickSystemFolder: () -> Unit,
    onOpenDocumentScanner: (() -> Unit)? = null
) {
    RegisterModalBlur()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categories = listOf(
        UploadCategoryCardItem("images", "Images", appIcon(AppIconSlot.GALLERY), Color(0xFF10B981)),
        UploadCategoryCardItem("videos", "Videos", Icons.Outlined.Videocam, Color(0xFF8B5CF6)),
        UploadCategoryCardItem("audios", "Audios", appIcon(AppIconSlot.MUSIC), Color(0xFFF59E0B)),
        UploadCategoryCardItem("apps", "Apps", Icons.Outlined.Android, Color(0xFF06B6D4)),
        UploadCategoryCardItem("documents", "Documents", Icons.Outlined.Description, Color(0xFF3B82F6)),
        UploadCategoryCardItem("pdf", "PDF", Icons.Outlined.PictureAsPdf, Color(0xFFEF4444)),
        UploadCategoryCardItem("archives", "Archives", Icons.Outlined.Archive, Color(0xFF6366F1)),
        UploadCategoryCardItem("folders", "Folders", Icons.Outlined.DriveFolderUpload, NexaTelegramBlue),
        UploadCategoryCardItem("all_files", "All Files", Icons.Outlined.InsertDriveFile, MaterialTheme.colorScheme.primary)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 22.dp)
        ) {
            Text(
                text = "Upload to Cloud",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Choose a category to browse & upload to $destinationTitle",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                categories.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onDismiss()
                                        when (item.id) {
                                            "images" -> onSelectCategory("GALLERY", "PHOTOS")
                                            "videos" -> onSelectCategory("GALLERY", "VIDEOS")
                                            "audios" -> onSelectCategory("GALLERY", "AUDIOS")
                                            "apps" -> onSelectCategory("GALLERY", "APPS")
                                            "documents" -> onSelectCategory("GALLERY", "DOCUMENTS")
                                            "pdf" -> onSelectCategory("GALLERY", "PDF")
                                            "archives" -> onSelectCategory("GALLERY", "ARCHIVES")
                                            "folders" -> onSelectCategory("FILE_MANAGER", "ALL")
                                            else -> onSelectCategory("FILE_MANAGER", "ALL")
                                        }
                                    }
                                    .testTag("upload_cat_${item.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(item.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = item.accent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UploadQuickActionChip(
                    icon = Icons.Outlined.FolderOpen,
                    label = "System Files",
                    onClick = {
                        onDismiss()
                        onPickSystemFiles()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_sheet_system_files")
                )
                UploadQuickActionChip(
                    icon = Icons.Outlined.DriveFolderUpload,
                    label = "Folder Tree",
                    onClick = {
                        onDismiss()
                        onPickSystemFolder()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("upload_sheet_folder_tree")
                )
                if (onOpenDocumentScanner != null) {
                    UploadQuickActionChip(
                        icon = appIcon(AppIconSlot.SCANNER),
                        label = "Scan PDF",
                        onClick = {
                            onDismiss()
                            onOpenDocumentScanner()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_sheet_scan_pdf")
                    )
                }
            }
        }
    }
}

@Composable
private fun UploadQuickActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
