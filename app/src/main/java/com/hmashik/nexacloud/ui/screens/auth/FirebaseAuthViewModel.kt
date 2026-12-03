package com.hmashik.nexacloud.ui.screens.auth

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthManager
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FirebaseAuthViewModel @Inject constructor(
    private val firebaseAuthManager: FirebaseAuthManager
) : ViewModel() {

    val authState: StateFlow<FirebaseAuthUiState> = firebaseAuthManager.authStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FirebaseAuthUiState.Loading)

    val authError: StateFlow<String?> = firebaseAuthManager.authError
    val isEmailAlreadyInUse: StateFlow<Boolean> = firebaseAuthManager.isEmailAlreadyInUse

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage: StateFlow<String?> = _infoMessage.asStateFlow()

    fun signInWithEmail(email: String, password: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _infoMessage.value = null
            firebaseAuthManager.signInWithEmail(email, password)
            _isBusy.value = false
        }
    }

    fun registerWithEmail(displayName: String, email: String, password: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _infoMessage.value = null
            firebaseAuthManager.registerWithEmail(displayName, email, password)
            _isBusy.value = false
        }
    }

    fun sendPasswordReset(email: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = firebaseAuthManager.sendPasswordReset(email)
            _isBusy.value = false
            if (result.isSuccess) {
                _infoMessage.value = "Password reset link sent to $email."
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _infoMessage.value = null
            firebaseAuthManager.signInWithGoogle(activity)
            _isBusy.value = false
        }
    }

    fun clearMessages() {
        firebaseAuthManager.clearError()
        _infoMessage.value = null
    }
}
