package com.hmashik.nexacloud

import android.content.ContextWrapper
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthManager
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthUiState
import com.hmashik.nexacloud.firebase.database.FirebaseRtdbService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseUnconfiguredStartupTest {

    @Test
    fun firebaseAuthManager_handlesMissingFirebaseGracefully() = runTest {
        val dummyContext = ContextWrapper(null)
        val manager = FirebaseAuthManager(context = dummyContext, firebaseAuth = null)

        assertFalse(manager.isFirebaseConfigured)
        assertNull(manager.currentUser)
        assertNull(manager.currentUid)
        assertEquals(FirebaseAuthUiState.SignedOut, manager.authStateFlow.first())

        val signInResult = manager.signInWithEmail("user@example.com", "secret123")
        assertTrue(signInResult.isFailure)
        assertEquals(FirebaseAuthManager.FIREBASE_NOT_CONFIGURED_MESSAGE, manager.authError.value)

        val registerResult = manager.registerWithEmail("Test User", "user@example.com", "secret123")
        assertTrue(registerResult.isFailure)
        assertEquals(FirebaseAuthManager.FIREBASE_NOT_CONFIGURED_MESSAGE, manager.authError.value)

        val connectResult = manager.connectOrCreateWithEmail("user@example.com", "secret123", "Test User")
        assertTrue(connectResult.isFailure)
        assertEquals(FirebaseAuthManager.FIREBASE_NOT_CONFIGURED_MESSAGE, manager.authError.value)
    }

    @Test
    fun firebaseRtdbService_handlesMissingDatabaseGracefully() = runTest {
        val service = FirebaseRtdbService(database = null)

        assertTrue(service.observeFiles("uid-1").first().isEmpty())
        assertTrue(service.observeFolders("uid-1").first().isEmpty())
        assertTrue(service.observeDevices("uid-1", "dev-1").first().isEmpty())
        assertTrue(service.observeActivities("uid-1").first().isEmpty())
        assertNull(service.observePreferences("uid-1").first())

        val writeResult = runCatching { service.deleteFileMetadata("uid-1", "file-1") }
        assertTrue(writeResult.isFailure)
    }
}
