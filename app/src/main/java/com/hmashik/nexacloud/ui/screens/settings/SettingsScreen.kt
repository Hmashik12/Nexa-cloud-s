package com.hmashik.nexacloud.ui.screens.settings

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.hmashik.nexacloud.BuildConfig
import com.hmashik.nexacloud.domain.model.AppIconPack
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.SortField
import com.hmashik.nexacloud.domain.model.StorageDestinationType
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.domain.model.ViewMode
import com.hmashik.nexacloud.ui.components.AppIconSlot
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.components.TopBarTransferShortcutButton
import com.hmashik.nexacloud.ui.components.appIcon
import com.hmashik.nexacloud.ui.components.resolveAppIcon
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.i18n.SupportedLanguage
import com.hmashik.nexacloud.ui.screens.telegram.CircleIconButton
import com.hmashik.nexacloud.ui.theme.LocalThemeRevealOrigin
import com.hmashik.nexacloud.ui.theme.NexaSuccess
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.ui.theme.NexaThemePresets
import com.hmashik.nexacloud.ui.theme.findThemePreset
import com.hmashik.nexacloud.utils.FileUtils
import java.io.File
import java.util.Locale

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTelegramTab: () -> Unit,
    onOpenTelegramAuth: () -> Unit = {},
    onOpenSecurityAndBackup: () -> Unit = {},
    onOpenTransfers: () -> Unit = {},
    onOpenStorageDestination: () -> Unit = {},
    onOpenAppUiStyle: () -> Unit = {},
    onOpenAppStorageManager: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    var showThemePickerDialog by remember { mutableStateOf(false) }
    var showIconPackDialog by remember { mutableStateOf(false) }
    var pendingIconPack by remember { mutableStateOf<AppIconPack?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showDefaultViewMenu by remember { mutableStateOf(false) }
    var showDevicesDialog by remember { mutableStateOf(false) }
    var showImgbbKeyDialog by remember { mutableStateOf(false) }
    var showDeveloperProfileDialog by remember { mutableStateOf(false) }
    var showAppProfileDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val folderSyncPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.assignSyncFolder(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.sendTestReminderNotification()
        } else {
            viewModel.setBackupRemindersEnabled(false)
        }
    }

    val currentPreset = remember(state.preferences.themePresetId) {
        findThemePreset(state.preferences.themePresetId)
    }
    val themeSummary = remember(state.preferences) {
        val modeLabel = when (state.preferences.themeMode) {
            ThemeMode.LIGHT -> "Light"
            ThemeMode.DARK -> "Dark"
            ThemeMode.SYSTEM -> "System"
        }
        val colorLabel = when {
            state.preferences.useDynamicColors -> "Dynamic Material You"
            !state.preferences.customAccentColorHex.isNullOrBlank() -> "Custom Accent (${state.preferences.customAccentColorHex})"
            else -> currentPreset.name
        }
        "$modeLabel • $colorLabel"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircleIconButton(
                        icon = appIcon(AppIconSlot.BACK),
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = strings.settings,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TopBarTransferShortcutButton(
                        activeCount = state.activeTransfersCount,
                        onClick = onOpenTransfers
                    )
                }
            }

            // Connected Telegram Cloud Profile & Multi-Account
            item { SettingsSectionTitle(strings.telegramSessionSection) }
            item {
                SettingsGroupCard {
                    val photoFile = remember(state.telegramProfilePhotoPath) {
                        state.telegramProfilePhotoPath
                            ?.takeIf { it.isNotBlank() }
                            ?.let { File(it) }
                            ?.takeIf { it.exists() && it.length() > 0L }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            NexaTelegramBlue.copy(alpha = 0.25f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                                .border(1.5.dp, NexaTelegramBlue.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoFile != null) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = photoFile),
                                    contentDescription = state.telegramUser?.fullName ?: "Telegram profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (state.telegramUser != null) {
                                val initials = state.telegramUser!!.fullName
                                    .split(' ')
                                    .filter { it.isNotBlank() }
                                    .take(2)
                                    .joinToString("") { it.first().uppercaseChar().toString() }
                                    .ifBlank { "TG" }
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NexaTelegramBlue
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    tint = NexaTelegramBlue
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.telegramUser?.fullName ?: "Telegram Not Connected",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (state.telegramUser != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = NexaSuccess.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = NexaSuccess,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val profileSub = if (state.telegramUser != null) {
                                listOfNotNull(
                                    state.telegramUser?.phoneNumber?.takeIf { it.isNotBlank() },
                                    state.telegramUser?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ).joinToString(" • ").ifBlank { "Telegram Cloud active" }
                            } else {
                                "Tap Connect to sign in with Telegram"
                            }
                            Text(
                                text = profileSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.telegramUser != null) {
                            TextButton(
                                onClick = { viewModel.logoutTelegram() },
                                modifier = Modifier.testTag("settings_logout_telegram")
                            ) {
                                Text("Log Out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onOpenTelegramAuth,
                                shape = CircleShape,
                                modifier = Modifier.testTag("settings_connect_telegram")
                            ) {
                                Text("Connect", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Telegram Accounts (${state.telegramAccounts.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { viewModel.addAnotherTelegramAccount(onOpenTelegramAuth) },
                                modifier = Modifier.testTag("settings_add_telegram_account")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Account", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (state.telegramAccounts.isEmpty()) {
                            Text(
                                text = "Add multiple Telegram accounts to switch storage clouds anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.telegramAccounts.forEach { acct ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (acct.isActive) {
                                        NexaTelegramBlue.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
                                    },
                                    border = BorderStroke(
                                        width = if (acct.isActive) 1.5.dp else 1.dp,
                                        color = if (acct.isActive) NexaTelegramBlue.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (!acct.isActive) {
                                                viewModel.switchTelegramAccount(acct)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Leading Icon in front of each account (Click to switch or shows Active checkmark)
                                        IconButton(
                                            onClick = {
                                                if (!acct.isActive) {
                                                    viewModel.switchTelegramAccount(acct)
                                                }
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            if (acct.isActive) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = "Active account",
                                                    tint = NexaTelegramBlue,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.Sync,
                                                    contentDescription = "Switch to ${acct.fullName}",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        // Profile Avatar (Initial)
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (acct.isActive) NexaTelegramBlue.copy(alpha = 0.25f)
                                                    else MaterialTheme.colorScheme.surface
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = acct.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "T",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (acct.isActive) NexaTelegramBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = acct.fullName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (acct.isActive) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = NexaSuccess.copy(alpha = 0.16f)
                                                    ) {
                                                        Text(
                                                            text = "Active",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = NexaSuccess,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = listOfNotNull(
                                                    acct.phoneNumber.takeIf { it.isNotBlank() },
                                                    acct.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                                ).joinToString(" • ").ifBlank { acct.dbDirectoryName },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (!acct.isActive) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Button(
                                                onClick = { viewModel.switchTelegramAccount(acct) },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Sync,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Switch", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(modifier = Modifier.width(2.dp))
                                            IconButton(
                                                onClick = { viewModel.removeTelegramAccount(acct) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Remove account",
                                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val destType = StorageDestinationType.fromStored(state.preferences.storageDestinationType)
                    val isDefaultDest = state.preferences.storageDestinationChatId == 0L
                    val destSubtitle = buildString {
                        append(state.preferences.storageDestinationTitle)
                        append(" • ")
                        append(destType.label)
                        state.preferences.storageDestinationUsername?.takeIf { it.isNotBlank() }?.let { uname ->
                            append(" • @$uname")
                        }
                    }
                    SettingsListItem(
                        title = "Telegram Storage Destination",
                        subtitle = destSubtitle,
                        leadingIcon = Icons.Outlined.CloudQueue,
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isDefaultDest) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "Default",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        modifier = Modifier.testTag("settings_storage_destination"),
                        onClick = onOpenStorageDestination
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val hasImgbbKey = state.preferences.imgbbApiKey.isNotBlank()
                    SettingsListItem(
                        title = "ImgBB API Key (Folder Covers)",
                        subtitle = if (hasImgbbKey) {
                            "Configured (••••${state.preferences.imgbbApiKey.takeLast(4)})"
                        } else {
                            "Optional • Set ImgBB key to host custom Telegram group photos"
                        },
                        leadingIcon = Icons.Outlined.Key,
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("settings_imgbb_api_key"),
                        onClick = { showImgbbKeyDialog = true }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Auto Sync Metadata",
                        subtitle = "Keep local Telegram folders & index updated automatically",
                        leadingIcon = Icons.Outlined.Sync,
                        trailing = {
                            Switch(
                                checked = state.preferences.autoSyncEnabled,
                                onCheckedChange = { viewModel.setAutoSync(it) }
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Connected Devices (${state.devices.size})",
                        subtitle = "${state.deviceModelLabel} • Last synced: ${FileUtils.formatDateTime(state.preferences.lastSyncTimestamp)}",
                        leadingIcon = Icons.Outlined.Devices,
                        onClick = { showDevicesDialog = true }
                    )
                }
            }

            // Folder Auto-Sync (Device folder -> Telegram Saved Messages)
            item { SettingsSectionTitle(strings.folderAutoSyncSection) }
            item {
                SettingsGroupCard {
                    val syncedUri = state.preferences.syncedFolderUri
                    val syncedLabel = state.preferences.syncedFolderLabel
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderShared,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (!syncedUri.isNullOrBlank()) {
                                        "Syncing: ${syncedLabel ?: "Selected folder"}"
                                    } else {
                                        "Assign a folder to sync"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (!syncedUri.isNullOrBlank()) {
                                        "Last synced: ${FileUtils.formatDateTime(state.preferences.lastFolderSyncAt)} • Periodic 6h + manual"
                                    } else {
                                        "Choose any device folder to automatically back up new files to Telegram Cloud."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (syncedUri.isNullOrBlank()) {
                            Button(
                                onClick = { folderSyncPicker.launch(null) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_assign_sync_folder")
                            ) {
                                Icon(Icons.Outlined.FolderShared, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Assign a folder to sync", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.triggerFolderSyncNow() },
                                    shape = CircleShape,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Folder Now", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { folderSyncPicker.launch(null) },
                                    shape = CircleShape
                                ) {
                                    Text("Change")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.unlinkSyncFolder() },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Outlined.StopCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop Sync", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Appearance (App UI Style + Rich Theme Picker + Dynamic Colours + Animations)
            item { SettingsSectionTitle(strings.appearanceSection) }
            item {
                SettingsGroupCard {
                    val activeUiStyle = remember(state.preferences.appUiStyle) {
                        AppUiStyle.fromId(state.preferences.appUiStyle)
                    }
                    SettingsListItem(
                        title = strings.appUiStyleLabel,
                        subtitle = "${activeUiStyle.title} • ${activeUiStyle.description}",
                        leadingIcon = Icons.Outlined.AutoAwesome,
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        modifier = Modifier.testTag("settings_app_ui_style"),
                        onClick = onOpenAppUiStyle
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = strings.themeLabel,
                        subtitle = themeSummary,
                        leadingIcon = Icons.Outlined.Palette,
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        },
                        onClick = { showThemePickerDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val activeIconPack = remember(state.preferences.appIconPackId) {
                        AppIconPack.fromId(state.preferences.appIconPackId)
                    }
                    SettingsListItem(
                        title = "App Icon System (20 Styles)",
                        subtitle = "${activeIconPack.title} • ${activeIconPack.subtitle}",
                        leadingIcon = resolveAppIcon(activeIconPack, AppIconSlot.TOOLS, selected = true),
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = resolveAppIcon(activeIconPack, AppIconSlot.HOME, selected = true),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Icon(
                                    imageVector = resolveAppIcon(activeIconPack, AppIconSlot.FILES, selected = false),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("settings_app_icon_pack"),
                        onClick = { showIconPackDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val currentLanguage = remember(state.preferences.languageCode) {
                        SupportedLanguage.fromCode(state.preferences.languageCode)
                    }
                    SettingsListItem(
                        title = strings.languageLabel,
                        subtitle = "${currentLanguage.flagEmoji} ${currentLanguage.nativeName} (${currentLanguage.englishName})",
                        leadingIcon = Icons.Outlined.Language,
                        onClick = { showLanguageDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    SettingsListItem(
                        title = "Dynamic colours (Android 12+)",
                        subtitle = if (dynamicSupported) "Use wallpaper Material You palette" else "Requires Android 12 or higher",
                        leadingIcon = Icons.Outlined.Colorize,
                        trailing = {
                            Switch(
                                checked = state.preferences.useDynamicColors,
                                enabled = dynamicSupported,
                                onCheckedChange = { viewModel.setUseDynamicColors(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Animations",
                        subtitle = "Enable circular theme reveal & smooth UI transitions",
                        leadingIcon = Icons.Outlined.Animation,
                        trailing = {
                            Switch(
                                checked = state.preferences.animationsEnabled,
                                onCheckedChange = { viewModel.setAnimationsEnabled(it) }
                            )
                        }
                    )
                }
            }

            // File Management
            item { SettingsSectionTitle(strings.fileManagementSection) }
            item {
                SettingsGroupCard {
                    Box {
                        SettingsListItem(
                            title = "Default Cloud View",
                            subtitle = "${state.preferences.defaultViewMode.label} view",
                            leadingIcon = Icons.Outlined.GridView,
                            onClick = { showDefaultViewMenu = true }
                        )
                        DropdownMenu(
                            expanded = showDefaultViewMenu,
                            onDismissRequest = { showDefaultViewMenu = false }
                        ) {
                            ViewMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text("${mode.label} view") },
                                    trailingIcon = {
                                        if (state.preferences.defaultViewMode == mode) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    onClick = {
                                        showDefaultViewMenu = false
                                        viewModel.setDefaultViewMode(mode)
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Default Sorting",
                        subtitle = "${state.preferences.defaultSortField.label} (${state.preferences.defaultSortOrder.name})",
                        leadingIcon = Icons.AutoMirrored.Outlined.Sort,
                        onClick = {
                            val nextField = when (state.preferences.defaultSortField) {
                                SortField.DATE -> SortField.NAME
                                SortField.NAME -> SortField.SIZE
                                SortField.SIZE -> SortField.TYPE
                                SortField.TYPE -> SortField.DATE
                            }
                            viewModel.setDefaultSort(nextField, state.preferences.defaultSortOrder)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Show hidden files",
                        subtitle = "Display dot-files and hidden folders in device browser",
                        leadingIcon = Icons.Outlined.Visibility,
                        trailing = {
                            Switch(
                                checked = state.preferences.showHiddenFiles,
                                onCheckedChange = { viewModel.setShowHiddenFiles(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Show file extensions",
                        subtitle = "Show suffixes like .jpg, .pdf, .apk in file titles",
                        leadingIcon = Icons.Outlined.Extension,
                        trailing = {
                            Switch(
                                checked = state.preferences.showFileExtensions,
                                onCheckedChange = { viewModel.setShowFileExtensions(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Use recycle bin",
                        subtitle = "Move deleted items to Recycle Bin instead of erasing immediately",
                        leadingIcon = Icons.Outlined.DeleteSweep,
                        trailing = {
                            Switch(
                                checked = state.preferences.useRecycleBin,
                                onCheckedChange = { viewModel.setUseRecycleBin(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Confirm before deleting",
                        subtitle = "Always ask for confirmation before removing files or folders",
                        leadingIcon = Icons.Outlined.Shield,
                        trailing = {
                            Switch(
                                checked = state.preferences.confirmBeforeDeleting,
                                onCheckedChange = { viewModel.setConfirmBeforeDeleting(it) }
                            )
                        }
                    )
                }
            }

            // Security & Private Vault
            item { SettingsSectionTitle(strings.securitySection) }
            item {
                SettingsGroupCard {
                    SettingsListItem(
                        title = "Biometric / Device App Lock",
                        subtitle = if (state.biometricSupported) "Require fingerprint or lock on launch" else "No device lock enrolled",
                        leadingIcon = Icons.Outlined.Fingerprint,
                        trailing = {
                            Switch(
                                checked = state.preferences.biometricLockEnabled,
                                enabled = state.biometricSupported,
                                onCheckedChange = { viewModel.setBiometricLock(it) }
                            )
                        }
                    )
                    if (state.preferences.biometricLockEnabled && state.biometricSupported) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.LockClock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.autoLockTimeoutLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0L to "Immediate", 30L to "30s", 60L to "1m", 300L to "5m").forEach { (sec, label) ->
                                    val selected = state.preferences.appLockTimeoutSeconds == sec
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.setAppLockTimeoutSeconds(sec) }
                                            .testTag("settings_autolock_${sec}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Private Vault PIN",
                        subtitle = if (state.preferences.vaultPinConfigured) "4-digit PIN configured (tap to reset)" else "Not set yet (set inside Private Vault)",
                        leadingIcon = Icons.Outlined.LockReset,
                        onClick = {
                            if (state.preferences.vaultPinConfigured) {
                                viewModel.resetVaultPin()
                            }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Security Log & JSON Backup",
                        subtitle = "View login audit log & export/import metadata JSON",
                        leadingIcon = Icons.Outlined.Shield,
                        onClick = onOpenSecurityAndBackup
                    )
                }
            }

            // Transfers & Notifications
            item { SettingsSectionTitle(strings.transfersNotifSection) }
            item {
                SettingsGroupCard {
                    SettingsListItem(
                        title = strings.transfers,
                        subtitle = "View active queue, live speed, ETA & transfer history",
                        leadingIcon = Icons.Outlined.SwapVert,
                        trailing = {
                            if (state.activeTransfersCount > 0) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${state.activeTransfersCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = onOpenTransfers
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        var customLimitTargetIsUpload by remember { mutableStateOf<Boolean?>(null) }
                        var customLimitDraft by remember { mutableStateOf("") }
                        var customLimitError by remember { mutableStateOf<String?>(null) }
                        val concurrencyPresets = listOf(1, 2, 5, 10, 20, 30)

                        Text(
                            text = strings.parallelTransfersLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        // Simultaneous Uploads (1..30)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.maxConcurrentUploadsLabel, style = MaterialTheme.typography.bodySmall)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        customLimitDraft = state.preferences.maxConcurrentUploads.toString()
                                        customLimitError = null
                                        customLimitTargetIsUpload = true
                                    }
                                    .testTag("settings_custom_concurrent_uploads_btn")
                            ) {
                                Text(
                                    text = "${state.preferences.maxConcurrentUploads} / 30 • Custom",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Slider(
                            value = state.preferences.maxConcurrentUploads.toFloat(),
                            onValueChange = { viewModel.setMaxConcurrentUploads(kotlin.math.round(it).toInt().coerceIn(1, 30)) },
                            valueRange = 1f..30f,
                            steps = 28,
                            modifier = Modifier.testTag("settings_concurrent_uploads_slider")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            concurrencyPresets.forEach { n ->
                                val active = state.preferences.maxConcurrentUploads == n
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.setMaxConcurrentUploads(n) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$n",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Simultaneous Downloads (1..30)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.maxConcurrentDownloadsLabel, style = MaterialTheme.typography.bodySmall)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        customLimitDraft = state.preferences.maxConcurrentDownloads.toString()
                                        customLimitError = null
                                        customLimitTargetIsUpload = false
                                    }
                                    .testTag("settings_custom_concurrent_downloads_btn")
                            ) {
                                Text(
                                    text = "${state.preferences.maxConcurrentDownloads} / 30 • Custom",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Slider(
                            value = state.preferences.maxConcurrentDownloads.toFloat(),
                            onValueChange = { viewModel.setMaxConcurrentDownloads(kotlin.math.round(it).toInt().coerceIn(1, 30)) },
                            valueRange = 1f..30f,
                            steps = 28,
                            modifier = Modifier.testTag("settings_concurrent_downloads_slider")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            concurrencyPresets.forEach { n ->
                                val active = state.preferences.maxConcurrentDownloads == n
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.setMaxConcurrentDownloads(n) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$n",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        val targetIsUpload = customLimitTargetIsUpload
                        if (targetIsUpload != null) {
                            AlertDialog(
                                onDismissRequest = { customLimitTargetIsUpload = null },
                                title = {
                                    Text(
                                        if (targetIsUpload) "Custom Upload Limit" else "Custom Download Limit",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Enter a concurrent limit between 1 and 30.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = customLimitDraft,
                                            onValueChange = { raw ->
                                                customLimitDraft = raw.filter { it.isDigit() }.take(2)
                                                customLimitError = null
                                            },
                                            label = { Text("Concurrent Limit (1–30)") },
                                            singleLine = true,
                                            isError = customLimitError != null,
                                            supportingText = customLimitError?.let { err -> { Text(err) } },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val parsed = customLimitDraft.toIntOrNull()
                                            if (parsed == null || parsed !in 1..30) {
                                                customLimitError = "Enter a number from 1 to 30"
                                            } else {
                                                if (targetIsUpload) viewModel.setMaxConcurrentUploads(parsed)
                                                else viewModel.setMaxConcurrentDownloads(parsed)
                                                customLimitTargetIsUpload = null
                                            }
                                        }
                                    ) {
                                        Text("Apply")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { customLimitTargetIsUpload = null }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Wi-Fi Only Uploads",
                        subtitle = "Wait for Wi-Fi before uploading files",
                        trailing = {
                            Switch(
                                checked = state.preferences.wifiOnlyUploads,
                                onCheckedChange = { viewModel.setWifiOnlyUploads(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Upload Notifications",
                        leadingIcon = Icons.Outlined.Notifications,
                        trailing = {
                            Switch(
                                checked = state.preferences.uploadNotificationsEnabled,
                                onCheckedChange = { viewModel.setUploadNotifications(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Download Notifications",
                        leadingIcon = Icons.Outlined.Notifications,
                        trailing = {
                            Switch(
                                checked = state.preferences.downloadNotificationsEnabled,
                                onCheckedChange = { viewModel.setDownloadNotifications(it) }
                            )
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Backup & Activity Reminders",
                        subtitle = "Random push reminders to visit NexaCloud & back up new files",
                        leadingIcon = Icons.Outlined.Notifications,
                        trailing = {
                            Switch(
                                checked = state.preferences.backupRemindersEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    viewModel.setBackupRemindersEnabled(enabled)
                                }
                            )
                        }
                    )
                    if (state.preferences.backupRemindersEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Reminder Frequency",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(6L, 12L, 24L, 48L).forEach { hours ->
                                    val selected = state.preferences.backupReminderIntervalHours == hours
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.setBackupReminderIntervalHours(hours) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${hours}h",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                            context,
                                            android.Manifest.permission.POST_NOTIFICATIONS
                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            viewModel.sendTestReminderNotification()
                                        } else {
                                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        viewModel.sendTestReminderNotification()
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_test_reminder_btn")
                            ) {
                                Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Send Test Reminder Now")
                            }
                        }
                    }
                }
            }

            // Offline Storage & Advanced
            item { SettingsSectionTitle(strings.storageAdvancedSection) }
            item {
                SettingsGroupCard {
                    SettingsListItem(
                        title = "Rebuild file index",
                        subtitle = "Re-scan device media & Telegram Cloud files",
                        leadingIcon = Icons.Outlined.Refresh,
                        trailing = if (state.isRebuildingIndex) {
                            { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
                        } else null,
                        onClick = { viewModel.rebuildFileIndex() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.storageBreakdownLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val b = state.cacheBreakdown
                        StorageMetricRow("Offline Cloud Downloads", FileUtils.formatBytes(b.offlineCloudBytes))
                        StorageMetricRow("Temp Staging Cache", FileUtils.formatBytes(b.stagingCacheBytes))
                        StorageMetricRow("Coil Image Cache", FileUtils.formatBytes(b.coilCacheBytes))
                        StorageMetricRow("Other App Cache", FileUtils.formatBytes(b.otherCacheBytes))
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = strings.clearTempCacheLabel,
                        subtitle = "Total temp cache: ${FileUtils.formatBytes(state.cacheSizeBytes)} (preserves active uploads)",
                        leadingIcon = Icons.Outlined.CleaningServices,
                        onClick = { viewModel.clearLocalCache() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = strings.cleanOfflineDownloadsLabel,
                        subtitle = "Offline copies: ${FileUtils.formatBytes(state.offlineDownloadsSizeBytes)}",
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        onClick = { viewModel.cleanupDownloads() }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = strings.storageManagerLabel,
                        subtitle = strings.storageManagerSubtitle,
                        leadingIcon = Icons.Outlined.CloudQueue,
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("settings_app_storage_manager"),
                        onClick = onOpenAppStorageManager
                    )
                }
            }

            // About
            item { SettingsSectionTitle(strings.aboutSection) }
            item {
                SettingsGroupCard {
                    SettingsListItem(
                        title = strings.developerProfile,
                        subtitle = "HM ASHIK • Owner & Creator",
                        leadingIcon = Icons.Outlined.Person,
                        onClick = { showDeveloperProfileDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = strings.appProfile,
                        subtitle = "NexaCloud v${BuildConfig.VERSION_NAME} • Technical & Security Profile",
                        leadingIcon = Icons.Outlined.Info,
                        onClick = { showAppProfileDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Privacy Policy",
                        leadingIcon = Icons.Outlined.Policy,
                        onClick = { showPrivacyDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsListItem(
                        title = "Open-Source Licenses",
                        leadingIcon = Icons.Outlined.Info,
                        onClick = { showLicensesDialog = true }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showThemePickerDialog) {
        ThemePickerDialog(
            currentMode = state.preferences.themeMode,
            currentPresetId = state.preferences.themePresetId,
            currentCustomAccentHex = state.preferences.customAccentColorHex,
            useDynamicColors = state.preferences.useDynamicColors,
            onSelectMode = { viewModel.setThemeMode(it) },
            onSelectPreset = { presetId ->
                viewModel.setUseDynamicColors(false)
                viewModel.setThemePreset(presetId, null)
            },
            onApplyCustomAccent = { hex ->
                viewModel.setUseDynamicColors(false)
                viewModel.setThemePreset(state.preferences.themePresetId, hex)
            },
            onDismiss = { showThemePickerDialog = false }
        )
    }

    if (showIconPackDialog) {
        IconPackPickerDialog(
            currentPackId = state.preferences.appIconPackId,
            onSelectPack = { packId ->
                showIconPackDialog = false
                val target = AppIconPack.fromId(packId)
                if (!target.id.equals(state.preferences.appIconPackId, ignoreCase = true)) {
                    pendingIconPack = target
                }
            },
            onDismiss = { showIconPackDialog = false }
        )
    }

    pendingIconPack?.let { targetPack ->
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { pendingIconPack = null },
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = resolveAppIcon(targetPack, AppIconSlot.TOOLS, selected = true),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Apply ${targetPack.title}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "NexaCloud will switch all tabs, toolbars, and action icons to \"${targetPack.title}\" and perform a clean restart so every screen updates immediately.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            AppIconSlot.HOME,
                            AppIconSlot.FILES,
                            AppIconSlot.CLOUD,
                            AppIconSlot.SEARCH,
                            AppIconSlot.TOOLS,
                            AppIconSlot.UPLOAD
                        ).forEach { slot ->
                            Icon(
                                imageVector = resolveAppIcon(targetPack, slot, selected = true),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = targetPack
                        pendingIconPack = null
                        scope.launch {
                            viewModel.persistAppIconPack(chosen.id)
                            val launchIntent = context.packageManager
                                .getLaunchIntentForPackage(context.packageName)
                            if (launchIntent?.component != null && activity != null) {
                                val restartIntent = Intent.makeRestartActivityTask(launchIntent.component)
                                activity.startActivity(restartIntent)
                                activity.finishAffinity()
                            } else {
                                activity?.recreate()
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("icon_pack_confirm_restart_btn")
                ) {
                    Text("Apply & Restart")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingIconPack = null },
                    modifier = Modifier.testTag("icon_pack_cancel_btn")
                ) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguageCode = state.preferences.languageCode,
            onSelectLanguage = {
                viewModel.setLanguageCode(it)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showDevicesDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showDevicesDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Registered Devices", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.devices.isEmpty()) {
                        Text("${state.deviceModelLabel} is the active Telegram Cloud device.")
                    } else {
                        state.devices.forEach { device ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (device.isCurrentDevice) "${device.deviceName} (This device)" else device.deviceName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${device.osVersion} • ${device.syncStatus} • ${FileUtils.formatDateTime(device.lastActiveAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!device.isCurrentDevice) {
                                    TextButton(onClick = { viewModel.removeDevice(device.deviceId) }) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showDevicesDialog = false }, shape = CircleShape) { Text("Done") }
            }
        )
    }

    if (showImgbbKeyDialog) {
        RegisterModalBlur()
        var keyDraft by remember(state.preferences.imgbbApiKey) {
            mutableStateOf(state.preferences.imgbbApiKey)
        }
        var revealKey by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showImgbbKeyDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("ImgBB API Key", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your ImgBB API key to upload custom folder cover photos when creating Telegram Cloud folder groups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("ImgBB API Key") },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { revealKey = !revealKey }) {
                                Icon(
                                    imageVector = if (revealKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imgbb_api_key_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setImgbbApiKey(keyDraft)
                        showImgbbKeyDialog = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("imgbb_api_key_save_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (state.preferences.imgbbApiKey.isNotBlank()) {
                        TextButton(
                            onClick = {
                                viewModel.setImgbbApiKey("")
                                showImgbbKeyDialog = false
                            }
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showImgbbKeyDialog = false }) {
                        Text(strings.cancelLabel)
                    }
                }
            }
        )
    }

    if (showPrivacyDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "NexaCloud stores your uploaded cloud files inside your chosen Telegram storage destination (Saved Messages or dedicated Nexa Cloud folder groups) via TDLib. " +
                        "Folder metadata, preferences, and transfer queues are stored locally on your device using Room and encrypted Keystore storage. " +
                        "Telegram passwords, OTPs, TDLib keys, and your Private Vault PIN never leave your device."
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }, shape = CircleShape) { Text("Close") }
            }
        )
    }

    if (showDeveloperProfileDialog) {
        DeveloperProfileDialog(
            onDismiss = { showDeveloperProfileDialog = false }
        )
    }

    if (showAppProfileDialog) {
        AppProfileDialog(
            onDismiss = { showAppProfileDialog = false }
        )
    }

    if (showLicensesDialog) {
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Open-Source Licenses", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Built with Android Jetpack (Compose, Material 3, Room, WorkManager, DataStore, Biometric), " +
                        "Dagger Hilt, Kotlin Coroutines & Serialization, OkHttp, Coil, and Telegram Database Library (TDLib, Boost Software License 1.0)."
                )
            },
            confirmButton = {
                Button(onClick = { showLicensesDialog = false }, shape = CircleShape) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ThemePickerDialog(
    currentMode: ThemeMode,
    currentPresetId: String,
    currentCustomAccentHex: String?,
    useDynamicColors: Boolean,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectPreset: (String) -> Unit,
    onApplyCustomAccent: (String) -> Unit,
    onDismiss: () -> Unit
) {
    RegisterModalBlur()
    val view = LocalView.current
    val revealOrigin = LocalThemeRevealOrigin.current

    val initialColor = remember(currentCustomAccentHex) {
        currentCustomAccentHex?.let { hex ->
            runCatching { android.graphics.Color.parseColor(hex) }.getOrNull()
        }
    }
    val initialHsv = remember(initialColor) {
        FloatArray(3).apply {
            if (initialColor != null) {
                android.graphics.Color.colorToHSV(initialColor, this)
            } else {
                this[0] = 215f; this[1] = 0.80f; this[2] = 0.88f
            }
        }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val previewColor = remember(hue, sat, value) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    }
    var hexInput by remember(hue, sat, value) {
        mutableStateOf(
            String.format(Locale.US, "#%06X", 0xFFFFFF and previewColor.toArgb())
        )
    }

    fun updateRevealFromCenter(centerInRoot: Offset) {
        val w = view.width.coerceAtLeast(1).toFloat()
        val h = view.height.coerceAtLeast(1).toFloat()
        revealOrigin.originFraction = Offset(
            x = (centerInRoot.x / w).coerceIn(0.05f, 0.95f),
            y = (centerInRoot.y / h).coerceIn(0.05f, 0.95f)
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = "Appearance & Theme",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                Text("Brightness mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        var btnCenter by remember { mutableStateOf(Offset(view.width * 0.5f, view.height * 0.3f)) }
                        SegmentedButton(
                            selected = currentMode == mode,
                            onClick = {
                                updateRevealFromCenter(btnCenter)
                                onSelectMode(mode)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    btnCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                                }
                                .testTag("theme_${mode.name.lowercase()}")
                        ) {
                            Text(
                                when (mode) {
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.SYSTEM -> "System"
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Theme Presets (14)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                ) {
                    items(NexaThemePresets, key = { it.id }) { preset ->
                        val selected = !useDynamicColors && currentCustomAccentHex.isNullOrBlank() && currentPresetId == preset.id
                        var cardCenter by remember { mutableStateOf(Offset(view.width * 0.5f, view.height * 0.5f)) }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    cardCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                                }
                                .clickable {
                                    updateRevealFromCenter(cardCenter)
                                    onSelectPreset(preset.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(1.dp, preset.secondary, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Custom Accent Colour", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))

                Text("Hue", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor)
                )
                Text("Saturation", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = sat,
                    onValueChange = { sat = it },
                    valueRange = 0.2f..1f,
                    colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor)
                )
                Text("Brightness", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 0.25f..1f,
                    colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor)
                )

                var applyCenter by remember { mutableStateOf(Offset(view.width * 0.5f, view.height * 0.7f)) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            hexInput = raw.take(7)
                            if (raw.startsWith("#") && raw.length == 7) {
                                runCatching { android.graphics.Color.parseColor(raw) }.getOrNull()?.let { parsed ->
                                    val arr = FloatArray(3)
                                    android.graphics.Color.colorToHSV(parsed, arr)
                                    hue = arr[0]; sat = arr[1]; value = arr[2]
                                }
                            }
                        },
                        singleLine = true,
                        label = { Text("Hex") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            updateRevealFromCenter(applyCenter)
                            val valid = runCatching { android.graphics.Color.parseColor(hexInput) }.isSuccess
                            val chosen = if (valid) hexInput else String.format(Locale.US, "#%06X", 0xFFFFFF and previewColor.toArgb())
                            onApplyCustomAccent(chosen)
                        },
                        shape = CircleShape,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            applyCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        }
                    ) {
                        Text("Apply")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun IconPackPickerDialog(
    currentPackId: String,
    onSelectPack: (String) -> Unit,
    onDismiss: () -> Unit
) {
    RegisterModalBlur()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .padding(20.dp)
            ) {
                Text(
                    text = "App Icon System",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose from 20 distinct icon styles applied across tabs & actions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppIconPack.entries.forEach { pack ->
                        val selected = pack.id.equals(currentPackId, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectPack(pack.id) }
                                .testTag("icon_pack_${pack.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pack.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = pack.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        listOf(
                                            AppIconSlot.HOME,
                                            AppIconSlot.FILES,
                                            AppIconSlot.CLOUD,
                                            AppIconSlot.SEARCH,
                                            AppIconSlot.TOOLS,
                                            AppIconSlot.UPLOAD
                                        ).forEach { slot ->
                                            Icon(
                                                imageVector = resolveAppIcon(pack, slot, selected = true),
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    currentLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    RegisterModalBlur()
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = { Text("Choose Language", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportedLanguage.entries.forEach { lang ->
                    val selected = lang.code.equals(currentLanguageCode, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectLanguage(lang.code) }
                            .testTag("settings_lang_${lang.code}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lang.flagEmoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${lang.englishName} • ${lang.regionTag}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun StorageMetricRow(label: String, sizeText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = sizeText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    NexaGlassCard(
        shape = RoundedCornerShape(22.dp),
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun SettingsListItem(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    ListItem(
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    )
}
