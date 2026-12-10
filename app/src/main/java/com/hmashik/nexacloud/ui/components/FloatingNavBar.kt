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
import androidx.compose.ui.draw.blur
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
 * Custom vector icon representing Telegram-powered Cloud storage:
 * a soft symmetric cloud silhouette combined with a crisp ascending paper-plane arrow.
 */
@Composable
fun TelegramCloudNavIcon(
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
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
        val strokePx = (w * 0.082f).coerceIn(2.5f, 5.2f)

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

        drawPath(
            path = cloudPath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )
        drawPath(
            path = planePath,
            color = tint,
            style = Stroke(width = strokePx * 0.85f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )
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

    val glassTopTarget = lerp(
        colorScheme.surfaceContainerHigh,
        Color.White,
        if (isDark) (if (isLiquidGlass) 0.14f else 0.08f) else (if (isLiquidGlass) 0.56f else 0.42f)
    ).copy(alpha = if (isLiquidGlass) (if (isDark) 0.58f else 0.68f) else (if (isDark) 0.78f else 0.84f))
    val glassBottomTarget = colorScheme.surface.copy(alpha = if (isLiquidGlass) (if (isDark) 0.66f else 0.74f) else (if (isDark) 0.88f else 0.90f))
    val glassAccentSheenTarget = colorScheme.primary.copy(alpha = if (isLiquidGlass) (if (isDark) 0.22f else 0.15f) else (if (isDark) 0.12f else 0.08f))
    val borderTopTarget = if (isDark) Color.White.copy(alpha = if (isLiquidGlass) 0.34f else 0.20f) else Color.White.copy(alpha = 0.92f)
    val borderBottomTarget = colorScheme.outline.copy(alpha = if (isDark) 0.52f else 0.46f)

    val animDuration = if (animationsEnabled) 280 else 0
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

    val localizedTabs = remember(strings) {
        listOf(
            FloatingNavItem("home", strings.navHome, NexaChiselIcons.House, NexaChiselIcons.HouseFilled, "nav_home"),
            FloatingNavItem("files", strings.navFiles, NexaChiselIcons.Folder, NexaChiselIcons.FolderFilled, "nav_files"),
            FloatingNavItem("cloud", strings.navCloud, Icons.AutoMirrored.Outlined.Send, Icons.AutoMirrored.Outlined.Send, "nav_telegram", isTelegramTab = true),
            FloatingNavItem("search", strings.navSearch, NexaChiselIcons.Search, NexaChiselIcons.SearchFilled, "nav_search"),
            FloatingNavItem("tools", strings.navTools, NexaChiselIcons.GridTools, NexaChiselIcons.GridToolsFilled, "nav_tools")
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
            shadowElevation = if (isDark) 18.dp else 10.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, frostedBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(CircleShape)
            ) {
                // Translucent frosted blur inner glass layer synced to theme colors
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(frostedBackdropBrush)
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(18.dp)
                            } else {
                                Modifier
                            }
                        )
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    glassAccentSheen,
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Crisp specular top highlight rim inside the pill
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(
                            width = 0.75.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.16f else 0.55f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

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
                            val glassBg = Brush.radialGradient(
                                colors = if (isGlassSelected) {
                                    listOf(Color(0xFF2AABEE), colorScheme.primary)
                                } else {
                                    listOf(unselectedCenterStart, unselectedCenterEnd)
                                }
                            )
                            val glass3dBorder = Brush.linearGradient(
                                colors = if (isGlassSelected) {
                                    listOf(Color.White.copy(alpha = 0.75f), Color(0xFF2AABEE).copy(alpha = 0.70f))
                                } else {
                                    listOf(borderTop, NexaTelegramBlue.copy(alpha = if (isDark) 0.40f else 0.28f))
                                }
                            )

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(glassBg)
                                    .border(BorderStroke(1.25.dp, glass3dBorder), CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSelectTab(tab.id) }
                                    .testTag(tab.testTag),
                                contentAlignment = Alignment.Center
                            ) {
                                TelegramCloudNavIcon(
                                    selected = isGlassSelected,
                                    tint = if (isGlassSelected) Color.White else NexaTelegramBlue,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        } else {
                            val selected = selectedTabId == tab.id
                            val pillColorTarget = if (selected) colorScheme.primary else Color.Transparent
                            val pillColor by animateColorAsState(
                                targetValue = pillColorTarget,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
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
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    ) + fadeIn(),
                                    exit = shrinkHorizontally(
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    ) + fadeOut()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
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
    val localizedTabs = remember(strings) {
        listOf(
            FloatingNavItem("home", strings.navHome, NexaChiselIcons.House, NexaChiselIcons.HouseFilled, "nav_home"),
            FloatingNavItem("files", strings.navFiles, NexaChiselIcons.Folder, NexaChiselIcons.FolderFilled, "nav_files"),
            FloatingNavItem("cloud", strings.navCloud, Icons.AutoMirrored.Outlined.Send, Icons.AutoMirrored.Outlined.Send, "nav_telegram", isTelegramTab = true),
            FloatingNavItem("search", strings.navSearch, NexaChiselIcons.Search, NexaChiselIcons.SearchFilled, "nav_search"),
            FloatingNavItem("tools", strings.navTools, NexaChiselIcons.GridTools, NexaChiselIcons.GridToolsFilled, "nav_tools")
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
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}
