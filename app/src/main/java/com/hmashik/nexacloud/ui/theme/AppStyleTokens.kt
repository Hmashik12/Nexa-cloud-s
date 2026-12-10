package com.hmashik.nexacloud.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hmashik.nexacloud.domain.model.AppUiStyle

// Nexa Premium UI (Default) dark neo-minimal glass palette
val NexaPremiumDarkBackground = Color(0xFF090D18)
val NexaPremiumDarkSurface = Color(0xFF151B29)
val NexaPremiumDarkCard = Color(0xFF1D2636)
val NexaPremiumDarkSurfaceElevated = Color(0xFF222D40)
val NexaPremiumDarkBorder = Color(0xFF303B4D)
val NexaPremiumDarkTextPrimary = Color(0xFFF8FAFC)
val NexaPremiumDarkTextSecondary = Color(0xFFAAB6C8)

val NexaPremiumAccentSky = Color(0xFF38BDF8)
val NexaPremiumAccentCobalt = Color(0xFF2563EB)
val NexaPremiumAccentIndigo = Color(0xFF6366F1)
val NexaPremiumAccentViolet = Color(0xFF8B5CF6)

// 3D Liquid Glass palette accents
val LiquidGlassDarkBackground = Color(0xFF070D1A)
val LiquidGlassDarkSurface = Color(0xFF121C30)
val LiquidGlassDarkCard = Color(0xFF19263F)
val LiquidGlassLightBackground = Color(0xFFEBF1F8)
val LiquidGlassLightSurface = Color(0xFFF7FAFF)
val LiquidGlassLightCard = Color(0xFFFFFFFF)

@Immutable
data class AppStyleTokens(
    val style: AppUiStyle,
    val isDark: Boolean,
    val cardCornerRadius: Dp,
    val tileCornerRadius: Dp,
    val dialogCornerRadius: Dp,
    val cardSurfaceAlpha: Float,
    val pillSurfaceAlpha: Float,
    val borderWidth: Dp,
    val shadowElevation: Dp,
    val tonalElevation: Dp,
    val useFloatingPillNav: Boolean,
    val useGlassSpecularHighlights: Boolean,
    val useBackdropBlur: Boolean,
    val glassGradientTop: Color,
    val glassGradientBottom: Color,
    val borderTopColor: Color,
    val borderBottomColor: Color,
    val specularHighlightColor: Color
)

val LocalAppUiStyle = compositionLocalOf { AppUiStyle.NEXA_PREMIUM }

val LocalAppStyleTokens = compositionLocalOf {
    resolveAppStyleTokens(
        style = AppUiStyle.NEXA_PREMIUM,
        isDark = true,
        primaryAccent = NexaPremiumAccentSky
    )
}

fun resolveAppStyleTokens(
    style: AppUiStyle,
    isDark: Boolean,
    primaryAccent: Color
): AppStyleTokens {
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return when (style) {
        AppUiStyle.NEXA_PREMIUM -> AppStyleTokens(
            style = style,
            isDark = isDark,
            cardCornerRadius = 22.dp,
            tileCornerRadius = 18.dp,
            dialogCornerRadius = 26.dp,
            cardSurfaceAlpha = if (isDark) 0.92f else 0.97f,
            pillSurfaceAlpha = if (isDark) 0.80f else 0.88f,
            borderWidth = 1.dp,
            shadowElevation = if (isDark) 8.dp else 3.dp,
            tonalElevation = if (isDark) 2.dp else 0.dp,
            useFloatingPillNav = true,
            useGlassSpecularHighlights = true,
            useBackdropBlur = canHardwareBlur,
            glassGradientTop = if (isDark) {
                lerp(NexaPremiumDarkCard, primaryAccent, 0.08f).copy(alpha = 0.88f)
            } else {
                Color.White.copy(alpha = 0.90f)
            },
            glassGradientBottom = if (isDark) {
                NexaPremiumDarkSurface.copy(alpha = 0.94f)
            } else {
                NexaLightCardBackground.copy(alpha = 0.95f)
            },
            borderTopColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f),
            borderBottomColor = if (isDark) NexaPremiumDarkBorder else NexaLightBorder,
            specularHighlightColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
        )

        AppUiStyle.MATERIAL_3 -> AppStyleTokens(
            style = style,
            isDark = isDark,
            cardCornerRadius = 16.dp,
            tileCornerRadius = 14.dp,
            dialogCornerRadius = 28.dp,
            cardSurfaceAlpha = 1f,
            pillSurfaceAlpha = 1f,
            borderWidth = if (isDark) 0.75.dp else 1.dp,
            shadowElevation = if (isDark) 2.dp else 1.dp,
            tonalElevation = 2.dp,
            useFloatingPillNav = false,
            useGlassSpecularHighlights = false,
            useBackdropBlur = false,
            glassGradientTop = if (isDark) NexaDarkSurfaceVariant else NexaLightCardBackground,
            glassGradientBottom = if (isDark) NexaDarkSurface else NexaLightSecondaryBackground,
            borderTopColor = if (isDark) NexaDarkOutline.copy(alpha = 0.65f) else NexaLightBorder,
            borderBottomColor = if (isDark) NexaDarkOutline.copy(alpha = 0.65f) else NexaLightBorder,
            specularHighlightColor = Color.Transparent
        )

        AppUiStyle.LIQUID_GLASS -> AppStyleTokens(
            style = style,
            isDark = isDark,
            cardCornerRadius = 24.dp,
            tileCornerRadius = 20.dp,
            dialogCornerRadius = 28.dp,
            cardSurfaceAlpha = if (isDark) 0.68f else 0.76f,
            pillSurfaceAlpha = if (isDark) 0.58f else 0.68f,
            borderWidth = 1.25.dp,
            shadowElevation = if (isDark) 16.dp else 8.dp,
            tonalElevation = 4.dp,
            useFloatingPillNav = true,
            useGlassSpecularHighlights = true,
            useBackdropBlur = canHardwareBlur,
            glassGradientTop = if (isDark) {
                lerp(LiquidGlassDarkCard, Color.White, 0.10f).copy(alpha = 0.72f)
            } else {
                Color.White.copy(alpha = 0.84f)
            },
            glassGradientBottom = if (isDark) {
                lerp(LiquidGlassDarkSurface, primaryAccent, 0.12f).copy(alpha = 0.78f)
            } else {
                lerp(LiquidGlassLightSurface, primaryAccent, 0.08f).copy(alpha = 0.82f)
            },
            borderTopColor = if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.96f),
            borderBottomColor = primaryAccent.copy(alpha = if (isDark) 0.34f else 0.24f),
            specularHighlightColor = if (isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.85f)
        )
    }
}

fun buildNexaShapes(appUiStyle: AppUiStyle): Shapes {
    return when (appUiStyle) {
        AppUiStyle.NEXA_PREMIUM -> Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
        AppUiStyle.MATERIAL_3 -> NexaShapes
        AppUiStyle.LIQUID_GLASS -> Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        )
    }
}

fun buildStyleAwareColorScheme(
    context: Context,
    appUiStyle: AppUiStyle,
    isDarkTheme: Boolean,
    presetId: String,
    customAccentColorHex: String?,
    useDynamicColors: Boolean
): ColorScheme {
    if (useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (isDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        return when (appUiStyle) {
            AppUiStyle.NEXA_PREMIUM -> if (isDarkTheme) {
                dynamic.copy(
                    background = NexaPremiumDarkBackground,
                    surface = NexaPremiumDarkSurface,
                    surfaceVariant = NexaPremiumDarkCard,
                    onBackground = NexaPremiumDarkTextPrimary,
                    onSurface = NexaPremiumDarkTextPrimary,
                    onSurfaceVariant = NexaPremiumDarkTextSecondary,
                    outline = NexaPremiumDarkBorder
                )
            } else {
                dynamic
            }
            AppUiStyle.MATERIAL_3, AppUiStyle.LIQUID_GLASS -> dynamic
        }
    }

    val baseScheme = buildColorSchemeForConfig(
        context = context,
        isDarkTheme = isDarkTheme,
        presetId = presetId,
        customAccentColorHex = customAccentColorHex,
        useDynamicColors = false
    )

    val customAccent = customAccentColorHex?.takeIf { it.isNotBlank() }?.let { hex ->
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
    }
    val isDefaultPreset = presetId == "obsidian_cream" && customAccent == null

    return when (appUiStyle) {
        AppUiStyle.NEXA_PREMIUM -> {
            if (isDarkTheme) {
                if (isDefaultPreset) {
                    darkColorScheme(
                        primary = NexaPremiumAccentSky,
                        onPrimary = Color(0xFF041423),
                        primaryContainer = Color(0xFF16324E),
                        onPrimaryContainer = Color(0xFFE0F2FE),
                        secondary = NexaPremiumAccentCobalt,
                        onSecondary = Color.White,
                        secondaryContainer = Color(0xFF1B2B4B),
                        onSecondaryContainer = Color(0xFFDBEAFE),
                        tertiary = NexaPremiumAccentViolet,
                        onTertiary = Color.White,
                        tertiaryContainer = Color(0xFF28204B),
                        onTertiaryContainer = Color(0xFFEDE9FE),
                        background = NexaPremiumDarkBackground,
                        onBackground = NexaPremiumDarkTextPrimary,
                        surface = NexaPremiumDarkSurface,
                        onSurface = NexaPremiumDarkTextPrimary,
                        surfaceVariant = NexaPremiumDarkCard,
                        onSurfaceVariant = NexaPremiumDarkTextSecondary,
                        surfaceContainerLowest = Color(0xFF060911),
                        surfaceContainerLow = NexaPremiumDarkSurface,
                        surfaceContainer = NexaPremiumDarkCard,
                        surfaceContainerHigh = NexaPremiumDarkSurfaceElevated,
                        outline = NexaPremiumDarkBorder,
                        outlineVariant = NexaPremiumDarkBorder.copy(alpha = 0.65f),
                        error = Color(0xFFF87171),
                        onError = Color(0xFF450A0A),
                        errorContainer = Color(0xFF7F1D1D),
                        onErrorContainer = Color(0xFFFEE2E2)
                    )
                } else {
                    baseScheme.copy(
                        background = lerp(baseScheme.background, NexaPremiumDarkBackground, 0.55f),
                        surface = lerp(baseScheme.surface, NexaPremiumDarkSurface, 0.45f),
                        surfaceVariant = lerp(baseScheme.surfaceVariant, NexaPremiumDarkCard, 0.45f),
                        onBackground = NexaPremiumDarkTextPrimary,
                        onSurface = NexaPremiumDarkTextPrimary,
                        onSurfaceVariant = NexaPremiumDarkTextSecondary,
                        outline = lerp(baseScheme.outline, NexaPremiumDarkBorder, 0.5f)
                    )
                }
            } else {
                if (isDefaultPreset) {
                    lightColorScheme(
                        primary = NexaPremiumAccentCobalt,
                        onPrimary = Color.White,
                        primaryContainer = Color(0xFFDBEAFE),
                        onPrimaryContainer = Color(0xFF1E3A8A),
                        secondary = Color(0xFF0284C7),
                        onSecondary = Color.White,
                        secondaryContainer = Color(0xFFE0F2FE),
                        onSecondaryContainer = Color(0xFF0C4A6E),
                        tertiary = NexaPremiumAccentIndigo,
                        onTertiary = Color.White,
                        tertiaryContainer = Color(0xFFE0E7FF),
                        onTertiaryContainer = Color(0xFF312E81),
                        background = NexaLightMainBackground,
                        onBackground = NexaLightPrimaryText,
                        surface = NexaLightCardBackground,
                        onSurface = NexaLightPrimaryText,
                        surfaceVariant = NexaLightSecondaryBackground,
                        onSurfaceVariant = Color(0xFF4E5768),
                        surfaceContainerLowest = Color.White,
                        surfaceContainerLow = NexaLightElevatedSurface,
                        surfaceContainer = NexaLightInputBackground,
                        surfaceContainerHigh = NexaLightSecondaryBackground,
                        outline = NexaLightBorder,
                        outlineVariant = NexaLightBorder.copy(alpha = 0.72f),
                        error = NexaError,
                        onError = Color.White,
                        errorContainer = Color(0xFFFEE2E2),
                        onErrorContainer = Color(0xFF991B1B)
                    )
                } else {
                    baseScheme
                }
            }
        }

        AppUiStyle.MATERIAL_3 -> baseScheme

        AppUiStyle.LIQUID_GLASS -> {
            val accent = customAccent ?: if (isDefaultPreset) {
                if (isDarkTheme) NexaPremiumAccentSky else Color(0xFF0088CC)
            } else {
                baseScheme.primary
            }
            if (isDarkTheme) {
                val onPrimary = if (accent.luminance() > 0.58f) LiquidGlassDarkBackground else Color.White
                baseScheme.copy(
                    primary = accent,
                    onPrimary = onPrimary,
                    secondary = NexaPremiumAccentIndigo,
                    background = LiquidGlassDarkBackground,
                    surface = LiquidGlassDarkSurface,
                    surfaceVariant = LiquidGlassDarkCard,
                    surfaceContainerLowest = Color(0xFF050A14),
                    surfaceContainerLow = LiquidGlassDarkSurface,
                    surfaceContainer = LiquidGlassDarkCard,
                    surfaceContainerHigh = Color(0xFF223352),
                    onBackground = Color(0xFFF8FAFC),
                    onSurface = Color(0xFFF8FAFC),
                    onSurfaceVariant = Color(0xFFB7C5D9),
                    outline = Color.White.copy(alpha = 0.22f),
                    outlineVariant = Color.White.copy(alpha = 0.12f)
                )
            } else {
                baseScheme.copy(
                    primary = accent,
                    background = LiquidGlassLightBackground,
                    surface = LiquidGlassLightSurface,
                    surfaceVariant = Color(0xFFDDE7F3),
                    surfaceContainerLowest = LiquidGlassLightCard,
                    surfaceContainerLow = LiquidGlassLightSurface,
                    surfaceContainer = Color(0xFFE4ECF6),
                    surfaceContainerHigh = Color(0xFFD6E2F1),
                    onBackground = Color(0xFF141C2B),
                    onSurface = Color(0xFF141C2B),
                    onSurfaceVariant = Color(0xFF475569),
                    outline = Color(0xFFC2D1E5),
                    outlineVariant = Color(0xFFD4E0EE)
                )
            }
        }
    }
}
