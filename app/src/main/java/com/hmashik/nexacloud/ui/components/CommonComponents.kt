package com.hmashik.nexacloud.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.ui.theme.parseFolderColor
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun NexaEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier.testTag("empty_state_action")
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun NexaErrorBanner(
    message: String,
    actionLabel: String? = "Retry",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onAction() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ViewModeSelectorButton(
    currentMode: ViewMode,
    onSelectMode: (ViewMode) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    testTag: String = "view_mode_selector_btn"
) {
    var expanded by remember { mutableStateOf(false) }
    val icon = when (currentMode) {
        ViewMode.GRID -> Icons.Outlined.GridView
        ViewMode.LIST -> Icons.AutoMirrored.Outlined.FormatListBulleted
        ViewMode.COMPACT -> Icons.Outlined.ViewStream
        ViewMode.DETAILS -> Icons.Outlined.TableRows
    }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(containerColor)
                .clickable { expanded = true }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "View mode: ${currentMode.label}",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ViewMode.entries.forEach { mode ->
                val modeIcon = when (mode) {
                    ViewMode.GRID -> Icons.Outlined.GridView
                    ViewMode.LIST -> Icons.AutoMirrored.Outlined.FormatListBulleted
                    ViewMode.COMPACT -> Icons.Outlined.ViewStream
                    ViewMode.DETAILS -> Icons.Outlined.ViewAgenda
                }
                DropdownMenuItem(
                    text = { Text("${mode.label} view") },
                    leadingIcon = { Icon(modeIcon, contentDescription = null) },
                    trailingIcon = {
                        if (mode == currentMode) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectMode(mode)
                    }
                )
            }
        }
    }
}

@Composable
fun FolderListRow(
    folder: CloudFolder,
    itemCountText: String,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onDownloadFolder: (() -> Unit)? = null,
    onEditAppearance: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val folderTint = parseFolderColor(folder.colorHex)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .nexaThreeSecondHoldMenu(enabled = true) { menuExpanded = true }
            .clickable { onClick() }
            .testTag("folder_row_${folder.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(folderTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Nexa3DFolderIcon(color = folderTint, size = 68.dp, iconName = folder.iconName)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = itemCountText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("folder_menu_${folder.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Folder actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (onDownloadFolder != null) {
                        DropdownMenuItem(
                            text = { Text("Download folder offline") },
                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                            onClick = { menuExpanded = false; onDownloadFolder() }
                        )
                    }
                    if (onEditAppearance != null) {
                        DropdownMenuItem(
                            text = { Text("Color & Icon") },
                            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                            onClick = { menuExpanded = false; onEditAppearance() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Move") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
                        onClick = { menuExpanded = false; onMove() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete folder", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloudFileListRow(
    file: CloudFile,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPreview: () -> Unit,
    onDetails: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
    onManageTags: (() -> Unit)? = null,
    onVersionHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbFile = remember(file.localCachedPath, file.thumbnailPath) {
        val candidate = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
            ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
        candidate
    }
    val isOfflineReady = remember(file.localCachedPath) {
        file.localCachedPath?.let { File(it).exists() } == true
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
            .combinedClickable(
                onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                onLongClick = onLongClick
            )
            .testTag("file_row_${file.uuid}"),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else nexaSurfaceBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            } else if (thumbFile != null && file.category == FileCategory.IMAGES) {
                Image(
                    painter = rememberAsyncImagePainter(model = thumbFile),
                    contentDescription = file.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 46.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${FileUtils.formatBytes(file.sizeBytes)} • ${FileUtils.formatRelativeTime(file.uploadedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (isOfflineReady) {
                        Icon(
                            imageVector = Icons.Outlined.OfflinePin,
                            contentDescription = "Offline ready",
                            tint = NexaSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (file.syncPending) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                            contentDescription = if (file.syncPending) "Sync pending" else "Synced",
                            tint = if (file.syncPending) NexaWarning else NexaSuccess,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (file.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = file.tags.take(2).joinToString(" • ") { "#$it" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (!selectionMode) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fav_btn_${file.uuid}")
                ) {
                    Icon(
                        imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (file.isFavorite) "Remove favorite" else "Favorite",
                        tint = if (file.isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("file_menu_${file.uuid}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "File options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FileContextMenu(
                        expanded = menuExpanded,
                        file = file,
                        onDismiss = { menuExpanded = false },
                        onPreview = onPreview,
                        onDetails = onDetails,
                        onRename = onRename,
                        onMove = onMove,
                        onDownload = onDownload,
                        onShare = onShare,
                        onToggleFavorite = onToggleFavorite,
                        onToggleHidden = onToggleHidden,
                        onDelete = onDelete,
                        onManageTags = onManageTags,
                        onVersionHistory = onVersionHistory
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloudFileGridCard(
    file: CloudFile,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPreview: () -> Unit,
    onDetails: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
    onManageTags: (() -> Unit)? = null,
    onVersionHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbFile = remember(file.localCachedPath, file.thumbnailPath) {
        file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
            ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val isOfflineReady = remember(file.localCachedPath) {
        file.localCachedPath?.let { File(it).exists() } == true
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("file_grid_${file.uuid}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface
                )
                .border(
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else nexaSurfaceBorder(),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            if (thumbFile != null && file.category == FileCategory.IMAGES) {
                Image(
                    painter = rememberAsyncImagePainter(model = thumbFile),
                    contentDescription = file.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 56.dp)
                }
            }

            if (!selectionMode) {
                // Direct top-right favorite Star button directly on the item (no menu needed)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable { onToggleFavorite() }
                        .testTag("fav_grid_${file.uuid}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (file.isFavorite) "Remove favorite" else "Favorite",
                        tint = if (file.isFavorite) Color(0xFFFACC15) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Offline / More button in bottom corners
                if (isOfflineReady) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OfflinePin,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable { menuExpanded = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "File options",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    FileContextMenu(
                        expanded = menuExpanded,
                        file = file,
                        onDismiss = { menuExpanded = false },
                        onPreview = onPreview,
                        onDetails = onDetails,
                        onRename = onRename,
                        onMove = onMove,
                        onDownload = onDownload,
                        onShare = onShare,
                        onToggleFavorite = onToggleFavorite,
                        onToggleHidden = onToggleHidden,
                        onDelete = onDelete,
                        onManageTags = onManageTags,
                        onVersionHistory = onVersionHistory
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = file.displayName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = FileUtils.formatBytes(file.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloudFileCompactRow(
    file: CloudFile,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onPreview: () -> Unit = onClick,
    onDetails: () -> Unit = {},
    onRename: () -> Unit = {},
    onMove: () -> Unit = {},
    onDownload: () -> Unit = {},
    onShare: () -> Unit = {},
    onToggleHidden: () -> Unit = {},
    onDelete: () -> Unit = {},
    onManageTags: (() -> Unit)? = null,
    onVersionHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbFile = remember(file.localCachedPath, file.thumbnailPath) {
        file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
            ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
            .combinedClickable(
                onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary) else nexaSurfaceBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            } else if (thumbFile != null && file.category == FileCategory.IMAGES) {
                Image(
                    painter = rememberAsyncImagePainter(model = thumbFile),
                    contentDescription = file.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                )
            } else {
                FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 30.dp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = file.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = FileUtils.formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!selectionMode) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (file.isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "File options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    FileContextMenu(
                        expanded = menuExpanded,
                        file = file,
                        onDismiss = { menuExpanded = false },
                        onPreview = onPreview,
                        onDetails = onDetails,
                        onRename = onRename,
                        onMove = onMove,
                        onDownload = onDownload,
                        onShare = onShare,
                        onToggleFavorite = onToggleFavorite,
                        onToggleHidden = onToggleHidden,
                        onDelete = onDelete,
                        onManageTags = onManageTags,
                        onVersionHistory = onVersionHistory
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloudFileDetailsRow(
    file: CloudFile,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onPreview: () -> Unit,
    onDetails: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
    onManageTags: (() -> Unit)? = null,
    onVersionHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbFile = remember(file.localCachedPath, file.thumbnailPath) {
        file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
            ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    }
    val isOfflineReady = remember(file.localCachedPath) {
        file.localCachedPath?.let { File(it).exists() } == true
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .nexaThreeSecondHoldMenu(enabled = !selectionMode) { menuExpanded = true }
            .combinedClickable(
                onClick = { if (selectionMode && onLongClick != null) onLongClick() else onClick() },
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else nexaSurfaceBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary)
                }
            } else if (thumbFile != null && file.category == FileCategory.IMAGES) {
                Image(
                    painter = rememberAsyncImagePainter(model = thumbFile),
                    contentDescription = file.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))
                )
            } else {
                FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 58.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${file.category.label} • ${FileUtils.formatBytes(file.sizeBytes)} • ${if (isOfflineReady) "Offline ready" else "Cloud"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Uploaded ${FileUtils.formatDateTime(file.uploadedAt)} • ${file.mimeType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (file.isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "File options")
                    }
                    FileContextMenu(
                        expanded = menuExpanded,
                        file = file,
                        onDismiss = { menuExpanded = false },
                        onPreview = onPreview,
                        onDetails = onDetails,
                        onRename = onRename,
                        onMove = onMove,
                        onDownload = onDownload,
                        onShare = onShare,
                        onToggleFavorite = onToggleFavorite,
                        onToggleHidden = onToggleHidden,
                        onDelete = onDelete,
                        onManageTags = onManageTags,
                        onVersionHistory = onVersionHistory
                    )
                }
            }
        }
    }
}

@Composable
fun FileContextMenu(
    expanded: Boolean,
    file: CloudFile,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onDetails: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onDelete: () -> Unit,
    onManageTags: (() -> Unit)? = null,
    onVersionHistory: (() -> Unit)? = null
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Open / View") },
            leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null) },
            onClick = { onDismiss(); onPreview() }
        )
        DropdownMenuItem(
            text = { Text("Download offline") },
            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
            onClick = { onDismiss(); onDownload() }
        )
        DropdownMenuItem(
            text = { Text("Share") },
            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
            onClick = { onDismiss(); onShare() }
        )
        DropdownMenuItem(
            text = { Text(if (file.isFavorite) "Remove favorite" else "Add to favorites") },
            leadingIcon = {
                Icon(
                    if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    contentDescription = null
                )
            },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        if (onManageTags != null) {
            DropdownMenuItem(
                text = { Text("Tags & Labels") },
                leadingIcon = { Icon(Icons.Outlined.Label, contentDescription = null) },
                onClick = { onDismiss(); onManageTags() }
            )
        }
        if (onVersionHistory != null) {
            DropdownMenuItem(
                text = { Text("Version History (Last 5)") },
                leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                onClick = { onDismiss(); onVersionHistory() }
            )
        }
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            text = { Text("Move to folder") },
            leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
            onClick = { onDismiss(); onMove() }
        )
        DropdownMenuItem(
            text = { Text(if (file.isHidden) "Unhide from Vault" else "Move to Private Vault") },
            leadingIcon = {
                Icon(
                    if (file.isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = null
                )
            },
            onClick = { onDismiss(); onToggleHidden() }
        )
        DropdownMenuItem(
            text = { Text("File details") },
            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
            onClick = { onDismiss(); onDetails() }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
fun TopBarTransferShortcutButton(
    activeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    testTag: String = "topbar_transfers_btn"
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val infiniteTransition = rememberInfiniteTransition(label = "transfer_btn_ring")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "transfer_sweep"
    )

    Box(modifier = modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(containerColor)
                .clickable { onClick() }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            if (activeCount > 0) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.22f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = sweepAngle,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.SwapVert,
                contentDescription = if (activeCount > 0) "Active transfers: $activeCount" else "Transfers",
                tint = if (activeCount > 0) primaryColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        if (activeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .clip(CircleShape)
                    .background(primaryColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (activeCount > 99) "99+" else "$activeCount",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

