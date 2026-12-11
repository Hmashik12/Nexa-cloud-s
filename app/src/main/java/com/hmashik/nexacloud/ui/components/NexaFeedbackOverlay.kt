package com.hmashik.nexacloud.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaInfo
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.ui.theme.NexaWarning

@Composable
fun UploadProgressRing(
    progressFraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    strokeWidth: Dp = 4.dp,
    trackColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
    progressColor: Color = NexaInfo,
    showPercentage: Boolean = true
) {
    val animated by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "upload_ring_progress"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        if (showPercentage) {
            Text(
                text = "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun NexaFeedbackOverlay(
    controller: NexaFeedbackController,
    modifier: Modifier = Modifier
) {
    val toast by controller.toast.collectAsStateWithLifecycle()
    val successDialog by controller.successDialog.collectAsStateWithLifecycle()
    val alertDialog by controller.alertDialog.collectAsStateWithLifecycle()
    val syncDialog by controller.syncDialog.collectAsStateWithLifecycle()
    val operationProgress by controller.operationProgress.collectAsStateWithLifecycle()
    val tokens = LocalAppStyleTokens.current
    val isDark = tokens.isDark

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(animationSpec = tween(220)),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp)
                .widthIn(max = 520.dp)
        ) {
            toast?.let { state ->
                NexaCustomToastItem(
                    state = state,
                    isDark = isDark,
                    onDismiss = { controller.dismissToast() }
                )
            }
        }
    }

    successDialog?.let { dlg ->
        RegisterModalBlur()
        Dialog(onDismissRequest = { controller.dismissSuccessDialog() }) {
            Surface(
                shape = RoundedCornerShape(tokens.dialogCornerRadius),
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(NexaSuccess.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Success",
                            tint = NexaSuccess,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = dlg.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = dlg.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { controller.dismissSuccessDialog() },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Done", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    alertDialog?.let { dlg ->
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { controller.dismissAlertDialog() },
            shape = RoundedCornerShape(tokens.dialogCornerRadius),
            icon = {
                Icon(
                    imageVector = if (dlg.isDestructive) Icons.Outlined.WarningAmber else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (dlg.isDestructive) NexaError else NexaWarning
                )
            },
            title = { Text(dlg.title, fontWeight = FontWeight.Bold) },
            text = { Text(dlg.message) },
            confirmButton = {
                Button(
                    onClick = {
                        val cb = dlg.onConfirm
                        controller.dismissAlertDialog()
                        cb?.invoke()
                    },
                    shape = CircleShape,
                    colors = if (dlg.isDestructive) {
                        ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White)
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(dlg.confirmLabel)
                }
            },
            dismissButton = {
                if (dlg.onConfirm != null) {
                    TextButton(onClick = { controller.dismissAlertDialog() }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    syncDialog?.let { dlg ->
        RegisterModalBlur()
        val stats = dlg.stats
        val hasWarnings = stats.hasWarnings
        val badgeColor = if (hasWarnings) NexaWarning else NexaSuccess
        Dialog(onDismissRequest = { controller.dismissSyncDialog() }) {
            Surface(
                shape = RoundedCornerShape(tokens.dialogCornerRadius),
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasWarnings) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = badgeColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (hasWarnings) "Sync Completed with Warnings" else "Synchronization Complete",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (stats.newFilesDiscovered > 0) {
                            "Folder hierarchy and Telegram cloud files are up to date."
                        } else {
                            "Checked ${stats.foldersSynced} folder(s) across Telegram Cloud."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncStatRow("Folders synced", "${stats.foldersSynced}")
                            if (stats.foldersReconstructed > 0) {
                                SyncStatRow("Folders reconstructed", "${stats.foldersReconstructed}")
                            }
                            SyncStatRow("New items discovered", "${stats.newFilesDiscovered}")
                            if (stats.photosSynced > 0) SyncStatRow("Photos", "${stats.photosSynced}")
                            if (stats.videosSynced > 0) SyncStatRow("Videos", "${stats.videosSynced}")
                            if (stats.documentsSynced > 0) SyncStatRow("Documents", "${stats.documentsSynced}")
                            if (stats.audioSynced > 0) SyncStatRow("Audio", "${stats.audioSynced}")
                            if (stats.otherSynced > 0) SyncStatRow("Other files", "${stats.otherSynced}")
                            if (stats.duplicatesSkipped > 0) {
                                SyncStatRow("Existing / skipped", "${stats.duplicatesSkipped}")
                            }
                            if (stats.orphanedPlacedInRecovery > 0) {
                                SyncStatRow("Placed in Recovery", "${stats.orphanedPlacedInRecovery}")
                            }
                        }
                    }

                    if (stats.inaccessibleFolderNames.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Inaccessible folder groups: ${stats.inaccessibleFolderNames.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaWarning,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (stats.errors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stats.errors.first(),
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaError,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasWarnings && dlg.onRetry != null) {
                            TextButton(
                                onClick = {
                                    controller.dismissSyncDialog()
                                    dlg.onRetry.invoke()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Button(
                            onClick = { controller.dismissSyncDialog() },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Done", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    operationProgress?.let { op ->
        RegisterModalBlur()
        val accentColor = if (op.isDestructive) NexaError else MaterialTheme.colorScheme.primary
        val fraction = if (op.totalItems > 0) {
            (op.processedItems.toFloat() / op.totalItems.toFloat()).coerceIn(0f, 1f)
        } else 0f
        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(tokens.dialogCornerRadius),
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UploadProgressRing(
                        progressFraction = fraction,
                        size = 64.dp,
                        strokeWidth = 5.dp,
                        progressColor = accentColor
                    )
                    Text(
                        text = op.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${op.subject} • ${op.processedItems} of ${op.totalItems}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = op.currentItemName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Centralized Custom Toast Notification component with:
 * - Rounded corners (26.dp pill shape)
 * - True hardware background blur (API 31+) & frosted glass gradient
 * - Theme-adaptive dynamic styling (light/dark high-contrast surfaces & specular rim)
 * - Standard toast types (Success, Error, Warning, Info, Delete, Restore, Uploading, Downloading)
 * - Modern Material Design outlined icons with accent badge
 */
@Composable
fun NexaCustomToastItem(
    state: FeedbackToastState,
    isDark: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOfflineNetwork = state.type == FeedbackToastType.NETWORK &&
        state.message.contains("offline", ignoreCase = true)

    val accent = when (state.type) {
        FeedbackToastType.SUCCESS -> NexaSuccess
        FeedbackToastType.ERROR -> NexaError
        FeedbackToastType.WARNING -> NexaWarning
        FeedbackToastType.INFO -> NexaInfo
        FeedbackToastType.UPLOADING -> NexaInfo
        FeedbackToastType.DOWNLOADING -> NexaTelegramBlue
        FeedbackToastType.SYNC -> Color(0xFF6366F1)
        FeedbackToastType.NETWORK -> if (isOfflineNetwork) NexaWarning else NexaSuccess
        FeedbackToastType.DELETE -> NexaError
        FeedbackToastType.RESTORE -> NexaSuccess
    }

    val glassTop = if (isDark) {
        Color(0xFF161B24).copy(alpha = 0.88f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.90f)
    }
    val glassBottom = if (isDark) {
        Color(0xFF0F131A).copy(alpha = 0.94f)
    } else {
        Color(0xFFF3F5F9).copy(alpha = 0.96f)
    }
    val frostedBrush = Brush.verticalGradient(listOf(glassTop, glassBottom))

    val borderTop = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }
    val borderBottom = if (isDark) {
        accent.copy(alpha = 0.40f)
    } else {
        Color(0xFFD5D9E2)
    }
    val borderBrush = Brush.verticalGradient(listOf(borderTop, borderBottom))

    val contentColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val toastShape = RoundedCornerShape(26.dp)

    Surface(
        shape = toastShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = if (isDark) 18.dp else 10.dp,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(toastShape)
        ) {
            // Background blur layer (API 31+) & frosted glass gradient
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(frostedBrush)
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(20.dp)
                        } else {
                            Modifier
                        }
                    )
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                accent.copy(alpha = if (isDark) 0.12f else 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Specular top highlight rim
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 0.8.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.18f else 0.60f),
                                Color.Transparent
                            )
                        ),
                        shape = toastShape
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val showProgressRing = state.type == FeedbackToastType.UPLOADING ||
                    state.type == FeedbackToastType.DOWNLOADING ||
                    (state.type == FeedbackToastType.SYNC && state.progressPercent != null)
                if (showProgressRing) {
                    val pct = (state.progressPercent ?: 0).coerceIn(0, 100)
                    UploadProgressRing(
                        progressFraction = pct / 100f,
                        size = 34.dp,
                        strokeWidth = 3.2.dp,
                        trackColor = accent.copy(alpha = 0.22f),
                        progressColor = accent,
                        showPercentage = false
                    )
                } else {
                    val icon = when (state.type) {
                        FeedbackToastType.SUCCESS -> Icons.Outlined.CheckCircle
                        FeedbackToastType.ERROR -> Icons.Outlined.ErrorOutline
                        FeedbackToastType.WARNING -> Icons.Outlined.WarningAmber
                        FeedbackToastType.INFO -> Icons.Outlined.Info
                        FeedbackToastType.SYNC -> Icons.Outlined.Sync
                        FeedbackToastType.NETWORK -> if (isOfflineNetwork) Icons.Outlined.CloudOff else Icons.Outlined.Wifi
                        FeedbackToastType.DELETE -> Icons.Outlined.DeleteOutline
                        FeedbackToastType.RESTORE -> Icons.Outlined.RestoreFromTrash
                        FeedbackToastType.UPLOADING, FeedbackToastType.DOWNLOADING -> Icons.Outlined.Info
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (state.progressPercent != null && showProgressRing) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${state.progressPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss notification",
                            tint = contentColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

