package com.hmashik.nexacloud.ui.theme

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.i18n.stringsFor
import kotlin.math.hypot

val LocalAnimationsEnabled = compositionLocalOf { true }

@Stable
class ThemeRevealOriginHolder {
    var originFraction: Offset by mutableStateOf(Offset(0.86f, 0.12f))
}

val LocalThemeRevealOrigin = compositionLocalOf { ThemeRevealOriginHolder() }

private data class ThemeVisualSnapshot(
    val key: String,
    val isDark: Boolean,
    val scheme: ColorScheme
)

@Composable
fun NexaCloudTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePresetId: String = "obsidian_cream",
    customAccentColorHex: String? = null,
    useDynamicColors: Boolean = false,
    animationsEnabled: Boolean = true,
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val targetScheme = remember(
        themeMode,
        systemDark,
        themePresetId,
        customAccentColorHex,
        useDynamicColors
    ) {
        buildColorSchemeForConfig(
            context = context,
            isDarkTheme = isDarkTheme,
            presetId = themePresetId,
            customAccentColorHex = customAccentColorHex,
            useDynamicColors = useDynamicColors
        )
    }

    val targetKey = "$isDarkTheme|$themePresetId|${customAccentColorHex.orEmpty()}|$useDynamicColors"
    val originHolder = remember { ThemeRevealOriginHolder() }

    var activeSnapshot by remember {
        mutableStateOf(ThemeVisualSnapshot(targetKey, isDarkTheme, targetScheme))
    }
    var previousSnapshot by remember { mutableStateOf<ThemeVisualSnapshot?>(null) }
    val transitionProgress = remember { Animatable(1f) }

    LaunchedEffect(targetKey, animationsEnabled) {
        if (activeSnapshot.key != targetKey) {
            if (animationsEnabled) {
                previousSnapshot = activeSnapshot
                activeSnapshot = ThemeVisualSnapshot(targetKey, isDarkTheme, targetScheme)
                transitionProgress.snapTo(0f)
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
                previousSnapshot = null
            } else {
                previousSnapshot = null
                activeSnapshot = ThemeVisualSnapshot(targetKey, isDarkTheme, targetScheme)
                transitionProgress.snapTo(1f)
            }
        }
    }

    val displayScheme = remember(
        previousSnapshot,
        activeSnapshot,
        transitionProgress.value
    ) {
        val prev = previousSnapshot
        val frac = transitionProgress.value
        if (prev != null && frac < 0.999f) {
            lerpColorScheme(prev.scheme, activeSnapshot.scheme, frac)
        } else {
            activeSnapshot.scheme
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDarkTheme
                isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    val appStrings = remember(languageCode) { stringsFor(languageCode) }
    val typography = remember(languageCode) { buildNexaTypography(languageCode) }

    CompositionLocalProvider(
        LocalAnimationsEnabled provides animationsEnabled,
        LocalThemeRevealOrigin provides originHolder,
        LocalAppStrings provides appStrings,
        LocalContentColor provides displayScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = displayScheme,
            typography = typography,
            shapes = NexaShapes
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
                val prev = previousSnapshot
                val progress = transitionProgress.value
                if (animationsEnabled && prev != null && progress < 0.995f) {
                    val waveFraction = originHolder.originFraction
                    val waveColor = activeSnapshot.scheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(
                            x = size.width * waveFraction.x.coerceIn(0.05f, 0.95f),
                            y = size.height * waveFraction.y.coerceIn(0.05f, 0.95f)
                        )
                        val maxRadius = hypot(size.width.toDouble(), size.height.toDouble()).toFloat()
                        val currentRadius = (maxRadius * progress).coerceAtLeast(12f)
                        val fadeAlpha = (1f - progress).coerceIn(0f, 1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    waveColor.copy(alpha = 0.08f * fadeAlpha),
                                    waveColor.copy(alpha = 0.22f * fadeAlpha),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = currentRadius
                            ),
                            center = center,
                            radius = currentRadius
                        )
                        drawCircle(
                            color = waveColor.copy(alpha = 0.28f * fadeAlpha),
                            radius = currentRadius * 0.92f,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

private fun lerpColorScheme(start: ColorScheme, stop: ColorScheme, fraction: Float): ColorScheme {
    val t = fraction.coerceIn(0f, 1f)
    return stop.copy(
        primary = lerp(start.primary, stop.primary, t),
        onPrimary = lerp(start.onPrimary, stop.onPrimary, t),
        primaryContainer = lerp(start.primaryContainer, stop.primaryContainer, t),
        onPrimaryContainer = lerp(start.onPrimaryContainer, stop.onPrimaryContainer, t),
        secondary = lerp(start.secondary, stop.secondary, t),
        onSecondary = lerp(start.onSecondary, stop.onSecondary, t),
        secondaryContainer = lerp(start.secondaryContainer, stop.secondaryContainer, t),
        onSecondaryContainer = lerp(start.onSecondaryContainer, stop.onSecondaryContainer, t),
        tertiary = lerp(start.tertiary, stop.tertiary, t),
        onTertiary = lerp(start.onTertiary, stop.onTertiary, t),
        tertiaryContainer = lerp(start.tertiaryContainer, stop.tertiaryContainer, t),
        onTertiaryContainer = lerp(start.onTertiaryContainer, stop.onTertiaryContainer, t),
        background = lerp(start.background, stop.background, t),
        onBackground = lerp(start.onBackground, stop.onBackground, t),
        surface = lerp(start.surface, stop.surface, t),
        onSurface = lerp(start.onSurface, stop.onSurface, t),
        surfaceVariant = lerp(start.surfaceVariant, stop.surfaceVariant, t),
        onSurfaceVariant = lerp(start.onSurfaceVariant, stop.onSurfaceVariant, t),
        surfaceContainerLowest = lerp(start.surfaceContainerLowest, stop.surfaceContainerLowest, t),
        surfaceContainerLow = lerp(start.surfaceContainerLow, stop.surfaceContainerLow, t),
        surfaceContainer = lerp(start.surfaceContainer, stop.surfaceContainer, t),
        surfaceContainerHigh = lerp(start.surfaceContainerHigh, stop.surfaceContainerHigh, t),
        outline = lerp(start.outline, stop.outline, t),
        outlineVariant = lerp(start.outlineVariant, stop.outlineVariant, t),
        error = lerp(start.error, stop.error, t),
        onError = lerp(start.onError, stop.onError, t),
        errorContainer = lerp(start.errorContainer, stop.errorContainer, t),
        onErrorContainer = lerp(start.onErrorContainer, stop.onErrorContainer, t)
    )
}
