package com.hmashik.nexacloud.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.OutlinedButton
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.ui.theme.NexaPurpleAccent
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.StorageCleanupSuggestion
import kotlin.math.roundToInt

data class CloudQuotaMetrics(
    val usedBytes: Long,
    val quotaBytes: Long,
    val remainingBytes: Long,
    val usageFraction: Float,
    val usagePercent: Int
)

fun calculateCloudQuotaMetrics(usedBytes: Long, quotaBytes: Long): CloudQuotaMetrics {
    val safeUsed = usedBytes.coerceAtLeast(0L)
    val safeQuota = quotaBytes.coerceAtLeast(1L)
    val fraction = (safeUsed.toDouble() / safeQuota.toDouble()).toFloat().coerceIn(0f, 1f)
    val percent = ((safeUsed.toDouble() / safeQuota.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    return CloudQuotaMetrics(
        usedBytes = safeUsed,
        quotaBytes = safeQuota,
        remainingBytes = (safeQuota - safeUsed).coerceAtLeast(0L),
        usageFraction = fraction,
        usagePercent = percent
    )
}

fun filterCloudFilesByQuery(files: List<CloudFile>, query: String): List<CloudFile> {
    val clean = query.trim().lowercase()
    if (clean.isEmpty()) return files
    return files.filter { file ->
        val ext = file.displayName.substringAfterLast('.', "").lowercase()
        file.displayName.lowercase().contains(clean) ||
            file.originalName.lowercase().contains(clean) ||
            file.mimeType.lowercase().contains(clean) ||
            file.category.label.lowercase().contains(clean) ||
            (ext.isNotEmpty() && ext.contains(clean))
    }
}

fun sortCloudFiles(
    files: List<CloudFile>,
    sortField: SortField,
    sortOrder: SortOrder
): List<CloudFile> {
    val ascSorted = when (sortField) {
        SortField.DATE -> files.sortedBy { it.uploadedAt }
        SortField.SIZE -> files.sortedBy { it.sizeBytes }
        SortField.TYPE -> files.sortedWith(
            compareBy<CloudFile>(
                { it.category.label.lowercase() },
                { it.displayName.substringAfterLast('.', "").lowercase() },
                { it.mimeType.lowercase() },
                { it.displayName.lowercase() }
            )
        )
        SortField.NAME -> files.sortedBy { it.displayName.lowercase() }
    }
    return if (sortOrder == SortOrder.DESCENDING) ascSorted.reversed() else ascSorted
}

@Composable
fun CloudGallerySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search cloud files by name or type…",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = NexaChiselIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_gallery_search_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("cloud_gallery_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StorageQuotaDashboardWidget(
    usedBytes: Long,
    quotaBytes: Long,
    fileCount: Int,
    offlineCachedCount: Int,
    onUpdateQuotaGb: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = remember(usedBytes, quotaBytes) {
        calculateCloudQuotaMetrics(usedBytes, quotaBytes)
    }
    var showQuotaDialog by remember { mutableStateOf(false) }

    val animatedFraction by animateFloatAsState(
        targetValue = if (metrics.usedBytes > 0L) metrics.usageFraction.coerceAtLeast(0.02f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cloud_quota_progress"
    )

    val ringColors = when {
        metrics.usagePercent >= 92 -> listOf(NexaError, NexaWarning)
        metrics.usagePercent >= 78 -> listOf(NexaWarning, NexaTelegramBlue)
        else -> listOf(NexaTelegramBlue, NexaPurpleAccent)
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("cloud_storage_dashboard_widget")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(76.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 7.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (animatedFraction > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(ringColors),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedFraction,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val pctText = if (metrics.usedBytes > 0L && metrics.usagePercent == 0) "<1%" else "${metrics.usagePercent}%"
                    Text(
                        text = pctText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "used",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cloud storage",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showQuotaDialog = true }
                            .testTag("cloud_quota_adjust_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Adjust quota",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Quota",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${FileUtils.formatBytes(metrics.usedBytes)} of ${FileUtils.formatBytes(metrics.quotaBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NexaTelegramBlue
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${FileUtils.formatBytes(metrics.remainingBytes)} remaining • $fileCount files • $offlineCachedCount offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showQuotaDialog) {
        CloudQuotaDialog(
            currentQuotaGb = (quotaBytes / (1024L * 1024L * 1024L)).toInt().coerceAtLeast(1),
            onDismiss = { showQuotaDialog = false },
            onSelectGb = { gb ->
                showQuotaDialog = false
                onUpdateQuotaGb(gb)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudQuotaDialog(
    currentQuotaGb: Int,
    onDismiss: () -> Unit,
    onSelectGb: (Int) -> Unit
) {
    RegisterModalBlur()
    val presets = listOf(5, 15, 50, 100, 250, 500)
    var customText by remember(currentQuotaGb) { mutableStateOf(currentQuotaGb.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Cloud Storage Quota", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose your storage quota target to track your indexed Telegram Cloud usage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { gb ->
                        FilterChip(
                            selected = customText == gb.toString(),
                            onClick = { customText = gb.toString() },
                            label = { Text("$gb GB") }
                        )
                    }
                }
                OutlinedTextField(
                    value = customText,
                    onValueChange = { input -> customText = input.filter { it.isDigit() }.take(5) },
                    label = { Text("Custom quota (GB)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val parsed = customText.toIntOrNull()?.coerceIn(1, 10000)
            Button(
                onClick = { if (parsed != null) onSelectGb(parsed) },
                enabled = parsed != null,
                shape = CircleShape
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CloudSortMenuButton(
    currentField: SortField,
    currentOrder: SortOrder,
    onSelectSort: (SortField, SortOrder) -> Unit,
    showLabelChip: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        if (showLabelChip) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                modifier = Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .clickable { expanded = true }
                    .testTag("cloud_sort_menu_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = "Sort cloud files",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentField.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (currentOrder == SortOrder.ASCENDING) {
                            Icons.Outlined.ArrowUpward
                        } else {
                            Icons.Outlined.ArrowDownward
                        },
                        contentDescription = if (currentOrder == SortOrder.ASCENDING) "Ascending" else "Descending",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { expanded = true }
                    .testTag("cloud_sort_menu_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = "Sort cloud files",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            val orderedFields = listOf(
                SortField.DATE to "Date",
                SortField.SIZE to "Size",
                SortField.TYPE to "File type",
                SortField.NAME to "Name"
            )
            orderedFields.forEach { (field, title) ->
                val selected = currentField == field
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Sort by $title",
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    leadingIcon = {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = NexaTelegramBlue
                            )
                        }
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = if (currentOrder == SortOrder.ASCENDING) {
                                    Icons.Outlined.ArrowUpward
                                } else {
                                    Icons.Outlined.ArrowDownward
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        val nextOrder = if (selected) {
                            if (currentOrder == SortOrder.DESCENDING) SortOrder.ASCENDING else SortOrder.DESCENDING
                        } else {
                            if (field == SortField.TYPE || field == SortField.NAME) SortOrder.ASCENDING else SortOrder.DESCENDING
                        }
                        onSelectSort(field, nextOrder)
                    },
                    modifier = Modifier.testTag("sort_option_${field.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun StorageCleanupSuggestionCard(
    suggestion: StorageCleanupSuggestion,
    onCleanDuplicates: () -> Unit,
    onClearLargeOfflineCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!suggestion.shouldSuggestCleanup) return
    val reasonLabel = when {
        suggestion.cloudUsagePercent >= 80 && suggestion.deviceUsagePercent >= 85 ->
            "Cloud (${suggestion.cloudUsagePercent}%) & device (${suggestion.deviceUsagePercent}%) storage near capacity"
        suggestion.cloudUsagePercent >= 80 ->
            "Cloud quota ${suggestion.cloudUsagePercent}% full"
        else ->
            "Device storage ${suggestion.deviceUsagePercent}% full"
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = NexaWarning.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, NexaWarning.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_cleanup_suggestion_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(NexaWarning.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = "Storage cleanup suggestion",
                        tint = NexaWarning,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reasonLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Reclaim up to ${FileUtils.formatBytes(suggestion.totalReclaimableBytes)} safely",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (suggestion.duplicateExtraCount > 0) {
                    Button(
                        onClick = onCleanDuplicates,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Duplicates (${FileUtils.formatBytes(suggestion.duplicateReclaimableBytes)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (suggestion.largeCachedFiles.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearLargeOfflineCache,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Clear Cache (${FileUtils.formatBytes(suggestion.largeCachedReclaimableBytes)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
