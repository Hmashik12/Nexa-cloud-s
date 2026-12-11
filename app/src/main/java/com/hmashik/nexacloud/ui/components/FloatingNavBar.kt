package com.hmashik.nexacloud.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.domain.model.AppIconPack
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.theme.LocalAnimationsEnabled
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens
import com.hmashik.nexacloud.ui.theme.NexaTelegramBlue
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem

data class FloatingNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val filledIcon: ImageVector,
    val testTag: String,
    val isTelegramTab: Boolean = false
)

val NexaBottomTabs = listOf(
    FloatingNavItem("home", "Home", NexaChiselIcons.House, NexaChiselIcons.HouseFilled, "nav_home"),
    FloatingNavItem("files", "Files", NexaChiselIcons.Folder, NexaChiselIcons.FolderFilled, "nav_files"),
    FloatingNavItem("cloud", "Cloud", Icons.AutoMirrored.Outlined.Send, Icons.AutoMirrored.Outlined.Send, "nav_telegram", isTelegramTab = true),
    FloatingNavItem("search", "Search", NexaChiselIcons.Search, NexaChiselIcons.SearchFilled, "nav_search"),
    FloatingNavItem("tools", "Tools", NexaChiselIcons.GridTools, NexaChiselIcons.GridToolsFilled, "nav_tools")
)

/**
 * Custom vector icon representing Telegram-powered Cloud storage,
 * visually styled to match the user's selected AppIconPack.
 */
@Composable
fun TelegramCloudNavIcon(
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    iconPack: AppIconPack = LocalAppIconPack.current
) {
    val semanticsModifier = if (!contentDescription.isNullOrBlank()) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .then(semanticsModifier)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val w = size.width
        val h = size.height
        val baseStroke = when (iconPack) {
            AppIconPack.OUTLINED_CRISP, AppIconPack.WIRE_CAD -> (w * 0.052f).coerceIn(1.7f, 3.2f)
            AppIconPack.IOS_MODERN, AppIconPack.ROUNDED_SOFT, AppIconPack.NEUMORPHIC_SOFT, AppIconPack.PASTEL_DUO -> (w * 0.095f).coerceIn(2.8f, 5.6f)
            AppIconPack.BRUTAL_STAMP, AppIconPack.MONO_INK -> (w * 0.115f).coerceIn(3.4f, 6.4f)
            else -> (w * 0.082f).coerceIn(2.4f, 5.0f)
        }
        val cap = when (iconPack) {
            AppIconPack.ROUNDED_SOFT, AppIconPack.IOS_MODERN, AppIconPack.MINIMAL_LINE,
            AppIconPack.TWO_TONE_GLASS, AppIconPack.CAPSULE_PILL, AppIconPack.NEUMORPHIC_SOFT,
            AppIconPack.FLUTTER_CUPS, AppIconPack.MONO_INK, AppIconPack.PASTEL_DUO -> StrokeCap.Round
            else -> StrokeCap.Square
        }
        val join = when (iconPack) {
            AppIconPack.ROUNDED_SOFT, AppIconPack.IOS_MODERN, AppIconPack.MINIMAL_LINE,
            AppIconPack.TWO_TONE_GLASS, AppIconPack.CAPSULE_PILL, AppIconPack.NEUMORPHIC_SOFT,
            AppIconPack.FLUTTER_CUPS, AppIconPack.MONO_INK, AppIconPack.PASTEL_DUO -> StrokeJoin.Round
            else -> StrokeJoin.Miter
        }

        val cloudPath = Path().apply {
            moveTo(w * 0.28f, h * 0.78f)
            lineTo(w * 0.73f, h * 0.78f)
            cubicTo(w * 0.87f, h * 0.78f, w * 0.94f, h * 0.67f, w * 0.93f, h * 0.56f)
            cubicTo(w * 0.92f, h * 0.45f, w * 0.83f, h * 0.39f, w * 0.75f, h * 0.39f)
            cubicTo(w * 0.72f, h * 0.23f, w * 0.59f, h * 0.16f, w * 0.46f, h * 0.18f)
            cubicTo(w * 0.34f, h * 0.20f, w * 0.26f, h * 0.29f, w * 0.24f, h * 0.41f)
            cubicTo(w * 0.14f, h * 0.42f, w * 0.07f, h * 0.50f, w * 0.07f, h * 0.60f)
            cubicTo(w * 0.07f, h * 0.71f, w * 0.16f, h * 0.78f, w * 0.28f, h * 0.78f)
            close()
        }

        val planePath = Path().apply {
            moveTo(w * 0.33f, h * 0.54f)
            lineTo(w * 0.68f, h * 0.39f)
            lineTo(w * 0.57f, h * 0.69f)
            lineTo(w * 0.49f, h * 0.57f)
            close()
        }

        when (iconPack) {
            AppIconPack.FILLED_BOLD -> {
                drawPath(path = cloudPath, color = tint, style = Fill)
                drawPath(
                    path = planePath,
                    color = Color.Transparent,
                    blendMode = BlendMode.Clear,
                    style = Fill
                )
            }
            AppIconPack.TWO_TONE_GLASS, AppIconPack.DUO_ACCENT -> {
                drawPath(path = cloudPath, color = tint.copy(alpha = 0.26f), style = Fill)
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke, cap = cap, join = join))
                drawPath(path = planePath, color = tint, style = Fill)
            }
            AppIconPack.SHARP_STUDIO -> {
                val angularCloud = Path().apply {
                    moveTo(w * 0.14f, h * 0.78f)
                    lineTo(w * 0.88f, h * 0.78f)
                    lineTo(w * 0.92f, h * 0.52f)
                    lineTo(w * 0.76f, h * 0.38f)
                    lineTo(w * 0.62f, h * 0.20f)
                    lineTo(w * 0.34f, h * 0.24f)
                    lineTo(w * 0.22f, h * 0.44f)
                    lineTo(w * 0.08f, h * 0.56f)
                    close()
                }
                drawPath(path = angularCloud, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                drawPath(path = planePath, color = tint, style = Stroke(width = baseStroke * 0.85f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
            }
            AppIconPack.MINIMAL_LINE -> {
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(color = tint, radius = w * 0.075f, center = Offset(w * 0.52f, h * 0.54f))
            }
            AppIconPack.IOS_MODERN -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.05f, h * 0.05f),
                    size = androidx.compose.ui.geometry.Size(w * 0.90f, h * 0.90f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.24f, h * 0.24f),
                    style = Stroke(width = baseStroke * 0.72f)
                )
                drawPath(path = planePath, color = tint, style = Stroke(width = baseStroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            AppIconPack.NEON_GLOW -> {
                drawPath(
                    path = cloudPath,
                    color = Color(0xFF00E5FF).copy(alpha = 0.28f),
                    style = Stroke(width = baseStroke * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path = planePath, color = Color(0xFF00E5FF), style = Fill)
            }
            AppIconPack.PIXEL_RETRO -> {
                val pixelCloud = Path().apply {
                    moveTo(w * 0.12f, h * 0.76f)
                    lineTo(w * 0.88f, h * 0.76f)
                    lineTo(w * 0.88f, h * 0.44f)
                    lineTo(w * 0.72f, h * 0.44f)
                    lineTo(w * 0.72f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.38f)
                    lineTo(w * 0.12f, h * 0.38f)
                    close()
                }
                drawPath(path = pixelCloud, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Square, join = StrokeJoin.Miter))
                drawRect(
                    color = tint,
                    topLeft = Offset(w * 0.40f, h * 0.48f),
                    size = androidx.compose.ui.geometry.Size(w * 0.22f, h * 0.14f)
                )
            }
            AppIconPack.CAPSULE_PILL -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.06f, h * 0.18f),
                    size = androidx.compose.ui.geometry.Size(w * 0.88f, h * 0.64f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.32f, h * 0.32f),
                    style = Stroke(width = baseStroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(path = planePath, color = tint, style = Fill)
            }
            AppIconPack.NEUMORPHIC_SOFT -> {
                drawPath(path = cloudPath, color = tint.copy(alpha = 0.20f), style = Fill)
                drawPath(
                    path = cloudPath,
                    color = tint,
                    style = Stroke(width = baseStroke * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(path = planePath, color = tint, style = Fill)
            }
            AppIconPack.FLUTTER_CUPS -> {
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.32f, h * 0.50f),
                    size = androidx.compose.ui.geometry.Size(w * 0.38f, h * 0.10f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f, h * 0.05f)
                )
            }
            AppIconPack.BRUTAL_STAMP -> {
                val angularCloud = Path().apply {
                    moveTo(w * 0.12f, h * 0.78f)
                    lineTo(w * 0.88f, h * 0.78f)
                    lineTo(w * 0.92f, h * 0.48f)
                    lineTo(w * 0.74f, h * 0.36f)
                    lineTo(w * 0.60f, h * 0.18f)
                    lineTo(w * 0.32f, h * 0.22f)
                    lineTo(w * 0.20f, h * 0.44f)
                    lineTo(w * 0.08f, h * 0.56f)
                    close()
                }
                drawPath(path = angularCloud, color = tint, style = Stroke(width = baseStroke * 1.25f, cap = StrokeCap.Square, join = StrokeJoin.Miter))
                drawPath(path = planePath, color = tint, style = Fill)
            }
            AppIconPack.HEX_CYBER -> {
                val hexPath = Path().apply {
                    moveTo(w * 0.50f, h * 0.06f)
                    lineTo(w * 0.90f, h * 0.28f)
                    lineTo(w * 0.90f, h * 0.72f)
                    lineTo(w * 0.50f, h * 0.94f)
                    lineTo(w * 0.10f, h * 0.72f)
                    lineTo(w * 0.10f, h * 0.28f)
                    close()
                }
                drawPath(path = hexPath, color = tint, style = Stroke(width = baseStroke * 0.78f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                drawPath(path = planePath, color = tint, style = Stroke(width = baseStroke * 0.9f, cap = StrokeCap.Square, join = StrokeJoin.Miter))
            }
            AppIconPack.MONO_INK -> {
                val archPath = Path().apply {
                    moveTo(w * 0.16f, h * 0.78f)
                    lineTo(w * 0.84f, h * 0.78f)
                }
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path = archPath, color = tint, style = Stroke(width = baseStroke * 1.35f, cap = StrokeCap.Round))
                drawPath(path = planePath, color = tint, style = Fill)
            }
            AppIconPack.PASTEL_DUO -> {
                drawPath(path = cloudPath, color = tint.copy(alpha = 0.24f), style = Fill)
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(color = tint, radius = w * 0.09f, center = Offset(w * 0.52f, h * 0.52f))
            }
            AppIconPack.WIRE_CAD -> {
                val b = w * 0.08f
                val arm = w * 0.20f
                val frameStroke = Stroke(width = baseStroke * 0.85f, cap = StrokeCap.Square)
                val corners = Path().apply {
                    moveTo(b, b + arm); lineTo(b, b); lineTo(b + arm, b)
                    moveTo(w - b - arm, b); lineTo(w - b, b); lineTo(w - b, b + arm)
                    moveTo(b, h - b - arm); lineTo(b, h - b); lineTo(b + arm, h - b)
                    moveTo(w - b - arm, h - b); lineTo(w - b, h - b); lineTo(w - b, h - b - arm)
                }
                drawPath(path = corners, color = tint, style = frameStroke)
                drawPath(path = cloudPath, color = tint, style = Stroke(width = baseStroke, cap = StrokeCap.Square, join = StrokeJoin.Miter))
            }
            else -> {
                drawPath(
                    path = cloudPath,
                    color = tint,
                    style = Stroke(width = baseStroke, cap = cap, join = join)
                )
                drawPath(
                    path = planePath,
                    color = tint,
                    style = Stroke(width = baseStroke * 0.85f, cap = cap, join = join)
                )
            }
        }
    }
}

@Composable
fun FloatingBottomNavBar(
    selectedTabId: String,
    isTelegramConnected: Boolean,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val unusedTelegramConnected = isTelegramConnected
    val animationsEnabled = LocalAnimationsEnabled.current
    val strings = LocalAppStrings.current
    val tokens = LocalAppStyleTokens.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = tokens.style == AppUiStyle.LIQUID_GLASS
    val isFullGlassmorphism = tokens.style == AppUiStyle.FULL_GLASSMORPHISM
    val isUltraGlass = isLiquidGlass || isFullGlassmorphism
    val isFlatNeumorphism = tokens.style == AppUiStyle.FLAT_NEUMORPHISM
    val isFlutterFlat = tokens.style == AppUiStyle.FLUTTER_FLAT
    val useGlassSheen = !isFlatNeumorphism && !isFlutterFlat

    val glassTopTarget = when {
        isFlutterFlat -> colorScheme.surface
        isFlatNeumorphism -> colorScheme.surface
        else -> lerp(
            colorScheme.surfaceContainerHigh,
            Color.White,
            if (isDark) (if (isUltraGlass) 0.16f else 0.08f) else (if (isUltraGlass) 0.62f else 0.42f)
        ).copy(
            alpha = when {
                isFullGlassmorphism -> if (isDark) 0.48f else 0.62f
                isLiquidGlass -> if (isDark) 0.58f else 0.68f
                else -> if (isDark) 0.80f else 0.86f
            }
        )
    }
    val glassBottomTarget = when {
        isFlutterFlat -> colorScheme.surface
        isFlatNeumorphism -> lerp(colorScheme.surface, colorScheme.surfaceContainerLow, 0.35f)
        else -> colorScheme.surface.copy(
            alpha = when {
                isFullGlassmorphism -> if (isDark) 0.56f else 0.68f
                isLiquidGlass -> if (isDark) 0.66f else 0.74f
                else -> if (isDark) 0.88f else 0.90f
            }
        )
    }
    val glassAccentSheenTarget = when {
        isFlutterFlat || isFlatNeumorphism -> Color.Transparent
        else -> colorScheme.primary.copy(
            alpha = when {
                isFullGlassmorphism -> if (isDark) 0.28f else 0.20f
                isLiquidGlass -> if (isDark) 0.22f else 0.15f
                else -> if (isDark) 0.12f else 0.08f
            }
        )
    }
    val borderTopTarget = when {
        isFlutterFlat -> colorScheme.outline
        isFlatNeumorphism -> tokens.borderTopColor
        else -> if (isDark) Color.White.copy(alpha = if (isUltraGlass) 0.38f else 0.20f) else Color.White.copy(alpha = 0.94f)
    }
    val borderBottomTarget = when {
        isFlutterFlat -> colorScheme.outline
        isFlatNeumorphism -> tokens.borderBottomColor
        isFullGlassmorphism -> colorScheme.tertiary.copy(alpha = if (isDark) 0.50f else 0.36f)
        else -> colorScheme.outline.copy(alpha = if (isDark) 0.52f else 0.46f)
    }

    val animDuration = if (animationsEnabled) 220 else 0
    val glassTop by animateColorAsState(glassTopTarget, tween(animDuration), label = "nav_glass_top")
    val glassBottom by animateColorAsState(glassBottomTarget, tween(animDuration), label = "nav_glass_bottom")
    val glassAccentSheen by animateColorAsState(glassAccentSheenTarget, tween(animDuration), label = "nav_glass_sheen")
    val borderTop by animateColorAsState(borderTopTarget, tween(animDuration), label = "nav_border_top")
    val borderBottom by animateColorAsState(borderBottomTarget, tween(animDuration), label = "nav_border_bottom")

    val frostedBackdropBrush = Brush.verticalGradient(
        colors = listOf(glassTop, glassBottom)
    )
    val frostedBorder = Brush.verticalGradient(
        colors = listOf(borderTop, borderBottom)
    )

    val iconPack = LocalAppIconPack.current
    val localizedTabs = remember(strings, iconPack) {
        listOf(
            FloatingNavItem("home", strings.navHome, resolveAppIcon(iconPack, AppIconSlot.HOME, false), resolveAppIcon(iconPack, AppIconSlot.HOME, true), "nav_home"),
            FloatingNavItem("files", strings.navFiles, resolveAppIcon(iconPack, AppIconSlot.FILES, false), resolveAppIcon(iconPack, AppIconSlot.FILES, true), "nav_files"),
            FloatingNavItem("cloud", strings.navCloud, resolveAppIcon(iconPack, AppIconSlot.CLOUD, false), resolveAppIcon(iconPack, AppIconSlot.CLOUD, true), "nav_telegram", isTelegramTab = true),
            FloatingNavItem("search", strings.navSearch, resolveAppIcon(iconPack, AppIconSlot.SEARCH, false), resolveAppIcon(iconPack, AppIconSlot.SEARCH, true), "nav_search"),
            FloatingNavItem("tools", strings.navTools, resolveAppIcon(iconPack, AppIconSlot.TOOLS, false), resolveAppIcon(iconPack, AppIconSlot.TOOLS, true), "nav_tools")
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = when {
                isFlutterFlat -> 0.dp
                isFlatNeumorphism -> if (isDark) 6.dp else 7.dp
                else -> if (isDark) 18.dp else 10.dp
            },
            tonalElevation = 0.dp,
            border = BorderStroke(if (isFlatNeumorphism) 1.25.dp else 1.dp, frostedBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(CircleShape)
            ) {
                // Backdrop layer adapted to UI style (avoids per-frame RenderEffect blur lag during tab transitions)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(frostedBackdropBrush)
                        .then(
                            if (useGlassSheen) {
                                Modifier.background(
                                    Brush.horizontalGradient(
                                        colors = if (isFullGlassmorphism) {
                                            listOf(
                                                colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.10f),
                                                glassAccentSheen,
                                                colorScheme.tertiary.copy(alpha = if (isDark) 0.16f else 0.10f)
                                            )
                                        } else {
                                            listOf(
                                                Color.Transparent,
                                                glassAccentSheen,
                                                Color.Transparent
                                            )
                                        }
                                    )
                                )
                            } else {
                                Modifier
                            }
                        )
                )

                // Specular top highlight rim for glass styles
                if (useGlassSheen) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDark) 0.22f else 0.65f),
                                        Color.Transparent
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    localizedTabs.forEach { tab ->
                        if (tab.isTelegramTab) {
                            val isGlassSelected = selectedTabId == tab.id
                            val unselectedCenterStart by animateColorAsState(
                                targetValue = lerp(colorScheme.surfaceVariant, colorScheme.surfaceContainerHigh, 0.5f).copy(alpha = 0.84f),
                                animationSpec = tween(animDuration),
                                label = "tg_btn_start"
                            )
                            val unselectedCenterEnd by animateColorAsState(
                                targetValue = lerp(colorScheme.surface, NexaTelegramBlue, 0.14f).copy(alpha = 0.88f),
                                animationSpec = tween(animDuration),
                                label = "tg_btn_end"
                            )
                            val centerBgModifier = if (isFlutterFlat) {
                                Modifier.background(
                                    if (isGlassSelected) colorScheme.primary else colorScheme.surfaceVariant
                                )
                            } else if (isFlatNeumorphism) {
                                Modifier.background(
                                    if (isGlassSelected) colorScheme.primary else colorScheme.surfaceContainerHigh
                                )
                            } else {
                                val glassBg = Brush.radialGradient(
                                    colors = if (isGlassSelected) {
                                        listOf(Color(0xFF2AABEE), colorScheme.primary)
                                    } else {
                                        listOf(unselectedCenterStart, unselectedCenterEnd)
                                    }
                                )
                                Modifier.background(glassBg)
                            }
                            val centerBorder = if (isFlutterFlat) {
                                BorderStroke(1.dp, if (isGlassSelected) colorScheme.primary else colorScheme.outline)
                            } else if (isFlatNeumorphism) {
                                BorderStroke(
                                    1.dp,
                                    Brush.verticalGradient(listOf(tokens.borderTopColor, tokens.borderBottomColor))
                                )
                            } else {
                                val glass3dBorder = Brush.linearGradient(
                                    colors = if (isGlassSelected) {
                                        listOf(Color.White.copy(alpha = 0.75f), Color(0xFF2AABEE).copy(alpha = 0.70f))
                                    } else {
                                        listOf(borderTop, NexaTelegramBlue.copy(alpha = if (isDark) 0.40f else 0.28f))
                                    }
                                )
                                BorderStroke(1.25.dp, glass3dBorder)
                            }

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .then(centerBgModifier)
                                    .border(centerBorder, CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectTab(tab.id) }
                                    .testTag(tab.testTag),
                                contentAlignment = Alignment.Center
                            ) {
                                TelegramCloudNavIcon(
                                    selected = isGlassSelected,
                                    tint = if (isGlassSelected) colorScheme.onPrimary else NexaTelegramBlue,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        } else {
                            val selected = selectedTabId == tab.id
                            val pillColorTarget = if (selected) colorScheme.primary else Color.Transparent
                            val pillColor by animateColorAsState(
                                targetValue = pillColorTarget,
                                animationSpec = tween(durationMillis = animDuration),
                                label = "tab_bg_${tab.id}"
                            )
                            val iconTintTarget = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant
                            val iconTint by animateColorAsState(
                                targetValue = iconTintTarget,
                                animationSpec = tween(animDuration),
                                label = "tab_tint_${tab.id}"
                            )

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (animationsEnabled) pillColor else pillColorTarget)
                                    .then(
                                        if (animationsEnabled) {
                                            Modifier.animateContentSize(
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        } else Modifier
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectTab(tab.id) }
                                    .padding(
                                        horizontal = if (selected) 15.dp else 11.dp,
                                        vertical = 10.dp
                                    )
                                    .testTag(tab.testTag),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.filledIcon else tab.icon,
                                    contentDescription = tab.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                                AnimatedVisibility(
                                    visible = selected,
                                    enter = expandHorizontally(
                                        animationSpec = tween(durationMillis = animDuration)
                                    ) + fadeIn(tween(durationMillis = (animDuration - 15).coerceAtLeast(0))),
                                    exit = shrinkHorizontally(
                                        animationSpec = tween(durationMillis = (animDuration - 10).coerceAtLeast(0))
                                    ) + fadeOut(tween(durationMillis = (animDuration - 25).coerceAtLeast(0)))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.onPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Material3BottomNavBar(
    selectedTabId: String,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val iconPack = LocalAppIconPack.current
    val localizedTabs = remember(strings, iconPack) {
        listOf(
            FloatingNavItem("home", strings.navHome, resolveAppIcon(iconPack, AppIconSlot.HOME, false), resolveAppIcon(iconPack, AppIconSlot.HOME, true), "nav_home"),
            FloatingNavItem("files", strings.navFiles, resolveAppIcon(iconPack, AppIconSlot.FILES, false), resolveAppIcon(iconPack, AppIconSlot.FILES, true), "nav_files"),
            FloatingNavItem("cloud", strings.navCloud, resolveAppIcon(iconPack, AppIconSlot.CLOUD, false), resolveAppIcon(iconPack, AppIconSlot.CLOUD, true), "nav_telegram", isTelegramTab = true),
            FloatingNavItem("search", strings.navSearch, resolveAppIcon(iconPack, AppIconSlot.SEARCH, false), resolveAppIcon(iconPack, AppIconSlot.SEARCH, true), "nav_search"),
            FloatingNavItem("tools", strings.navTools, resolveAppIcon(iconPack, AppIconSlot.TOOLS, false), resolveAppIcon(iconPack, AppIconSlot.TOOLS, true), "nav_tools")
        )
    }
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        localizedTabs.forEach { tab ->
            val selected = selectedTabId == tab.id
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab.id) },
                icon = {
                    if (tab.isTelegramTab) {
                        TelegramCloudNavIcon(
                            selected = selected,
                            tint = androidx.compose.material3.LocalContentColor.current,
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (selected) tab.filledIcon else tab.icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}
