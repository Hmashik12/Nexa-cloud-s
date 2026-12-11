package com.hmashik.nexacloud.ui.screens.settings

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.components.RegisterModalBlur
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.screens.telegram.CircleIconButton
import com.hmashik.nexacloud.ui.theme.LiquidGlassDarkBackground
import com.hmashik.nexacloud.ui.theme.LiquidGlassDarkCard
import com.hmashik.nexacloud.ui.theme.NexaPremiumAccentCobalt
import com.hmashik.nexacloud.ui.theme.NexaPremiumAccentSky
import com.hmashik.nexacloud.ui.theme.NexaPremiumAccentViolet
import com.hmashik.nexacloud.ui.theme.NexaPremiumDarkBackground
import com.hmashik.nexacloud.ui.theme.NexaPremiumDarkBorder
import com.hmashik.nexacloud.ui.theme.NexaPremiumDarkCard
import kotlinx.coroutines.launch

@Composable
fun AppUiStyleSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    val activeStyle = remember(state.preferences.appUiStyle) {
        AppUiStyle.fromId(state.preferences.appUiStyle)
    }
    var pendingStyle by remember { mutableStateOf<AppUiStyle?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircleIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = strings.backLabel,
                        onClick = onBack,
                        modifier = Modifier.testTag("ui_style_back_btn")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.appUiStyleLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.appUiStyleSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Active theme applies across every screen, card, navigation bar, and popup. Switching triggers a clean instant restart without clearing any files or sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            items(AppUiStyle.entries, key = { it.id }) { style ->
                val isActive = style == activeStyle
                AppUiStylePreviewCard(
                    style = style,
                    isActive = isActive,
                    isDefault = style == AppUiStyle.NEXA_PREMIUM,
                    onClick = {
                        if (!isActive) {
                            pendingStyle = style
                        }
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    pendingStyle?.let { targetStyle ->
        RegisterModalBlur()
        AlertDialog(
            onDismissRequest = { pendingStyle = null },
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Switch to ${targetStyle.title}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "NexaCloud will save \"${targetStyle.title}\" and perform a clean restart so every navigation shell, glass surface, and dialog updates cleanly. Your Telegram login, local catalog, and pending transfers remain untouched.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = targetStyle
                        pendingStyle = null
                        scope.launch {
                            viewModel.persistAppUiStyle(chosen.id)
                            val launchIntent = context.packageManager
                                .getLaunchIntentForPackage(context.packageName)
                            if (launchIntent?.component != null && activity != null) {
                                val restartIntent = Intent.makeRestartActivityTask(launchIntent.component)
                                activity.startActivity(restartIntent)
                                activity.finishAffinity()
                            } else {
                                activity?.recreate()
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("ui_style_confirm_restart_btn")
                ) {
                    Text("Apply & Restart")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingStyle = null },
                    modifier = Modifier.testTag("ui_style_cancel_btn")
                ) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }
}

@Composable
private fun AppUiStylePreviewCard(
    style: AppUiStyle,
    isActive: Boolean,
    isDefault: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isActive) 2.dp else 1.dp, borderColor),
        tonalElevation = if (isActive) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("ui_style_card_${style.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = style.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isDefault) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Default",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (isActive) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Active",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = style.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))
            ThemeMiniMockupPreview(style = style)
        }
    }
}

@Composable
private fun ThemeMiniMockupPreview(style: AppUiStyle) {
    when (style) {
        AppUiStyle.NEXA_PREMIUM -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(NexaPremiumDarkBackground)
                    .border(1.dp, NexaPremiumDarkBorder, RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(NexaPremiumAccentSky.copy(alpha = 0.25f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.85f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(NexaPremiumAccentCobalt)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexaPremiumDarkCard)
                                .border(1.dp, NexaPremiumDarkBorder, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = NexaPremiumAccentSky,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexaPremiumDarkCard)
                                .border(1.dp, NexaPremiumDarkBorder, RoundedCornerShape(12.dp))
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = NexaPremiumAccentViolet,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    // Floating pill bottom nav preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(22.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(Color(0xFF1A2233))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(NexaPremiumAccentSky)
                        )
                    }
                }
            }
        }

        AppUiStyle.MATERIAL_3 -> {
            val containerBg = MaterialTheme.colorScheme.surfaceContainerLow
            val tonalCard = MaterialTheme.colorScheme.surfaceContainerHigh
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(containerBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f))
                        )
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) { idx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tonalCard)
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    // Standard Material 3 docked NavigationBar preview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        )
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        }

        AppUiStyle.LIQUID_GLASS -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                LiquidGlassDarkBackground,
                                Color(0xFF13294B),
                                LiquidGlassDarkBackground
                            )
                        )
                    )
                    .border(
                        BorderStroke(
                            1.25.dp,
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.42f), NexaPremiumAccentSky.copy(alpha = 0.35f))
                            )
                        ),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(86.dp)
                                .height(9.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.9f))
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color.White.copy(alpha = 0.55f), NexaPremiumAccentSky)
                                    )
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.22f),
                                                LiquidGlassDarkCard.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            Brush.verticalGradient(
                                                listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.08f))
                                            )
                                        ),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(22.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.10f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(NexaPremiumAccentSky, NexaPremiumAccentCobalt)
                                    )
                                )
                        )
                    }
                }
            }
        }

        AppUiStyle.FLAT_NEUMORPHISM -> {
            val neuBg = Color(0xFFE8EDF5)
            val neuSurface = Color(0xFFF3F7FD)
            val neuHighlight = Color.White.copy(alpha = 0.96f)
            val neuShadow = Color(0xFFC5D0E0)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(neuBg)
                    .border(
                        BorderStroke(1.25.dp, Brush.linearGradient(listOf(neuHighlight, neuShadow))),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1D2738).copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3B6FD8))
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) { idx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(neuSurface)
                                    .border(
                                        BorderStroke(1.25.dp, Brush.linearGradient(listOf(neuHighlight, neuShadow))),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = if (idx == 0) Color(0xFF3B6FD8) else Color(0xFF6366F1),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(22.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(neuSurface)
                            .border(
                                BorderStroke(1.dp, Brush.linearGradient(listOf(neuHighlight, neuShadow))),
                                CircleShape
                            )
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3B6FD8))
                        )
                    }
                }
            }
        }

        AppUiStyle.FLUTTER_FLAT -> {
            val flutterBg = Color(0xFFF8FAFC)
            val flutterOutline = Color(0xFFE2E8F0)
            val flutterBlue = Color(0xFF0175C2)
            val flutterEmerald = Color(0xFF059669)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(flutterBg)
                    .border(1.dp, flutterOutline, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(88.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF0F172A))
                        )
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(16.dp)
                                .clip(CircleShape)
                                .background(flutterBlue)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(2) { idx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .border(1.dp, flutterOutline, RoundedCornerShape(12.dp))
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = if (idx == 0) flutterBlue else flutterEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(22.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, flutterOutline, CircleShape)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(flutterBlue)
                        )
                    }
                }
            }
        }

        AppUiStyle.FULL_GLASSMORPHISM -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0A122E),
                                Color(0xFF1E1B4B),
                                Color(0xFF0C2E4E),
                                Color(0xFF3B1248)
                            )
                        )
                    )
                    .border(
                        BorderStroke(
                            1.35.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    Color(0xFF00E5FF).copy(alpha = 0.55f),
                                    Color(0xFFEC4899).copy(alpha = 0.45f)
                                )
                            )
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(90.dp)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f))
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF00E5FF), Color(0xFF8B5CF6), Color(0xFFEC4899))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tints = listOf(Color(0xFF00E5FF), Color(0xFFEC4899))
                        tints.forEach { tint ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.28f),
                                                tint.copy(alpha = 0.20f)
                                            )
                                        )
                                    )
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            Brush.linearGradient(
                                                listOf(Color.White.copy(alpha = 0.65f), tint.copy(alpha = 0.45f))
                                            )
                                        ),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.80f)
                            .height(24.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.28f),
                                        Color(0xFF00E5FF).copy(alpha = 0.16f),
                                        Color(0xFFEC4899).copy(alpha = 0.18f)
                                    )
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.62f), CircleShape)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(13.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF00E5FF), Color(0xFF8B5CF6), Color(0xFFEC4899))
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}
