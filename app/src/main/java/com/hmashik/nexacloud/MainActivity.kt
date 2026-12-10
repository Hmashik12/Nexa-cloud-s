package com.hmashik.nexacloud

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.AppIconPack
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.security.BiometricAuthHelper
import com.hmashik.nexacloud.ui.components.BackdropBlurController
import com.hmashik.nexacloud.ui.components.LocalBackdropBlurController
import com.hmashik.nexacloud.ui.components.SafeAndroidTextToolbar
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.navigation.AppViewModel
import com.hmashik.nexacloud.ui.navigation.NexaCloudRootShell
import com.hmashik.nexacloud.ui.theme.NexaCloudTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var biometricAuthHelper: BiometricAuthHelper

    private val appViewModel: AppViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        appViewModel.evaluateAutoLockOnForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            appViewModel.onAppBackgrounded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by appViewModel.preferences.collectAsStateWithLifecycle()
            val isSessionUnlocked by appViewModel.isAppUnlocked.collectAsStateWithLifecycle()
            var lockErrorMessage by remember { mutableStateOf<String?>(null) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* User decision respected gracefully */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val requiresUnlock = prefs.biometricLockEnabled &&
                biometricAuthHelper.isBiometricOrDeviceCredentialAvailable() &&
                !isSessionUnlocked

            fun triggerBiometricUnlock() {
                appViewModel.setBiometricPromptRunning(true)
                biometricAuthHelper.authenticate(
                    activity = this@MainActivity,
                    onSuccess = {
                        appViewModel.setBiometricPromptRunning(false)
                        lockErrorMessage = null
                        appViewModel.markAppUnlocked()
                    },
                    onError = { err ->
                        appViewModel.setBiometricPromptRunning(false)
                        lockErrorMessage = err
                    }
                )
            }

            LaunchedEffect(requiresUnlock) {
                if (requiresUnlock) {
                    triggerBiometricUnlock()
                }
            }

            val hostView = LocalView.current
            val safeTextToolbar = remember(hostView) { SafeAndroidTextToolbar(hostView) }
            val backdropBlurController = remember { BackdropBlurController() }

            CompositionLocalProvider(
                LocalTextToolbar provides safeTextToolbar,
                LocalBackdropBlurController provides backdropBlurController
            ) {
                NexaCloudTheme(
                    themeMode = prefs.themeMode,
                    appUiStyle = AppUiStyle.fromId(prefs.appUiStyle),
                    appIconPack = AppIconPack.fromId(prefs.appIconPackId),
                    themePresetId = prefs.themePresetId,
                    customAccentColorHex = prefs.customAccentColorHex,
                    useDynamicColors = prefs.useDynamicColors,
                    animationsEnabled = prefs.animationsEnabled,
                    languageCode = prefs.languageCode
                ) {
                    if (requiresUnlock) {
                        AppLockGateScreen(
                            errorMessage = lockErrorMessage,
                            onUnlock = { triggerBiometricUnlock() }
                        )
                    } else {
                        NexaCloudRootShell(appViewModel = appViewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppLockGateScreen(
    errorMessage: String?,
    onUnlock: () -> Unit
) {
    val strings = LocalAppStrings.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexacloud_brand_logo),
                    contentDescription = strings.appName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.appLockedTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMessage ?: strings.appLockedSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onUnlock,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("app_lock_unlock_button")
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.unlockButton, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
