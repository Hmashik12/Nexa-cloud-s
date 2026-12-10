package com.hmashik.nexacloud.ui.screens.telegram

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.ui.components.CloudFileCompactRow
import com.hmashik.nexacloud.ui.components.CloudFileDetailsRow
import com.hmashik.nexacloud.ui.components.CloudFileGridCard
import com.hmashik.nexacloud.ui.components.CloudFileListRow
import com.hmashik.nexacloud.ui.components.CloudGallerySearchBar
import com.hmashik.nexacloud.ui.components.CloudScreenSkeleton
import com.hmashik.nexacloud.ui.components.CloudSortMenuButton
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.ConfirmDeleteFolderDialog
import com.hmashik.nexacloud.ui.components.CreateFolderDialog
import com.hmashik.nexacloud.ui.components.DeleteProgressDialog
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.EditFolderAppearanceDialog
import com.hmashik.nexacloud.ui.components.FileDetailsDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.FileVersionHistoryDialog
import com.hmashik.nexacloud.ui.components.FolderListRow
import com.hmashik.nexacloud.ui.components.ManageTagsDialog
import com.hmashik.nexacloud.ui.components.MoveDestinationDialog
import com.hmashik.nexacloud.ui.components.Nexa3DFolderIcon
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.RenameItemDialog
import com.hmashik.nexacloud.ui.components.StorageCleanupSuggestionCard
import com.hmashik.nexacloud.ui.components.StorageQuotaDashboardWidget
import com.hmashik.nexacloud.ui.components.TopBarTransferShortcutButton
import com.hmashik.nexacloud.ui.components.UploadProgressRing
import com.hmashik.nexacloud.ui.components.ViewModeSelectorButton
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.components.Nexa3DGlassFab
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.components.nexaThreeSecondHoldMenu
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.parseFolderColor
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun TelegramScreen(
    initialFolderId: String = CloudFile.ROOT_FOLDER_ID,
    onOpenAuth: () -> Unit,
    onOpenSearch: (cloudOnly: Boolean) -> Unit,
    onOpenCloudGallery: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenDocumentScanner: () -> Unit = {},
    onOpenLinkedChats: (initialChatId: Long) -> Unit = {},
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    onOpenMediaUploadBrowser: (targetFolderId: String) -> Unit = {},
    viewModel: TelegramViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val showScrollFab by remember { derivedStateOf { gridState.firstVisibleItemIndex >= 2 } }
    val inSelectionMode = state.selectedFileIds.isNotEmpty()
    val syncSpinTransition = rememberInfiniteTransition(label = "cloud_header_sync_spin")
    val syncAngle by syncSpinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cloud_header_sync_angle"
    )

    LaunchedEffect(initialFolderId) {
        if (initialFolderId != CloudFile.ROOT_FOLDER_ID) {
            viewModel.openFolder(initialFolderId)
        }
    }

    BackHandler(enabled = inSelectionMode || state.currentFolderId != CloudFile.ROOT_FOLDER_ID) {
        if (inSelectionMode) {
            viewModel.clearSelection()
        } else {
            viewModel.navigateUpFolder()
        }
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
    var showLinkConversationSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showUploadMenu by remember { mutableStateOf(false) }
    var showFabMenu by remember { mutableStateOf(false) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }

    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var detailsFile by remember { mutableStateOf<CloudFile?>(null) }
    var renameFileTarget by remember { mutableStateOf<CloudFile?>(null) }
    var moveFileTarget by remember { mutableStateOf<CloudFile?>(null) }
    var renameFolderTarget by remember { mutableStateOf<CloudFolder?>(null) }
    var moveFolderTarget by remember { mutableStateOf<CloudFolder?>(null) }
    var editAppearanceFolderTarget by remember { mutableStateOf<CloudFolder?>(null) }
    var confirmDeleteFile by remember { mutableStateOf<CloudFile?>(null) }
    var confirmDeleteFolder by remember { mutableStateOf<CloudFolder?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmCleanupAction by remember { mutableStateOf<String?>(null) }
    var tagsTargetFile by remember { mutableStateOf<CloudFile?>(null) }
    var versionTargetFile by remember { mutableStateOf<CloudFile?>(null) }

    val currentFolderObj = remember(state.allFolders, state.currentFolderId) {
        state.allFolders.find { it.id == state.currentFolderId }
    }

    val breadcrumbs = remember(state.allFolders, state.currentFolderId, strings.rootBreadcrumb) {
        val byId = state.allFolders.associateBy { it.id }
        val chain = mutableListOf<Pair<String, String>>()
        val visited = hashSetOf<String>()
        var cursorId = state.currentFolderId
        while (cursorId != CloudFile.ROOT_FOLDER_ID && visited.add(cursorId)) {
            val folder = byId[cursorId] ?: break
            chain.add(folder.id to folder.name)
            cursorId = folder.parentId
        }
        chain.reverse()
        listOf(CloudFile.ROOT_FOLDER_ID to strings.rootBreadcrumb) + chain
    }

    val tgProfile = (state.authStep as? TelegramAuthStep.Ready)?.profile

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(if (state.viewMode == ViewMode.GRID) 2 else 1),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Top icon buttons row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.currentFolderId != CloudFile.ROOT_FOLDER_ID) {
                        CircleIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back folder",
                            onClick = { viewModel.navigateUpFolder() }
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleIconButton(
                            icon = NexaChiselIcons.Search,
                            contentDescription = "Search cloud",
                            onClick = { onOpenSearch(true) }
                        )
                        CircleIconButton(
                            icon = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Cloud Gallery",
                            onClick = onOpenCloudGallery,
                            testTag = "cloud_gallery_btn"
                        )
                        CloudSortMenuButton(
                            currentField = state.sortField,
                            currentOrder = state.sortOrder,
                            onSelectSort = { field, order -> viewModel.setSort(field, order) },
                            showLabelChip = false
                        )
                        ViewModeSelectorButton(
                            currentMode = state.viewMode,
                            onSelectMode = { viewModel.setViewMode(it) },
                            containerColor = MaterialTheme.colorScheme.surface,
                            testTag = "cloud_view_mode_btn"
                        )
                        Box {
                            CircleIconButton(
                                icon = Icons.Outlined.MoreHoriz,
                                contentDescription = "More Cloud actions",
                                onClick = { showMoreMenu = true },
                                testTag = "cloud_more_menu"
                            )
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Upload Photos & Videos") },
                                    leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        if (tgProfile == null) onOpenAuth()
                                        else onOpenMediaUploadBrowser(state.currentFolderId)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Upload Folder") },
                                    leadingIcon = { Icon(Icons.Outlined.DriveFolderUpload, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        if (tgProfile == null) onOpenAuth()
                                        else folderUploadPicker.launch(null)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan Document -> PDF") },
                                    leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenDocumentScanner()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Link a conversation") },
                                    leadingIcon = { Icon(Icons.Outlined.Forum, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showLinkConversationSheet = true
                                        viewModel.loadTelegramChatsForLinking()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Linked Chats (${state.linkedChats.size})") },
                                    leadingIcon = { Icon(Icons.Outlined.Forum, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenLinkedChats(0L)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Select Multiple Files") },
                                    leadingIcon = { Icon(Icons.Outlined.SelectAll, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.selectAllInCurrentFolder()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cloud Sync") },
                                    leadingIcon = { Icon(Icons.Outlined.Sync, contentDescription = null) },
                                    onClick = { showMoreMenu = false; viewModel.syncCloudNow() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Private Vault") },
                                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onOpenPrivateVault() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Transfers") },
                                    leadingIcon = { Icon(Icons.Outlined.CloudUpload, contentDescription = null) },
                                    onClick = { showMoreMenu = false; onOpenTransfers() }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(if (tgProfile != null) "Switch / Reconnect Telegram" else "Connect Telegram") },
                                    onClick = { showMoreMenu = false; onOpenAuth() }
                                )
                            }
                        }
                    }
                }
            }

            // Large "Cloud" Header + green dot + Telegram user name + Real-time Search + Storage Dashboard Widget
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentFolderObj?.name ?: strings.navCloud,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable {
                                    if (tgProfile == null) onOpenAuth() else viewModel.syncCloudNow()
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (tgProfile != null) NexaSuccess else MaterialTheme.colorScheme.error)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tgProfile?.let { "${it.fullName} • ${state.storageDestinationTitle}" }
                                        ?: "Tap to connect Telegram Cloud",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (state.isSyncing) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = nexaSurfaceBorder(),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (tgProfile == null) onOpenAuth() else viewModel.syncCloudNow()
                                    }
                                    .testTag("cloud_sync_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = if (state.isSyncing) "Syncing Cloud" else "Sync Cloud",
                                        tint = if (state.isSyncing) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier
                                            .size(21.dp)
                                            .graphicsLayer {
                                                rotationZ = if (state.isSyncing) syncAngle else 0f
                                            }
                                    )
                                }
                            }
                            TopBarTransferShortcutButton(
                                activeCount = state.activeTransferCount,
                                onClick = onOpenTransfers
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("cloud_breadcrumbs"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        breadcrumbs.forEachIndexed { index, (nodeId, label) ->
                            val isCurrent = index == breadcrumbs.lastIndex
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (isCurrent) null else nexaSurfaceBorder(),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = !isCurrent) { viewModel.openFolder(nodeId) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                            if (!isCurrent) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (tgProfile == null) {
                        NexaGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = 8.dp,
                            onClick = onOpenAuth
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
                                        imageVector = Icons.AutoMirrored.Outlined.Send,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.graphicsLayer { rotationZ = -28f }
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Connect Telegram Cloud",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Sign in to upload & sync files in Telegram Cloud. Local tabs work without login.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onOpenAuth,
                                    shape = CircleShape
                                ) {
                                    Text("Login")
                                }
                            }
                        }
                    }

                    CloudGallerySearchBar(
                        query = state.searchQuery,
                        onQueryChange = { viewModel.setSearchQuery(it) },
                        placeholder = "Search cloud files by name or type…"
                    )

                    StorageQuotaDashboardWidget(
                        usedBytes = state.cloudUsedBytes,
                        quotaBytes = state.cloudQuotaBytes,
                        fileCount = state.allCloudFiles.size,
                        offlineCachedCount = state.offlineCachedCount,
                        onUpdateQuotaGb = { gb -> viewModel.setCloudQuotaGb(gb) }
                    )

                    state.cleanupSuggestion?.let { suggestion ->
                        if (suggestion.shouldSuggestCleanup) {
                            StorageCleanupSuggestionCard(
                                suggestion = suggestion,
                                onCleanDuplicates = {
                                    if (state.confirmBeforeDeleting) confirmCleanupAction = "duplicates"
                                    else viewModel.cleanDuplicateCloudFiles()
                                },
                                onClearLargeOfflineCache = {
                                    if (state.confirmBeforeDeleting) confirmCleanupAction = "cache"
                                    else viewModel.clearLargeOfflineCache()
                                }
                            )
                        }
                    }
                }
            }

            // Upload (black pill with picker menu) + New folder (surface pill)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Button(
                            onClick = {
                                if (tgProfile == null) onOpenAuth() else showUploadMenu = true
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("cloud_upload_button")
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.upload, fontWeight = FontWeight.SemiBold)
                        }
                        DropdownMenu(expanded = showUploadMenu, onDismissRequest = { showUploadMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Photos & Videos") },
                                leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    onOpenMediaUploadBrowser(state.currentFolderId)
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
                            DropdownMenuItem(
                                text = { Text("Scan Document -> PDF") },
                                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    onOpenDocumentScanner()
                                }
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(CircleShape)
                            .clickable { showCreateFolderDialog = true }
                            .testTag("cloud_new_folder_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.newFolder, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Active Uploading Progress Cards with circular progress ring + percentage
            if (state.activeUploadsList.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.uploadingLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        state.activeUploadsList.forEach { task ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = nexaSurfaceBorder(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UploadProgressRing(
                                        progressFraction = task.progress,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${FileUtils.formatBytes(task.uploadedBytes)} / ${FileUtils.formatBytes(task.totalBytes)} • ${FileUtils.formatSpeed(task.bytesPerSecond)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.cancelUpload(task.id) }) {
                                        Icon(Icons.Outlined.Cancel, contentDescription = "Cancel upload", tint = NexaError)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Folders Section
            if (state.childFolders.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.folders,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${state.childFolders.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(state.childFolders, key = { "fld_${it.id}" }) { folder ->
                    val count = state.allCloudFiles.count { it.folderId == folder.id }
                    val requestDeleteFolder = {
                        if (state.confirmBeforeDeleting) confirmDeleteFolder = folder
                        else viewModel.deleteFolderRecursively(folder)
                    }
                    if (state.viewMode == ViewMode.GRID) {
                        CloudFolderGridCard(
                            folder = folder,
                            fileCount = count,
                            onClick = { viewModel.openFolder(folder.id) },
                            onDownloadFolder = { viewModel.downloadFolder(folder) },
                            onEditAppearance = { editAppearanceFolderTarget = folder },
                            onRename = { renameFolderTarget = folder },
                            onMove = { moveFolderTarget = folder },
                            onDelete = requestDeleteFolder
                        )
                    } else {
                        FolderListRow(
                            folder = folder,
                            itemCountText = "$count ${if (count == 1) "file" else "files"}",
                            onClick = { viewModel.openFolder(folder.id) },
                            onRename = { renameFolderTarget = folder },
                            onMove = { moveFolderTarget = folder },
                            onDelete = requestDeleteFolder,
                            onDownloadFolder = { viewModel.downloadFolder(folder) },
                            onEditAppearance = { editAppearanceFolderTarget = folder }
                        )
                    }
                }
            }

            // Files Section
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.navFiles,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${state.filesInCurrentFolder.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.filesInCurrentFolder.isNotEmpty()) {
                        Text(
                            text = if (inSelectionMode) "Cancel" else "Select",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    if (inSelectionMode) viewModel.clearSelection()
                                    else viewModel.selectAllInCurrentFolder()
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if ((state.isInitialLoading || state.isSyncing) && state.filesInCurrentFolder.isEmpty() && state.childFolders.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CloudScreenSkeleton()
                }
            } else if (state.filesInCurrentFolder.isEmpty() && state.childFolders.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    NexaEmptyState(
                        icon = Icons.Outlined.CloudUpload,
                        title = "No Cloud Files Here",
                        subtitle = "Tap Upload to save files, photos, or folders directly to ${state.storageDestinationTitle}.",
                        actionLabel = "Upload Media",
                        onAction = { onOpenMediaUploadBrowser(state.currentFolderId) }
                    )
                }
            } else {
                items(state.filesInCurrentFolder, key = { "file_${it.uuid}" }) { file ->
                    val isSelected = file.uuid in state.selectedFileIds
                    val onTapItem: () -> Unit = {
                        if (inSelectionMode) {
                            viewModel.toggleFileSelection(file.uuid)
                        } else {
                            val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                            val isApk = file.category == FileCategory.APKS ||
                                file.mimeType == "application/vnd.android.package-archive" ||
                                file.displayName.endsWith(".apk", ignoreCase = true)

                            if (cached != null) {
                                if (isApk) {
                                    ApkInstallerHelper.installApkWithFeedback(context, cached)
                                } else if (file.category == FileCategory.IMAGES) {
                                    onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                                } else {
                                    onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                                }
                            } else if (file.category == FileCategory.IMAGES || isApk) {
                                downloadPromptFile = file
                            } else {
                                previewFile = file
                            }
                        }
                        Unit
                    }
                    val onLongTapItem = { viewModel.toggleFileSelection(file.uuid) }
                    val onShareItem: () -> Unit = {
                        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                        if (cached != null) {
                            runCatching {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cached)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = file.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share ${file.displayName}"))
                            }
                        } else {
                            downloadPromptFile = file
                        }
                    }
                    val onPreviewItem: () -> Unit = {
                        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                        if (cached != null) {
                            if (file.category == FileCategory.IMAGES) {
                                onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                            } else {
                                onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                            }
                        } else {
                            previewFile = file
                        }
                    }
                    val onDeleteItem: () -> Unit = {
                        if (state.confirmBeforeDeleting) confirmDeleteFile = file
                        else viewModel.deleteFile(file)
                    }

                    when (state.viewMode) {
                        ViewMode.GRID -> CloudFileGridCard(
                            file = file,
                            isSelected = isSelected,
                            selectionMode = inSelectionMode,
                            onClick = onTapItem,
                            onLongClick = onLongTapItem,
                            onPreview = onPreviewItem,
                            onDetails = { detailsFile = file },
                            onRename = { renameFileTarget = file },
                            onMove = { moveFileTarget = file },
                            onDownload = { viewModel.downloadFile(file) },
                            onShare = onShareItem,
                            onToggleFavorite = { viewModel.toggleFavorite(file) },
                            onToggleHidden = { viewModel.toggleHidden(file) },
                            onDelete = onDeleteItem,
                            onManageTags = { tagsTargetFile = file },
                            onVersionHistory = { versionTargetFile = file }
                        )
                        ViewMode.COMPACT -> CloudFileCompactRow(
                            file = file,
                            isSelected = isSelected,
                            selectionMode = inSelectionMode,
                            onClick = onTapItem,
                            onLongClick = onLongTapItem,
                            onToggleFavorite = { viewModel.toggleFavorite(file) },
                            onPreview = onPreviewItem,
                            onDetails = { detailsFile = file },
                            onRename = { renameFileTarget = file },
                            onMove = { moveFileTarget = file },
                            onDownload = { viewModel.downloadFile(file) },
                            onShare = onShareItem,
                            onToggleHidden = { viewModel.toggleHidden(file) },
                            onDelete = onDeleteItem,
                            onManageTags = { tagsTargetFile = file },
                            onVersionHistory = { versionTargetFile = file }
                        )
                        ViewMode.DETAILS -> CloudFileDetailsRow(
                            file = file,
                            isSelected = isSelected,
                            selectionMode = inSelectionMode,
                            onClick = onTapItem,
                            onLongClick = onLongTapItem,
                            onPreview = onPreviewItem,
                            onDetails = { detailsFile = file },
                            onRename = { renameFileTarget = file },
                            onMove = { moveFileTarget = file },
                            onDownload = { viewModel.downloadFile(file) },
                            onShare = onShareItem,
                            onToggleFavorite = { viewModel.toggleFavorite(file) },
                            onToggleHidden = { viewModel.toggleHidden(file) },
                            onDelete = onDeleteItem,
                            onManageTags = { tagsTargetFile = file },
                            onVersionHistory = { versionTargetFile = file }
                        )
                        ViewMode.LIST -> CloudFileListRow(
                            file = file,
                            isSelected = isSelected,
                            selectionMode = inSelectionMode,
                            onClick = onTapItem,
                            onLongClick = onLongTapItem,
                            onPreview = onPreviewItem,
                            onDetails = { detailsFile = file },
                            onRename = { renameFileTarget = file },
                            onMove = { moveFileTarget = file },
                            onDownload = { viewModel.downloadFile(file) },
                            onShare = onShareItem,
                            onToggleFavorite = { viewModel.toggleFavorite(file) },
                            onToggleHidden = { viewModel.toggleHidden(file) },
                            onDelete = onDeleteItem,
                            onManageTags = { tagsTargetFile = file },
                            onVersionHistory = { versionTargetFile = file }
                        )
                    }
                }
            }
        }

        // Scroll-aware animated expandable '+' FAB
        AnimatedVisibility(
            visible = showScrollFab && !inSelectionMode,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 104.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(visible = showFabMenu, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FabQuickPill(Icons.Outlined.PhotoLibrary, "Photos & Videos") {
                            showFabMenu = false
                            if (tgProfile == null) onOpenAuth() else onOpenMediaUploadBrowser(state.currentFolderId)
                        }
                        FabQuickPill(Icons.Outlined.InsertDriveFile, "Upload Files") {
                            showFabMenu = false
                            if (tgProfile == null) onOpenAuth() else uploadPicker.launch(arrayOf("*/*"))
                        }
                        FabQuickPill(Icons.Outlined.DriveFolderUpload, "Upload Folder") {
                            showFabMenu = false
                            if (tgProfile == null) onOpenAuth() else folderUploadPicker.launch(null)
                        }
                        FabQuickPill(Icons.Outlined.PictureAsPdf, "Scan Document") {
                            showFabMenu = false
                            onOpenDocumentScanner()
                        }
                        FabQuickPill(Icons.Outlined.CreateNewFolder, "New Folder") {
                            showFabMenu = false
                            showCreateFolderDialog = true
                        }
                    }
                }
                Nexa3DGlassFab(
                    onClick = { showFabMenu = !showFabMenu },
                    modifier = Modifier.testTag("cloud_scroll_fab")
                ) {
                    Icon(
                        imageVector = if (showFabMenu) Icons.Outlined.Close else Icons.Outlined.Add,
                        contentDescription = "Quick upload or create folder",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Multi-Select Batch Action Bar
        AnimatedVisibility(
            visible = inSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 100.dp)
        ) {
            val isM3 = tokens.style == AppUiStyle.MATERIAL_3
            val barBg = if (isM3) {
                MaterialTheme.colorScheme.inverseSurface
            } else {
                Color(0xFF141B2B).copy(alpha = 0.94f)
            }
            val barFg = if (isM3) MaterialTheme.colorScheme.inverseOnSurface else Color.White
            val barBorder = if (isM3) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            } else {
                BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            }
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = barBg,
                border = barBorder,
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${state.selectedFileIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = barFg
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Select All",
                                style = MaterialTheme.typography.labelMedium,
                                color = barFg.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectAllInCurrentFolder() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = barFg.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.clearSelection() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BatchActionPill(Icons.Outlined.Download, "Download", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchDownloadSelected() }
                        BatchActionPill(Icons.Outlined.SaveAlt, "Save to Phone", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchSaveToDevice(context) }
                        BatchActionPill(Icons.Outlined.Star, "Favorite", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchToggleFavoriteSelected() }
                        BatchActionPill(Icons.Outlined.DriveFileMove, "Move", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { showBatchMoveDialog = true }
                        BatchActionPill(Icons.Outlined.VisibilityOff, "Vault", tint = barFg, pillBg = barFg.copy(alpha = 0.14f)) { viewModel.batchHideSelectedToVault() }
                        BatchActionPill(Icons.Outlined.Delete, "Delete", tint = Color(0xFFFCA5A5), pillBg = Color(0xFFFCA5A5).copy(alpha = 0.16f)) {
                            if (state.confirmBeforeDeleting) confirmBatchDelete = true
                            else viewModel.batchDeleteSelected()
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            title = "New cloud folder",
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { name, colorHex, iconName ->
                showCreateFolderDialog = false
                viewModel.createFolder(name, colorHex, iconName)
            }
        )
    }

    editAppearanceFolderTarget?.let { folder ->
        EditFolderAppearanceDialog(
            folder = folder,
            onDismiss = { editAppearanceFolderTarget = null },
            onSave = { colorHex, iconName ->
                editAppearanceFolderTarget = null
                viewModel.updateFolderAppearance(folder, colorHex, iconName)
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

    detailsFile?.let { file ->
        val folderName = state.allFolders.find { it.id == file.folderId }?.name ?: "Root"
        FileDetailsDialog(
            file = file,
            folderName = folderName,
            onDismiss = { detailsFile = null },
            onDownload = { viewModel.downloadFile(file) }
        )
    }

    renameFileTarget?.let { file ->
        RenameItemDialog(
            title = "Rename File",
            initialName = file.displayName,
            onDismiss = { renameFileTarget = null },
            onRename = { newName ->
                renameFileTarget = null
                viewModel.renameFile(file, newName)
            }
        )
    }

    moveFileTarget?.let { file ->
        MoveDestinationDialog(
            title = "Move File",
            folders = state.allFolders,
            onDismiss = { moveFileTarget = null },
            onSelectFolder = { targetId ->
                moveFileTarget = null
                viewModel.moveFile(file, targetId)
            }
        )
    }

    if (showBatchMoveDialog) {
        MoveDestinationDialog(
            title = "Move ${state.selectedFileIds.size} File(s)",
            folders = state.allFolders,
            onDismiss = { showBatchMoveDialog = false },
            onSelectFolder = { targetId ->
                showBatchMoveDialog = false
                viewModel.batchMoveSelected(targetId)
            }
        )
    }

    renameFolderTarget?.let { folder ->
        RenameItemDialog(
            title = "Rename Folder",
            initialName = folder.name,
            onDismiss = { renameFolderTarget = null },
            onRename = { newName ->
                renameFolderTarget = null
                viewModel.renameFolder(folder, newName)
            }
        )
    }

    moveFolderTarget?.let { folder ->
        val excludedIds = remember(folder.id, state.allFolders) {
            val result = mutableSetOf(folder.id)
            val queue = ArrayDeque<String>().apply { add(folder.id) }
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                state.allFolders.filter { !it.isDeleted && it.parentId == id }.forEach { child ->
                    if (result.add(child.id)) queue.addLast(child.id)
                }
            }
            result
        }
        MoveDestinationDialog(
            title = "Move Folder",
            folders = state.allFolders,
            excludedFolderIds = excludedIds,
            onDismiss = { moveFolderTarget = null },
            onSelectFolder = { targetId ->
                moveFolderTarget = null
                viewModel.moveFolder(folder, targetId)
            }
        )
    }

    confirmDeleteFile?.let { file ->
        ConfirmDeleteDialog(
            title = "Delete file?",
            message = "Remove \"${file.displayName}\" from NexaCloud?",
            onDismiss = { confirmDeleteFile = null },
            onConfirm = { viewModel.deleteFile(file) }
        )
    }

    confirmDeleteFolder?.let { folder ->
        val (nestedFolders, nestedFiles) = remember(folder.id, state.allFolders, state.allCloudFiles) {
            val ids = mutableSetOf(folder.id)
            val q = ArrayDeque<String>().apply { add(folder.id) }
            while (q.isNotEmpty()) {
                val id = q.removeFirst()
                state.allFolders.filter { !it.isDeleted && it.parentId == id }.forEach { child ->
                    if (ids.add(child.id)) q.addLast(child.id)
                }
            }
            val subFolderCount = (ids.size - 1).coerceAtLeast(0)
            val fileCount = state.allCloudFiles.count { it.folderId in ids }
            subFolderCount to fileCount
        }
        ConfirmDeleteFolderDialog(
            folderName = folder.name,
            nestedFolderCount = nestedFolders,
            nestedFileCount = nestedFiles,
            onDismiss = { confirmDeleteFolder = null },
            onDeleteRecursively = { viewModel.deleteFolderRecursively(folder) },
            onKeepFilesInRoot = { viewModel.deleteFolder(folder) }
        )
    }

    state.folderDeleteProgress?.let { progress ->
        DeleteProgressDialog(progress = progress)
    }

    if (confirmBatchDelete) {
        ConfirmDeleteDialog(
            title = "Delete ${state.selectedFileIds.size} file(s)?",
            message = "Remove the selected cloud file(s) from NexaCloud?",
            onDismiss = { confirmBatchDelete = false },
            onConfirm = { viewModel.batchDeleteSelected() }
        )
    }

    confirmCleanupAction?.let { action ->
        val suggestion = state.cleanupSuggestion
        val title = if (action == "duplicates") "Remove duplicate cloud files?" else "Clear large offline cache?"
        val msg = if (action == "duplicates") {
            "Move ${suggestion?.duplicateExtraCount ?: 0} duplicate cloud file(s) (${FileUtils.formatBytes(suggestion?.duplicateReclaimableBytes ?: 0L)}) to Recycle Bin?"
        } else {
            "Remove ${suggestion?.largeCachedFiles?.size ?: 0} large offline cached copy(ies) (${FileUtils.formatBytes(suggestion?.largeCachedReclaimableBytes ?: 0L)}) from phone storage?"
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

    tagsTargetFile?.let { file ->
        ManageTagsDialog(
            file = file,
            onDismiss = { tagsTargetFile = null },
            onSaveTags = { newTags -> viewModel.updateFileTags(file, newTags) }
        )
    }

    versionTargetFile?.let { file ->
        val versions by remember(file.uuid) {
            viewModel.observeVersionsForFile(file.uuid)
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        FileVersionHistoryDialog(
            file = file,
            versions = versions,
            onRecordSnapshot = { viewModel.recordFileVersionSnapshot(file) },
            onRestoreVersion = { ver ->
                viewModel.restoreFileVersion(ver)
                versionTargetFile = null
            },
            onDismiss = { versionTargetFile = null }
        )
    }

    if (showLinkConversationSheet) {
        LinkConversationBottomSheet(
            chats = state.telegramChats,
            isLoading = state.isLoadingChats,
            errorMessage = state.chatsErrorMessage,
            isTelegramConnected = tgProfile != null,
            onRetry = { viewModel.loadTelegramChatsForLinking() },
            onConnectTelegram = {
                showLinkConversationSheet = false
                onOpenAuth()
            },
            onDismiss = { showLinkConversationSheet = false },
            onLinkChat = { chat ->
                viewModel.linkConversation(chat)
                showLinkConversationSheet = false
                onOpenLinkedChats(chat.id)
            },
            onOpenLinkedChat = { chat ->
                showLinkConversationSheet = false
                onOpenLinkedChats(chat.id)
            }
        )
    }
}

@Composable
private fun FabQuickPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        tonalElevation = 6.dp,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BatchActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    pillBg: Color = Color.White.copy(alpha = 0.12f),
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = pillBg,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun CircleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun CloudFolderGridCard(
    folder: CloudFolder,
    fileCount: Int,
    onClick: () -> Unit,
    onDownloadFolder: () -> Unit,
    onEditAppearance: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val folderColor = parseFolderColor(folder.colorHex)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = nexaSurfaceBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .nexaThreeSecondHoldMenu(enabled = true) { menuExpanded = true }
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Nexa3DFolderIcon(color = folderColor, size = 88.dp, iconName = folder.iconName)
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Folder menu",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Download folder offline") },
                            onClick = { menuExpanded = false; onDownloadFolder() }
                        )
                        DropdownMenuItem(
                            text = { Text("Color & Icon") },
                            onClick = { menuExpanded = false; onEditAppearance() }
                        )
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
                        DropdownMenuItem(text = { Text("Move") }, onClick = { menuExpanded = false; onMove() })
                        DropdownMenuItem(
                            text = { Text("Delete", color = NexaError) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$fileCount ${if (fileCount == 1) "file" else "files"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
