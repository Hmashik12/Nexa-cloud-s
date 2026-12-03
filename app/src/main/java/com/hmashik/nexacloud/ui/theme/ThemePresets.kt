package com.hmashik.nexacloud.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

data class NexaThemePreset(
    val id: String,
    val name: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val lightBackground: Color,
    val lightSurface: Color,
    val lightSurfaceVariant: Color,
    val darkBackground: Color,
    val darkSurface: Color,
    val darkSurfaceVariant: Color
)

val NexaThemePresets: List<NexaThemePreset> = listOf(
    NexaThemePreset(
        id = "obsidian_cream",
        name = "Soft Slate Blue",
        primary = NexaPrimaryBlue,
        secondary = Color(0xFF3B82F6),
        tertiary = Color(0xFF7C3AED),
        lightBackground = NexaLightBackground,
        lightSurface = NexaLightSecondaryBackground,
        lightSurfaceVariant = NexaLightSurfaceVariant,
        darkBackground = NexaDarkBackground,
        darkSurface = NexaDarkSurface,
        darkSurfaceVariant = NexaDarkSurfaceVariant
    ),
    NexaThemePreset(
        id = "telegram_sky",
        name = "Telegram Sky",
        primary = Color(0xFF0088CC),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFF6366F1),
        lightBackground = Color(0xFFEDF2F8),
        lightSurface = Color(0xFFF6F9FC),
        lightSurfaceVariant = Color(0xFFE2EBF4),
        darkBackground = Color(0xFF0F1622),
        darkSurface = Color(0xFF162130),
        darkSurfaceVariant = Color(0xFF1E2B3E)
    ),
    NexaThemePreset(
        id = "midnight_oled",
        name = "Midnight Deep",
        primary = Color(0xFF6B93FF),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFFA78BFA),
        lightBackground = Color(0xFFF0F1F4),
        lightSurface = Color(0xFFF6F7F9),
        lightSurfaceVariant = Color(0xFFE6E8EE),
        darkBackground = Color(0xFF090B0F),
        darkSurface = Color(0xFF11151D),
        darkSurfaceVariant = Color(0xFF191F2B)
    ),
    NexaThemePreset(
        id = "emerald_moss",
        name = "Emerald Moss",
        primary = Color(0xFF059669),
        secondary = Color(0xFF10B981),
        tertiary = Color(0xFF0D9488),
        lightBackground = Color(0xFFEDF4F1),
        lightSurface = Color(0xFFF5FAF7),
        lightSurfaceVariant = Color(0xFFE1EDE7),
        darkBackground = Color(0xFF0E1714),
        darkSurface = Color(0xFF14211C),
        darkSurfaceVariant = Color(0xFF1C2C26)
    ),
    NexaThemePreset(
        id = "royal_violet",
        name = "Royal Violet",
        primary = Color(0xFF7C3AED),
        secondary = Color(0xFF8B5CF6),
        tertiary = Color(0xFFEC4899),
        lightBackground = Color(0xFFF1EFF7),
        lightSurface = Color(0xFFF8F6FC),
        lightSurfaceVariant = Color(0xFFE7E2F4),
        darkBackground = Color(0xFF13101D),
        darkSurface = Color(0xFF1A1629),
        darkSurfaceVariant = Color(0xFF231E36)
    ),
    NexaThemePreset(
        id = "sunset_coral",
        name = "Sunset Coral",
        primary = Color(0xFFEA580C),
        secondary = Color(0xFFF97316),
        tertiary = Color(0xFFE11D48),
        lightBackground = Color(0xFFF6F1EE),
        lightSurface = Color(0xFFFAF7F4),
        lightSurfaceVariant = Color(0xFFEDE4DE),
        darkBackground = Color(0xFF181210),
        darkSurface = Color(0xFF211916),
        darkSurfaceVariant = Color(0xFF2C221E)
    ),
    NexaThemePreset(
        id = "rose_quartz",
        name = "Rose Quartz",
        primary = Color(0xFFDB2777),
        secondary = Color(0xFFF43F5E),
        tertiary = Color(0xFF9333EA),
        lightBackground = Color(0xFFF6EFF3),
        lightSurface = Color(0xFFFAF5F8),
        lightSurfaceVariant = Color(0xFFEDE1E8),
        darkBackground = Color(0xFF181016),
        darkSurface = Color(0xFF22161F),
        darkSurfaceVariant = Color(0xFF2D1E29)
    ),
    NexaThemePreset(
        id = "nord_frost",
        name = "Nord Frost",
        primary = Color(0xFF3B82F6),
        secondary = Color(0xFF06B6D4),
        tertiary = Color(0xFF64748B),
        lightBackground = Color(0xFFEEF2F6),
        lightSurface = Color(0xFFF6F8FB),
        lightSurfaceVariant = Color(0xFFE2E8F0),
        darkBackground = Color(0xFF111826),
        darkSurface = Color(0xFF182233),
        darkSurfaceVariant = Color(0xFF212E42)
    ),
    NexaThemePreset(
        id = "cyber_indigo",
        name = "Cyber Indigo",
        primary = Color(0xFF4F46E5),
        secondary = Color(0xFF06B6D4),
        tertiary = Color(0xFFA855F7),
        lightBackground = Color(0xFFEEF0F8),
        lightSurface = Color(0xFFF6F7FC),
        lightSurfaceVariant = Color(0xFFE2E5F3),
        darkBackground = Color(0xFF101322),
        darkSurface = Color(0xFF171C30),
        darkSurfaceVariant = Color(0xFF20263E)
    ),
    NexaThemePreset(
        id = "warm_amber",
        name = "Warm Amber",
        primary = Color(0xFFD97706),
        secondary = Color(0xFFF59E0B),
        tertiary = Color(0xFFEA580C),
        lightBackground = Color(0xFFF5F1E9),
        lightSurface = Color(0xFFFAF7F1),
        lightSurfaceVariant = Color(0xFFECE5D8),
        darkBackground = Color(0xFF17140E),
        darkSurface = Color(0xFF211C14),
        darkSurfaceVariant = Color(0xFF2B241A)
    ),
    NexaThemePreset(
        id = "espresso",
        name = "Espresso Roast",
        primary = Color(0xFF78350F),
        secondary = Color(0xFFB45309),
        tertiary = Color(0xFF0F766E),
        lightBackground = Color(0xFFF3EFEA),
        lightSurface = Color(0xFFF9F6F2),
        lightSurfaceVariant = Color(0xFFE8E1D9),
        darkBackground = Color(0xFF161210),
        darkSurface = Color(0xFF201A16),
        darkSurfaceVariant = Color(0xFF2B221D)
    ),
    NexaThemePreset(
        id = "crimson",
        name = "Crimson Velvet",
        primary = Color(0xFFDC2626),
        secondary = Color(0xFFF43F5E),
        tertiary = Color(0xFFF97316),
        lightBackground = Color(0xFFF6EFEF),
        lightSurface = Color(0xFFFAF5F5),
        lightSurfaceVariant = Color(0xFFECE0E0),
        darkBackground = Color(0xFF171011),
        darkSurface = Color(0xFF221718),
        darkSurfaceVariant = Color(0xFF2E1E20)
    ),
    NexaThemePreset(
        id = "mint_breeze",
        name = "Mint Breeze",
        primary = Color(0xFF0D9488),
        secondary = Color(0xFF14B8A6),
        tertiary = Color(0xFF3B82F6),
        lightBackground = Color(0xFFEDF5F3),
        lightSurface = Color(0xFFF5FAF9),
        lightSurfaceVariant = Color(0xFFDFECEA),
        darkBackground = Color(0xFF0E1716),
        darkSurface = Color(0xFF152221),
        darkSurfaceVariant = Color(0xFF1D2E2C)
    ),
    NexaThemePreset(
        id = "graphite",
        name = "Graphite Slate",
        primary = Color(0xFF334155),
        secondary = Color(0xFF2563EB),
        tertiary = Color(0xFF8B5CF6),
        lightBackground = Color(0xFFF1F2F5),
        lightSurface = Color(0xFFF7F8FA),
        lightSurfaceVariant = Color(0xFFE9EBF0),
        darkBackground = Color(0xFF12151C),
        darkSurface = Color(0xFF191E27),
        darkSurfaceVariant = Color(0xFF202733)
    )
)

fun findThemePreset(presetId: String): NexaThemePreset {
    return NexaThemePresets.firstOrNull { it.id == presetId } ?: NexaThemePresets.first()
}

fun buildColorSchemeForConfig(
    context: Context,
    isDarkTheme: Boolean,
    presetId: String,
    customAccentColorHex: String?,
    useDynamicColors: Boolean
): ColorScheme {
    if (useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return if (isDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }

    val preset = findThemePreset(presetId)
    val customAccent = customAccentColorHex?.takeIf { it.isNotBlank() }?.let { hex ->
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
    }

    val effectivePrimaryLight = customAccent ?: preset.primary
    val effectivePrimaryDark = if (customAccent != null) {
        lerp(customAccent, Color.White, 0.30f)
    } else if (preset.id == "obsidian_cream") {
        Color(0xFF6B93FF)
    } else {
        lerp(preset.primary, Color.White, 0.34f)
    }
    val effectiveSecondary = customAccent?.let { lerp(it, Color(0xFF38BDF8), 0.25f) } ?: preset.secondary

    return if (isDarkTheme) {
        val onPrimary = if (effectivePrimaryDark.luminance() > 0.58f) NexaDarkBackground else Color.White
        darkColorScheme(
            primary = effectivePrimaryDark,
            onPrimary = onPrimary,
            primaryContainer = lerp(preset.darkSurfaceVariant, effectivePrimaryDark, 0.32f),
            onPrimaryContainer = NexaDarkOnSurface,
            secondary = lerp(effectiveSecondary, Color.White, 0.22f),
            onSecondary = NexaDarkBackground,
            secondaryContainer = lerp(preset.darkSurfaceVariant, effectiveSecondary, 0.26f),
            onSecondaryContainer = NexaDarkOnSurface,
            tertiary = lerp(preset.tertiary, Color.White, 0.24f),
            onTertiary = NexaDarkBackground,
            tertiaryContainer = lerp(preset.darkSurfaceVariant, preset.tertiary, 0.28f),
            onTertiaryContainer = NexaDarkOnSurface,
            background = preset.darkBackground,
            onBackground = NexaDarkOnSurface,
            surface = preset.darkSurface,
            onSurface = NexaDarkOnSurface,
            surfaceVariant = preset.darkSurfaceVariant,
            onSurfaceVariant = NexaDarkOnSurfaceVariant,
            surfaceContainerLowest = lerp(preset.darkBackground, Color.Black, 0.25f),
            surfaceContainerLow = preset.darkSurface,
            surfaceContainer = preset.darkSurfaceVariant,
            surfaceContainerHigh = lerp(preset.darkSurfaceVariant, Color.White, 0.06f),
            outline = lerp(preset.darkSurfaceVariant, Color.White, 0.14f),
            outlineVariant = lerp(preset.darkSurface, Color.White, 0.08f),
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        val onPrimary = if (effectivePrimaryLight.luminance() > 0.62f) NexaObsidian else Color.White
        val useExactSoftGray = preset.id == "obsidian_cream" || preset.id == "graphite"
        lightColorScheme(
            primary = effectivePrimaryLight,
            onPrimary = onPrimary,
            primaryContainer = lerp(preset.lightSurface, effectivePrimaryLight, 0.14f),
            onPrimaryContainer = lerp(effectivePrimaryLight, Color.Black, 0.50f),
            secondary = effectiveSecondary,
            onSecondary = if (effectiveSecondary.luminance() > 0.62f) NexaObsidian else Color.White,
            secondaryContainer = lerp(preset.lightSurface, effectiveSecondary, 0.13f),
            onSecondaryContainer = lerp(effectiveSecondary, Color.Black, 0.45f),
            tertiary = preset.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = lerp(preset.lightSurface, preset.tertiary, 0.13f),
            onTertiaryContainer = lerp(preset.tertiary, Color.Black, 0.50f),
            background = preset.lightBackground,
            onBackground = NexaLightOnSurface,
            surface = preset.lightSurface,
            onSurface = NexaLightOnSurface,
            surfaceVariant = preset.lightSurfaceVariant,
            onSurfaceVariant = NexaLightOnSurfaceVariant,
            surfaceContainerLowest = preset.lightSurface,
            surfaceContainerLow = if (useExactSoftGray) NexaLightElevatedSurface else lerp(preset.lightSurface, preset.lightSurfaceVariant, 0.35f),
            surfaceContainer = if (useExactSoftGray) NexaLightInputBackground else lerp(preset.lightSurface, preset.lightSurfaceVariant, 0.68f),
            surfaceContainerHigh = preset.lightSurfaceVariant,
            outline = NexaLightOutline,
            outlineVariant = NexaLightOutline.copy(alpha = 0.72f),
            error = NexaError,
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }
}
