package com.hmashik.nexacloud.ui.screens.tools

import android.content.Context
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.FileDao
import com.hmashik.nexacloud.data.local.NexaCloudDatabase
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository
import com.hmashik.nexacloud.data.repository.DeviceStorageRepository.AppStorageBreakdown
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.components.nexaSurfaceBorder
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaAudioOrange
import com.hmashik.nexacloud.ui.theme.NexaImageGreen
import com.hmashik.nexacloud.ui.theme.NexaPrimaryBlue
import com.hmashik.nexacloud.ui.theme.NexaPurpleAccent
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppStorageManagerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceStorageRepository: DeviceStorageRepository,
    private val transferRepository: TransferRepository,
    private val fileDao: FileDao,
    private val database: NexaCloudDatabase,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val _breakdown = MutableStateFlow(AppStorageBreakdown())
    val breakdown: StateFlow<AppStorageBreakdown> = _breakdown.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        refreshBreakdown()
    }

    fun refreshBreakdown() {
        viewModelScope.launch {
            _isBusy.value = true
            _breakdown.value = deviceStorageRepository.getDetailedAppStorageBreakdown()
            _isBusy.value = false
        }
    }

    fun clearCoilAndCache() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val activeStaging = transferRepository.getActiveUploadStagingPaths()
            val freed = deviceStorageRepository.clearCoilAndAppCache(activeStaging)
            _breakdown.value = deviceStorageRepository.getDetailedAppStorageBreakdown()
            _isBusy.value = false
            feedbackController.showSuccessToast(
                if (freed > 0L) "Freed ${FileUtils.formatBytes(freed)} from app & image cache"
                else "App & image cache is already clean"
            )
        }
    }

    fun cleanTempStagingFiles() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val activeStaging = transferRepository.getActiveUploadStagingPaths()
            val freed = deviceStorageRepository.cleanTempStagingFiles(activeStaging)
            _breakdown.value = deviceStorageRepository.getDetailedAppStorageBreakdown()
            _isBusy.value = false
            feedbackController.showSuccessToast(
                if (freed > 0L) "Removed ${FileUtils.formatBytes(freed)} of temp staging files"
                else "No orphaned temp files found"
            )
        }
    }

    fun removeUnusedThumbnails() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val referenced = fileDao.getAllNonDeletedFilesOnce()
                .mapNotNull { it.thumbnailPath }
                .toSet()
            val freed = deviceStorageRepository.removeUnusedThumbnails(referenced)
            _breakdown.value = deviceStorageRepository.getDetailedAppStorageBreakdown()
            _isBusy.value = false
            feedbackController.showSuccessToast(
                if (freed > 0L) "Freed ${FileUtils.formatBytes(freed)} of unused thumbnails"
                else "All cached thumbnails are actively referenced"
            )
        }
    }

    fun runDatabaseMaintenance() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val freed = deviceStorageRepository.performDatabaseMaintenance(database)
            _breakdown.value = deviceStorageRepository.getDetailedAppStorageBreakdown()
            _isBusy.value = false
            feedbackController.showSuccessToast(
                if (freed > 0L) "Compacted database and reclaimed ${FileUtils.formatBytes(freed)}"
                else "Database WAL checkpoint & VACUUM completed"
            )
        }
    }
}

private enum class StorageActionType(
    val title: String,
    val message: String,
    val confirmLabel: String
) {
    CLEAR_CACHE(
        title = "Clear App & Image Cache?",
        message = "Clears Coil image cache and temporary viewer files. Active uploads and your Telegram Cloud files are never affected.",
        confirmLabel = "Clear Cache"
    ),
    CLEAN_TEMP(
        title = "Clean Temp & Staging Files?",
        message = "Deletes finished viewer temp files, decrypted vault previews, and completed staging copies while protecting active transfers.",
        confirmLabel = "Clean Temp"
    ),
    REMOVE_THUMBS(
        title = "Remove Unused Thumbnails?",
        message = "Removes orphaned thumbnail images whose cloud files are deleted or no longer referenced.",
        confirmLabel = "Remove Unused"
    ),
    DB_MAINTENANCE(
        title = "Run Database Maintenance?",
        message = "Flushes SQLite write-ahead logs and runs VACUUM to compact the NexaCloud database safely.",
        confirmLabel = "Compact Database"
    )
}

@Composable
fun AppStorageManagerScreen(
    onBack: () -> Unit,
    viewModel: AppStorageManagerViewModel = hiltViewModel()
) {
    val breakdown by viewModel.breakdown.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current

    var pendingAction by remember { mutableStateOf<StorageActionType?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshBreakdown()
    }

    val total = breakdown.totalAppDataBytes.coerceAtLeast(1L).toFloat()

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
                        .testTag("storage_mgr_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.storageManagerLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.storageManagerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = nexaSurfaceBorder(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isBusy) { viewModel.refreshBreakdown() }
                        .testTag("storage_mgr_refresh_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh storage metrics")
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    NexaGlassCard(
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Total App Data Footprint",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FileUtils.formatBytes(breakdown.totalAppDataBytes),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = {
                                    val reclaimable = breakdown.coilCacheBytes + breakdown.tempStagingBytes
                                    (reclaimable.toFloat() / total).coerceIn(0f, 1f)
                                },
                                color = NexaTelegramBlue,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = "Reclaimable temp + image cache: ${FileUtils.formatBytes(breakdown.coilCacheBytes + breakdown.tempStagingBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Detailed Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        NexaGlassCard(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.Cached,
                                    tint = NexaTelegramBlue,
                                    title = "TDLib Cache & Session",
                                    subtitle = "Telegram client cache & active chat chunks",
                                    bytes = breakdown.tdlibCacheBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.BrokenImage,
                                    tint = NexaImageGreen,
                                    title = "Coil Image Cache",
                                    subtitle = "Decoded image previews in cache",
                                    bytes = breakdown.coilCacheBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.FolderDelete,
                                    tint = NexaAudioOrange,
                                    title = "Temp & Staging Files",
                                    subtitle = "Upload staging, viewer temp & scan buffers",
                                    bytes = breakdown.tempStagingBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.BrokenImage,
                                    tint = NexaPurpleAccent,
                                    title = "Local Thumbnails",
                                    subtitle = "Cloud, face & encrypted vault thumbnails",
                                    bytes = breakdown.thumbnailsBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.Lock,
                                    tint = NexaPrimaryBlue,
                                    title = "Encrypted Private Vault",
                                    subtitle = "AES-GCM offline vault files",
                                    bytes = breakdown.vaultEncryptedBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.CloudDownload,
                                    tint = NexaTelegramBlue,
                                    title = "Offline Cloud Downloads",
                                    subtitle = "Downloaded Telegram Cloud files",
                                    bytes = breakdown.offlineDownloadsBytes
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                StorageBreakdownRow(
                                    icon = Icons.Outlined.Storage,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    title = "Room Database & WAL",
                                    subtitle = "Local metadata index & sync queue",
                                    bytes = breakdown.databaseBytes
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Optimization Actions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { pendingAction = StorageActionType.CLEAR_CACHE },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("storage_clear_cache_btn")
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear App & Image Cache", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { pendingAction = StorageActionType.CLEAN_TEMP },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("storage_clean_temp_btn")
                        ) {
                            Icon(Icons.Outlined.FolderDelete, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clean Temp & Staging Files", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { pendingAction = StorageActionType.REMOVE_THUMBS },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("storage_clean_thumbs_btn")
                        ) {
                            Icon(Icons.Outlined.BrokenImage, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove Unused Thumbnails", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { pendingAction = StorageActionType.DB_MAINTENANCE },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("storage_db_maint_btn")
                        ) {
                            Icon(Icons.Outlined.Storage, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Database Maintenance (VACUUM)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            shape = RoundedCornerShape(tokens.dialogCornerRadius),
            title = { Text(action.title, fontWeight = FontWeight.Bold) },
            text = { Text(action.message) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAction = null
                        when (action) {
                            StorageActionType.CLEAR_CACHE -> viewModel.clearCoilAndCache()
                            StorageActionType.CLEAN_TEMP -> viewModel.cleanTempStagingFiles()
                            StorageActionType.REMOVE_THUMBS -> viewModel.removeUnusedThumbnails()
                            StorageActionType.DB_MAINTENANCE -> viewModel.runDatabaseMaintenance()
                        }
                    },
                    shape = CircleShape
                ) {
                    Text(action.confirmLabel, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StorageBreakdownRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    bytes: Long
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = FileUtils.formatBytes(bytes),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
