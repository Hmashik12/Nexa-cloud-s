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

@Composable
fun nexaGlassBorderBrush(): Brush {
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f &&
        MaterialTheme.colorScheme.background.green < 0.25f &&
        MaterialTheme.colorScheme.background.blue < 0.25f
    return Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.outline,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.outline
            )
        }
    )
}

@Composable
fun nexaSurfaceBorder(): BorderStroke {
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f &&
        MaterialTheme.colorScheme.background.green < 0.25f &&
        MaterialTheme.colorScheme.background.blue < 0.25f
    return if (isDark) {
        BorderStroke(1.dp, nexaGlassBorderBrush())
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun NexaGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f &&
        MaterialTheme.colorScheme.background.green < 0.25f &&
        MaterialTheme.colorScheme.background.blue < 0.25f
    val borderStroke = nexaSurfaceBorder()
    Surface(
        shape = shape,
        color = containerColor,
        shadowElevation = if (isDark) elevation else elevation.coerceAtMost(3.dp),
        tonalElevation = if (isDark) 2.dp else 0.dp,
        border = borderStroke,
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(content = content)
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
