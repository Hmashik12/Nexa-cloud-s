package com.hmashik.nexacloud.ui.screens.telegram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.security.BiometricAuthHelper
import com.hmashik.nexacloud.ui.components.CloudFileListRow
import com.hmashik.nexacloud.ui.components.ConfirmDeleteDialog
import com.hmashik.nexacloud.ui.components.DownloadToViewDialog
import com.hmashik.nexacloud.ui.components.FileDetailsDialog
import com.hmashik.nexacloud.ui.components.FilePreviewDialog
import com.hmashik.nexacloud.ui.components.FileTypeBadge
import com.hmashik.nexacloud.ui.components.NexaEmptyState
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.ui.theme.NexaObsidian
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File

@Composable
fun PrivateVaultScreen(
    onBack: () -> Unit,
    onOpenImageViewer: (filePath: String, title: String, cloudFileUuid: String) -> Unit,
    onOpenInAppFileViewer: (filePath: String, title: String, mimeType: String, cloudFileUuid: String) -> Unit = { _, _, _, _ -> },
    viewModel: PrivateVaultViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val biometricHelper = remember(context) { BiometricAuthHelper(context) }

    var pinInput by remember { mutableStateOf("") }
    var confirmFirstPin by remember { mutableStateOf<String?>(null) }
    var setupMismatch by remember { mutableStateOf<String?>(null) }

    var showAddFromCloudDialog by remember { mutableStateOf(false) }
    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var detailsFile by remember { mutableStateOf<CloudFile?>(null) }
    var confirmDeleteFile by remember { mutableStateOf<CloudFile?>(null) }

    fun triggerBiometric() {
        if (activity != null && state.biometricAvailable) {
            biometricHelper.authenticate(
                activity = activity,
                onSuccess = { viewModel.unlockWithBiometricSuccess() },
                onError = { /* User can enter PIN cleanly */ }
            )
        }
    }

    LaunchedEffect(state.isPinConfigured, state.isUnlocked) {
        if (state.isPinConfigured && !state.isUnlocked && state.biometricAvailable) {
            triggerBiometric()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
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
                if (state.isUnlocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showAddFromCloudDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hide File", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.lockVault() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Lock, contentDescription = "Lock Vault")
                            }
                        }
                    }
                }
            }

            if (!state.isUnlocked) {
                val isSettingUp = !state.isPinConfigured
                val titleText = when {
                    isSettingUp && confirmFirstPin == null -> "Create Vault PIN"
                    isSettingUp -> "Confirm Vault PIN"
                    else -> "Private Vault"
                }
                val subtitleText = when {
                    isSettingUp && confirmFirstPin == null -> "Set a 4-digit PIN to protect hidden cloud files."
                    isSettingUp -> "Re-enter your 4-digit PIN to confirm."
                    else -> "Enter your 4-digit PIN or use fingerprint to view hidden files."
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        repeat(4) { idx ->
                            val filled = idx < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                    }

                    val errorText = setupMismatch ?: state.pinError
                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(errorText, color = NexaError, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf(
                            if (!isSettingUp && state.biometricAvailable) "BIO" else "",
                            "0",
                            "DEL"
                        )
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                row.forEach { key ->
                                    when (key) {
                                        "" -> Spacer(modifier = Modifier.size(68.dp))
                                        "BIO" -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .clickable { triggerBiometric() }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Outlined.Fingerprint,
                                                        contentDescription = "Unlock with fingerprint",
                                                        modifier = Modifier.size(30.dp)
                                                    )
                                                }
                                            }
                                        }
                                        "DEL" -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        if (pinInput.isNotEmpty()) {
                                                            pinInput = pinInput.dropLast(1)
                                                        }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.AutoMirrored.Outlined.Backspace,
                                                        contentDescription = "Delete digit"
                                                    )
                                                }
                                            }
                                        }
                                        else -> {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        if (pinInput.length < 4) {
                                                            val next = pinInput + key
                                                            pinInput = next
                                                            setupMismatch = null
                                                            if (next.length == 4) {
                                                                if (isSettingUp) {
                                                                    val first = confirmFirstPin
                                                                    if (first == null) {
                                                                        confirmFirstPin = next
                                                                        pinInput = ""
                                                                    } else if (first == next) {
                                                                        viewModel.setupPin(next)
                                                                        pinInput = ""
                                                                        confirmFirstPin = null
                                                                    } else {
                                                                        setupMismatch = "PINs did not match. Try again."
                                                                        pinInput = ""
                                                                        confirmFirstPin = null
                                                                    }
                                                                } else {
                                                                    viewModel.submitPin(next)
                                                                    pinInput = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = key,
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        fontWeight = FontWeight.SemiBold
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
            } else {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Private Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val encryptedCount = state.hiddenFiles.count { it.isVaultEncrypted }
                    Text(
                        text = "${state.hiddenFiles.size} hidden files • $encryptedCount AES-GCM encrypted locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (state.hiddenFiles.isEmpty()) {
                    NexaEmptyState(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Private Vault is Empty",
                        subtitle = "Hide sensitive cloud files from the Cloud tab or tap Hide File above to protect them with local AES-GCM encryption.",
                        actionLabel = "Hide a Cloud File",
                        onAction = { showAddFromCloudDialog = true }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.hiddenFiles, key = { it.uuid }) { file ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CloudFileListRow(
                                    file = file,
                                    onClick = {
                                        scope.launch {
                                            val openPath = viewModel.openVaultFilePath(file)
                                            if (openPath != null) {
                                                if (file.category == FileCategory.IMAGES) {
                                                    onOpenImageViewer(openPath, file.displayName, file.uuid)
                                                } else {
                                                    onOpenInAppFileViewer(openPath, file.displayName, file.mimeType, file.uuid)
                                                }
                                            } else if (file.category == FileCategory.IMAGES) {
                                                downloadPromptFile = file
                                            } else {
                                                previewFile = file
                                            }
                                        }
                                    },
                                    onPreview = {
                                        scope.launch {
                                            val openPath = viewModel.openVaultFilePath(file)
                                            if (openPath != null) {
                                                if (file.category == FileCategory.IMAGES) {
                                                    onOpenImageViewer(openPath, file.displayName, file.uuid)
                                                } else {
                                                    onOpenInAppFileViewer(openPath, file.displayName, file.mimeType, file.uuid)
                                                }
                                            } else {
                                                previewFile = file
                                            }
                                        }
                                    },
                                    onDetails = { detailsFile = file },
                                    onRename = {},
                                    onMove = {},
                                    onDownload = { viewModel.downloadFile(file) },
                                    onShare = {},
                                    onToggleFavorite = { viewModel.toggleFavorite(file) },
                                    onToggleHidden = { viewModel.unhideFile(file) },
                                    onDelete = {
                                        if (state.confirmBeforeDeleting) confirmDeleteFile = file
                                        else viewModel.deleteFile(file)
                                    }
                                )
                                if (!file.isVaultEncrypted && file.localCachedPath?.let { File(it).exists() } == true) {
                                    TextButton(onClick = { viewModel.encryptOfflineCopy(file) }) {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Encrypt offline copy (AES-GCM)")
                                    }
                                } else if (file.isVaultEncrypted) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "AES-GCM encrypted locally",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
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

    if (showAddFromCloudDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showAddFromCloudDialog = false },
            title = { Text("Move File to Private Vault", fontWeight = FontWeight.Bold) },
            text = {
                if (state.visibleCloudFiles.isEmpty()) {
                    Text("No visible cloud files available to hide.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.visibleCloudFiles, key = { it.uuid }) { file ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.hideCloudFile(file)
                                        showAddFromCloudDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FileTypeBadge(mimeType = file.mimeType, fileName = file.displayName, size = 38.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(FileUtils.formatBytes(file.sizeBytes), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddFromCloudDialog = false }) { Text("Close") }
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
        FileDetailsDialog(
            file = file,
            folderName = "Private Vault",
            onDismiss = { detailsFile = null },
            onDownload = { viewModel.downloadFile(file) }
        )
    }

    confirmDeleteFile?.let { file ->
        ConfirmDeleteDialog(
            title = "Delete hidden file?",
            message = "Remove \"${file.displayName}\" from Private Vault?",
            onDismiss = { confirmDeleteFile = null },
            onConfirm = { viewModel.deleteFile(file) }
        )
    }
}
