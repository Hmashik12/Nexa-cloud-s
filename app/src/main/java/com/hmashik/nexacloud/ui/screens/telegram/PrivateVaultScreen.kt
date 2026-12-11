package com.hmashik.nexacloud.ui.screens.telegram

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.data.local.VaultFolderEntity
import com.hmashik.nexacloud.data.local.VaultItemEntity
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
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.theme.NexaError
import com.hmashik.nexacloud.utils.FileUtils
import kotlinx.coroutines.launch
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val biometricHelper = remember(context) { BiometricAuthHelper(context) }

    var pinInput by remember { mutableStateOf("") }
    var confirmFirstPin by remember { mutableStateOf<String?>(null) }
    var setupMismatch by remember { mutableStateOf<String?>(null) }

    var showAddMenu by remember { mutableStateOf(false) }
    var showAddBottomSheet by remember { mutableStateOf(false) }
    var showAddFromCloudDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameFolderTarget by remember { mutableStateOf<VaultFolderEntity?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<VaultFolderEntity?>(null) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showResetPinDialog by remember { mutableStateOf(false) }
    var confirmDeleteBatch by remember { mutableStateOf(false) }

    var downloadPromptFile by remember { mutableStateOf<CloudFile?>(null) }
    var previewFile by remember { mutableStateOf<CloudFile?>(null) }
    var detailsFile by remember { mutableStateOf<CloudFile?>(null) }
    var confirmDeleteFile by remember { mutableStateOf<CloudFile?>(null) }
    var confirmDeleteLocalItem by remember { mutableStateOf<VaultItemEntity?>(null) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importDeviceUris(uris)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importDeviceUris(uris)
    }

    fun triggerBiometric(onSuccess: () -> Unit = { viewModel.unlockWithBiometricSuccess() }) {
        if (activity != null && state.biometricAvailable) {
            biometricHelper.authenticate(
                activity = activity,
                onSuccess = onSuccess,
                onError = { /* User can enter PIN cleanly */ }
            )
        }
    }

    LaunchedEffect(state.isPinConfigured, state.isUnlocked, state.vaultBiometricEnabled) {
        if (state.isPinConfigured && !state.isUnlocked && state.biometricAvailable && state.vaultBiometricEnabled) {
            triggerBiometric()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onVaultStopped()
                Lifecycle.Event.ON_RESUME -> viewModel.onVaultResumed()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onVaultScreenLeft()
        }
    }

    BackHandler(enabled = state.isUnlocked && (state.selectedKeys.isNotEmpty() || (state.selectedTab == VaultGalleryTab.FOLDERS && state.currentFolderId != VaultFolderEntity.VAULT_ROOT_FOLDER_ID))) {
        when {
            state.selectedKeys.isNotEmpty() -> viewModel.clearSelection()
            state.selectedTab == VaultGalleryTab.FOLDERS && state.currentFolderId != VaultFolderEntity.VAULT_ROOT_FOLDER_ID ->
                viewModel.navigateUpFolder()
        }
    }

    fun openLocalItem(item: VaultItemEntity) {
        scope.launch {
            val openPath = viewModel.openLocalVaultItemPath(item) ?: return@launch
            if (item.categoryName == FileCategory.IMAGES.name) {
                onOpenImageViewer(openPath, item.displayName, "")
            } else {
                onOpenInAppFileViewer(openPath, item.displayName, item.mimeType, "")
            }
        }
    }

    fun openHiddenCloudFile(file: CloudFile) {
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
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (state.isUnlocked) {
                FloatingActionButton(
                    onClick = { showAddBottomSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("vault_fab_add")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add to Vault")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                        border = nexaSurfaceBorder(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (state.selectedTab == VaultGalleryTab.FOLDERS &&
                                    state.currentFolderId != VaultFolderEntity.VAULT_ROOT_FOLDER_ID
                                ) {
                                    viewModel.navigateUpFolder()
                                } else {
                                    onBack()
                                }
                            }
                            .testTag("vault_back_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }

                    if (state.isUnlocked) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = nexaSurfaceBorder(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectTab(VaultGalleryTab.SETTINGS) }
                                    .testTag("vault_settings_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Vault Settings")
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = nexaSurfaceBorder(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.lockVault() }
                                    .testTag("vault_lock_btn")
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
                        isSettingUp && confirmFirstPin == null -> "Set a 4-digit PIN to protect locally encrypted items and hidden files."
                        isSettingUp -> "Re-enter your 4-digit PIN to confirm."
                        else -> "Enter your 4-digit PIN or use fingerprint to unlock Private Vault."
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
                        Text(text = titleText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
                                if (!isSettingUp && state.biometricAvailable && state.vaultBiometricEnabled) "BIO" else "",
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
                                                    border = nexaSurfaceBorder(),
                                                    modifier = Modifier
                                                        .size(68.dp)
                                                        .clip(CircleShape)
                                                        .clickable { triggerBiometric() }
                                                        .testTag("vault_pin_bio_btn")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Outlined.Fingerprint, contentDescription = "Unlock with fingerprint", modifier = Modifier.size(30.dp))
                                                    }
                                                }
                                            }
                                            "DEL" -> {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surface,
                                                    border = nexaSurfaceBorder(),
                                                    modifier = Modifier
                                                        .size(68.dp)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                                        }
                                                        .testTag("vault_pin_del_btn")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Delete digit")
                                                    }
                                                }
                                            }
                                            else -> {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surface,
                                                    border = nexaSurfaceBorder(),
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
                                                        .testTag("vault_pin_key_$key")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(key, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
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
                    val totalVaultCount = state.localVaultItems.size + state.hiddenCloudFiles.size
                    val encryptedCount = state.localVaultItems.size + state.hiddenCloudFiles.count { it.isVaultEncrypted }
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Private Vault", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "$totalVaultCount protected items • $encryptedCount AES-GCM encrypted • Auto-lock: ${vaultAutoLockLabel(state.vaultAutoLockSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (state.isBusy) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }

                    // Independent gallery category tabs
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(VaultGalleryTab.entries) { tab ->
                            val selected = state.selectedTab == tab
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = if (selected) null else nexaSurfaceBorder(),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectTab(tab) }
                                    .testTag("vault_tab_${tab.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Filtered local & cloud lists per selected tab
                    val localFiltered = remember(state.selectedTab, state.localVaultItems, state.currentFolderId) {
                        when (state.selectedTab) {
                            VaultGalleryTab.PHOTOS -> state.localVaultItems.filter { it.categoryName == FileCategory.IMAGES.name }
                            VaultGalleryTab.VIDEOS -> state.localVaultItems.filter { it.categoryName == FileCategory.VIDEOS.name }
                            VaultGalleryTab.AUDIO -> state.localVaultItems.filter { it.categoryName == FileCategory.AUDIO.name }
                            VaultGalleryTab.FILES -> state.localVaultItems.filter {
                                it.categoryName !in setOf(FileCategory.IMAGES.name, FileCategory.VIDEOS.name, FileCategory.AUDIO.name)
                            }
                            VaultGalleryTab.FOLDERS -> state.localVaultItems.filter { it.folderId == state.currentFolderId }
                            VaultGalleryTab.HIDDEN_ITEMS -> state.localVaultItems
                            VaultGalleryTab.RECENTLY_ADDED -> state.localVaultItems.sortedByDescending { it.addedAt }
                            VaultGalleryTab.SETTINGS -> emptyList()
                        }
                    }
                    val cloudFiltered = remember(state.selectedTab, state.hiddenCloudFiles) {
                        when (state.selectedTab) {
                            VaultGalleryTab.PHOTOS -> state.hiddenCloudFiles.filter { it.category == FileCategory.IMAGES }
                            VaultGalleryTab.VIDEOS -> state.hiddenCloudFiles.filter { it.category == FileCategory.VIDEOS }
                            VaultGalleryTab.AUDIO -> state.hiddenCloudFiles.filter { it.category == FileCategory.AUDIO }
                            VaultGalleryTab.FILES -> state.hiddenCloudFiles.filter {
                                it.category !in setOf(FileCategory.IMAGES, FileCategory.VIDEOS, FileCategory.AUDIO)
                            }
                            VaultGalleryTab.FOLDERS -> emptyList()
                            VaultGalleryTab.HIDDEN_ITEMS -> state.hiddenCloudFiles
                            VaultGalleryTab.RECENTLY_ADDED -> state.hiddenCloudFiles.sortedByDescending { it.modifiedAt }
                            VaultGalleryTab.SETTINGS -> emptyList()
                        }
                    }

                    val allKeysInTab = remember(localFiltered, cloudFiltered) {
                        localFiltered.map { "v:${it.uuid}" } + cloudFiltered.map { "c:${it.uuid}" }
                    }
                    val allSelectedInTab = allKeysInTab.isNotEmpty() && state.selectedKeys.containsAll(allKeysInTab)
                    val bottomBarPad = if (state.selectedKeys.isNotEmpty()) 136.dp else 20.dp

                    if (state.selectedTab == VaultGalleryTab.SETTINGS) {
                        VaultSettingsTabContent(
                            state = state,
                            onChangePinClick = { showChangePinDialog = true },
                            onResetPinClick = { showResetPinDialog = true },
                            onToggleBiometric = { viewModel.setVaultBiometricEnabled(it) },
                            onSelectAutoLockSeconds = { viewModel.setVaultAutoLockSeconds(it) },
                            bottomPadding = 24.dp
                        )
                    } else {
                        if (allKeysInTab.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (allSelectedInTab) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = nexaSurfaceBorder(),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.selectAll(allKeysInTab) }
                                        .testTag("vault_select_all_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (allSelectedInTab) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (allSelectedInTab) "Deselect All" else "Select All (${allKeysInTab.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        if (state.selectedTab == VaultGalleryTab.FOLDERS) {
                            val currentFolder = state.vaultFolders.firstOrNull { it.id == state.currentFolderId }
                            val subFolders = remember(state.vaultFolders, state.currentFolderId) {
                                state.vaultFolders.filter { it.parentId == state.currentFolderId }
                            }
                            if (currentFolder == null && subFolders.isEmpty() && localFiltered.isEmpty()) {
                                NexaEmptyState(
                                    icon = Icons.Outlined.CreateNewFolder,
                                    title = "No Vault Folders Yet",
                                    subtitle = "Organize sensitive encrypted files into dedicated offline Vault folders.",
                                    actionLabel = "Create Folder",
                                    onAction = { showCreateFolderDialog = true }
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomBarPad),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (currentFolder != null) {
                                        item {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Folder: ${currentFolder.name}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                TextButton(onClick = { viewModel.navigateUpFolder() }) {
                                                    Text("Up")
                                                }
                                            }
                                        }
                                    }
                                    items(subFolders, key = { it.id }) { folder ->
                                        val count = state.localVaultItems.count { it.folderId == folder.id }
                                        VaultFolderCard(
                                            folder = folder,
                                            itemCount = count,
                                            onOpen = { viewModel.openVaultFolder(folder.id) },
                                            onRename = { renameFolderTarget = folder },
                                            onDelete = { deleteFolderTarget = folder }
                                        )
                                    }
                                    items(localFiltered, key = { "vl_${it.uuid}" }) { item ->
                                        val key = "v:${item.uuid}"
                                        VaultLocalListRow(
                                            item = item,
                                            isSelected = key in state.selectedKeys,
                                            selectionMode = state.selectedKeys.isNotEmpty(),
                                            onOpen = { openLocalItem(item) },
                                            onToggleSelect = { viewModel.toggleSelection(key) },
                                            onRestore = { viewModel.restoreLocalVaultItem(item) },
                                            onDelete = {
                                                if (state.confirmBeforeDeleting) confirmDeleteLocalItem = item
                                                else viewModel.deleteLocalVaultItem(item)
                                            }
                                        )
                                    }
                                }
                            }
                        } else if (localFiltered.isEmpty() && cloudFiltered.isEmpty()) {
                            val isMediaTab = state.selectedTab == VaultGalleryTab.PHOTOS || state.selectedTab == VaultGalleryTab.VIDEOS
                            NexaEmptyState(
                                icon = Icons.Outlined.VisibilityOff,
                                title = "No ${state.selectedTab.label} in Vault",
                                subtitle = "Import device media privately or hide cloud files. Locally imported Vault items are AES-GCM encrypted and stay strictly on your device.",
                                actionLabel = if (isMediaTab) "Import Photos / Videos" else "Import Files",
                                onAction = {
                                    if (isMediaTab) {
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(
                                                if (state.selectedTab == VaultGalleryTab.PHOTOS)
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                else
                                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                            )
                                        )
                                    } else {
                                        documentPickerLauncher.launch(arrayOf("*/*"))
                                    }
                                }
                            )
                        } else if (state.selectedTab == VaultGalleryTab.PHOTOS || state.selectedTab == VaultGalleryTab.VIDEOS) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomBarPad),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(localFiltered, key = { "vg_${it.uuid}" }) { item ->
                                    val key = "v:${item.uuid}"
                                    VaultLocalMediaGridCard(
                                        item = item,
                                        isSelected = key in state.selectedKeys,
                                        selectionMode = state.selectedKeys.isNotEmpty(),
                                        onOpen = { openLocalItem(item) },
                                        onToggleSelect = { viewModel.toggleSelection(key) },
                                        onRestore = { viewModel.restoreLocalVaultItem(item) },
                                        onDelete = {
                                            if (state.confirmBeforeDeleting) confirmDeleteLocalItem = item
                                            else viewModel.deleteLocalVaultItem(item)
                                        }
                                    )
                                }
                                items(cloudFiltered, key = { "cg_${it.uuid}" }) { file ->
                                    val key = "c:${file.uuid}"
                                    CloudFileListRow(
                                        file = file,
                                        isSelected = key in state.selectedKeys,
                                        selectionMode = state.selectedKeys.isNotEmpty(),
                                        onClick = { openHiddenCloudFile(file) },
                                        onLongClick = { viewModel.toggleSelection(key) },
                                        onPreview = { openHiddenCloudFile(file) },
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
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomBarPad),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(localFiltered, key = { "vl_${it.uuid}" }) { item ->
                                    val key = "v:${item.uuid}"
                                    VaultLocalListRow(
                                        item = item,
                                        isSelected = key in state.selectedKeys,
                                        selectionMode = state.selectedKeys.isNotEmpty(),
                                        onOpen = { openLocalItem(item) },
                                        onToggleSelect = { viewModel.toggleSelection(key) },
                                        onRestore = { viewModel.restoreLocalVaultItem(item) },
                                        onDelete = {
                                            if (state.confirmBeforeDeleting) confirmDeleteLocalItem = item
                                            else viewModel.deleteLocalVaultItem(item)
                                        }
                                    )
                                }
                                items(cloudFiltered, key = { "cl_${it.uuid}" }) { file ->
                                    val key = "c:${file.uuid}"
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CloudFileListRow(
                                            file = file,
                                            isSelected = key in state.selectedKeys,
                                            selectionMode = state.selectedKeys.isNotEmpty(),
                                            onClick = { openHiddenCloudFile(file) },
                                            onLongClick = { viewModel.toggleSelection(key) },
                                            onPreview = { openHiddenCloudFile(file) },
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
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.isUnlocked && state.selectedKeys.isNotEmpty(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                VaultSelectionBottomBar(
                    selectedCount = state.selectedKeys.size,
                    hasFolders = state.selectedKeys.any { it.startsWith("v:") },
                    onClear = { viewModel.clearSelection() },
                    onMoveToFolder = { showMoveFolderDialog = true },
                    onRestore = { viewModel.restoreSelectedItems() },
                    onDelete = { confirmDeleteBatch = true }
                )
            }
        }
    }

    if (showAddFromCloudDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showAddFromCloudDialog = false },
            title = { Text("Move Cloud File to Private Vault", fontWeight = FontWeight.Bold) },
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

    if (showCreateFolderDialog) {
        CreateOrRenameVaultFolderDialog(
            initialName = "",
            title = "New Vault Folder",
            confirmLabel = "Create",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                viewModel.createVaultFolder(name)
            }
        )
    }

    renameFolderTarget?.let { folder ->
        CreateOrRenameVaultFolderDialog(
            initialName = folder.name,
            title = "Rename Vault Folder",
            confirmLabel = "Rename",
            onDismiss = { renameFolderTarget = null },
            onConfirm = { newName ->
                renameFolderTarget = null
                viewModel.renameVaultFolder(folder, newName)
            }
        )
    }

    deleteFolderTarget?.let { folder ->
        ConfirmDeleteDialog(
            title = "Delete Vault folder?",
            message = "Delete \"${folder.name}\"? Encrypted items inside will be moved to Vault Root.",
            onDismiss = { deleteFolderTarget = null },
            onConfirm = {
                deleteFolderTarget = null
                viewModel.deleteVaultFolder(folder)
            }
        )
    }

    if (showMoveFolderDialog) {
        MoveVaultItemsFolderDialog(
            folders = state.vaultFolders,
            onDismiss = { showMoveFolderDialog = false },
            onSelectFolder = { folderId ->
                showMoveFolderDialog = false
                viewModel.moveSelectedToFolder(folderId)
            }
        )
    }

    if (showChangePinDialog) {
        ChangeVaultPinDialog(
            onDismiss = { showChangePinDialog = false },
            onConfirm = { oldPin, newPin, confirmPin ->
                viewModel.changePin(oldPin, newPin, confirmPin) {
                    showChangePinDialog = false
                }
            }
        )
    }

    if (showResetPinDialog) {
        ResetVaultPinDialog(
            canVerifyWithBiometric = state.biometricAvailable && state.vaultBiometricEnabled,
            onTriggerBiometricVerify = { onVerified -> triggerBiometric(onVerified) },
            onDismiss = { showResetPinDialog = false },
            onConfirmReset = { wipeLocal ->
                showResetPinDialog = false
                viewModel.resetPin(wipeLocal) {}
            }
        )
    }

    if (confirmDeleteBatch) {
        ConfirmDeleteDialog(
            title = "Remove ${state.selectedKeys.size} item(s) from Vault?",
            message = "Locally encrypted items will be permanently erased. Hidden Cloud items will follow your Recycle Bin setting.",
            confirmLabel = "Remove",
            onDismiss = { confirmDeleteBatch = false },
            onConfirm = {
                confirmDeleteBatch = false
                viewModel.deleteSelectedItemsPermanently()
            }
        )
    }

    confirmDeleteLocalItem?.let { item ->
        ConfirmDeleteDialog(
            title = "Delete encrypted item?",
            message = "Permanently erase \"${item.displayName}\" from Private Vault?",
            onDismiss = { confirmDeleteLocalItem = null },
            onConfirm = {
                confirmDeleteLocalItem = null
                viewModel.deleteLocalVaultItem(item)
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
            onConfirm = {
                confirmDeleteFile = null
                viewModel.deleteFile(file)
            }
        )
    }

    if (showAddBottomSheet) {
        VaultAddCategoryBottomSheet(
            onDismiss = { showAddBottomSheet = false },
            onPickPhotosVideos = {
                mediaPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            },
            onPickAudioDocs = {
                documentPickerLauncher.launch(arrayOf("*/*"))
            },
            onCreateFolder = {
                showCreateFolderDialog = true
            },
            onHideCloudFile = {
                showAddFromCloudDialog = true
            }
        )
    }
}

private data class VaultAddCardItem(
    val id: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultAddCategoryBottomSheet(
    onDismiss: () -> Unit,
    onPickPhotosVideos: () -> Unit,
    onPickAudioDocs: () -> Unit,
    onCreateFolder: () -> Unit,
    onHideCloudFile: () -> Unit
) {
    RegisterModalBlur()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cards = listOf(
        VaultAddCardItem("photos", "Photos / Videos", Icons.Outlined.PhotoLibrary, Color(0xFF10B981)),
        VaultAddCardItem("docs", "Files & Audio", Icons.Outlined.UploadFile, Color(0xFF3B82F6)),
        VaultAddCardItem("folder", "New Folder", Icons.Outlined.CreateNewFolder, Color(0xFF8B5CF6)),
        VaultAddCardItem("cloud", "Hide Cloud File", Icons.Outlined.VisibilityOff, MaterialTheme.colorScheme.primary)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 22.dp)
        ) {
            Text(
                text = "Add to Private Vault",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Choose how to encrypt and hide items securely",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cards.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onDismiss()
                                        when (item.id) {
                                            "photos" -> onPickPhotosVideos()
                                            "docs" -> onPickAudioDocs()
                                            "folder" -> onCreateFolder()
                                            "cloud" -> onHideCloudFile()
                                        }
                                    }
                                    .testTag("vault_add_cat_${item.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(item.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = item.accent,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(7.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
