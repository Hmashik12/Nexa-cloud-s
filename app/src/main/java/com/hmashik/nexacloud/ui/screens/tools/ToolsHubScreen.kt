package com.hmashik.nexacloud.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.ui.components.AppIconSlot
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.TopBarTransferShortcutButton
import com.hmashik.nexacloud.ui.components.appIcon
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.utils.FileUtils

@Composable
fun ToolsHubScreen(
    onOpenStorageAnalyzer: () -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenDuplicateFinder: () -> Unit,
    onOpenHiddenFiles: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenCompress: () -> Unit,
    onOpenExtract: () -> Unit,
    onOpenApkManager: () -> Unit,
    onOpenTransfers: () -> Unit = {},
    onOpenDocumentScanner: () -> Unit = {},
    onOpenSmartCategories: () -> Unit = {},
    onOpenActivityTimeline: () -> Unit = {},
    onOpenCloudReconciliation: () -> Unit = {},
    onOpenAutomationRules: () -> Unit = {},
    onOpenAppStorageManager: () -> Unit = {},
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val breakdown by viewModel.deviceBreakdown.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val uploadTasks by viewModel.uploadTasks.collectAsStateWithLifecycle()
    val downloadTasks by viewModel.downloadTasks.collectAsStateWithLifecycle()
    val activeTransfersCount = remember(uploadTasks, downloadTasks) {
        uploadTasks.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        } + downloadTasks.count {
            it.status == TransferStatus.RUNNING ||
                it.status == TransferStatus.QUEUED ||
                it.status == TransferStatus.WAITING_FOR_NETWORK
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshStorageBreakdown()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header (Matches Screenshot 4)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.tools,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Free up space and manage your files",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TopBarTransferShortcutButton(
                    activeCount = activeTransfersCount,
                    onClick = onOpenTransfers
                )
            }
        }

        // Style-Aware Storage Analyzer Hero Card
        item {
            val isM3 = tokens.style == AppUiStyle.MATERIAL_3
            val isLightNeu = tokens.style == AppUiStyle.FLAT_NEUMORPHISM && !tokens.isDark
            val isFlutterFlat = tokens.style == AppUiStyle.FLUTTER_FLAT
            val useLightHeroFg = isM3 || isLightNeu || (isFlutterFlat && !tokens.isDark)
            val heroShape = RoundedCornerShape((tokens.cardCornerRadius + 4.dp).coerceAtLeast(18.dp))
            val heroFg = if (useLightHeroFg) MaterialTheme.colorScheme.onSurface else Color.White
            val heroSub = heroFg.copy(alpha = 0.74f)
            val badgeBg = when {
                isM3 -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                isLightNeu -> Color(0xFFE1E8F3)
                isFlutterFlat && !tokens.isDark -> Color(0xFFE0F2FE)
                isFlutterFlat && tokens.isDark -> Color(0xFF213049)
                tokens.style == AppUiStyle.FLAT_NEUMORPHISM && tokens.isDark -> Color(0xFF26334A)
                else -> Color(0xFF202A3E)
            }
            val badgeFg = if (useLightHeroFg) MaterialTheme.colorScheme.primary else Color.White
            val heroBg = when (tokens.style) {
                AppUiStyle.MATERIAL_3 -> Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer)
                )
                AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
                    listOf(Color(0xFF15243D).copy(alpha = 0.90f), Color(0xFF0E182B).copy(alpha = 0.94f))
                )
                AppUiStyle.FULL_GLASSMORPHISM -> Brush.linearGradient(
                    listOf(
                        Color(0xFF0E1733),
                        Color(0xFF1E1B4B),
                        Color(0xFF0C2E4E)
                    )
                )
                AppUiStyle.NEXA_PREMIUM -> Brush.linearGradient(
                    listOf(Color(0xFF141B2D), Color(0xFF1A2540))
                )
                AppUiStyle.FLAT_NEUMORPHISM -> if (tokens.isDark) {
                    Brush.linearGradient(listOf(Color(0xFF212B3E), Color(0xFF1A2232)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFFF5F8FD), Color(0xFFEBEEF6)))
                }
                AppUiStyle.FLUTTER_FLAT -> if (tokens.isDark) {
                    Brush.linearGradient(listOf(Color(0xFF182235), Color(0xFF182235)))
                } else {
                    Brush.linearGradient(listOf(Color.White, Color.White))
                }
            }
            val heroBorder = when (tokens.style) {
                AppUiStyle.MATERIAL_3 -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                AppUiStyle.FLUTTER_FLAT -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                AppUiStyle.FLAT_NEUMORPHISM -> BorderStroke(
                    1.25.dp,
                    Brush.linearGradient(listOf(tokens.borderTopColor, tokens.borderBottomColor))
                )
                else -> BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.22f), NexaTelegramBlue.copy(alpha = 0.35f))
                    )
                )
            }

            Surface(
                shape = heroShape,
                color = Color.Transparent,
                shadowElevation = when (tokens.style) {
                    AppUiStyle.FLUTTER_FLAT -> 0.dp
                    AppUiStyle.MATERIAL_3 -> 2.dp
                    AppUiStyle.FLAT_NEUMORPHISM -> 5.dp
                    else -> 12.dp
                },
                border = heroBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
                    .clickable { onOpenStorageAnalyzer() }
            ) {
                Column(
                    modifier = Modifier
                        .background(heroBg)
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DataUsage,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.storageAnalyzer,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = heroFg
                            )
                            Text(
                                text = "See what's using space",
                                style = MaterialTheme.typography.bodySmall,
                                color = heroSub
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Open storage analyzer",
                                tint = badgeFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = FileUtils.formatBytes(breakdown.usedBytes),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = heroFg
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "of ${FileUtils.formatBytes(breakdown.totalBytes)} used",
                                style = MaterialTheme.typography.bodyMedium,
                                color = heroSub,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        Text(
                            text = "${breakdown.usedPercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = heroFg
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (breakdown.usedPercent / 100f).coerceIn(0f, 1f) },
                        color = heroFg,
                        trackColor = heroFg.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Clean up grouped card (Matches Screenshots 4 & 5)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Clean up",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        ToolsMenuRow(
                            icon = Icons.Outlined.InsertDriveFile,
                            title = "Large files",
                            subtitle = "Files over 50 MB, biggest first",
                            onClick = onOpenLargeFiles
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.DUPLICATES),
                            title = "Duplicates",
                            subtitle = "Identical copies taking extra space",
                            onClick = onOpenDuplicateFinder
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.TRASH),
                            title = "Recycle bin",
                            subtitle = "Restore or permanently delete",
                            onClick = onOpenRecycleBin
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.CLEANUP),
                            title = strings.storageManagerLabel,
                            subtitle = strings.storageManagerSubtitle,
                            onClick = onOpenAppStorageManager
                        )
                    }
                }
            }
        }

        // Files grouped card (Matches Screenshot 5)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Files",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.TRANSFER),
                            title = "Transfers & Queue",
                            subtitle = if (activeTransfersCount > 0) "$activeTransfersCount active • Live speed & ETA" else "Uploads, downloads & transfer history",
                            onClick = onOpenTransfers
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.DOWNLOAD),
                            title = "Downloads",
                            subtitle = "Open your Downloads folder",
                            onClick = onOpenDownloads
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.VisibilityOff,
                            title = "Hidden files",
                            subtitle = "Dot-files and hidden folders",
                            onClick = onOpenHiddenFiles
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.Archive,
                            title = "Compress",
                            subtitle = "Zip files into Downloads",
                            onClick = onOpenCompress
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.Unarchive,
                            title = "Extract",
                            subtitle = "Unpack zip archives into Downloads",
                            onClick = onOpenExtract
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.Android,
                            title = "Apps",
                            subtitle = "Installed apps, info and APK sharing",
                            onClick = onOpenApkManager
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = appIcon(AppIconSlot.SCANNER),
                            title = "Scan Document → PDF",
                            subtitle = "Capture multi-page camera scans & save as PDF",
                            onClick = onOpenDocumentScanner
                        )
                    }
                }
            }
        }

        // Smart Cloud Tools grouped card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Smart Cloud Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        ToolsMenuRow(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "Smart Categories",
                            subtitle = "Images, Videos, PDF, Docs, APK, Audio & custom tags",
                            onClick = onOpenSmartCategories
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.History,
                            title = "Activity Timeline",
                            subtitle = "Full audit feed of uploads, downloads & versions",
                            onClick = onOpenActivityTimeline
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.CloudSync,
                            title = "Cloud Reconciliation",
                            subtitle = "Compare local index with Telegram Cloud groups",
                            onClick = onOpenCloudReconciliation
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ToolsMenuRow(
                            icon = Icons.Outlined.Rule,
                            title = "Automation Rules",
                            subtitle = "Background folder backup rules & Wi-Fi controls",
                            onClick = onOpenAutomationRules
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
