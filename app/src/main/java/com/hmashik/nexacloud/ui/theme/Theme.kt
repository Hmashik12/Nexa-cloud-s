package com.hmashik.nexacloud.ui.theme

import android.app.Activity
import android.graphics.Bitmap
import android.view.View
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hmashik.nexacloud.domain.model.AppIconPack
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.domain.model.ThemeMode
import com.hmashik.nexacloud.ui.components.LocalAppIconPack
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.i18n.stringsFor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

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
    appUiStyle: AppUiStyle = AppUiStyle.NEXA_PREMIUM,
    appIconPack: AppIconPack = AppIconPack.CHISEL_PRO,
    themePresetId: String = "obsidian_cream",
    customAccentColorHex: String? = null,
    useDynamicColors: Boolean = false,
    animationsEnabled: Boolean = true,
    languageCode: String = "en",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val targetScheme = remember(
        themeMode,
        appUiStyle,
        systemDark,
        themePresetId,
        customAccentColorHex,
        useDynamicColors
    ) {
        buildStyleAwareColorScheme(
            context = context,
            appUiStyle = appUiStyle,
            isDarkTheme = isDarkTheme,
            presetId = themePresetId,
            customAccentColorHex = customAccentColorHex,
            useDynamicColors = useDynamicColors
        )
    }

    val targetKey = "$isDarkTheme|${appUiStyle.id}|$themePresetId|${customAccentColorHex.orEmpty()}|$useDynamicColors"
    val originHolder = remember { ThemeRevealOriginHolder() }

    var renderedSnapshot by remember {
        mutableStateOf(ThemeVisualSnapshot(targetKey, isDarkTheme, targetScheme))
    }
    var capturedOldBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val revealProgress = remember { Animatable(1f) }

    LaunchedEffect(targetKey, animationsEnabled) {
        if (renderedSnapshot.key != targetKey) {
            val nextSnapshot = ThemeVisualSnapshot(targetKey, isDarkTheme, targetScheme)
            val snapshotBitmap = if (animationsEnabled && !view.isInEditMode) {
                captureViewSnapshot(view)
            } else {
                null
            }
            if (animationsEnabled && snapshotBitmap != null) {
                capturedOldBitmap = snapshotBitmap
                renderedSnapshot = nextSnapshot
                revealProgress.snapTo(0f)
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
                )
                capturedOldBitmap = null
            } else if (animationsEnabled) {
                capturedOldBitmap = null
                renderedSnapshot = nextSnapshot
                revealProgress.snapTo(0f)
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
                )
            } else {
                capturedOldBitmap = null
                renderedSnapshot = nextSnapshot
                revealProgress.snapTo(1f)
            }
        }
    }

    val displayIsDark = renderedSnapshot.isDark
    val displayScheme = renderedSnapshot.scheme

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !displayIsDark
                isAppearanceLightNavigationBars = !displayIsDark
            }
        }
    }

    val appStrings = remember(languageCode) { stringsFor(languageCode) }
    val typography = remember(languageCode) { buildNexaTypography(languageCode) }
    val shapes = remember(appUiStyle) { buildNexaShapes(appUiStyle) }
    val styleTokens = remember(appUiStyle, displayIsDark, displayScheme.primary) {
        resolveAppStyleTokens(
            style = appUiStyle,
            isDark = displayIsDark,
            primaryAccent = displayScheme.primary
        )
    }

    CompositionLocalProvider(
        LocalAnimationsEnabled provides animationsEnabled,
        LocalThemeRevealOrigin provides originHolder,
        LocalAppStrings provides appStrings,
        LocalAppUiStyle provides appUiStyle,
        LocalAppIconPack provides appIconPack,
        LocalAppStyleTokens provides styleTokens,
        LocalContentColor provides displayScheme.onBackground
    ) {
        MaterialTheme(
            colorScheme = displayScheme,
            typography = typography,
            shapes = shapes
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
                val progress = revealProgress.value
                val oldFrame = capturedOldBitmap
                if (animationsEnabled && progress < 0.996f) {
                    val waveFraction = originHolder.originFraction
                    val waveColor = displayScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(
                            x = size.width * waveFraction.x.coerceIn(0.04f, 0.96f),
                            y = size.height * waveFraction.y.coerceIn(0.04f, 0.96f)
                        )
                        val maxRadius = max(
                            max(
                                hypot(center.x.toDouble(), center.y.toDouble()),
                                hypot((size.width - center.x).toDouble(), center.y.toDouble())
                            ),
                            max(
                                hypot(center.x.toDouble(), (size.height - center.y).toDouble()),
                                hypot((size.width - center.x).toDouble(), (size.height - center.y).toDouble())
                            )
                        ).toFloat()
                        val currentRadius = (maxRadius * progress).coerceAtLeast(1f)
                        val circlePath = Path().apply {
                            addOval(
                                Rect(
                                    left = center.x - currentRadius,
                                    top = center.y - currentRadius,
                                    right = center.x + currentRadius,
                                    bottom = center.y + currentRadius
                                )
                            )
                        }

                        if (oldFrame != null) {
                            clipPath(path = circlePath, clipOp = ClipOp.Difference) {
                                drawImage(
                                    image = oldFrame,
                                    dstSize = IntSize(
                                        size.width.roundToInt().coerceAtLeast(1),
                                        size.height.roundToInt().coerceAtLeast(1)
                                    )
                                )
                            }
                        }

                        val fadeAlpha = (1f - progress).coerceIn(0f, 1f)
                        drawCircle(
                            color = waveColor.copy(alpha = 0.28f * fadeAlpha),
                            radius = currentRadius,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

private fun captureViewSnapshot(view: View): ImageBitmap? {
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        view.jumpDrawablesToCurrentState()
        view.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}
