package com.hmashik.nexacloud.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.telegram.client.TelegramConnectionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TelegramAuthViewModel @Inject constructor(
    private val telegramAuthManager: TelegramAuthManager,
    private val preferencesDataStore: PreferencesDataStore
) : ViewModel() {

    val authStep: StateFlow<TelegramAuthStep> = telegramAuthManager.authStep
    val connectionStatus: StateFlow<TelegramConnectionStatus> = telegramAuthManager.connectionStatus
    val isBusy: StateFlow<Boolean> = telegramAuthManager.isBusy
    val errorMessage: StateFlow<String?> = telegramAuthManager.errorMessage
    val resendSecondsRemaining: StateFlow<Int> = telegramAuthManager.resendSecondsRemaining
    val isEditingPhone: StateFlow<Boolean> = telegramAuthManager.isEditingPhone
    val lastPhoneSubmitted: StateFlow<String> = telegramAuthManager.lastPhoneSubmitted

    val themeMode: StateFlow<ThemeMode> = preferencesDataStore.preferencesFlow
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.LIGHT)

    init {
        telegramAuthManager.start()
    }

    fun toggleThemeMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun requestEditPhoneNumber() {
        telegramAuthManager.requestEditPhoneNumber()
    }

    fun cancelEditPhoneNumber() {
        telegramAuthManager.cancelEditPhoneNumber()
    }

    fun submitPhone(dialCode: String, localNumber: String) {
        viewModelScope.launch {
            val cleanedDigits = localNumber.filter { it.isDigit() }
            val e164 = if (localNumber.trim().startsWith("+")) localNumber.trim() else "$dialCode$cleanedDigits"
            telegramAuthManager.submitPhoneNumber(e164)
        }
    }

    fun submitOtp(code: String) {
        viewModelScope.launch {
            telegramAuthManager.submitOtpCode(code)
        }
    }

    fun resendOtp() {
        viewModelScope.launch {
            telegramAuthManager.resendCode()
        }
    }

    fun submitPassword(password: String) {
        viewModelScope.launch {
            telegramAuthManager.submitTwoStepPassword(password)
        }
    }

    fun registerUser(firstName: String, lastName: String) {
        viewModelScope.launch {
            telegramAuthManager.registerAccount(firstName, lastName)
        }
    }

    fun clearError() {
        telegramAuthManager.clearError()
    }

    fun cancelAddAccountAndRestoreIfNeeded() {
        viewModelScope.launch {
            telegramAuthManager.cancelAddAccountAndRestoreIfNeeded()
        }
    }
}
