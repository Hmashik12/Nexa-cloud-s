package com.hmashik.nexacloud.ui.screens.telegram

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.FileRepository
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.security.BiometricAuthHelper
import com.hmashik.nexacloud.security.KeystoreCryptoManager
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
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
import javax.inject.Inject

data class PrivateVaultUiState(
    val isPinConfigured: Boolean = false,
    val isUnlocked: Boolean = false,
    val biometricAvailable: Boolean = false,
    val confirmBeforeDeleting: Boolean = true,
    val useRecycleBin: Boolean = true,
    val hiddenFiles: List<CloudFile> = emptyList(),
    val visibleCloudFiles: List<CloudFile> = emptyList(),
    val pinError: String? = null
)

@HiltViewModel
class PrivateVaultViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val biometricAuthHelper: BiometricAuthHelper,
    private val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val _isUnlocked = MutableStateFlow(false)
    private val _pinError = MutableStateFlow<String?>(null)
    val biometricSupported: Boolean get() = biometricAuthHelper.isBiometricOrDeviceCredentialAvailable()

    val uiState: StateFlow<PrivateVaultUiState> = combine(
        preferencesDataStore.preferencesFlow,
        fileRepository.observeHiddenFiles(),
        fileRepository.observeActiveVisibleFiles(),
        _isUnlocked,
        _pinError
    ) { prefs, hidden, visible, unlocked, err ->
        PrivateVaultUiState(
            isPinConfigured = prefs.vaultPinConfigured,
            isUnlocked = unlocked,
            biometricAvailable = biometricAuthHelper.isBiometricOrDeviceCredentialAvailable(),
            confirmBeforeDeleting = prefs.confirmBeforeDeleting,
            useRecycleBin = prefs.useRecycleBin,
            hiddenFiles = hidden,
            visibleCloudFiles = visible,
            pinError = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrivateVaultUiState())

    fun setupPin(pin: String) {
        if (pin.length != 4) {
            _pinError.value = "PIN must be 4 digits."
            return
        }
        viewModelScope.launch {
            preferencesDataStore.setVaultPin(pin)
            _pinError.value = null
            _isUnlocked.value = true
            feedbackController.showSuccessToast("Private Vault PIN configured")
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val ok = preferencesDataStore.verifyVaultPin(pin)
            if (ok) {
                _pinError.value = null
                _isUnlocked.value = true
            } else {
                _pinError.value = "Incorrect PIN. Try again."
            }
        }
    }

    fun unlockWithBiometricSuccess() {
        _pinError.value = null
        _isUnlocked.value = true
    }

    fun lockVault() {
        _isUnlocked.value = false
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(context.cacheDir, "vault_view").deleteRecursively() }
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
