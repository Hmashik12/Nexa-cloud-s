package com.hmashik.nexacloud.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.theme.LocalAppStyleTokens

@Composable
fun nexaGlassBorderBrush(): Brush {
    val tokens = LocalAppStyleTokens.current
    val isDark = tokens.isDark
    return Brush.linearGradient(
        colors = when (tokens.style) {
            AppUiStyle.LIQUID_GLASS -> if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.08f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.72f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                )
            }
            AppUiStyle.MATERIAL_3 -> listOf(
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.colorScheme.outlineVariant
            )
            AppUiStyle.NEXA_PREMIUM -> if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.05f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                )
            } else {
                listOf(
                    MaterialTheme.colorScheme.outline,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.85f),
                    MaterialTheme.colorScheme.outline
                )
            }
            AppUiStyle.FLAT_NEUMORPHISM -> listOf(
                tokens.borderTopColor,
                Color.Transparent,
                tokens.borderBottomColor
            )
            AppUiStyle.FLUTTER_FLAT -> listOf(
                MaterialTheme.colorScheme.outline,
                MaterialTheme.colorScheme.outline
            )
            AppUiStyle.FULL_GLASSMORPHISM -> if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.48f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.36f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
                )
            }
        }
    )
}

@Composable
fun nexaSurfaceBorder(): BorderStroke {
    val tokens = LocalAppStyleTokens.current
    return when (tokens.style) {
        AppUiStyle.MATERIAL_3 -> BorderStroke(tokens.borderWidth, MaterialTheme.colorScheme.outlineVariant)
        AppUiStyle.FLUTTER_FLAT -> BorderStroke(tokens.borderWidth, MaterialTheme.colorScheme.outline)
        AppUiStyle.FLAT_NEUMORPHISM -> BorderStroke(tokens.borderWidth, nexaGlassBorderBrush())
        AppUiStyle.LIQUID_GLASS, AppUiStyle.FULL_GLASSMORPHISM -> BorderStroke(tokens.borderWidth, nexaGlassBorderBrush())
        AppUiStyle.NEXA_PREMIUM -> if (tokens.isDark) {
            BorderStroke(tokens.borderWidth, nexaGlassBorderBrush())
        } else {
            BorderStroke(tokens.borderWidth, MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun NexaGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    containerColor: Color? = null,
    elevation: Dp? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalAppStyleTokens.current
    val resolvedShape = shape ?: RoundedCornerShape(tokens.cardCornerRadius)
    val resolvedColor = containerColor ?: when (tokens.style) {
        AppUiStyle.LIQUID_GLASS, AppUiStyle.FULL_GLASSMORPHISM -> MaterialTheme.colorScheme.surface.copy(alpha = tokens.cardSurfaceAlpha)
        AppUiStyle.MATERIAL_3 -> MaterialTheme.colorScheme.surfaceContainerLow
        AppUiStyle.NEXA_PREMIUM -> MaterialTheme.colorScheme.surface.copy(alpha = tokens.cardSurfaceAlpha)
        AppUiStyle.FLAT_NEUMORPHISM -> MaterialTheme.colorScheme.surface
        AppUiStyle.FLUTTER_FLAT -> MaterialTheme.colorScheme.surface
    }
    val resolvedElevation = if (tokens.style == AppUiStyle.FLUTTER_FLAT) {
        0.dp
    } else {
        elevation ?: tokens.shadowElevation
    }
    val borderStroke = nexaSurfaceBorder()
    Surface(
        shape = resolvedShape,
        color = resolvedColor,
        shadowElevation = if (tokens.isDark) resolvedElevation else resolvedElevation.coerceAtMost(4.dp),
        tonalElevation = tokens.tonalElevation,
        border = borderStroke,
        modifier = modifier
            .clip(resolvedShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box {
            if ((tokens.style == AppUiStyle.LIQUID_GLASS || tokens.style == AppUiStyle.FULL_GLASSMORPHISM) && tokens.useGlassSpecularHighlights) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (tokens.style == AppUiStyle.FULL_GLASSMORPHISM) {
                                    listOf(
                                        tokens.specularHighlightColor.copy(alpha = 0.30f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = if (tokens.isDark) 0.08f else 0.04f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.12f else 0.06f)
                                    )
                                } else {
                                    listOf(
                                        tokens.specularHighlightColor.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.06f else 0.03f)
                                    )
                                }
                            )
                        )
                )
            }
            Column(content = content)
        }
    }
}

@Composable
fun Nexa3DGlassFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val glassFill = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.94f),
            accentColor.copy(alpha = 0.78f)
        )
    )
    val topHighlight = Brush.radialGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.48f),
            Color.Transparent
        )
    )
    val rimBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.85f),
            Color.White.copy(alpha = 0.20f),
            accentColor.copy(alpha = 0.65f)
        )
    )

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = accentColor.copy(alpha = 0.45f),
                spotColor = accentColor.copy(alpha = 0.55f)
            )
            .clip(CircleShape)
            .background(glassFill)
            .border(BorderStroke(1.5.dp, rimBorder), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(topHighlight)
        )
        content()
    }
}

/**
 * Triggers [onHoldThreeSeconds] when the pointer stays pressed for 3000ms without lifting/cancelling.
 * Can be composed alongside normal clicks or long-press selection.
 */
@Composable
fun Modifier.nexaThreeSecondHoldMenu(
    enabled: Boolean = true,
    durationMs: Long = 3000L,
    onHoldThreeSeconds: () -> Unit
): Modifier {
    if (!enabled) return this
    val haptic = LocalHapticFeedback.current
    val callback by rememberUpdatedState(onHoldThreeSeconds)
    return this.pointerInput(enabled, durationMs) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var cancelledEarly = false
            val up = withTimeoutOrNull(durationMs) {
                val lifted = waitForUpOrCancellation()
                if (lifted == null) {
                    cancelledEarly = true
                }
                lifted
            }
            if (up == null && !cancelledEarly) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                callback()
            }
        }
    }
}
