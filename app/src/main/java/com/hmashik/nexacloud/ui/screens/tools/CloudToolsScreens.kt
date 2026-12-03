package com.hmashik.nexacloud.ui.screens.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.screens.telegram.CircleIconButton
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.utils.FileUtils
import com.hmashik.nexacloud.utils.SafTreeHelper
import java.io.File

private enum class SmartBucket(
    val label: String,
    val icon: ImageVector,
    val tint: Color
) {
    ALL("All", Icons.Outlined.AutoAwesome, Color(0xFF3B82F6)),
    IMAGES("Images", Icons.Outlined.Image, Color(0xFF10B981)),
    VIDEOS("Videos", Icons.Outlined.VideoLibrary, Color(0xFFEC4899)),
    PDF("PDF", Icons.Outlined.PictureAsPdf, Color(0xFFEF4444)),
    DOCUMENTS("Documents", Icons.Outlined.Description, Color(0xFF6366F1)),
    APK("APK", Icons.Outlined.Android, Color(0xFF22C55E)),
    AUDIO("Audio", Icons.Outlined.AudioFile, Color(0xFFF59E0B))
}

private fun CloudFile.matchesSmartBucket(bucket: SmartBucket): Boolean {
    val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
        displayName.endsWith(".pdf", ignoreCase = true)
    return when (bucket) {
        SmartBucket.ALL -> true
        SmartBucket.IMAGES -> category == FileCategory.IMAGES
        SmartBucket.VIDEOS -> category == FileCategory.VIDEOS
        SmartBucket.PDF -> isPdf
        SmartBucket.DOCUMENTS -> category == FileCategory.DOCUMENTS && !isPdf
        SmartBucket.APK -> category == FileCategory.APKS
        SmartBucket.AUDIO -> category == FileCategory.AUDIO
    }
}

@Composable
private fun CloudToolsTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircleIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.testTag("cloud_tool_back")
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun SmartCategoriesScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit,
    viewModel: CloudToolsViewModel = hiltViewModel()
) {
    val files by viewModel.allCloudFiles.collectAsStateWithLifecycle()
    var selectedBucket by remember { mutableStateOf(SmartBucket.ALL) }
    var selectedTag by remember { mutableStateOf<String?>(null) }

    val availableTags = remember(files) {
        files.flatMap { it.tags }.distinct().sorted()
    }

    val filteredFiles = remember(files, selectedBucket, selectedTag) {
        files.filter { file ->
            file.matchesSmartBucket(selectedBucket) &&
                (selectedTag == null || file.tags.any { it.equals(selectedTag, ignoreCase = true) })
        }
    }

    val summaryBuckets = remember {
        listOf(
            SmartBucket.IMAGES,
            SmartBucket.VIDEOS,
            SmartBucket.PDF,
            SmartBucket.DOCUMENTS,
            SmartBucket.APK,
            SmartBucket.AUDIO
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CloudToolsTopBar(
                title = "Smart Categories",
                subtitle = "${files.size} cloud files organized automatically",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 6 Category summary cards (2 per row)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summaryBuckets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { bucket ->
                                val bucketFiles = files.filter { it.matchesSmartBucket(bucket) }
                                val totalBytes = bucketFiles.sumOf { it.sizeBytes }
                                val isSelected = selectedBucket == bucket
                                NexaGlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable {
                                            selectedBucket = if (isSelected) SmartBucket.ALL else bucket
                                        }
                                        .testTag("smart_cat_${bucket.name.lowercase()}"),
                                    elevation = if (isSelected) 10.dp else 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(bucket.tint.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = bucket.icon,
                                                contentDescription = bucket.label,
                                                tint = bucket.tint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bucket.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = "${bucketFiles.size} • ${FileUtils.formatBytes(totalBytes)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Category filter pills + Custom tags chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartBucket.entries.forEach { bucket ->
                        FilterChip(
                            selected = selectedBucket == bucket,
                            onClick = { selectedBucket = bucket },
                            label = { Text(bucket.label) }
                        )
                    }
                }
            }

            if (availableTags.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Tags & Labels",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedTag == null,
                                onClick = { selectedTag = null },
                                label = { Text("All tags") }
                            )
                            availableTags.forEach { tag ->
                                FilterChip(
                                    selected = selectedTag.equals(tag, ignoreCase = true),
                                    onClick = {
                                        selectedTag = if (selectedTag.equals(tag, ignoreCase = true)) null else tag
                                    },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredFiles.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "No matching files",
                        subtitle = "Upload files to Telegram Cloud or pick a different category/tag filter."
                    )
                }
            } else {
                items(filteredFiles, key = { it.uuid }) { file ->
                    val localCached = file.localCachedPath?.takeIf { File(it).exists() }
                    NexaGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                if (localCached != null) {
                                    if (file.category == FileCategory.IMAGES) {
                                        onOpenImageViewer(localCached, file.displayName, file.uuid)
                                    } else {
                                        onOpenInAppFileViewer(localCached, file.displayName, file.mimeType, file.uuid)
                                    }
                                } else {
                                    viewModel.downloadFile(file)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileTypeBadge(
                                mimeType = file.mimeType,
                                fileName = file.displayName,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val tagSuffix = if (file.tags.isNotEmpty()) {
                                    " • ${file.tags.joinToString(" ") { "#$it" }}"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "${FileUtils.formatBytes(file.sizeBytes)}$tagSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (localCached == null) {
                                IconButton(
                                    onClick = { viewModel.downloadFile(file) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = "Download ${file.displayName}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityTimelineScreen(
    onBack: () -> Unit,
    viewModel: CloudToolsViewModel = hiltViewModel()
) {
    val events by viewModel.activityTimeline.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CloudToolsTopBar(
                title = "File Activity Timeline",
                subtitle = "Uploads, downloads, renames, moves & versions",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (events.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Outlined.History,
                        title = "No file activity yet",
                        subtitle = "Every upload, download, rename, tag update, or version restore appears here."
                    )
                }
            } else {
                items(events, key = { it.id }) { event ->
                    NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = event.actionType.replace('_', ' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = FileUtils.formatDateTime(event.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = event.targetName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val detailText = buildString {
                                    append(event.deviceName)
                                    if (event.details.isNotBlank()) {
                                        append(" • ")
                                        append(event.details)
                                    }
                                }
                                Text(
                                    text = detailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CloudReconciliationScreen(
    onBack: () -> Unit,
    viewModel: CloudToolsViewModel = hiltViewModel()
) {
    val report by viewModel.reconciliationReport.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CloudToolsTopBar(
                title = "Cloud Reconciliation",
                subtitle = "Compare local index with Telegram Cloud",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Telegram Cloud Integrity Audit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Scans your active Telegram storage destination via TDLib to restore missing cloud items and spot local metadata records whose Telegram messages were deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { viewModel.reconcileCloud() },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_reconciliation_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Run Cloud Integrity Check", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (report != null) {
                val r = report!!
                item {
                    NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Audit Summary",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPill("Checked", r.checkedTelegramCount.toString(), Modifier.weight(1f))
                                StatPill("Matched", r.matchedCount.toString(), Modifier.weight(1f))
                                StatPill("Restored", r.restoredCount.toString(), Modifier.weight(1f))
                                StatPill("Orphaned", r.orphanedLocalFiles.size.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (r.orphanedLocalFiles.isEmpty()) {
                    item {
                        NexaEmptyState(
                            icon = Icons.Outlined.CloudDone,
                            title = "Index matches Telegram Cloud",
                            subtitle = "No orphaned local metadata records were detected."
                        )
                    }
                } else {
                    item {
                        Button(
                            onClick = { viewModel.removeOrphanedMetadata(r.orphanedLocalFiles) },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remove_orphaned_metadata_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove Orphaned Metadata (${r.orphanedLocalFiles.size})")
                        }
                    }

                    items(r.orphanedLocalFiles, key = { it.uuid }) { orphan ->
                        NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FileTypeBadge(
                                    mimeType = orphan.mimeType,
                                    fileName = orphan.displayName,
                                    size = 40.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = orphan.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${FileUtils.formatBytes(orphan.sizeBytes)} • Msg #${orphan.telegramMessageId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AutomationRulesScreen(
    onBack: () -> Unit,
    viewModel: CloudToolsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val rules by viewModel.automationRules.collectAsStateWithLifecycle()
    val folders by viewModel.allFolders.collectAsStateWithLifecycle()

    var pendingTreeUri by remember { mutableStateOf<Uri?>(null) }
    var ruleNameInput by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf(CloudFile.ROOT_FOLDER_ID) }
    var wifiOnlyInput by remember { mutableStateOf(true) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val label = SafTreeHelper.getTreeDisplayName(context, uri)
            ruleNameInput = "Sync $label"
            selectedFolderId = CloudFile.ROOT_FOLDER_ID
            wifiOnlyInput = true
            pendingTreeUri = uri
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CloudToolsTopBar(
                title = "Smart Automation Rules",
                subtitle = "Background folder backup rules",
                onBack = onBack,
                trailing = {
                    CircleIconButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Add automation rule",
                        onClick = { folderPicker.launch(null) },
                        modifier = Modifier.testTag("add_automation_rule_button")
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { folderPicker.launch(null) },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_automation_folder_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Folder", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.runAutomationNow() },
                        enabled = rules.any { it.enabled },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_automation_now_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run All Now", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Outlined.Rule,
                        title = "No automation rules",
                        subtitle = "Pick a local folder to automatically back up new files to Telegram Cloud."
                    )
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    val targetFolderName = remember(folders, rule.targetFolderId) {
                        if (rule.targetFolderId == CloudFile.ROOT_FOLDER_ID) {
                            "Cloud Root"
                        } else {
                            folders.firstOrNull { it.id == rule.targetFolderId }?.name ?: "Cloud Root"
                        }
                    }
                    NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val lastRunText = if (rule.lastRunAt > 0L) {
                                    "Last run ${FileUtils.formatDateTime(rule.lastRunAt)}"
                                } else {
                                    "Not run yet"
                                }
                                Text(
                                    text = "Target: $targetFolderName • ${if (rule.wifiOnly) "Wi-Fi only" else "Any network"} • $lastRunText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { viewModel.toggleAutomationRule(rule) }
                            )
                            IconButton(
                                onClick = { viewModel.deleteAutomationRule(rule) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${rule.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTreeUri?.let { chosenUri ->
        AlertDialog(
            onDismissRequest = { pendingTreeUri = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Create Backup Rule", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = ruleNameInput,
                        onValueChange = { ruleNameInput = it },
                        label = { Text("Rule name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Destination cloud folder",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFolderId == CloudFile.ROOT_FOLDER_ID,
                            onClick = { selectedFolderId = CloudFile.ROOT_FOLDER_ID },
                            label = { Text("Cloud Root") }
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = folder.id },
                                label = { Text(folder.name) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Wi-Fi only uploads", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = wifiOnlyInput,
                            onCheckedChange = { wifiOnlyInput = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createAutomationRule(
                            name = ruleNameInput,
                            sourceUri = chosenUri.toString(),
                            targetFolderId = selectedFolderId,
                            wifiOnly = wifiOnlyInput
                        )
                        pendingTreeUri = null
                    },
                    shape = CircleShape
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTreeUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SecurityAndBackupScreen(
    onBack: () -> Unit,
    viewModel: CloudToolsViewModel = hiltViewModel()
) {
    val loginEvents by viewModel.loginActivity.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CloudToolsTopBar(
                title = "Security & JSON Backup",
                subtitle = "Auth audit log & portable metadata snapshot",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexaGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Metadata Backup & Restore",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Export or restore your NexaCloud folders, file index tags, and automation rules as a portable JSON file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    exportLauncher.launch("nexacloud_backup_${System.currentTimeMillis()}.json")
                                },
                                enabled = !isBusy,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_json_backup_button")
                            ) {
                                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    importLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                enabled = !isBusy,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_json_backup_button")
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sign-In & Security Log (${loginEvents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (loginEvents.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearLoginActivity() }) {
                            Text("Clear Log")
                        }
                    }
                }
            }

            if (loginEvents.isEmpty()) {
                item {
                    NexaEmptyState(
                        icon = Icons.Outlined.Security,
                        title = "No recorded sign-in events",
                        subtitle = "Google / Gmail authentication attempts and warnings appear here."
                    )
                }
            } else {
                items(loginEvents, key = { it.id }) { event ->
                    val accent = if (event.isSuspicious) NexaError else NexaSuccess
                    NexaGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (event.isSuspicious) {
                                    Modifier.border(1.dp, NexaError.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (event.isSuspicious) Icons.Outlined.WarningAmber else Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${event.provider} • ${event.status}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (event.isSuspicious) NexaError else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${event.accountLabel} • ${event.deviceName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = FileUtils.formatDateTime(event.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
