package com.hmashik.nexacloud.ui.screens.telegram

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.local.VaultDao
import com.hmashik.nexacloud.data.local.VaultFolderEntity
import com.hmashik.nexacloud.data.local.VaultItemEntity
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.FileCategory
import com.hmashik.nexacloud.security.BiometricAuthHelper
import com.hmashik.nexacloud.security.KeystoreCryptoManager
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.utils.FileUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

enum class VaultGalleryTab(val label: String) {
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    FILES("Files"),
    FOLDERS("Folders"),
    HIDDEN_ITEMS("Hidden Items"),
    RECENTLY_ADDED("Recently Added"),
    SETTINGS("Settings")
}

data class VaultAutoLockOption(
    val seconds: Long,
    val label: String
)

val VAULT_AUTO_LOCK_OPTIONS = listOf(
    VaultAutoLockOption(0L, "Immediately"),
    VaultAutoLockOption(30L, "30 seconds"),
    VaultAutoLockOption(60L, "1 minute"),
    VaultAutoLockOption(300L, "5 minutes"),
    VaultAutoLockOption(600L, "10 minutes"),
    VaultAutoLockOption(1800L, "30 minutes"),
    VaultAutoLockOption(-1L, "When app backgrounded")
)

fun vaultAutoLockLabel(seconds: Long): String =
    VAULT_AUTO_LOCK_OPTIONS.firstOrNull { it.seconds == seconds }?.label ?: "Immediately"

data class PrivateVaultUiState(
    val isPinConfigured: Boolean = false,
    val isUnlocked: Boolean = false,
    val biometricAvailable: Boolean = false,
    val vaultBiometricEnabled: Boolean = true,
    val vaultAutoLockSeconds: Long = 0L,
    val confirmBeforeDeleting: Boolean = true,
    val useRecycleBin: Boolean = true,
    val selectedTab: VaultGalleryTab = VaultGalleryTab.PHOTOS,
    val currentFolderId: String = VaultFolderEntity.VAULT_ROOT_FOLDER_ID,
    val localVaultItems: List<VaultItemEntity> = emptyList(),
    val vaultFolders: List<VaultFolderEntity> = emptyList(),
    val hiddenCloudFiles: List<CloudFile> = emptyList(),
    val visibleCloudFiles: List<CloudFile> = emptyList(),
    val selectedKeys: Set<String> = emptySet(),
    val isBusy: Boolean = false,
    val pinError: String? = null
)

@HiltViewModel
class PrivateVaultViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val vaultDao: VaultDao,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val _isUnlocked = MutableStateFlow(false)
    private val _pinError = MutableStateFlow<String?>(null)
    private val _selectedTab = MutableStateFlow(VaultGalleryTab.PHOTOS)
    private val _currentFolderId = MutableStateFlow(VaultFolderEntity.VAULT_ROOT_FOLDER_ID)
    private val _selectedKeys = MutableStateFlow<Set<String>>(emptySet())
    private val _isBusy = MutableStateFlow(false)

    private var lastBackgroundedAt: Long = 0L

    val biometricSupported: Boolean get() = biometricAuthHelper.isBiometricOrDeviceCredentialAvailable()

    private data class VaultDataBundle(
        val items: List<VaultItemEntity>,
        val folders: List<VaultFolderEntity>,
        val hiddenCloud: List<CloudFile>,
        val visibleCloud: List<CloudFile>
    )

    private data class VaultControlsBundle(
        val unlocked: Boolean,
        val pinError: String?,
        val selectedTab: VaultGalleryTab,
        val folderId: String,
        val selectedKeys: Set<String>,
        val isBusy: Boolean
    )

    private val dataFlow = combine(
        vaultDao.observeAllVaultItems(),
        vaultDao.observeAllVaultFolders(),
        fileRepository.observeHiddenFiles(),
        fileRepository.observeActiveVisibleFiles()
    ) { items, folders, hidden, visible ->
        VaultDataBundle(items, folders, hidden, visible)
    }

    private val controlsFlow = combine(
        _isUnlocked,
        _pinError,
        _selectedTab,
        _currentFolderId,
        _selectedKeys
    ) { unlocked, err, tab, folderId, selected ->
        VaultControlsBundle(unlocked, err, tab, folderId, selected, false)
    }.combine(_isBusy) { bundle, busy ->
        bundle.copy(isBusy = busy)
    }

    val uiState: StateFlow<PrivateVaultUiState> = combine(
        preferencesDataStore.preferencesFlow,
        dataFlow,
        controlsFlow
    ) { prefs, data, controls ->
        PrivateVaultUiState(
            isPinConfigured = prefs.vaultPinConfigured,
            isUnlocked = controls.unlocked,
            biometricAvailable = biometricAuthHelper.isBiometricOrDeviceCredentialAvailable(),
            vaultBiometricEnabled = prefs.vaultBiometricEnabled,
            vaultAutoLockSeconds = prefs.vaultAutoLockSeconds,
            confirmBeforeDeleting = prefs.confirmBeforeDeleting,
            useRecycleBin = prefs.useRecycleBin,
            selectedTab = controls.selectedTab,
            currentFolderId = controls.folderId,
            localVaultItems = data.items,
            vaultFolders = data.folders,
            hiddenCloudFiles = data.hiddenCloud,
            visibleCloudFiles = data.visibleCloud,
            selectedKeys = controls.selectedKeys,
            isBusy = controls.isBusy,
            pinError = controls.pinError
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrivateVaultUiState())

    fun selectTab(tab: VaultGalleryTab) {
        _selectedTab.value = tab
        _selectedKeys.value = emptySet()
        if (tab != VaultGalleryTab.FOLDERS) {
            _currentFolderId.value = VaultFolderEntity.VAULT_ROOT_FOLDER_ID
        }
    }

    fun openVaultFolder(folderId: String) {
        _currentFolderId.value = folderId
        _selectedKeys.value = emptySet()
    }

    fun navigateUpFolder() {
        val current = _currentFolderId.value
        if (current == VaultFolderEntity.VAULT_ROOT_FOLDER_ID) return
        val folder = uiState.value.vaultFolders.firstOrNull { it.id == current }
        _currentFolderId.value = folder?.parentId ?: VaultFolderEntity.VAULT_ROOT_FOLDER_ID
        _selectedKeys.value = emptySet()
    }

    fun setupPin(pin: String) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            _pinError.value = "PIN must be 4 digits."
            return
        }
        viewModelScope.launch {
            preferencesDataStore.setVaultPin(pin)
            _pinError.value = null
            lastBackgroundedAt = 0L
            _isUnlocked.value = true
            feedbackController.showSuccessToast("Private Vault PIN configured")
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val ok = preferencesDataStore.verifyVaultPin(pin)
            if (ok) {
                _pinError.value = null
                lastBackgroundedAt = 0L
                _isUnlocked.value = true
            } else {
                _pinError.value = "Incorrect PIN. Try again."
            }
        }
    }

    fun changePin(currentPin: String, newPin: String, confirmPin: String, onSuccess: () -> Unit) {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            feedbackController.showErrorToast("New PIN must be exactly 4 digits.")
            return
        }
        if (newPin != confirmPin) {
            feedbackController.showErrorToast("New PINs do not match.")
            return
        }
        viewModelScope.launch {
            val verified = preferencesDataStore.verifyVaultPin(currentPin)
            if (!verified) {
                feedbackController.showErrorToast("Current PIN is incorrect.")
                return@launch
            }
            preferencesDataStore.setVaultPin(newPin)
            feedbackController.showSuccessToast("Vault PIN updated")
            onSuccess()
        }
    }

    fun resetPin(wipeLocalVaultItems: Boolean, onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (wipeLocalVaultItems) {
                val items = withContext(Dispatchers.IO) { vaultDao.getAllVaultItemsOnce() }
                withContext(Dispatchers.IO) {
                    items.forEach { item ->
                        runCatching { File(item.encryptedPath).delete() }
                        item.thumbnailPath?.let { runCatching { File(it).delete() } }
                    }
                    runCatching { File(context.cacheDir, "vault_view").deleteRecursively() }
                    vaultDao.clearAllItems()
                    vaultDao.clearAllFolders()
                }
            }
            preferencesDataStore.clearVaultPin()
            _selectedKeys.value = emptySet()
            _isUnlocked.value = false
            _pinError.value = null
            feedbackController.showInfoToast(
                if (wipeLocalVaultItems) "Vault PIN & local items reset. Set a new PIN."
                else "Vault PIN cleared. Create a new PIN to unlock."
            )
            onSuccess()
        }
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setVaultBiometricEnabled(enabled)
            feedbackController.showInfoToast(
                if (enabled) "Fingerprint unlock enabled for Vault" else "Fingerprint unlock disabled for Vault"
            )
        }
    }

    fun setVaultAutoLockSeconds(seconds: Long) {
        viewModelScope.launch {
            preferencesDataStore.setVaultAutoLockSeconds(seconds)
            feedbackController.showInfoToast("Auto-lock set to ${vaultAutoLockLabel(seconds)}")
        }
    }

    fun unlockWithBiometricSuccess() {
        _pinError.value = null
        lastBackgroundedAt = 0L
        _isUnlocked.value = true
    }

    fun lockVault() {
        _isUnlocked.value = false
        _selectedKeys.value = emptySet()
        lastBackgroundedAt = 0L
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(context.cacheDir, "vault_view").deleteRecursively() }
        }
    }

    fun onVaultStopped() {
        if (!_isUnlocked.value) return
        val interval = uiState.value.vaultAutoLockSeconds
        if (interval == 0L || interval == -1L) {
            lockVault()
        } else {
            lastBackgroundedAt = System.currentTimeMillis()
        }
    }

    fun onVaultScreenLeft() {
        if (!_isUnlocked.value) return
        val interval = uiState.value.vaultAutoLockSeconds
        if (interval == 0L) {
            lockVault()
        } else {
            lastBackgroundedAt = System.currentTimeMillis()
        }
    }

    fun onVaultResumed() {
        if (!_isUnlocked.value) return
        val interval = uiState.value.vaultAutoLockSeconds
        if (interval > 0L && lastBackgroundedAt > 0L) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundedAt
            if (elapsedMs >= interval * 1000L) {
                lockVault()
                return
            }
        }
        lastBackgroundedAt = 0L
    }

    fun toggleSelection(key: String) {
        val next = _selectedKeys.value.toMutableSet()
        if (!next.add(key)) next.remove(key)
        _selectedKeys.value = next
    }

    fun selectAll(keys: Collection<String>) {
        val all = keys.toSet()
        _selectedKeys.value = if (all.isNotEmpty() && _selectedKeys.value.containsAll(all)) emptySet() else all
    }

    fun clearSelection() {
        _selectedKeys.value = emptySet()
    }

    fun createVaultFolder(name: String, parentId: String = _currentFolderId.value) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            vaultDao.upsertFolder(
                VaultFolderEntity(
                    id = "vf_${UUID.randomUUID().toString().take(10)}",
                    name = clean,
                    parentId = parentId,
                    createdAt = now,
                    modifiedAt = now
                )
            )
            feedbackController.showSuccessToast("Created Vault folder \"$clean\"")
        }
    }

    fun renameVaultFolder(folder: VaultFolderEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            vaultDao.renameFolder(folder.id, clean)
            feedbackController.showSuccessToast("Renamed folder to \"$clean\"")
        }
    }

    fun deleteVaultFolder(folder: VaultFolderEntity) {
        viewModelScope.launch {
            vaultDao.reassignItemsFromFolder(folder.id, VaultFolderEntity.VAULT_ROOT_FOLDER_ID)
            vaultDao.deleteFolderById(folder.id)
            if (_currentFolderId.value == folder.id) {
                _currentFolderId.value = VaultFolderEntity.VAULT_ROOT_FOLDER_ID
            }
            feedbackController.showInfoToast("Deleted folder \"${folder.name}\" (items moved to Root)")
        }
    }

    fun importDeviceUris(
        uris: List<Uri>,
        targetFolderId: String = _currentFolderId.value
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var imported = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                val vaultDir = File(context.filesDir, "vault_encrypted").apply {
                    mkdirs()
                    File(this, ".nomedia").apply { if (!exists()) createNewFile() }
                }
                val thumbDir = File(context.filesDir, "vault_thumbs").apply {
                    mkdirs()
                    File(this, ".nomedia").apply { if (!exists()) createNewFile() }
                }
                val stageDir = File(context.cacheDir, "vault_import_stage").apply { mkdirs() }
                for (uri in uris) {
                    var stagedFile: File? = null
                    try {
                        val uuid = UUID.randomUUID().toString()
                        val displayName = FileUtils.queryDisplayName(context, uri)
                        val mimeType = FileUtils.resolveMimeType(context, uri, displayName)
                        val category = CloudFile.categorizeMimeAndName(mimeType, displayName)
                        val temp = File(stageDir, "${uuid}_$displayName")
                        stagedFile = temp
                        val input = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Cannot read selected item")
                        var bytesCopied = 0L
                        input.use { src ->
                            temp.outputStream().use { out ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val read = src.read(buffer)
                                    if (read <= 0) break
                                    out.write(buffer, 0, read)
                                    bytesCopied += read
                                }
                                out.flush()
                            }
                        }
                        val thumbPath = if (category == FileCategory.IMAGES) {
                            FileUtils.generateImageThumbnail(context, temp, "vault_$uuid")?.let { srcThumb ->
                                val destThumb = File(thumbDir, "$uuid.jpg")
                                runCatching {
                                    File(srcThumb).copyTo(destThumb, overwrite = true)
                                    File(srcThumb).delete()
                                    destThumb.absolutePath
                                }.getOrNull()
                            }
                        } else {
                            null
                        }
                        val destEncrypted = File(vaultDir, "$uuid.vaultenc")
                        keystoreCryptoManager.encryptFile(temp, destEncrypted)
                        val now = System.currentTimeMillis()
                        vaultDao.upsertItem(
                            VaultItemEntity(
                                uuid = uuid,
                                displayName = displayName,
                                originalName = displayName,
                                mimeType = mimeType,
                                sizeBytes = bytesCopied,
                                encryptedPath = destEncrypted.absolutePath,
                                thumbnailPath = thumbPath,
                                categoryName = category.name,
                                folderId = targetFolderId,
                                originalPath = uri.toString(),
                                sourceType = "DEVICE_IMPORT",
                                addedAt = now,
                                modifiedAt = now
                            )
                        )
                        imported++
                    } catch (_: Throwable) {
                        failed++
                    } finally {
                        runCatching { stagedFile?.delete() }
                    }
                }
                runCatching { stageDir.deleteRecursively() }
            }
            _isBusy.value = false
            when {
                imported > 0 && failed == 0 ->
                    feedbackController.showSuccessToast("Encrypted $imported item(s) into Private Vault")
                imported > 0 && failed > 0 ->
                    feedbackController.showWarningToast("Encrypted $imported item(s), $failed failed")
                else ->
                    feedbackController.showErrorToast("Failed to import selected items into Vault.")
            }
        }
    }

    suspend fun openLocalVaultItemPath(item: VaultItemEntity): String? {
        val encFile = File(item.encryptedPath)
        if (!encFile.exists()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val tempDir = File(context.cacheDir, "vault_view").apply { mkdirs() }
                val out = File(tempDir, "${item.uuid}_${item.displayName}")
                if (!out.exists()) {
                    keystoreCryptoManager.decryptFile(encFile, out)
                }
                out.absolutePath
            }.getOrNull()
        }
    }

    fun restoreLocalVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = restoreSingleLocalItemInternal(item)
            _isBusy.value = false
            if (ok) {
                feedbackController.showRestoreToast("Restored ${item.displayName} to NexaCloud Media")
            } else {
                feedbackController.showErrorToast("Failed to restore ${item.displayName}.")
            }
        }
    }

    fun deleteLocalVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { File(item.encryptedPath).delete() }
                item.thumbnailPath?.let { runCatching { File(it).delete() } }
                vaultDao.deleteItemByUuid(item.uuid)
            }
            feedbackController.showDeleteToast("Removed ${item.displayName} from Private Vault")
        }
    }

    private suspend fun restoreSingleLocalItemInternal(item: VaultItemEntity): Boolean = withContext(Dispatchers.IO) {
        val encFile = File(item.encryptedPath)
        if (!encFile.exists()) {
            vaultDao.deleteItemByUuid(item.uuid)
            return@withContext false
        }
        val stageDir = File(context.cacheDir, "vault_restore_stage").apply { mkdirs() }
        val decrypted = File(stageDir, "${item.uuid}_${item.displayName}")
        try {
            keystoreCryptoManager.decryptFile(encFile, decrypted)
            val category = CloudFile.categorizeMimeAndName(item.mimeType, item.displayName)
            val exported = FileUtils.saveFileToNexaCloudMediaStore(
                context = context,
                sourceFile = decrypted,
                displayName = item.displayName,
                category = category
            )
            if (exported != null) {
                encFile.delete()
                item.thumbnailPath?.let { runCatching { File(it).delete() } }
                vaultDao.deleteItemByUuid(item.uuid)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { decrypted.delete() }
        }
    }

    fun moveSelectedToFolder(targetFolderId: String) {
        val keys = _selectedKeys.value
        val localUuids = keys.filter { it.startsWith("v:") }.map { it.removePrefix("v:") }
        if (localUuids.isEmpty()) {
            feedbackController.showInfoToast("Select locally imported Vault items to organize into Vault folders.")
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                localUuids.forEach { uuid ->
                    vaultDao.moveItemToFolder(uuid, targetFolderId)
                }
            }
            _selectedKeys.value = emptySet()
            feedbackController.showSuccessToast("Moved ${localUuids.size} item(s) to folder")
        }
    }

    fun restoreSelectedItems() {
        val keys = _selectedKeys.value
        if (keys.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var restored = 0
            var failed = 0
            val stateSnapshot = uiState.value
            stateSnapshot.localVaultItems
                .filter { "v:${it.uuid}" in keys }
                .forEach { item ->
                    if (restoreSingleLocalItemInternal(item)) restored++ else failed++
                }
            stateSnapshot.hiddenCloudFiles
                .filter { "c:${it.uuid}" in keys }
                .forEach { file ->
                    runCatching {
                        withContext(Dispatchers.IO) {
                            file.vaultEncryptedPath?.let { runCatching { File(it).delete() } }
                        }
                        if (file.isVaultEncrypted) {
                            fileRepository.updateVaultEncryption(file, isEncrypted = false, encryptedPath = null, clearPlainCache = false)
                        }
                        fileRepository.setHidden(file, false)
                    }.onSuccess { restored++ }.onFailure { failed++ }
                }
            _selectedKeys.value = emptySet()
            _isBusy.value = false
            when {
                failed == 0 && restored > 0 ->
                    feedbackController.showRestoreToast("Restored $restored item(s) from Vault")
                restored > 0 && failed > 0 ->
                    feedbackController.showWarningToast("Restored $restored item(s), $failed failed")
                else ->
                    feedbackController.showErrorToast("Failed to restore selected items.")
            }
        }
    }

    fun deleteSelectedItemsPermanently() {
        val keys = _selectedKeys.value
        if (keys.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var deleted = 0
            var failed = 0
            val stateSnapshot = uiState.value
            val prefs = preferencesDataStore.preferencesFlow.first()
            stateSnapshot.localVaultItems
                .filter { "v:${it.uuid}" in keys }
                .forEach { item ->
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            File(item.encryptedPath).delete()
                            item.thumbnailPath?.let { File(it).delete() }
                            vaultDao.deleteItemByUuid(item.uuid)
                            true
                        }.getOrDefault(false)
                    }
                    if (ok) deleted++ else failed++
                }
            stateSnapshot.hiddenCloudFiles
                .filter { "c:${it.uuid}" in keys }
                .forEach { file ->
                    withContext(Dispatchers.IO) {
                        file.vaultEncryptedPath?.let { runCatching { File(it).delete() } }
                    }
                    if (prefs.useRecycleBin) {
                        runCatching {
                            fileRepository.deleteLocalOfflineCopy(file)
                            fileRepository.moveToRecycleBin(file)
                        }.onSuccess { deleted++ }.onFailure { failed++ }
                    } else {
                        fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                            .onSuccess { deleted++ }
                            .onFailure { failed++ }
                    }
                }
            _selectedKeys.value = emptySet()
            _isBusy.value = false
            when {
                failed == 0 && deleted > 0 ->
                    feedbackController.showDeleteToast("Removed $deleted item(s) from Vault")
                deleted > 0 && failed > 0 ->
                    feedbackController.showWarningToast("Removed $deleted item(s), $failed failed")
                else ->
                    feedbackController.showErrorToast("Failed to remove selected items.")
            }
        }
    }

    fun hideCloudFile(file: CloudFile) {
        viewModelScope.launch {
            fileRepository.setHidden(file, true)
            val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
            if (cached != null) {
                encryptLocalCopyInternal(file.copy(isHidden = true), cached)
            }
            feedbackController.showSuccessToast("${file.displayName} moved to Private Vault")
        }
    }

    fun encryptOfflineCopy(file: CloudFile) {
        val cached = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        if (cached == null) {
            feedbackController.showInfoToast("Download offline copy first to encrypt locally.")
            return
        }
        viewModelScope.launch {
            val ok = encryptLocalCopyInternal(file, cached)
            if (ok) {
                feedbackController.showSuccessToast("Encrypted ${file.displayName} locally with AES-GCM")
            } else {
                feedbackController.showErrorToast("Failed to encrypt ${file.displayName}.")
            }
        }
    }

    private suspend fun encryptLocalCopyInternal(file: CloudFile, plainFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val vaultDir = File(context.filesDir, "vault_encrypted").apply { mkdirs() }
            val dest = File(vaultDir, "${file.uuid}.vaultenc")
            keystoreCryptoManager.encryptFile(plainFile, dest)
            plainFile.delete()
            fileRepository.updateVaultEncryption(
                file = file,
                isEncrypted = true,
                encryptedPath = dest.absolutePath,
                clearPlainCache = true
            )
            true
        }.getOrDefault(false)
    }

    suspend fun openVaultFilePath(file: CloudFile): String? {
        val plain = file.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        if (plain != null) return plain.absolutePath
        val encPath = file.vaultEncryptedPath ?: return null
        val encFile = File(encPath)
        if (!encFile.exists()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val tempDir = File(context.cacheDir, "vault_view").apply { mkdirs() }
                val out = File(tempDir, "${file.uuid}_${file.displayName}")
                keystoreCryptoManager.decryptFile(encFile, out)
                out.absolutePath
            }.getOrNull()
        }
    }

    fun unhideFile(file: CloudFile) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                file.vaultEncryptedPath?.let { runCatching { File(it).delete() } }
            }
            if (file.isVaultEncrypted) {
                fileRepository.updateVaultEncryption(file, isEncrypted = false, encryptedPath = null, clearPlainCache = false)
            }
            fileRepository.setHidden(file, false)
            feedbackController.showInfoToast("${file.displayName} restored to Cloud")
        }
    }

    fun toggleFavorite(file: CloudFile) {
        viewModelScope.launch { fileRepository.toggleFavorite(file) }
    }

    fun downloadFile(file: CloudFile) {
        viewModelScope.launch {
            transferRepository.enqueueDownload(file)
            feedbackController.showDownloadingToast("Downloading ${file.displayName}…", 0)
        }
    }

    fun deleteFile(file: CloudFile) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            withContext(Dispatchers.IO) {
                file.vaultEncryptedPath?.let { runCatching { File(it).delete() } }
            }
            if (prefs.useRecycleBin) {
                fileRepository.deleteLocalOfflineCopy(file)
                fileRepository.moveToRecycleBin(file)
                feedbackController.showSuccessToast("${file.displayName} moved to Recycle Bin")
            } else {
                fileRepository.deleteCloudFilePermanently(file, deleteFromTelegram = true)
                    .onSuccess {
                        feedbackController.showInfoToast("${file.displayName} permanently deleted")
                    }
                    .onFailure { err ->
                        feedbackController.showErrorToast(err.localizedMessage ?: "Failed to delete from Telegram.")
                    }
            }
        }
    }
}
