package com.hmashik.nexacloud.ui.theme

import androidx.compose.ui.graphics.Color

// Soft Gray & Eye-Friendly Muted Light Palette (PRD Phase 10)
val NexaLightMainBackground = Color(0xFFF1F2F5)
val NexaLightSecondaryBackground = Color(0xFFE9EBF0)
val NexaLightCardBackground = Color(0xFFF7F8FA)
val NexaLightElevatedSurface = Color(0xFFF4F5F8)
val NexaLightInputBackground = Color(0xFFECEEF3)
val NexaLightBorder = Color(0xFFD5D9E2)
val NexaLightPrimaryText = Color(0xFF202531)
val NexaLightSecondaryText = Color(0xFF687080)
val NexaLightDisabledText = Color(0xFF9AA1AE)

// Backward-compatible semantic aliases
val NexaCreamBackground = NexaLightMainBackground
val NexaWarmSurface = NexaLightSecondaryBackground
val NexaPureWhite = NexaLightCardBackground
val NexaObsidian = NexaLightPrimaryText
val NexaObsidianContainer = Color(0xFF202733)
val NexaWarmGray = NexaLightSecondaryText
val NexaWarmOutline = NexaLightBorder

// Accent Colors
val NexaPrimaryBlue = Color(0xFF2563EB)
val NexaTelegramBlue = Color(0xFF2563EB)
val NexaSecondaryBlue = Color(0xFF60A5FA)
val NexaPurpleAccent = Color(0xFF7C3AED)
val NexaAudioOrange = Color(0xFFEA580C)
val NexaImageGreen = Color(0xFF16A34A)
val NexaOtherSlate = Color(0xFF475569)
val NexaSystemGray = Color(0xFFCBD5E1)

// Light Surface Palette
val NexaLightBackground = NexaLightMainBackground
val NexaLightSurfaceVariant = NexaLightSecondaryBackground
val NexaLightOutline = NexaLightBorder
val NexaLightOnSurface = NexaLightPrimaryText
val NexaLightOnSurfaceVariant = NexaLightSecondaryText

// Balanced Soft Dark Palette (preserved untouched)
val NexaDarkBackground = Color(0xFF12151C)
val NexaDarkSurface = Color(0xFF191E27)
val NexaDarkSurfaceVariant = Color(0xFF202733)
val NexaDarkOutline = Color(0xFF2E3746)
val NexaDarkOnSurface = Color(0xFFF3F4F6)
val NexaDarkOnSurfaceVariant = Color(0xFFA1A8B5)

// Semantic Status Colors
val NexaSuccess = Color(0xFF16A34A)
val NexaWarning = Color(0xFFF59E0B)
val NexaError = Color(0xFFEF4444)
val NexaInfo = Color(0xFF2563EB)

val FolderColorPalette = listOf(
    "#2563EB", // Cobalt Blue
    "#F59E0B", // Amber
    "#8B5CF6", // Violet
    "#06B6D4", // Cyan
    "#EC4899", // Rose
    "#10B981", // Emerald
    "#14B8A6", // Teal
    "#6366F1", // Indigo
    "#EA580C", // Orange
    "#64748B"  // Slate
)

fun parseFolderColor(hex: String?): Color {
    if (hex.isNullOrBlank()) return NexaPrimaryBlue
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(NexaPrimaryBlue)
}
