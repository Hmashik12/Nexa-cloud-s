package com.hmashik.nexacloud.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.CreateFolderDialog
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.HomeScreenSkeleton
import com.hmashik.nexacloud.ui.components.Nexa3DFolderIcon
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.StorageCleanupSuggestionCard
import com.hmashik.nexacloud.ui.components.TopBarTransferShortcutButton
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.screens.people.FaceScanProgressDialog
import com.hmashik.nexacloud.ui.screens.people.PersonCoverAvatar
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaAudioOrange
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaImageGreen
import com.hmashik.nexacloud.ui.theme.NexaObsidianContainer
import com.hmashik.nexacloud.ui.theme.NexaPurpleAccent
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.ui.theme.parseFolderColor
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File
import java.util.Calendar

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenCloudFolder: (String) -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenDeviceLibrary: (String) -> Unit,
    onOpenStorageAnalyzer: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    onOpenMediaUploadBrowser: (targetFolderId: String) -> Unit = {},
    onOpenTransfers: () -> Unit = {},
    onOpenPeopleAlbums: () -> Unit = {},
    onOpenPeopleAlbumDetail: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDeviceStorage()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val uploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.uploadFiles(uris)
    }

    val folderUploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) viewModel.uploadFolderTree(treeUri)
    }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showUploadMenu by remember { mutableStateOf(false) }
    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var confirmCleanupAction by remember { mutableStateOf<String?>(null) }

    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val greeting = remember(strings) {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> strings.goodMorning
            in 12..16 -> strings.goodAfternoon
            else -> strings.goodEvening
        }
    }

    val tgProfile = state.telegramProfile
    val displayName = tgProfile?.firstName?.takeIf { it.isNotBlank() }
        ?: tgProfile?.fullName
        ?: "NexaCloud"

    if (state.isLoading) {
        HomeScreenSkeleton(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Greeting + Connected Telegram Profile Photo (Enlarged 58.dp avatar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TopBarTransferShortcutButton(
                        activeCount = state.activeTransferCount,
                        onClick = onOpenTransfers
                    )
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable { onOpenSettings() }
                            .testTag("home_profile_settings")
                    ) {
                        val photoFile = tgProfile?.profilePhotoPath?.let { File(it) }?.takeIf { it.exists() }
                        if (photoFile != null) {
                            Image(
                                painter = rememberAsyncImagePainter(model = photoFile),
                                contentDescription = "Telegram Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = "Profile & Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .align(Alignment.BottomEnd)
                                .offset(x = (-1).dp, y = (-1).dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(if (tgProfile != null) NexaSuccess else MaterialTheme.colorScheme.error)
                        )
                    }
                }
            }
        }

        // Pill Search Bar
        item {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(CircleShape)
                    .clickable { onOpenSearch("ALL") }
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = NexaChiselIcons.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.searchHint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Style-Aware Telegram Cloud Hero Card
        item {
            val isMaterial3 = tokens.style == AppUiStyle.MATERIAL_3
            val heroShape = RoundedCornerShape((tokens.cardCornerRadius + 4.dp).coerceAtLeast(20.dp))
            val heroTextColor = if (isMaterial3) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
            val heroSubtextColor = heroTextColor.copy(alpha = 0.76f)
            val heroTileBg = if (isMaterial3) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            } else if (tokens.style == AppUiStyle.LIQUID_GLASS) {
                Color.White.copy(alpha = 0.14f)
            } else {
                Color(0xFF202A3E)
            }
            val heroTileTextColor = if (isMaterial3) MaterialTheme.colorScheme.onSurface else Color.White
            val heroBgBrush = when (tokens.style) {
                AppUiStyle.MATERIAL_3 -> Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
                AppUiStyle.LIQUID_GLASS -> Brush.linearGradient(
                    listOf(
                        Color(0xFF15243D).copy(alpha = 0.90f),
                        Color(0xFF0E182B).copy(alpha = 0.94f)
                    )
                )
                AppUiStyle.NEXA_PREMIUM -> Brush.linearGradient(
                    listOf(
                        Color(0xFF141B2D),
                        Color(0xFF1A2540)
                    )
                )
            }
            val heroBorder = if (isMaterial3) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else if (tokens.style == AppUiStyle.LIQUID_GLASS) {
                BorderStroke(
                    1.25.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.36f),
                            NexaTelegramBlue.copy(alpha = 0.38f)
                        )
                    )
                )
            } else {
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.20f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                    )
                )
            }

            Surface(
                shape = heroShape,
                color = Color.Transparent,
                shadowElevation = if (isMaterial3) 2.dp else 12.dp,
                border = heroBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
            ) {
                Column(
                    modifier = Modifier
                        .background(heroBgBrush)
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NexaTelegramBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .size(19.dp)
                                    .graphicsLayer { rotationZ = -35f }
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = strings.telegramCloud,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = heroTextColor
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${state.totalCloudFiles}",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold,
                            color = heroTextColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.totalCloudFiles == 1) "file" else "files",
                            style = MaterialTheme.typography.titleMedium,
                            color = heroSubtextColor,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Text(
                        text = "in ${state.totalCloudFolders} ${if (state.totalCloudFolders == 1) "folder" else "folders"} • safe in your account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = heroSubtextColor
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            HeroActionTile(
                                icon = Icons.Outlined.Upload,
                                label = "Upload",
                                tileColor = heroTileBg,
                                contentColor = heroTileTextColor,
                                cornerRadius = tokens.tileCornerRadius,
                                onClick = { showUploadMenu = true },
                                modifier = Modifier.fillMaxWidth().testTag("home_hero_upload")
                            )
                            DropdownMenu(
                                expanded = showUploadMenu,
                                onDismissRequest = { showUploadMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Photos & Videos") },
                                    leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        showUploadMenu = false
                                        onOpenMediaUploadBrowser(CloudFile.ROOT_FOLDER_ID)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Documents / Any File") },
                                    leadingIcon = { Icon(Icons.Outlined.InsertDriveFile, contentDescription = null) },
                                    onClick = {
                                        showUploadMenu = false
                                        uploadPicker.launch(arrayOf("*/*"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Upload Folder") },
                                    leadingIcon = { Icon(Icons.Outlined.DriveFolderUpload, contentDescription = null) },
                                    onClick = {
                                        showUploadMenu = false
                                        folderUploadPicker.launch(null)
                                    }
                                )
                            }
                        }
                        HeroActionTile(
                            icon = Icons.Outlined.CreateNewFolder,
                            label = "Folder",
                            tileColor = heroTileBg,
                            contentColor = heroTileTextColor,
                            cornerRadius = tokens.tileCornerRadius,
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.weight(1f).testTag("home_hero_folder")
                        )
                        HeroActionTile(
                            icon = Icons.Outlined.Sync,
                            label = if (state.isSyncing) "Syncing" else "Sync",
                            tileColor = if (state.isSyncing) NexaTelegramBlue.copy(alpha = 0.28f) else heroTileBg,
                            contentColor = heroTileTextColor,
                            cornerRadius = tokens.tileCornerRadius,
                            isSpinning = state.isSyncing,
                            onClick = { viewModel.syncCloudNow() },
                            modifier = Modifier.weight(1f).testTag("home_hero_sync")
                        )
                    }
                }
            }
        }

        // Near-Capacity Storage Cleanup Suggestion Card
        state.cleanupSuggestion?.let { suggestion ->
            if (suggestion.shouldSuggestCleanup) {
                item {
                    StorageCleanupSuggestionCard(
                        suggestion = suggestion,
                        onCleanDuplicates = {
                            if (state.confirmBeforeDeleting) {
                                confirmCleanupAction = "duplicates"
                            } else {
                                viewModel.cleanDuplicateCloudFiles()
                            }
                        },
                        onClearLargeOfflineCache = {
                            if (state.confirmBeforeDeleting) {
                                confirmCleanupAction = "cache"
                            } else {
                                viewModel.clearLargeOfflineCache()
                            }
                        }
                    )
                }
            }
        }

        // Folders horizontal section + New folder card with 3D folder icons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.folders,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${state.totalCloudFolders}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.rootFolders, key = { it.id }) { folder ->
                        val count = state.folderFileCounts[folder.id] ?: 0
                        val tint = parseFolderColor(folder.colorHex)
                        NexaGlassCard(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            onClick = { onOpenCloudFolder(folder.id) },
                            modifier = Modifier.size(width = 175.dp, height = 162.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Nexa3DFolderIcon(color = tint, size = 88.dp, iconName = folder.iconName)
                                Column {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$count ${if (count == 1) "file" else "files"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Box(
                            modifier = Modifier
                                .size(width = 164.dp, height = 162.dp)
                                .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(tokens.cardCornerRadius)
                                )
                                .clickable { showCreateFolderDialog = true }
                                .padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                }
                                Text(
                                    text = "New folder",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Library Grouped Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.library,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        LibraryMenuRow(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = "Photos & videos",
                            subtitle = "On this phone",
                            onClick = { onOpenDeviceLibrary("PHOTOS_VIDEOS") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        LibraryMenuRow(
                            icon = Icons.Outlined.LibraryMusic,
                            title = "Music",
                            subtitle = "Songs, albums, playlists",
                            onClick = { onOpenDeviceLibrary("MUSIC") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        LibraryMenuRow(
                            icon = Icons.Outlined.Lock,
                            title = "Private Vault",
                            subtitle = "PIN & fingerprint protected",
                            onClick = onOpenPrivateVault
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        LibraryMenuRow(
                            icon = Icons.Outlined.StarOutline,
                            title = "Starred",
                            subtitle = "Cloud and device",
                            onClick = { onOpenDeviceLibrary("STARRED") }
                        )
                    }
                }
            }
        }

        // People & Faces On-Device Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "People & Faces",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${state.peopleAlbums.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        androidx.compose.material3.TextButton(
                            onClick = { viewModel.rescanPeopleAlbums() },
                            modifier = Modifier.testTag("home_people_scan_btn")
                        ) {
                            Text(if (state.peopleAlbums.isEmpty()) "Scan" else "Rescan")
                        }
                        androidx.compose.material3.TextButton(
                            onClick = onOpenPeopleAlbums,
                            modifier = Modifier.testTag("home_people_manage_btn")
                        ) {
                            Text("Manage")
                        }
                    }
                }

                if (state.peopleAlbums.isEmpty()) {
                    NexaGlassCard(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        onClick = { viewModel.rescanPeopleAlbums() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_people_empty_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Face,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "On-Device People Albums",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap to group photos locally by face. Never uploaded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.peopleAlbums, key = { it.id }) { album ->
                            NexaGlassCard(
                                shape = RoundedCornerShape(tokens.cardCornerRadius),
                                onClick = { onOpenPeopleAlbumDetail(album.id) },
                                modifier = Modifier
                                    .width(114.dp)
                                    .testTag("home_person_card_${album.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PersonCoverAvatar(
                                        coverUri = album.coverImageUri,
                                        contentDescription = album.displayName,
                                        size = 64.dp
                                    )
                                    Text(
                                        text = album.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${album.photoCount} photo${if (album.photoCount == 1) "" else "s"}",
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

        // On this device pills + Real Phone Storage card
        item {
            val storage = state.deviceStorage
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.onThisDevice,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DeviceCountPill(
                        dotColor = NexaImageGreen,
                        label = "Images",
                        count = storage.imageCount,
                        onClick = { onOpenSearch("IMAGES") }
                    )
                    DeviceCountPill(
                        dotColor = NexaPurpleAccent,
                        label = "Videos",
                        count = storage.videoCount,
                        onClick = { onOpenSearch("VIDEOS") }
                    )
                    DeviceCountPill(
                        dotColor = NexaAudioOrange,
                        label = "Audio",
                        count = storage.audioCount,
                        onClick = { onOpenSearch("AUDIO") }
                    )
                }

                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    onClick = { onOpenStorageAnalyzer() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.phoneStorage,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${storage.usedPercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (storage.usedPercent / 100f).coerceIn(0f, 1f) },
                            color = if (storage.usedPercent >= 90) NexaError else NexaTelegramBlue,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${FileUtils.formatBytes(storage.usedBytes)} of ${FileUtils.formatBytes(storage.totalBytes)} used",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Recent in cloud grouped card
        if (state.recentCloudFiles.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.recentInCloud,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    NexaGlassCard(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            state.recentCloudFiles.forEachIndexed { idx, file ->
                                val thumbFile = remember(file.localCachedPath, file.thumbnailPath) {
                                    file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                        ?: file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                                }
                                val titleText = if (state.showFileExtensions) file.displayName else file.displayName.substringBeforeLast('.')
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                            if (cached != null) {
                                                if (file.category == FileCategory.IMAGES) {
                                                    onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                                                } else {
                                                    onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                                                }
                                            } else if (file.category == FileCategory.IMAGES) {
                                                downloadPromptFile = file
                                            } else {
                                                previewFile = file
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (thumbFile != null && file.category == FileCategory.IMAGES) {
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
                                            text = titleText,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = FileUtils.formatRelativeTime(file.uploadedAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleFavorite(file) }) {
                                        Icon(
                                            imageVector = if (file.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                            contentDescription = "Favorite",
                                            tint = if (file.isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (idx < state.recentCloudFiles.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 18.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            title = strings.newFolder,
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { name, colorHex, iconName ->
                showCreateFolderDialog = false
                viewModel.createFolder(name, colorHex, iconName)
            }
        )
    }

    downloadPromptFile?.let { file ->
        DownloadToViewDialog(
            file = file,
            onDismiss = { downloadPromptFile = null },
            onDownload = { viewModel.downloadFile(file) }
        )
    }

    previewFile?.let { file ->
        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        FilePreviewDialog(
            file = file,
            onDismiss = { previewFile = null },
            onDownload = { viewModel.downloadFile(file) },
            onOpenInAppViewer = cached?.let { local ->
                {
                    if (file.category == FileCategory.IMAGES) {
                        onOpenImageViewer(local.absolutePath, file.displayName, file.uuid)
                    } else {
                        onOpenInAppFileViewer(local.absolutePath, file.displayName, file.mimeType, file.uuid)
                    }
                }
            }
        )
    }

    confirmCleanupAction?.let { action ->
        val suggestion = state.cleanupSuggestion
        val title = if (action == "duplicates") "Remove duplicate cloud files?" else "Clear large offline cache?"
        val msg = if (action == "duplicates") {
            "Move ${suggestion?.duplicateExtraCount ?: 0} duplicate cloud file(s) (${FileUtils.formatBytes(suggestion?.duplicateReclaimableBytes ?: 0L)}) to Recycle Bin, keeping one copy of each?"
        } else {
            "Remove ${suggestion?.largeCachedFiles?.size ?: 0} large local offline copy(ies) (${FileUtils.formatBytes(suggestion?.largeCachedReclaimableBytes ?: 0L)}) from phone storage? Your cloud files remain safe in Telegram."
        }
        ConfirmDeleteDialog(
            title = title,
            message = msg,
            confirmLabel = if (action == "duplicates") "Clean Duplicates" else "Clear Cache",
            onDismiss = { confirmCleanupAction = null },
            onConfirm = {
                if (action == "duplicates") viewModel.cleanDuplicateCloudFiles()
                else viewModel.clearLargeOfflineCache()
            }
        )
    }

    state.faceScanProgress?.let { (scanned, total) ->
        FaceScanProgressDialog(scanned = scanned, total = total)
    }
}

@Composable
private fun HeroActionTile(
    icon: ImageVector,
    label: String,
    tileColor: Color = NexaObsidianContainer,
    contentColor: Color = Color.White,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    isSpinning: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spinTransition = rememberInfiniteTransition(label = "hero_sync_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hero_sync_angle"
    )
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = tileColor,
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        rotationZ = if (isSpinning) spinAngle else 0f
                    }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}

@Composable
private fun LibraryMenuRow(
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
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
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

@Composable
private fun DeviceCountPill(
    dotColor: Color,
    label: String,
    count: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
