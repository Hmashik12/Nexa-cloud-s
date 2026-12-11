package com.hmashik.nexacloud.ui.screens.tools

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.outlined.InstallMobile
import com.hmashik.nexacloud.domain.model.InstalledAppInfo
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.utils.ApkInstallLaunchResult
import com.hmashik.nexacloud.utils.ApkInstallerHelper
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun ZipToolsScreen(
    initialTab: Int = 0,
    onBack: () -> Unit,
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val lastSummary by viewModel.lastZipSummary.collectAsStateWithLifecycle()
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var archiveName by remember { mutableStateOf("NexaCloud_Archive_${System.currentTimeMillis() % 10000}.zip") }

    val compressPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.compressToDownloads(uris, archiveName)
    }

    val extractPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.extractArchiveToDownloads(uri)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(if (selectedTab == 0) "Compress" else "Extract", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Save & unpack archives in Downloads", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(0 to "Compress", 1 to "Extract").forEach { (idx, label) ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { selectedTab = idx }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        if (selectedTab == 0) {
                            Text("Create ZIP in Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Pick device files to package into a compressed ZIP archive inside Downloads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedTextField(
                                value = archiveName,
                                onValueChange = { archiveName = it },
                                label = { Text("Archive name") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { compressPicker.launch(arrayOf("*/*")) },
                                enabled = !isBusy,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Outlined.Archive, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select Files & Compress", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("Extract ZIP into Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Choose a .zip archive from your device to safely unpack into Downloads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { extractPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                                enabled = !isBusy,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Outlined.Unarchive, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choose Archive & Extract", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isBusy) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Processing archive…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (lastSummary != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(lastSummary!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApkManagerScreen(
    onBack: () -> Unit,
    viewModel: ToolsHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var inspectApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val apkFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stagedDir = File(context.cacheDir, "apk_share").apply { mkdirs() }
            val staged = File(stagedDir, FileUtils.queryDisplayName(context, uri))
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    staged.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (staged.exists()) {
                when (val res = ApkInstallerHelper.installApk(context, staged)) {
                    is ApkInstallLaunchResult.RequestedUnknownSourcesPermission -> {
                        android.widget.Toast.makeText(
                            context,
                            "Allow unknown app installs for NexaCloud and retry.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    is ApkInstallLaunchResult.Error -> {
                        android.widget.Toast.makeText(context, res.message, android.widget.Toast.LENGTH_LONG).show()
                    }
                    else -> Unit
                }
            }
        }
    }

    LaunchedEffect(Unit) { viewModel.loadInstalledApps() }

    val filtered = remember(apps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Apps", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${apps.size} installed apps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { apkFilePicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.InstallMobile, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Install APK", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(NexaChiselIcons.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (isBusy && apps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filtered.isEmpty()) {
                NexaEmptyState(
                    icon = Icons.Outlined.Android,
                    title = "No Apps Found",
                    subtitle = "No installed applications match your search."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val appIconBitmap = remember(app.packageName) {
                            app.iconDrawable?.toBitmapOrNull()?.asImageBitmap()
                        }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (appIconBitmap != null) {
                                    Image(
                                        bitmap = appIconBitmap,
                                        contentDescription = app.appName,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Android, contentDescription = null)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val systemSuffix = if (app.isSystemApp) " • System" else ""
                                    Text(
                                        text = "v${app.versionName} • ${FileUtils.formatBytes(app.apkSizeBytes)}$systemSuffix",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { inspectApp = app }) {
                                    Icon(Icons.Outlined.Info, contentDescription = "App info")
                                }
                                IconButton(onClick = {
                                    viewModel.prepareApkShare(app) { apkFile ->
                                        shareLocalFile(context, apkFile, "application/vnd.android.package-archive")
                                    }
                                }) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Share APK")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectApp?.let { app ->
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { inspectApp = null },
            title = { Text(app.appName, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Package: ${app.packageName}", style = MaterialTheme.typography.bodySmall)
                    Text("Version: ${app.versionName} (${app.versionCode})", style = MaterialTheme.typography.bodySmall)
                    Text("APK Size: ${FileUtils.formatBytes(app.apkSizeBytes)}", style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${if (app.isSystemApp) "System App" else "User Installed"}", style = MaterialTheme.typography.bodySmall)
                    Text("Source: ${app.apkSourcePath}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            val src = File(app.apkSourcePath)
                            inspectApp = null
                            ApkInstallerHelper.installApk(context, src)
                        }
                    ) {
                        Text("Install")
                    }
                    Button(
                        onClick = {
                            val target = app
                            inspectApp = null
                            viewModel.prepareApkShare(target) { apkFile ->
                                shareLocalFile(context, apkFile, "application/vnd.android.package-archive")
                            }
                        },
                        shape = CircleShape
                    ) {
                        Text("Share APK")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectApp = null }) { Text("Close") }
            }
        )
    }
}

private fun Drawable.toBitmapOrNull(): Bitmap? {
    if (this is BitmapDrawable && bitmap != null) return bitmap
    val w = intrinsicWidth.takeIf { it > 0 } ?: 96
    val h = intrinsicHeight.takeIf { it > 0 } ?: 96
    return runCatching {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }.getOrNull()
}

fun shareLocalFile(context: Context, file: File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }
}

fun shareLocalPathOrUri(context: Context, pathOrUri: String, mimeType: String, title: String = "file") {
    if (pathOrUri.startsWith("content://")) {
        runCatching {
            val uri = android.net.Uri.parse(pathOrUri)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share $title"))
        }
    } else {
        val f = File(pathOrUri)
        if (f.exists()) shareLocalFile(context, f, mimeType.ifBlank { "*/*" })
    }
}
