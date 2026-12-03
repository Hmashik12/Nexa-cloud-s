package com.hmashik.nexacloud.ui.screens.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.screens.tools.shareLocalPathOrUri
import com.hmashik.nexacloud.ui.theme.NexaWarning
import com.hmashik.nexacloud.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun InAppFileViewerScreen(
    filePath: String,
    title: String,
    mimeType: String,
    cloudFileUuid: String = "",
    onBack: () -> Unit,
    onOpenImageEditor: (String, String, String) -> Unit,
    viewModel: InAppFileViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val cloudFile by viewModel.cloudFile.collectAsStateWithLifecycle()
    val isDeviceFav by viewModel.isDeviceFavorite.collectAsStateWithLifecycle()
    val textContent by viewModel.textContent.collectAsStateWithLifecycle()
    val zipEntries by viewModel.zipEntries.collectAsStateWithLifecycle()
    val apkMeta by viewModel.apkMetadata.collectAsStateWithLifecycle()
    val resolvedApkFile by viewModel.resolvedApkFile.collectAsStateWithLifecycle()

    val isContentUri = remember(filePath) { filePath.startsWith("content://") }
    val file = remember(filePath) { if (isContentUri) null else File(filePath) }
    val isReadable = remember(filePath) { FileUtils.isPathOrUriReadable(context, filePath) }
    val fileLengthBytes = remember(filePath) { FileUtils.resolveLength(context, filePath) }
    val resolvedName = remember(filePath, title) {
        title.ifBlank {
            if (isContentUri) FileUtils.queryDisplayName(context, android.net.Uri.parse(filePath))
            else file?.name.orEmpty()
        }
    }
    val category = remember(mimeType, resolvedName) {
        CloudFile.categorizeMimeAndName(mimeType, resolvedName)
    }
    val ext = remember(filePath, resolvedName) {
        (file?.extension?.ifBlank { resolvedName.substringAfterLast('.', "") }
            ?: resolvedName.substringAfterLast('.', "")).lowercase()
    }
    val isFavorite = cloudFile?.isFavorite ?: isDeviceFav
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(filePath, cloudFileUuid, resolvedName) {
        viewModel.loadFile(filePath, cloudFileUuid, resolvedName)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                        .testTag("inapp_viewer_back")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resolvedName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${category.label} • ${FileUtils.formatBytes(fileLengthBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.toggleFavorite(filePath) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) NexaWarning else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = {
                    viewModel.saveToDeviceFolder(filePath, resolvedName, category)
                }) {
                    Icon(Icons.Outlined.SaveAlt, contentDescription = "Save to device NexaCloud folder")
                }
                IconButton(onClick = {
                    if (isReadable) {
                        shareLocalPathOrUri(context, filePath, mimeType.ifBlank { "*/*" }, resolvedName)
                    }
                }) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share file")
                }
                IconButton(onClick = {
                    if (prefs.confirmBeforeDeleting) {
                        showDeleteConfirm = true
                    } else {
                        viewModel.deleteFile(filePath, onDeleted = onBack)
                    }
                }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (!isReadable) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "File not available locally.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                when {
                    ext == "pdf" || mimeType.contains("pdf", ignoreCase = true) -> {
                        InAppPdfViewer(pathOrUri = filePath, modifier = Modifier.weight(1f))
                    }
                    category == FileCategory.IMAGES -> {
                        val imgModel: Any = if (isContentUri) android.net.Uri.parse(filePath) else file!!
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = rememberAsyncImagePainter(model = imgModel),
                                contentDescription = resolvedName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.saveToDeviceFolder(filePath, resolvedName, category) },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.SaveAlt, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save to Phone")
                                }
                                Button(
                                    onClick = { onOpenImageEditor(filePath, resolvedName, cloudFileUuid) },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Full Editor")
                                }
                            }
                        }
                    }
                    category == FileCategory.VIDEOS -> {
                        Media3VideoPlayer(
                            filePath = filePath,
                            onSaveToPhone = { viewModel.saveToDeviceFolder(filePath, resolvedName, category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    category == FileCategory.AUDIO -> {
                        Media3AudioPlayer(
                            filePath = filePath,
                            title = resolvedName,
                            onSaveToPhone = { viewModel.saveToDeviceFolder(filePath, resolvedName, category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ext == "apk" || mimeType == "application/vnd.android.package-archive" -> {
                        val apkTarget = resolvedApkFile ?: file ?: File(filePath)
                        InAppApkViewer(
                            file = apkTarget,
                            meta = apkMeta,
                            onInstall = { viewModel.installApk(apkTarget) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ext == "zip" -> {
                        InAppZipViewer(
                            displayName = resolvedName,
                            entries = zipEntries,
                            onExtract = { viewModel.extractZipToDownloads(filePath) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    textContent != null -> {
                        InAppTextViewer(
                            content = textContent.orEmpty(),
                            fileName = resolvedName,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        InAppGenericFileCard(
                            displayName = resolvedName,
                            sizeBytes = fileLengthBytes,
                            pathLabel = filePath,
                            mimeType = mimeType,
                            onSaveToPhone = { viewModel.saveToDeviceFolder(filePath, resolvedName, category) },
                            onShare = { shareLocalPathOrUri(context, filePath, mimeType.ifBlank { "*/*" }, resolvedName) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete file?",
            message = "Are you sure you want to remove \"$resolvedName\"?",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = { viewModel.deleteFile(filePath, onDeleted = onBack) }
        )
    }
}

@Composable
private fun InAppPdfViewer(pathOrUri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pathOrUri, pageIndex) {
        isLoading = true
        scale = 1f
        withContext(Dispatchers.IO) {
            runCatching {
                val pfd = if (pathOrUri.startsWith("content://")) {
                    context.contentResolver.openFileDescriptor(android.net.Uri.parse(pathOrUri), "r")
                        ?: throw IllegalStateException("Unable to open PDF URI.")
                } else {
                    ParcelFileDescriptor.open(File(pathOrUri), ParcelFileDescriptor.MODE_READ_ONLY)
                }
                pfd.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val clamped = pageIndex.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(clamped).use { page ->
                                val targetWidth = (page.width * 2).coerceIn(720, 2048)
                                val targetHeight = (targetWidth.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt()
                                val bmp = Bitmap.createBitmap(targetWidth, targetHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        } else null
                    }
                }
            }.onSuccess { bmp ->
                renderedBitmap = bmp
                errorMsg = null
            }.onFailure { err ->
                errorMsg = err.localizedMessage ?: "Unable to render PDF page."
            }
        }
        isLoading = false
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 3.5f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> CircularProgressIndicator()
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                renderedBitmap != null -> {
                    Image(
                        bitmap = renderedBitmap!!.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                    )
                }
            }
        }

        if (pageCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (pageIndex > 0) pageIndex-- },
                    enabled = pageIndex > 0,
                    shape = CircleShape
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous page")
                    Text("Prev")
                }
                Text(
                    text = "Page ${pageIndex + 1} of $pageCount",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                    enabled = pageIndex < pageCount - 1,
                    shape = CircleShape
                ) {
                    Text("Next")
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next page")
                }
            }
        }
    }
}

@Composable
private fun InAppTextViewer(content: String, fileName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    val filteredText = remember(content, search) {
        if (search.isBlank()) content
        else content.lines().filter { it.contains(search, ignoreCase = true) }.joinToString("\n")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Find in $fileName") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(fileName, content))
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy text")
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = filteredText.ifEmpty { "No matching lines." },
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InAppApkViewer(
    file: File,
    meta: com.hmashik.nexacloud.utils.ApkArchiveMetadata?,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val bmp = meta?.icon
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = meta.appName,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Android, contentDescription = null, modifier = Modifier.size(40.dp))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = meta?.appName ?: file.nameWithoutExtension,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meta?.packageName ?: file.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (meta != null) {
                        "Version ${meta.versionName} (${meta.versionCode}) • ${FileUtils.formatBytes(file.length())}"
                    } else {
                        "Android Package • ${FileUtils.formatBytes(file.length())}"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onInstall,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("install_apk_button")
                ) {
                    Icon(Icons.Outlined.InstallMobile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Install APK", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun InAppZipViewer(
    displayName: String,
    entries: List<ZipEntryPreview>,
    onExtract: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Button(
            onClick = onExtract,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Outlined.Unarchive, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Extract Archive to Downloads", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        ) {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        text = "${entries.size} entries in $displayName",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                items(entries) { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!entry.isDirectory && entry.sizeBytes > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = FileUtils.formatBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun InAppGenericFileCard(
    displayName: String,
    sizeBytes: Long,
    pathLabel: String,
    mimeType: String,
    onSaveToPhone: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FileTypeBadge(mimeType = mimeType, fileName = displayName, size = 76.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${mimeType.ifBlank { "Binary file" }} • ${FileUtils.formatBytes(sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pathLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                OutlinedButton(onClick = onSaveToPhone, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.SaveAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save to NexaCloud Folder")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onShare, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share File")
                }
            }
        }
    }
}
