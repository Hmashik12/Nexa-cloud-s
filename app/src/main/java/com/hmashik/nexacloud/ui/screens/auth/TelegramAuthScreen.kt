package com.hmashik.nexacloud.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import com.hmashik.nexacloud.R
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.ui.theme.LocalThemeRevealOrigin
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.CountryCode
import com.hmashik.nexacloud.domain.model.CountryCodes
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.ui.components.NexaErrorBanner
import com.hmashik.nexacloud.ui.theme.NexaSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramAuthScreen(
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    showBackButton: Boolean = true,
    viewModel: TelegramAuthViewModel = hiltViewModel()
) {
    val authStep by viewModel.authStep.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val error by viewModel.errorMessage.collectAsStateWithLifecycle()
    val resendSeconds by viewModel.resendSecondsRemaining.collectAsStateWithLifecycle()
    val isEditingPhone by viewModel.isEditingPhone.collectAsStateWithLifecycle()
    val lastPhoneSubmitted by viewModel.lastPhoneSubmitted.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    var sawNonReadyState by remember { mutableStateOf(authStep !is TelegramAuthStep.Ready) }
    if (authStep !is TelegramAuthStep.Ready) {
        sawNonReadyState = true
    }

    androidx.activity.compose.BackHandler(
        enabled = true
    ) {
        if (isEditingPhone) {
            viewModel.cancelEditPhoneNumber()
        } else if (authStep is TelegramAuthStep.WaitOtpCode) {
            viewModel.requestEditPhoneNumber()
        } else {
            viewModel.cancelAddAccountAndRestoreIfNeeded()
            if (showBackButton) onBack()
        }
    }

    LaunchedEffect(authStep) {
        if (sawNonReadyState && authStep is TelegramAuthStep.Ready) {
            onAuthenticated()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Floating Rounded Pill Top Bar
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isEditingPhone) {
                            IconButton(onClick = { viewModel.cancelEditPhoneNumber() }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Cancel edit")
                            }
                        } else if (showBackButton) {
                            IconButton(onClick = {
                                viewModel.cancelAddAccountAndRestoreIfNeeded()
                                onBack()
                            }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Connect Telegram",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val view = LocalView.current
                    val revealOrigin = LocalThemeRevealOrigin.current
                    var toggleCenter by remember { mutableStateOf(Offset.Zero) }
                    IconButton(
                        onClick = {
                            if (toggleCenter != Offset.Zero) {
                                val w = view.width.coerceAtLeast(1).toFloat()
                                val h = view.height.coerceAtLeast(1).toFloat()
                                revealOrigin.originFraction = Offset(
                                    x = (toggleCenter.x / w).coerceIn(0.05f, 0.95f),
                                    y = (toggleCenter.y / h).coerceIn(0.05f, 0.95f)
                                )
                            }
                            viewModel.toggleThemeMode(isDark)
                        },
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                toggleCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                            }
                            .testTag("telegram_auth_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (error != null) {
                    NexaErrorBanner(
                        message = error!!,
                        actionLabel = "Dismiss",
                        onAction = { viewModel.clearError() }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (isEditingPhone || authStep is TelegramAuthStep.WaitPhoneNumber) {
                    PhoneNumberStep(
                        isBusy = isBusy,
                        isEditing = isEditingPhone,
                        initialFullPhone = lastPhoneSubmitted,
                        onCancelEdit = { viewModel.cancelEditPhoneNumber() },
                        onContinue = { dialCode, phone ->
                            viewModel.submitPhone(dialCode, phone)
                        }
                    )
                } else when (val step = authStep) {
                    is TelegramAuthStep.Initializing,
                    is TelegramAuthStep.LoggingOut,
                    is TelegramAuthStep.Closed -> {
                        Spacer(modifier = Modifier.height(48.dp))
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Initializing Telegram TDLib engine…",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Preparing encrypted local session store via Android Keystore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    is TelegramAuthStep.CredentialsMissing -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Telegram API Configuration Required",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = step.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    is TelegramAuthStep.WaitPhoneNumber -> {
                        // Handled above
                    }

                    is TelegramAuthStep.WaitOtpCode -> {
                        OtpVerificationStep(
                            codeLength = step.codeLength,
                            phoneHint = step.phoneNumberHint,
                            resendSeconds = resendSeconds,
                            isBusy = isBusy,
                            onEditNumber = { viewModel.requestEditPhoneNumber() },
                            onSubmitOtp = { viewModel.submitOtp(it) },
                            onResend = { viewModel.resendOtp() }
                        )
                    }

                    is TelegramAuthStep.WaitTwoStepPassword -> {
                        TwoStepPasswordStep(
                            passwordHint = step.passwordHint,
                            isBusy = isBusy,
                            onSubmitPassword = { viewModel.submitPassword(it) }
                        )
                    }

                    is TelegramAuthStep.WaitRegistration -> {
                        RegistrationStep(
                            isBusy = isBusy,
                            onSubmit = { first, last -> viewModel.registerUser(first, last) }
                        )
                    }

                    is TelegramAuthStep.Ready -> {
                        Spacer(modifier = Modifier.height(48.dp))
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = NexaSuccess,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Connected as ${step.profile.fullName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Saved Messages cloud storage is ready.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TelegramAuthAnimatedHeader(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "tg_plane_anim")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_offset"
    )

    Box(
        modifier = modifier.size(110.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
                .clip(CircleShape)
                .background(NexaTelegramBlue.copy(alpha = 0.35f))
        )
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NexaTelegramBlue.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )
        Image(
            painter = painterResource(id = R.drawable.nexacloud_brand_logo),
            contentDescription = "NexaCloud",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(76.dp)
                .offset(y = floatOffset.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    BorderStroke(
                        1.5.dp,
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.65f), NexaTelegramBlue.copy(alpha = 0.35f))
                        )
                    ),
                    RoundedCornerShape(22.dp)
                )
        )
    }
}

@Composable
private fun PhoneNumberStep(
    isBusy: Boolean,
    isEditing: Boolean = false,
    initialFullPhone: String = "",
    onCancelEdit: () -> Unit = {},
    onContinue: (String, String) -> Unit
) {
    val context = LocalContext.current
    val detectedCountry = remember { CountryCodes.detectCountry(context) }
    val initialSplit = remember(initialFullPhone, detectedCountry) {
        if (initialFullPhone.isNotBlank()) {
            CountryCodes.splitPhoneHint(initialFullPhone, detectedCountry)
        } else {
            detectedCountry to ""
        }
    }
    var selectedCountry by remember { mutableStateOf(initialSplit.first) }
    var phoneDigits by remember { mutableStateOf(initialSplit.second) }
    var showCountryPicker by remember { mutableStateOf(false) }

    TelegramAuthAnimatedHeader()
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = if (isEditing) "Change Phone Number" else "Your Phone Number",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Confirm your country code and enter your Telegram phone number to connect Saved Messages.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(24.dp))

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { showCountryPicker = true }
            .testTag("telegram_country_selector"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = selectedCountry.flagEmoji, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = selectedCountry.name,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Select country")
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.height(56.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectedCountry.dialCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        OutlinedTextField(
            value = phoneDigits,
            onValueChange = { input -> phoneDigits = input.filter { it.isDigit() || it == ' ' } },
            label = { Text("Phone number") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (!isBusy && phoneDigits.filter { it.isDigit() }.length >= 5) {
                        onContinue(selectedCountry.dialCode, phoneDigits)
                    }
                }
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("telegram_phone_input")
        )
    }

    Spacer(modifier = Modifier.height(22.dp))

    Button(
        onClick = { onContinue(selectedCountry.dialCode, phoneDigits) },
        enabled = !isBusy && phoneDigits.filter { it.isDigit() }.length >= 5,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("telegram_phone_continue")
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text("Continue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }

    if (isEditing) {
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = onCancelEdit, modifier = Modifier.fillMaxWidth()) {
            Text("Back to Verification Code")
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            onDismiss = { showCountryPicker = false },
            onSelect = {
                selectedCountry = it
                showCountryPicker = false
            }
        )
    }
}

@Composable
private fun CountryPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (CountryCode) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) CountryCodes.all
        else CountryCodes.all.filter {
            it.name.lowercase().contains(q) || it.dialCode.contains(q) || it.iso.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Country") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search country or code") },
                    leadingIcon = { Icon(NexaChiselIcons.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(filtered, key = { it.iso }) { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(country) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(country.flagEmoji, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(country.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                country.dialCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun OtpVerificationStep(
    codeLength: Int,
    phoneHint: String,
    resendSeconds: Int,
    isBusy: Boolean,
    onEditNumber: () -> Unit,
    onSubmitOtp: (String) -> Unit,
    onResend: () -> Unit
) {
    var otpValue by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    TelegramAuthAnimatedHeader()
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = "Enter Verification Code",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(8.dp))
    if (phoneHint.isNotBlank()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .clickable { onEditNumber() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = phoneHint,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = "Edit phone number",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Edit",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
    Text(
        text = "Enter the $codeLength-digit code sent to your Telegram app or SMS.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(20.dp))

    // Segmented OTP boxes backed by a single focus-managed BasicTextField for seamless auto-advance & paste
    BasicTextField(
        value = otpValue,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(codeLength)
            otpValue = digits
            if (digits.length == codeLength && !isBusy) {
                onSubmitOtp(digits)
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        modifier = Modifier
            .focusRequester(focusRequester)
            .testTag("telegram_otp_input"),
        decorationBox = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(codeLength) { index ->
                    val char = otpValue.getOrNull(index)?.toString() ?: ""
                    val isFocusedBox = otpValue.length == index
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                width = if (isFocusedBox) 2.dp else 1.dp,
                                color = if (isFocusedBox) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    )

    Spacer(modifier = Modifier.height(24.dp))

    Button(
        onClick = { onSubmitOtp(otpValue) },
        enabled = !isBusy && otpValue.length == codeLength,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("telegram_otp_verify")
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text("Verify Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    OutlinedButton(
        onClick = onResend,
        enabled = !isBusy && resendSeconds == 0,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (resendSeconds > 0) "Resend code in ${resendSeconds}s" else "Resend Code"
        )
    }
}

@Composable
private fun TwoStepPasswordStep(
    passwordHint: String,
    isBusy: Boolean,
    onSubmitPassword: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    TelegramAuthAnimatedHeader()
    Spacer(modifier = Modifier.height(14.dp))
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(24.dp)
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = "Two-Step Verification",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Your Telegram account is protected by an additional cloud password.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    if (passwordHint.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Hint: $passwordHint",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Cloud Password") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = "Toggle password visibility"
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                if (!isBusy && password.isNotEmpty()) {
                    onSubmitPassword(password)
                }
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telegram_2fa_input")
    )

    Spacer(modifier = Modifier.height(22.dp))

    Button(
        onClick = { onSubmitPassword(password) },
        enabled = !isBusy && password.isNotEmpty(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("telegram_2fa_submit")
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text("Unlock Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RegistrationStep(
    isBusy: Boolean,
    onSubmit: (String, String) -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }

    Text(
        text = "Complete Telegram Profile",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(16.dp))
    OutlinedTextField(
        value = firstName,
        onValueChange = { firstName = it },
        label = { Text("First Name") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = lastName,
        onValueChange = { lastName = it },
        label = { Text("Last Name (optional)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
        onClick = { onSubmit(firstName, lastName) },
        enabled = !isBusy && firstName.isNotBlank(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        Text("Complete Setup")
    }
}
