package com.hmashik.nexacloud.ui.screens.viewer

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.ImageEditSpec
import com.hmashik.nexacloud.utils.ImageEditUtils
import com.hmashik.nexacloud.utils.ImageFilterPreset
import java.io.File

@Composable
fun ImageViewerEditorScreen(
    filePath: String,
    title: String,
    cloudFileUuid: String = "",
    onBack: () -> Unit,
    viewModel: ImageViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val cloudFile by viewModel.cloudFile.collectAsStateWithLifecycle()
    val isDeviceFav by viewModel.isDeviceFavorite.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val imageMeta by viewModel.imageMetadata.collectAsStateWithLifecycle()
    val styleTokens = LocalAppStyleTokens.current

    LaunchedEffect(filePath, cloudFileUuid) {
        viewModel.loadContext(filePath, cloudFileUuid)
    }

    var reloadVersion by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(filePath, reloadVersion) {
        bitmap = ImageEditUtils.loadDisplayBitmap(context, filePath)
    }

    var isEditing by remember { mutableStateOf(false) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var filterPreset by remember { mutableStateOf(ImageFilterPreset.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSaveOptionsDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    BackHandler(enabled = isEditing || scale > 1.05f) {
        if (isEditing) {
            isEditing = false
        } else {
            scale = 1f
            offset = Offset.Zero
        }
    }

    val isFavorite = cloudFile?.isFavorite ?: isDeviceFav
    val editSpec = remember(rotationDegrees, flipHorizontal, filterPreset, brightness, contrast) {
        ImageEditSpec(
            rotationDegrees = rotationDegrees,
            flipHorizontal = flipHorizontal,
            filter = filterPreset,
            brightness = brightness,
            contrast = contrast
        )
    }
    val liveAndroidMatrix = remember(editSpec) { ImageEditUtils.buildColorMatrix(editSpec) }
    val liveComposeColorFilter = remember(liveAndroidMatrix) {
        liveAndroidMatrix?.let { cm ->
            ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(cm.array))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C))
    ) {
        // Zoomable & Editable Image Canvas
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                colorFilter = liveComposeColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isEditing) {
                        if (!isEditing) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                    }
                    .pointerInput(isEditing) {
                        if (!isEditing) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                offset = if (nextScale > 1f) offset + pan else Offset.Zero
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale * (if (flipHorizontal) -1f else 1f)
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        rotationZ = rotationDegrees.toFloat()
                    }
            )
            if (!isEditing && scale > 1.05f) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 62.dp)
                        .clickable {
                            scale = 1f
                            offset = Offset.Zero
                        }
                        .testTag("image_zoom_reset_pill")
                ) {
                    Text(
                        text = "${String.format("%.1f", scale)}x • Tap to reset",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Image file not found on device",
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isEditing) isEditing = false else onBack()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("image_viewer_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (isEditing) "Edit Image" else title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!isEditing) {
                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("image_viewer_info")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Image details",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { viewModel.toggleFavorite(filePath) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("image_viewer_favorite")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFFACC15) else Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { viewModel.saveToNexaCloudFolder(filePath, title) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("image_viewer_save")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SaveAlt,
                        contentDescription = "Save to device NexaCloud folder",
                        tint = Color.White
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (cloudFile != null) {
                            showSaveOptionsDialog = true
                        } else {
                            viewModel.saveEditedImage(filePath, editSpec, false) {
                                isEditing = false
                                rotationDegrees = 0
                                flipHorizontal = false
                                filterPreset = ImageFilterPreset.ORIGINAL
                                brightness = 0f
                                contrast = 1f
                                reloadVersion++
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3B82F6))
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Outlined.Check, contentDescription = "Save edits", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Controls
        if (isEditing) {
            Surface(
                color = Color(0xFF141418).copy(alpha = 0.94f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Filter Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImageFilterPreset.entries.forEach { preset ->
                            val selected = preset == filterPreset
                            Surface(
                                shape = CircleShape,
                                color = if (selected) Color.White else Color(0xFF26262C),
                                modifier = Modifier.clickable { filterPreset = preset }
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (selected) Color.Black else Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Brightness", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
                        valueRange = -80f..80f
                    )
                    Text("Contrast", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = contrast,
                        onValueChange = { contrast = it },
                        valueRange = 0.6f..1.6f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ViewerActionButton(
                            icon = Icons.AutoMirrored.Outlined.RotateRight,
                            label = "Rotate"
                        ) { rotationDegrees = (rotationDegrees + 90) % 360 }
                        ViewerActionButton(
                            icon = Icons.Outlined.Flip,
                            label = "Flip"
                        ) { flipHorizontal = !flipHorizontal }
                        ViewerActionButton(
                            icon = Icons.Outlined.Refresh,
                            label = "Reset"
                        ) {
                            rotationDegrees = 0
                            flipHorizontal = false
                            filterPreset = ImageFilterPreset.ORIGINAL
                            brightness = 0f
                            contrast = 1f
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1A1E).copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerActionButton(
                        icon = Icons.Outlined.SaveAlt,
                        label = "Save"
                    ) {
                        viewModel.saveToNexaCloudFolder(filePath, title)
                    }
                    ViewerActionButton(
                        icon = Icons.Outlined.Edit,
                        label = "Edit"
                    ) {
                        scale = 1f
                        offset = Offset.Zero
                        isEditing = true
                    }
                    ViewerActionButton(
                        icon = Icons.Outlined.Share,
                        label = "Share"
                    ) {
                        com.hmashik.nexacloud.ui.screens.tools.shareLocalPathOrUri(
                            context = context,
                            pathOrUri = filePath,
                            mimeType = "image/*",
                            title = title
                        )
                    }
                    ViewerActionButton(
                        icon = Icons.Outlined.Delete,
                        label = "Delete",
                        tint = NexaError
                    ) { showDeleteDialog = true }
                }
            }
        }
    }

    if (showDeleteDialog) {
        val isCloud = cloudFile != null
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(if (isCloud) "Delete Image?" else "Delete from Device?") },
            text = {
                Text(
                    if (isCloud) "Remove the offline copy only, or also move this cloud item to the Recycle Bin?"
                    else "Move \"$title\" to NexaCloud Recycle Bin?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteImage(filePath, removeCloudMetadata = true, onDeleted = onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White)
                ) {
                    Text(if (isCloud) "Move to Bin" else "Delete")
                }
            },
            dismissButton = {
                Row {
                    if (isCloud) {
                        TextButton(onClick = {
                            showDeleteDialog = false
                            viewModel.deleteImage(filePath, removeCloudMetadata = false, onDeleted = onBack)
                        }) {
                            Text("Offline Copy Only")
                        }
                    }
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showSaveOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveOptionsDialog = false },
            title = { Text("Save Edited Image") },
            text = { Text("Save changes to your offline copy on this phone, or also upload the edited copy to Telegram Cloud?") },
            confirmButton = {
                Button(onClick = {
                    showSaveOptionsDialog = false
                    viewModel.saveEditedImage(filePath, editSpec, uploadEditedCopyToCloud = true) {
                        isEditing = false
                        rotationDegrees = 0
                        flipHorizontal = false
                        filterPreset = ImageFilterPreset.ORIGINAL
                        brightness = 0f
                        contrast = 1f
                        reloadVersion++
                    }
                }) {
                    Text("Save & Upload")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveOptionsDialog = false
                    viewModel.saveEditedImage(filePath, editSpec, uploadEditedCopyToCloud = false) {
                        isEditing = false
                        rotationDegrees = 0
                        flipHorizontal = false
                        filterPreset = ImageFilterPreset.ORIGINAL
                        brightness = 0f
                        contrast = 1f
                        reloadVersion++
                    }
                }) {
                    Text("Save Offline Only")
                }
            },
            shape = RoundedCornerShape(styleTokens.dialogCornerRadius)
        )
    }

    if (showInfoDialog) {
        val meta = imageMeta
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            shape = RoundedCornerShape(styleTokens.dialogCornerRadius),
            title = { Text("Image Details", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: $title", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (meta != null) {
                        if (meta.widthPx > 0 && meta.heightPx > 0) {
                            Text("Resolution: ${meta.widthPx} × ${meta.heightPx} px", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Size: ${FileUtils.formatBytes(meta.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                        if (meta.mimeType.isNotBlank()) {
                            Text("Format: ${meta.mimeType}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (meta.modifiedAtMs > 0L) {
                            Text("Modified: ${FileUtils.formatDateTime(meta.modifiedAtMs)}", style = MaterialTheme.typography.bodySmall)
                        }
                        meta.cameraModel?.let {
                            Text("Camera: $it", style = MaterialTheme.typography.bodySmall)
                        }
                        meta.dateTaken?.let {
                            Text("Captured: $it", style = MaterialTheme.typography.bodySmall)
                        }
                        meta.exposureSummary?.let {
                            Text("Optics: $it", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    cloudFile?.let { cf ->
                        if (cf.sha256.isNotBlank()) {
                            Text(
                                "SHA-256: ${cf.sha256.take(16)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = filePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}
