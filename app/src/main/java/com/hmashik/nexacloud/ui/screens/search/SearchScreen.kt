package com.hmashik.nexacloud.ui.screens.search

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.SortOrder
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.Nexa3DFolderIcon
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import com.hmashik.nexacloud.ui.components.SearchScreenSkeleton
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.screens.files.formatDeviceDisplayName
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.ui.theme.parseFolderColor
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun SearchScreen(
    initialFilter: String = "ALL",
    cloudOnly: Boolean = false,
    onBack: () -> Unit,
    onOpenCloudFolder: (String) -> Unit = {},
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: SearchViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialFilter, cloudOnly) {
        val cat = runCatching { FileCategory.valueOf(initialFilter) }.getOrDefault(FileCategory.ALL)
        viewModel.selectCategory(cat)
        viewModel.setCloudOnly(cloudOnly)
    }

    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val chips = if (state.cloudOnly || state.selectedScope == SearchScope.CLOUD) {
        listOf(
            FileCategory.ALL to strings.searchAllScope,
            FileCategory.IMAGES to "Images",
            FileCategory.VIDEOS to "Videos",
            FileCategory.AUDIO to "Audio",
            FileCategory.DOCUMENTS to "Docs"
        )
    } else {
        listOf(
            FileCategory.ALL to strings.searchAllScope,
            FileCategory.IMAGES to "Images",
            FileCategory.VIDEOS to "Videos",
            FileCategory.AUDIO to "Audio",
            FileCategory.DOCUMENTS to "Docs",
            FileCategory.APKS to "APKs"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top pill search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onBack() }
                    .testTag("search_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = strings.backLabel)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = nexaSurfaceBorder(),
                modifier = Modifier
                    .weight(1f)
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
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.query.isEmpty()) {
                            Text(
                                text = if (state.cloudOnly) strings.searchCloudOnly else strings.searchHint,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.query,
                            onValueChange = { viewModel.setQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    viewModel.submitSearchQuery(state.query)
                                    keyboard?.hide()
                                }
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input")
                        )
                    }
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.setQuery("") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.searchClearHistory, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = nexaSurfaceBorder(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { showSortMenu = true }
                        .testTag("search_sort_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort results")
                    }
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    SortField.entries.forEach { field ->
                        val active = state.sortField == field
                        DropdownMenuItem(
                            text = { Text(field.label) },
                            trailingIcon = {
                                if (active) {
                                    Icon(
                                        imageVector = if (state.sortOrder == SortOrder.ASCENDING) {
                                            Icons.Outlined.ArrowUpward
                                        } else {
                                            Icons.Outlined.ArrowDownward
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            onClick = {
                                viewModel.setSortField(field)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Source Scope Filter Pills (when not restricted to cloudOnly)
        if (!state.cloudOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    SearchScope.ALL to strings.searchAllScope,
                    SearchScope.CLOUD to strings.navCloud,
                    SearchScope.DEVICE to strings.onThisDevice
                ).forEach { (scope, label) ->
                    val selected = state.selectedScope == scope
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        border = if (selected) null else nexaSurfaceBorder(),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { viewModel.setSearchScope(scope) }
                            .testTag("search_scope_${scope.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips.forEach { (cat, label) ->
                val selected = state.selectedCategory == cat
                Surface(
                    shape = CircleShape,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = if (selected) null else nexaSurfaceBorder(),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { viewModel.selectCategory(cat) }
                        .testTag("search_cat_${cat.name.lowercase()}")
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Recent Search History Chips
        if (state.searchHistory.isNotEmpty() && state.query.isBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.searchRecentTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { viewModel.clearSearchHistory() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(strings.searchClearHistory, style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.searchHistory.forEach { recentQuery ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { viewModel.submitSearchQuery(recentQuery) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = recentQuery,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { viewModel.removeSearchHistoryItem(recentQuery) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Remove recent search",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (state.isSearching && state.results.isEmpty() && state.matchingFolders.isEmpty()) {
            SearchScreenSkeleton(modifier = Modifier.fillMaxSize())
        } else if (state.results.isEmpty() && state.matchingFolders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(76.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NexaChiselIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = strings.searchNoResultsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.searchNoResultsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.matchingFolders.isNotEmpty()) {
                    item {
                        Text(
                            text = strings.folders,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    items(state.matchingFolders, key = { "sfld_${it.id}" }) { folder ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = nexaSurfaceBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    if (state.query.isNotBlank()) viewModel.submitSearchQuery(state.query)
                                    onOpenCloudFolder(folder.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Nexa3DFolderIcon(color = parseFolderColor(folder.colorHex), size = 68.dp, iconName = folder.iconName)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = strings.telegramCloud,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                items(state.results, key = { it.key }) { item ->
                    val displayName = formatDeviceDisplayName(item.name, state.showFileExtensions)
                    val thumbModel: Any? = when (item) {
                        is UnifiedSearchItem.Cloud -> {
                            if (item.file.category == FileCategory.IMAGES) {
                                item.file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                    ?: item.file.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                            } else null
                        }
                        is UnifiedSearchItem.Device -> {
                            if (item.item.category == FileCategory.IMAGES) {
                                File(item.item.path).takeIf { it.exists() } ?: item.item.contentUri
                            } else null
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                if (state.query.isNotBlank()) viewModel.submitSearchQuery(state.query)
                                when (item) {
                                    is UnifiedSearchItem.Cloud -> {
                                        val cached = item.file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
                                        val isApk = ApkInstallerHelper.isApkFile(item.name, item.mimeType)
                                        if (cached != null) {
                                            if (isApk) {
                                                ApkInstallerHelper.installApkWithFeedback(context, cached)
                                            } else if (item.file.category == FileCategory.IMAGES) {
                                                onOpenImageViewer(cached.absolutePath, item.name, item.file.uuid)
                                            } else {
                                                onOpenInAppFileViewer(cached.absolutePath, item.name, item.mimeType, item.file.uuid)
                                            }
                                        } else if (item.file.category == FileCategory.IMAGES || isApk) {
                                            downloadPromptFile = item.file
                                        } else {
                                            previewFile = item.file
                                        }
                                    }
                                    is UnifiedSearchItem.Device -> {
                                        viewModel.resolveDevicePathForViewing(item.item) { playablePath ->
                                            if (ApkInstallerHelper.isApkFile(item.name, item.mimeType)) {
                                                ApkInstallerHelper.installApkWithFeedback(context, File(playablePath))
                                            } else if (item.item.category == FileCategory.IMAGES) {
                                                onOpenImageViewer(playablePath, item.name, "")
                                            } else {
                                                onOpenInAppFileViewer(playablePath, item.name, item.mimeType, "")
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (thumbModel != null) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = thumbModel),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                FileTypeBadge(mimeType = item.mimeType, fileName = item.name, size = 48.dp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FileUtils.formatBytes(item.sizeBytes)} • ${FileUtils.formatShortDate(item.timestampMs)} • ${if (item is UnifiedSearchItem.Cloud) strings.navCloud else strings.onThisDevice}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                                Icon(
                                    imageVector = if (item.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                    contentDescription = strings.starred,
                                    tint = if (item.isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    downloadPromptFile?.let { file ->
        DownloadToViewDialog(
            file = file,
            onDismiss = { downloadPromptFile = null },
            onDownload = { viewModel.downloadCloudFile(file) }
        )
    }

    previewFile?.let { file ->
        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        FilePreviewDialog(
            file = file,
            onDismiss = { previewFile = null },
            onDownload = { viewModel.downloadCloudFile(file) },
            onOpenInAppViewer = if (cached != null) {
                {
                    if (file.category == FileCategory.IMAGES) {
                        onOpenImageViewer(cached.absolutePath, file.displayName, file.uuid)
                    } else {
                        onOpenInAppFileViewer(cached.absolutePath, file.displayName, file.mimeType, file.uuid)
                    }
                }
            } else null
        )
    }
}

