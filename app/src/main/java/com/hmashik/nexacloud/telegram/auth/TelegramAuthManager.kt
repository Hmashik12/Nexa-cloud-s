package com.hmashik.nexacloud.telegram.auth

import com.hmashik.nexacloud.data.local.TelegramAccountDao
import com.hmashik.nexacloud.data.repository.AccountSessionIsolationManager
import com.hmashik.nexacloud.security.TelegramCredentialsProvider
import com.hmashik.nexacloud.telegram.client.TdLibClientManager
import com.hmashik.nexacloud.telegram.client.TelegramConnectionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import javax.inject.Inject
import javax.inject.Singleton

sealed interface TelegramAuthStep {
    data object Initializing : TelegramAuthStep
    data class CredentialsMissing(val message: String) : TelegramAuthStep
    data object WaitPhoneNumber : TelegramAuthStep
    data class WaitOtpCode(
        val codeLength: Int = 5,
        val phoneNumberHint: String = "",
        val resendTimeoutSeconds: Int = 60
    ) : TelegramAuthStep
    data class WaitTwoStepPassword(
        val passwordHint: String = "",
        val recoveryEmailPattern: String = ""
    ) : TelegramAuthStep
    data object WaitRegistration : TelegramAuthStep
    data class Ready(val profile: TelegramUserProfile) : TelegramAuthStep
    data object LoggingOut : TelegramAuthStep
    data object Closed : TelegramAuthStep
}

data class TelegramUserProfile(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val username: String,
    val phoneNumber: String,
    val profilePhotoPath: String?
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Telegram User" }
}

@Singleton
class TelegramAuthManager @Inject constructor(
    private val clientManager: TdLibClientManager,
    private val credentialsProvider: TelegramCredentialsProvider,
    private val accountSessionIsolationManager: AccountSessionIsolationManager,
    private val telegramAccountDao: TelegramAccountDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _lastPhoneSubmitted = MutableStateFlow("")
    val lastPhoneSubmitted: StateFlow<String> = _lastPhoneSubmitted.asStateFlow()

    private val _resendSecondsRemaining = MutableStateFlow(0)
    val resendSecondsRemaining: StateFlow<Int> = _resendSecondsRemaining.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var countdownJob: Job? = null

    val connectionStatus: StateFlow<TelegramConnectionStatus> = clientManager.connectionStatus

    val authStep: StateFlow<TelegramAuthStep> = combine(
        clientManager.effectiveAuthorizationState,
        clientManager.effectiveCurrentUser,
        clientManager.profilePhotoPath,
        clientManager.clientInitError,
        _lastPhoneSubmitted
    ) { authState, user, downloadedPhotoPath, initError, phoneHint ->
        if (!credentialsProvider.areConfigured()) {
            return@combine TelegramAuthStep.CredentialsMissing(
                "Telegram API credentials (TELEGRAM_API_ID / TELEGRAM_API_HASH) must be configured in the Secrets panel."
            )
        }
        if (initError != null && authState == null) {
            return@combine TelegramAuthStep.CredentialsMissing(initError)
        }
        when (authState) {
            null, is TdApi.AuthorizationStateWaitTdlibParameters -> TelegramAuthStep.Initializing
            is TdApi.AuthorizationStateWaitPhoneNumber -> TelegramAuthStep.WaitPhoneNumber
            is TdApi.AuthorizationStateWaitCode -> {
                val len = when (val type = authState.codeInfo?.type) {
                    is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length
                    is TdApi.AuthenticationCodeTypeSms -> type.length
                    is TdApi.AuthenticationCodeTypeFragment -> type.length
                    else -> 5
                }
                val timeout = (authState.codeInfo?.timeout ?: 60).coerceIn(15, 120)
                startResendCountdownIfNeeded(timeout)
                TelegramAuthStep.WaitOtpCode(
                    codeLength = len.coerceIn(4, 8),
                    phoneNumberHint = authState.codeInfo?.phoneNumber?.takeIf { it.isNotBlank() } ?: phoneHint,
                    resendTimeoutSeconds = timeout
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> TelegramAuthStep.WaitTwoStepPassword(
                passwordHint = authState.passwordHint.orEmpty(),
                recoveryEmailPattern = authState.recoveryEmailAddressPattern.orEmpty()
            )
            is TdApi.AuthorizationStateWaitRegistration -> TelegramAuthStep.WaitRegistration
            is TdApi.AuthorizationStateReady -> {
                val u = user
                if (u == null) {
                    TelegramAuthStep.Initializing
                } else {
                    val username = u.usernames?.editableUsername
                        ?.takeIf { it.isNotBlank() }
                        ?: u.usernames?.activeUsernames?.firstOrNull().orEmpty()
                    val photoPath = downloadedPhotoPath?.takeIf { it.isNotBlank() }
                        ?: u.profilePhoto?.small?.local?.path?.takeIf { it.isNotBlank() }
                    TelegramAuthStep.Ready(
                        TelegramUserProfile(
                            id = u.id,
                            firstName = u.firstName.orEmpty(),
                            lastName = u.lastName.orEmpty(),
                            username = username,
                            phoneNumber = u.phoneNumber.orEmpty(),
                            profilePhotoPath = photoPath
                        )
                    )
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> TelegramAuthStep.LoggingOut
            is TdApi.AuthorizationStateClosing, is TdApi.AuthorizationStateClosed -> TelegramAuthStep.Closed
            else -> TelegramAuthStep.Initializing
        }
    }.stateIn(scope, SharingStarted.Eagerly, TelegramAuthStep.Initializing)

    fun start() {
        clientManager.ensureInitialized()
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private val _isEditingPhone = MutableStateFlow(false)
    val isEditingPhone: StateFlow<Boolean> = _isEditingPhone.asStateFlow()

    fun requestEditPhoneNumber() {
        _isEditingPhone.value = true
        _errorMessage.value = null
    }

    fun cancelEditPhoneNumber() {
        _isEditingPhone.value = false
    }

    suspend fun submitPhoneNumber(fullE164Phone: String): Result<Unit> {
        _errorMessage.value = null
        val cleaned = fullE164Phone.trim().replace(" ", "")
        if (!cleaned.startsWith("+") || cleaned.length < 7) {
            val msg = "Enter a valid international phone number including country code."
            _errorMessage.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        _isBusy.value = true
        _lastPhoneSubmitted.value = cleaned
        _isEditingPhone.value = false
        return runCatching {
            clientManager.sendAuthSuspend(
                TdApi.SetAuthenticationPhoneNumber(
                    cleaned,
                    TdApi.PhoneNumberAuthenticationSettings(
                        false,
                        false,
                        false,
                        false,
                        false,
                        null,
                        emptyArray()
                    )
                )
            )
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Failed to send verification code."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun submitOtpCode(code: String): Result<Unit> {
        _errorMessage.value = null
        val cleaned = code.trim()
        if (cleaned.length < 4) {
            val msg = "Enter the complete verification code."
            _errorMessage.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        _isBusy.value = true
        return runCatching {
            clientManager.sendAuthSuspend(TdApi.CheckAuthenticationCode(cleaned))
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Invalid verification code."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun resendCode(): Result<Unit> {
        _errorMessage.value = null
        _isBusy.value = true
        return runCatching {
            val primaryAttempt = runCatching {
                clientManager.sendAuthSuspend(TdApi.ResendAuthenticationCode(TdApi.ResendCodeReasonUserRequest()))
            }.recoverCatching {
                clientManager.sendAuthSuspend(TdApi.ResendAuthenticationCode(null))
            }
            if (primaryAttempt.isFailure) {
                val lastPhone = _lastPhoneSubmitted.value
                if (lastPhone.isNotBlank()) {
                    clientManager.sendAuthSuspend(
                        TdApi.SetAuthenticationPhoneNumber(
                            lastPhone,
                            TdApi.PhoneNumberAuthenticationSettings(
                                false,
                                true,
                                false,
                                false,
                                false,
                                null,
                                emptyArray()
                            )
                        )
                    )
                } else {
                    throw primaryAttempt.exceptionOrNull() ?: IllegalStateException("Unable to resend verification code.")
                }
            }
            startResendCountdownIfNeeded(60, forceRestart = true)
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Unable to resend verification code."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun submitTwoStepPassword(password: String): Result<Unit> {
        _errorMessage.value = null
        if (password.isEmpty()) {
            val msg = "Enter your Telegram two-step verification password."
            _errorMessage.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        _isBusy.value = true
        return runCatching {
            clientManager.sendAuthSuspend(TdApi.CheckAuthenticationPassword(password))
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Incorrect two-step verification password."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun registerAccount(firstName: String, lastName: String): Result<Unit> {
        _errorMessage.value = null
        if (firstName.isBlank()) {
            val msg = "First name is required."
            _errorMessage.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        _isBusy.value = true
        return runCatching {
            clientManager.sendAuthSuspend(TdApi.RegisterUser(firstName.trim(), lastName.trim(), false))
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Registration failed."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun logout(): Result<Unit> {
        _errorMessage.value = null
        _isBusy.value = true
        val loggedOutId = clientManager.currentUser.value?.id ?: 0L
        return runCatching {
            clientManager.sendSuspend(TdApi.LogOut())
            accountSessionIsolationManager.clearOnLogout(loggedOutId)
            if (loggedOutId > 0L) {
                runCatching { telegramAccountDao.deleteAccount(loggedOutId) }
            }
            Unit
        }.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "Failed to log out from Telegram."
        }.also {
            _isBusy.value = false
        }
    }

    suspend fun switchAccountDirectory(dbDirectoryName: String) {
        _errorMessage.value = null
        _isEditingPhone.value = false
        _lastPhoneSubmitted.value = ""
        clientManager.switchAccountDbDirectory(dbDirectoryName)
    }

    suspend fun startAddAccountSession(dbDirectoryName: String) {
        _errorMessage.value = null
        _isEditingPhone.value = false
        _lastPhoneSubmitted.value = ""
        clientManager.beginAddNewAccountSession(dbDirectoryName)
    }

    suspend fun cancelAddAccountAndRestoreIfNeeded() {
        _errorMessage.value = null
        _isEditingPhone.value = false
        _lastPhoneSubmitted.value = ""
        clientManager.restorePreviousAccountIfAddAborted()
    }

    fun reconnect() {
        clientManager.reconnect()
    }

    private fun startResendCountdownIfNeeded(seconds: Int, forceRestart: Boolean = false) {
        if (!forceRestart && _resendSecondsRemaining.value > 0) return
        countdownJob?.cancel()
        countdownJob = scope.launch {
            var remaining = seconds.coerceAtLeast(0)
            while (remaining >= 0) {
                _resendSecondsRemaining.value = remaining
                if (remaining == 0) break
                delay(1000L)
                remaining--
            }
        }
    }
}
