package com.hmashik.nexacloud.ui.screens.people

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.data.local.PersonAlbum
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaError
import java.io.File

@Composable
fun PeopleAlbumsScreen(
    onBack: () -> Unit,
    onOpenAlbumDetail: (albumId: String) -> Unit,
    viewModel: PeopleAlbumsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tokens = LocalAppStyleTokens.current

    var showHeaderMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PersonAlbum?>(null) }
    var mergeSource by remember { mutableStateOf<PersonAlbum?>(null) }
    var confirmMergePair by remember { mutableStateOf<Pair<PersonAlbum, PersonAlbum>?>(null) }
    var showConfirmDisableDialog by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        .testTag("people_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "People & Faces",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.albums.size} person album(s) • 100% on-device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !state.isScanning) { viewModel.rescanFaceAlbums() }
                        .testTag("people_rescan_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Scan faces locally",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box {
                    IconButton(
                        onClick = { showHeaderMenu = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("people_more_btn")
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "People options")
                    }
                    DropdownMenu(
                        expanded = showHeaderMenu,
                        onDismissRequest = { showHeaderMenu = false }
                    ) {
                        if (state.hiddenCount > 0) {
                            DropdownMenuItem(
                                text = { Text("Unhide ${state.hiddenCount} hidden person(s)") },
                                leadingIcon = { Icon(Icons.Outlined.Visibility, contentDescription = null) },
                                onClick = {
                                    showHeaderMenu = false
                                    viewModel.unhideAllAlbums()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Disable & Delete Face Data", color = NexaError) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = NexaError)
                            },
                            onClick = {
                                showHeaderMenu = false
                                showConfirmDisableDialog = true
                            }
                        )
                    }
                }
            }

            NexaGlassCard(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "AI face detection and clustering happen strictly on this phone. Face data is never synced to Telegram or Firebase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.albums.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        NexaEmptyState(
                            icon = Icons.Outlined.Face,
                            title = "No People Albums yet",
                            subtitle = "Scan photos on this device locally to group faces automatically."
                        )
                        Button(
                            onClick = { viewModel.rescanFaceAlbums() },
                            enabled = !state.isScanning,
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("people_empty_scan_btn")
                        ) {
                            Icon(Icons.Outlined.AutoFixHigh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Device Photos", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(state.albums, key = { it.id }) { album ->
                        PersonAlbumGridCard(
                            album = album,
                            canMerge = state.albums.size > 1,
                            onClick = { onOpenAlbumDetail(album.id) },
                            onRename = { renameTarget = album },
                            onMerge = { mergeSource = album },
                            onHide = { viewModel.hidePersonAlbum(album.id) }
                        )
                    }
                }
            }
        }
    }

    if (state.isScanning) {
        val progress = state.scanProgress
        FaceScanProgressDialog(scanned = progress?.first ?: 0, total = progress?.second ?: 0)
    }

    renameTarget?.let { target ->
        RenamePersonAlbumDialog(
            currentName = target.displayName,
            onDismiss = { renameTarget = null },
            onSave = { newName ->
                renameTarget = null
                viewModel.renamePersonAlbum(target.id, newName)
            }
        )
    }

    mergeSource?.let { source ->
        val candidates = state.albums.filter { it.id != source.id }
        MergePersonPickerDialog(
            source = source,
            candidates = candidates,
            onDismiss = { mergeSource = null },
            onPickTarget = { target ->
                mergeSource = null
                confirmMergePair = source to target
            }
        )
    }

    confirmMergePair?.let { (source, target) ->
        ConfirmMergePeopleDialog(
            source = source,
            target = target,
            onDismiss = { confirmMergePair = null },
            onConfirm = {
                confirmMergePair = null
                viewModel.mergePersonAlbums(source.id, target.id)
            }
        )
    }

    if (showConfirmDisableDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showConfirmDisableDialog = false },
            shape = RoundedCornerShape(tokens.dialogCornerRadius),
            icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = NexaError) },
            title = { Text("Disable & Delete Face Data?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This permanently deletes all locally stored People Albums and face thumbnails from this device. Your photos are not affected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDisableDialog = false
                        viewModel.disableAndDeleteAllFaceData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White),
                    shape = CircleShape,
                    modifier = Modifier.testTag("confirm_disable_people_btn")
                ) {
                    Text("Delete Face Data", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDisableDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PeopleAlbumDetailScreen(
    albumId: String,
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    viewModel: PeopleAlbumsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val album = remember(state.albums, albumId) {
        state.albums.firstOrNull { it.id == albumId }
    }
    val tokens = LocalAppStyleTokens.current

    var showRenameDialog by remember { mutableStateOf(false) }
    var showMergePicker by remember { mutableStateOf(false) }
    var confirmMergeTarget by remember { mutableStateOf<PersonAlbum?>(null) }
    var selectedPhotoPathForAction by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        .testTag("person_detail_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album?.displayName ?: "Person Album",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${album?.matchingPaths?.size ?: 0} photo(s) • On-device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (album == null) {
                NexaEmptyState(
                    icon = Icons.Outlined.Face,
                    title = "Album unavailable",
                    subtitle = "This person album may have been merged, hidden, or cleared."
                )
            } else {
                NexaGlassCard(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PersonCoverAvatar(
                                coverUri = album.coverImageUri,
                                contentDescription = album.displayName,
                                size = 64.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${album.matchingPaths.size} photo(s) grouped locally",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { showRenameDialog = true },
                                label = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            if (state.albums.size > 1) {
                                FilterChip(
                                    selected = false,
                                    onClick = { showMergePicker = true },
                                    label = { Text("Merge") },
                                    leadingIcon = { Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.hidePersonAlbum(album.id)
                                    onBack()
                                },
                                label = { Text("Hide Person") },
                                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(album.matchingPaths, key = { it }) { pathOrUri ->
                        val title = remember(pathOrUri) {
                            if (pathOrUri.startsWith("content://")) "Photo" else File(pathOrUri).name.ifBlank { "Photo" }
                        }
                        PersonPhotoGridTile(
                            pathOrUri = pathOrUri,
                            title = title,
                            onClick = { onOpenImageViewer(pathOrUri, title, "") },
                            onLongClick = { selectedPhotoPathForAction = pathOrUri }
                        )
                    }
                }
            }
        }
    }

    if (showRenameDialog && album != null) {
        RenamePersonAlbumDialog(
            currentName = album.displayName,
            onDismiss = { showRenameDialog = false },
            onSave = { newName ->
                showRenameDialog = false
                viewModel.renamePersonAlbum(album.id, newName)
            }
        )
    }

    if (showMergePicker && album != null) {
        MergePersonPickerDialog(
            source = album,
            candidates = state.albums.filter { it.id != album.id },
            onDismiss = { showMergePicker = false },
            onPickTarget = { target ->
                showMergePicker = false
                confirmMergeTarget = target
            }
        )
    }

    if (confirmMergeTarget != null && album != null) {
        val target = confirmMergeTarget!!
        ConfirmMergePeopleDialog(
            source = album,
            target = target,
            onDismiss = { confirmMergeTarget = null },
            onConfirm = {
                confirmMergeTarget = null
                viewModel.mergePersonAlbums(album.id, target.id)
                onBack()
            }
        )
    }

    selectedPhotoPathForAction?.let { path ->
        if (album != null) {
            RegisterModalBlur()
            AlertDialog(
                onDismissRequest = { selectedPhotoPathForAction = null },
                shape = RoundedCornerShape(tokens.dialogCornerRadius),
                title = { Text("Photo Options", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                selectedPhotoPathForAction = null
                                viewModel.chooseCoverPhoto(album.id, path)
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Set as Person Cover")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedPhotoPathForAction = null
                                viewModel.removePhotoFromPerson(album.id, path)
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp), tint = NexaError)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Not This Person", color = NexaError)
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { selectedPhotoPathForAction = null }) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun PersonAlbumGridCard(
    album: PersonAlbum,
    canMerge: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMerge: () -> Unit,
    onHide: () -> Unit
) {
    val tokens = LocalAppStyleTokens.current
    var showMenu by remember { mutableStateOf(false) }

    NexaGlassCard(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("person_album_card_${album.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Person options",
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onRename()
                        }
                    )
                    if (canMerge) {
                        DropdownMenuItem(
                            text = { Text("Merge with another person") },
                            leadingIcon = { Icon(Icons.Outlined.MergeType, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onMerge()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Hide person") },
                        leadingIcon = { Icon(Icons.Outlined.PersonOff, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onHide()
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonCoverAvatar(
                    coverUri = album.coverImageUri,
                    contentDescription = album.displayName,
                    size = 86.dp
                )
                Text(
                    text = album.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${album.photoCount} ${if (album.photoCount == 1) "photo" else "photos"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonPhotoGridTile(
    pathOrUri: String,
    title: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val model: Any = remember(pathOrUri) {
        val f = File(pathOrUri)
        if (f.exists()) f else pathOrUri
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = model),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable { onLongClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "Photo actions",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun PersonCoverAvatar(
    coverUri: String?,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val model = remember(coverUri) {
        coverUri?.let {
            val f = File(it)
            if (f.exists()) f else it
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (model != null) {
            Image(
                painter = rememberAsyncImagePainter(model = model),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Face,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}

@Composable
fun FaceScanProgressDialog(scanned: Int, total: Int) {
    RegisterModalBlur()
    val tokens = LocalAppStyleTokens.current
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(46.dp))
                Text(
                    text = "Scanning Faces Locally…",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (total > 0) "$scanned of $total photos analyzed" else "Loading device photos…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "100% on-device. Nothing is uploaded.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun RenamePersonAlbumDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    RegisterModalBlur()
    val tokens = LocalAppStyleTokens.current
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.dialogCornerRadius),
        title = { Text("Rename Person", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Person name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim()) },
                enabled = name.isNotBlank(),
                shape = CircleShape
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MergePersonPickerDialog(
    source: PersonAlbum,
    candidates: List<PersonAlbum>,
    onDismiss: () -> Unit,
    onPickTarget: (PersonAlbum) -> Unit
) {
    RegisterModalBlur()
    val tokens = LocalAppStyleTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.dialogCornerRadius),
        title = { Text("Merge \"${source.displayName}\" into…", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(candidates, key = { it.id }) { candidate ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickTarget(candidate) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PersonCoverAvatar(
                                coverUri = candidate.coverImageUri,
                                contentDescription = candidate.displayName,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(candidate.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${candidate.photoCount} photo(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ConfirmMergePeopleDialog(
    source: PersonAlbum,
    target: PersonAlbum,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    RegisterModalBlur()
    val tokens = LocalAppStyleTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.dialogCornerRadius),
        icon = { Icon(Icons.Outlined.MergeType, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Confirm Merge", fontWeight = FontWeight.Bold) },
        text = {
            Text("Merge all photos from \"${source.displayName}\" into \"${target.displayName}\"? This combines their local albums.")
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) {
                Text("Merge", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
