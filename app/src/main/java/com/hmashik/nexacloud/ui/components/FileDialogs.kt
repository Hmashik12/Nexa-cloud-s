package com.hmashik.nexacloud.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import com.hmashik.nexacloud.data.repository.FolderDeleteProgress
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.CloudFolder
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.domain.model.FileVersionInfo
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.FolderColorPalette
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.parseFolderColor
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun CreateFolderDialog(
    title: String = "New cloud folder",
    initialColorHex: String = FolderColorPalette.first(),
    initialIconName: String = "default",
    onDismiss: () -> Unit,
    onCreate: (name: String, colorHex: String, iconName: String) -> Unit
) {
    RegisterModalBlur()
    var name by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf(initialColorHex) }
    var selectedIcon by remember { mutableStateOf(initialIconName) }
    val selectedColor = parseFolderColor(selectedHex)
    val tokens = LocalAppStyleTokens.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(tokens.dialogCornerRadius),
            color = MaterialTheme.colorScheme.surface,
            border = nexaSurfaceBorder(),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Nexa3DFolderIcon(color = selectedColor, size = 80.dp, iconName = selectedIcon)
                }
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_folder_name_input")
                )
                Spacer(modifier = Modifier.height(14.dp))
                FolderIconPickerSection(
                    selectedIconName = selectedIcon,
                    tintColor = selectedColor,
                    onSelectIcon = { selectedIcon = it }
                )
                Spacer(modifier = Modifier.height(14.dp))
                FolderColorPickerSection(
                    selectedHex = selectedHex,
                    onSelectHex = { selectedHex = it }
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { if (name.isNotBlank()) onCreate(name.trim(), selectedHex, selectedIcon) },
                        enabled = name.isNotBlank(),
                        shape = CircleShape,
                        modifier = Modifier.testTag("create_folder_confirm_button")
                    ) {
                        Text("Create", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun EditFolderAppearanceDialog(
    folder: CloudFolder,
    onDismiss: () -> Unit,
    onSave: (colorHex: String, iconName: String) -> Unit
) {
    RegisterModalBlur()
    var selectedHex by remember(folder.id) { mutableStateOf(folder.colorHex) }
    var selectedIcon by remember(folder.id) { mutableStateOf(folder.iconName) }
    val selectedColor = parseFolderColor(selectedHex)
    val tokens = LocalAppStyleTokens.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(tokens.dialogCornerRadius),
            color = MaterialTheme.colorScheme.surface,
            border = nexaSurfaceBorder(),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Customize \"${folder.name}\"",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Nexa3DFolderIcon(color = selectedColor, size = 80.dp, iconName = selectedIcon)
                }
                Spacer(modifier = Modifier.height(14.dp))
                FolderIconPickerSection(
                    selectedIconName = selectedIcon,
                    tintColor = selectedColor,
                    onSelectIcon = { selectedIcon = it }
                )
                Spacer(modifier = Modifier.height(14.dp))
                FolderColorPickerSection(
                    selectedHex = selectedHex,
                    onSelectHex = { selectedHex = it }
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(selectedHex, selectedIcon) },
                        shape = CircleShape
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    RegisterModalBlur()
    val tokens = LocalAppStyleTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.dialogCornerRadius),
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteForever,
                contentDescription = null,
                tint = NexaError
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ConfirmDeleteFolderDialog(
    folderName: String,
    nestedFolderCount: Int,
    nestedFileCount: Int,
    onDismiss: () -> Unit,
    onDeleteRecursively: () -> Unit,
    onKeepFilesInRoot: () -> Unit
) {
    RegisterModalBlur()
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(tokens.dialogCornerRadius),
        icon = {
            Icon(
                imageVector = Icons.Outlined.DeleteForever,
                contentDescription = null,
                tint = NexaError
            )
        },
        title = {
            Text(
                text = "Delete \"$folderName\"?",
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (nestedFolderCount == 0 && nestedFileCount == 0) {
                        "This empty cloud folder will be removed from NexaCloud and synced devices."
                    } else {
                        "Contains $nestedFileCount file(s) across $nestedFolderCount subfolder(s). Deepest child items will be deleted first from Telegram Cloud and Cloud metadata."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (nestedFileCount > 0 || nestedFolderCount > 0) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onKeepFilesInRoot()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("keep_files_root_button")
                    ) {
                        Text("Remove Folder Only (Move Files to Root)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onDeleteRecursively()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = NexaError, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_recursive_delete_button")
            ) {
                Text(
                    text = if (nestedFileCount > 0 || nestedFolderCount > 0) "Delete All" else strings.deleteLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}

@Composable
fun DeleteProgressDialog(
    progress: FolderDeleteProgress
) {
    RegisterModalBlur()
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val fraction = if (progress.totalItems > 0) {
        (progress.processedItems.toFloat() / progress.totalItems.toFloat()).coerceIn(0f, 1f)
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
                    progressColor = NexaError
                )
                Text(
                    text = strings.deletingProgressTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${progress.folderName} • ${progress.processedItems} of ${progress.totalItems}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { fraction },
                    color = NexaError,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = progress.currentItemName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ConfirmExitDialog(
    onDismiss: () -> Unit,
    onConfirmExit: () -> Unit
) {
    RegisterModalBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Exit NexaCloud?", fontWeight = FontWeight.Bold) },
        text = { Text("Active background transfers will continue safely. Do you want to close the app?") },
        confirmButton = {
            Button(
                onClick = onConfirmExit,
                shape = CircleShape,
                modifier = Modifier.testTag("confirm_exit_button")
            ) {
                Text("Exit", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay")
            }
        }
    )
}

@Composable
fun DownloadToViewDialog(
    file: CloudFile,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    RegisterModalBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = { Text("Download to view", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "\"${file.displayName}\" (${FileUtils.formatBytes(file.sizeBytes)}) is stored in Telegram Cloud. Download it now for offline viewing inside NexaCloud?"
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onDownload()
                },
                shape = CircleShape
            ) {
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RenameItemDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    RegisterModalBlur()
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onRename(name.trim()) },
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
fun MoveDestinationDialog(
    title: String,
    folders: List<CloudFolder>,
    excludedFolderId: String? = null,
    excludedFolderIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSelectFolder: (String) -> Unit
) {
    RegisterModalBlur()
    val available = remember(folders, excludedFolderId, excludedFolderIds) {
        folders.filter { !it.isDeleted && it.id != excludedFolderId && it.id !in excludedFolderIds }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectFolder(CloudFile.ROOT_FOLDER_ID) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(NexaChiselIcons.House, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("All Files (Root)", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                items(available, key = { it.id }) { folder ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectFolder(folder.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = nexaSurfaceBorder()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Nexa3DFolderIcon(color = parseFolderColor(folder.colorHex), size = 66.dp, iconName = folder.iconName)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
fun FileDetailsDialog(
    file: CloudFile,
    folderName: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    RegisterModalBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = file.displayName,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Original Name", file.originalName)
                DetailRow("Folder", folderName)
                DetailRow("MIME Type", file.mimeType)
                DetailRow("Size", FileUtils.formatBytes(file.sizeBytes))
                DetailRow("Offline Copy", if (file.localCachedPath != null && File(file.localCachedPath).exists()) "Downloaded offline" else "Cloud only")
                DetailRow("Uploaded", FileUtils.formatDateTime(file.uploadedAt))
                DetailRow("Modified", FileUtils.formatDateTime(file.modifiedAt))
                DetailRow("Telegram Chat ID", file.telegramChatId.toString())
                DetailRow("Telegram Message ID", file.telegramMessageId.toString())
                DetailRow("SHA-256", file.sha256.ifEmpty { "Pending" })
            }
        },
        confirmButton = {
            Button(onClick = { onDismiss(); onDownload() }, shape = CircleShape) {
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun FilePreviewDialog(
    file: CloudFile,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenInAppViewer: (() -> Unit)? = null
) {
    RegisterModalBlur()
    val context = LocalContext.current
    val localFile = remember(file.localCachedPath) {
        file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = file.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (localFile != null && file.category == FileCategory.IMAGES) {
                    Image(
                        painter = rememberAsyncImagePainter(model = localFile),
                        contentDescription = file.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else if (localFile != null && (file.mimeType.startsWith("text/") || file.displayName.endsWith(".json") || file.displayName.endsWith(".md"))) {
                    val snippet = remember(localFile.absolutePath) {
                        runCatching { localFile.bufferedReader().use { it.readText().take(1500) } }
                            .getOrDefault("Preview unavailable.")
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                    ) {
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 64.dp)
                    Text(
                        text = if (localFile == null) {
                            "This file is stored in Telegram Cloud. Download it first to open offline."
                        } else {
                            "Offline copy ready (${FileUtils.formatBytes(localFile.length())})."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (localFile != null) {
                if (onOpenInAppViewer != null) {
                    Button(onClick = { onDismiss(); onOpenInAppViewer() }, shape = CircleShape) {
                        Text(if (file.category == FileCategory.IMAGES) "Open & Edit" else "Open In App")
                    }
                } else {
                    Button(onClick = {
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                localFile
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, file.mimeType)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Open with"))
                        }
                    }, shape = CircleShape) {
                        Text("Open")
                    }
                }
            } else {
                Button(onClick = { onDismiss(); onDownload() }, shape = CircleShape) {
                    Text("Download Now")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageTagsDialog(
    file: CloudFile,
    onDismiss: () -> Unit,
    onSaveTags: (List<String>) -> Unit
) {
    RegisterModalBlur()
    var tags by remember(file.uuid, file.tags) { mutableStateOf(file.tags) }
    var newTag by remember { mutableStateOf("") }

    val addPendingTag = {
        val cleaned = newTag.trim().removePrefix("#")
        if (cleaned.isNotEmpty() && tags.none { it.equals(cleaned, ignoreCase = true) }) {
            tags = tags + cleaned
        }
        newTag = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Tags • ${file.displayName}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        label = { Text("Add tag") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = addPendingTag,
                        enabled = newTag.trim().isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add tag"
                        )
                    }
                }
                if (tags.isEmpty()) {
                    Text(
                        text = "No tags yet. Add tags to organize and find this file quickly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { tags = tags.filterNot { it == tag } },
                                label = { Text("#$tag") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove tag $tag",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = newTag.trim().removePrefix("#")
                    val finalTags = if (cleaned.isNotEmpty() && tags.none { it.equals(cleaned, ignoreCase = true) }) {
                        tags + cleaned
                    } else {
                        tags
                    }
                    onSaveTags(finalTags)
                    onDismiss()
                },
                shape = CircleShape
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FileVersionHistoryDialog(
    file: CloudFile,
    versions: List<FileVersionInfo>,
    onRecordSnapshot: () -> Unit,
    onRestoreVersion: (FileVersionInfo) -> Unit,
    onDismiss: () -> Unit
) {
    RegisterModalBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Version History",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (versions.isEmpty()) {
                    Text(
                        text = "No saved snapshots yet. Record a snapshot of the current file metadata and Telegram pointer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(versions, key = { it.id }) { version ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = nexaSurfaceBorder(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "v${version.versionNumber} • ${version.displayName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${FileUtils.formatBytes(version.sizeBytes)} • ${FileUtils.formatDateTime(version.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { onRestoreVersion(version) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Restore,
                                            contentDescription = "Restore version ${version.versionNumber}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onRecordSnapshot, shape = CircleShape) {
                Text("Save Snapshot", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

