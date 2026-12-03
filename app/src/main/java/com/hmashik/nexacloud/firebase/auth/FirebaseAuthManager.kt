package com.hmashik.nexacloud.firebase.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class FirebaseUserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?,
    val providerId: String
)

sealed interface FirebaseAuthUiState {
    data object Loading : FirebaseAuthUiState
    data object SignedOut : FirebaseAuthUiState
    data class Authenticated(val user: FirebaseUserProfile) : FirebaseAuthUiState
}

@Singleton
class FirebaseAuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseAuth: FirebaseAuth?
) {
    val isFirebaseConfigured: Boolean
        get() = firebaseAuth != null

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isEmailAlreadyInUse = MutableStateFlow(false)
    val isEmailAlreadyInUse: StateFlow<Boolean> = _isEmailAlreadyInUse.asStateFlow()

    val authStateFlow: Flow<FirebaseAuthUiState> = callbackFlow {
        val auth = firebaseAuth
        if (auth == null) {
            trySend(FirebaseAuthUiState.SignedOut)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { instance ->
            val user = instance.currentUser
            trySend(
                if (user != null) {
                    FirebaseAuthUiState.Authenticated(user.toProfile())
                } else {
                    FirebaseAuthUiState.SignedOut
                }
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val currentUser: FirebaseUser?
        get() = firebaseAuth?.currentUser

    val currentUid: String?
        get() = firebaseAuth?.currentUser?.uid

    fun clearError() {
        _authError.value = null
        _isEmailAlreadyInUse.value = false
    }

    private fun requireFirebaseAuth(): FirebaseAuth {
        return firebaseAuth ?: throw IllegalStateException(FIREBASE_NOT_CONFIGURED_MESSAGE)
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUserProfile> {
        clearError()
        return runCatching {
            val auth = requireFirebaseAuth()
            val cleanEmail = email.trim()
            require(cleanEmail.isNotEmpty()) { "Please enter your email address." }
            require(password.length >= 6) { "Password must be at least 6 characters." }
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: throw IllegalStateException("Firebase authentication returned no user.")
            user.toProfile()
        }.onFailure { err ->
            _authError.value = mapFirebaseAuthError(err)
        }
    }

    suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<FirebaseUserProfile> {
        clearError()
        return runCatching {
            val auth = requireFirebaseAuth()
            val cleanName = displayName.trim()
            val cleanEmail = email.trim()
            require(cleanName.isNotEmpty()) { "Please enter your name." }
            require(cleanEmail.isNotEmpty()) { "Please enter a valid email address." }
            require(password.length >= 6) { "Password must be at least 6 characters." }
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: throw IllegalStateException("Account creation failed.")
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(cleanName)
                .build()
            user.updateProfile(profileUpdate).await()
            user.toProfile().copy(displayName = cleanName)
        }.onFailure { err ->
            _isEmailAlreadyInUse.value = err is FirebaseAuthUserCollisionException ||
                (err as? FirebaseAuthException)?.errorCode == "ERROR_EMAIL_ALREADY_IN_USE"
            _authError.value = mapFirebaseAuthError(err)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        _authError.value = null
        return runCatching {
            val auth = requireFirebaseAuth()
            val cleanEmail = email.trim()
            require(cleanEmail.isNotEmpty()) { "Enter your email address first." }
            auth.sendPasswordResetEmail(cleanEmail).await()
            Unit
        }.onFailure { err ->
            _authError.value = mapFirebaseAuthError(err)
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<FirebaseUserProfile> {
        _authError.value = null
        return runCatching {
            val auth = requireFirebaseAuth()
            val webClientId = resolveDefaultWebClientId()
                ?: throw IllegalStateException(
                    "Google Sign-In OAuth client is not configured in google-services.json yet. " +
                        "Enable Google Sign-In in Firebase Console (with your app SHA-1) and update google-services.json, or sign in with Email & Password."
                )

            val credentialManager = CredentialManager.create(activity)
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val response = try {
                credentialManager.getCredential(activity, request)
            } catch (e: NoCredentialException) {
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .build()
                credentialManager.getCredential(
                    activity,
                    GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                )
            }

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user ?: throw IllegalStateException("Google sign-in returned no Firebase user.")
                user.toProfile()
            } else {
                throw IllegalStateException("Unsupported credential type returned by Google Sign-In.")
            }
        }.onFailure { err ->
            _authError.value = when (err) {
                is GetCredentialCancellationException -> "Google Sign-In was cancelled."
                else -> mapFirebaseAuthError(err)
            }
        }
    }

    suspend fun signOut() {
        firebaseAuth?.signOut()
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    fun hasGoogleOAuthConfigured(): Boolean = isFirebaseConfigured && resolveDefaultWebClientId() != null

    /**
     * Connects a Gmail / email address to Firebase Authentication:
     * Signs into the existing account first; if the account does not exist yet,
     * creates it automatically and attaches the display name so subsequent connects
     * restore all cloud metadata synced under the same UID.
     */
    suspend fun connectOrCreateWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUserProfile> {
        clearError()
        val auth = firebaseAuth ?: run {
            _authError.value = FIREBASE_NOT_CONFIGURED_MESSAGE
            return Result.failure(IllegalStateException(FIREBASE_NOT_CONFIGURED_MESSAGE))
        }
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore('@') }
        if (cleanEmail.isBlank() || !cleanEmail.contains('@')) {
            val msg = "Please enter a valid Gmail or email address."
            _authError.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }
        if (password.length < 6) {
            val msg = "Sync passcode must be at least 6 characters."
            _authError.value = msg
            return Result.failure(IllegalArgumentException(msg))
        }

        val signInAttempt = runCatching {
            val res = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = res.user ?: throw IllegalStateException("Firebase authentication returned no user.")
            user.toProfile()
        }
        if (signInAttempt.isSuccess) {
            return signInAttempt
        }

        val err = signInAttempt.exceptionOrNull()
        val isNewUserCase = err is FirebaseAuthInvalidUserException ||
            (err as? FirebaseAuthException)?.errorCode in setOf("ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL")

        if (isNewUserCase) {
            val createAttempt = runCatching {
                val res = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                val user = res.user ?: throw IllegalStateException("Account creation failed.")
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                runCatching { user.updateProfile(profileUpdate).await() }
                user.toProfile().copy(displayName = cleanName)
            }
            if (createAttempt.isSuccess) {
                return createAttempt
            }
            val createErr = createAttempt.exceptionOrNull()!!
            val mapped = if (createErr is FirebaseAuthUserCollisionException ||
                (createErr as? FirebaseAuthException)?.errorCode == "ERROR_EMAIL_ALREADY_IN_USE"
            ) {
                "Incorrect sync passcode for $cleanEmail. Enter your existing passcode to restore synced data."
            } else {
                mapFirebaseAuthError(createErr)
            }
            _authError.value = mapped
            return Result.failure(IllegalStateException(mapped))
        }

        val mapped = err?.let { mapFirebaseAuthError(it) } ?: "Firebase connection failed."
        _authError.value = mapped
        return Result.failure(err ?: IllegalStateException(mapped))
    }

    private fun resolveDefaultWebClientId(): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        val value = context.getString(resId).trim()
        return value.takeIf { it.isNotEmpty() && it.contains(".apps.googleusercontent.com") }
    }

    private fun FirebaseUser.toProfile(): FirebaseUserProfile = FirebaseUserProfile(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "NexaCloud Owner",
        photoUrl = photoUrl?.toString(),
        providerId = providerData.firstOrNull { it.providerId != "firebase" }?.providerId ?: "password"
    )

    private fun mapFirebaseAuthError(err: Throwable): String {
        return when (err) {
            is FirebaseAuthUserCollisionException ->
                "An account with this email already exists. Switch to Sign In to log into your account."
            is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Use at least 6 characters."
            is FirebaseAuthInvalidUserException ->
                "No NexaCloud account found for this email."
            is FirebaseAuthInvalidCredentialsException ->
                if (err.errorCode == "ERROR_INVALID_EMAIL") "Please enter a valid email address."
                else "Incorrect email or password."
            is FirebaseAuthException -> when (err.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Incorrect email or password."
                "ERROR_USER_NOT_FOUND" -> "No NexaCloud account found for this email."
                "ERROR_EMAIL_ALREADY_IN_USE" ->
                    "An account with this email already exists. Switch to Sign In to log into your account."
                "ERROR_WEAK_PASSWORD" -> "Password is too weak. Use at least 6 characters."
                "ERROR_NETWORK_REQUEST_FAILED" -> "Network error while contacting Firebase. Check your internet connection."
                "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
                else -> err.localizedMessage ?: "Firebase authentication failed (${err.errorCode})."
            }
            else -> err.localizedMessage ?: "Authentication error occurred."
        }
    }

    companion object {
        const val FIREBASE_NOT_CONFIGURED_MESSAGE =
            "Firebase is not configured in this build (missing app/google-services.json). Local device tools and Telegram Cloud continue to work normally."
    }
}
