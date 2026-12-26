package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Matte Light ("Papel Mate")
val MattePaper = Color(0xFFF5F3EE)
val MattePaperCard = Color(0xFFEAE6DC)
val MattePaperContainer = Color(0xFFEFECE5)
val MattePaperContainerHigh = Color(0xFFE4E0D6)
val MatteBlackInk = Color(0xFF141414)
val MatteCharcoal = Color(0xFF2B2B2B)
val MatteMutedText = Color(0xFF524F49)
val MatteLightOutline = Color(0xFFCFCAC0)
val MatteLightDivider = Color(0xFFE0DCD2)
val MatteLightError = Color(0xFF8B2626)

// Matte Dark ("Obsidiana Mate")
val MatteObsidian = Color(0xFF121212)
val MatteObsidianCard = Color(0xFF1C1C1C)
val MatteObsidianContainer = Color(0xFF171717)
val MatteObsidianContainerHigh = Color(0xFF232323)
val MatteIvory = Color(0xFFEAE7E0)
val MatteStone = Color(0xFFC4C0B7)
val MatteDarkMutedText = Color(0xFF9B978E)
val MatteDarkOutline = Color(0xFF2E2D2A)
val MatteDarkDivider = Color(0xFF242320)
val MatteDarkError = Color(0xFFD66868)

// Reader Theme: White ("Blanco")
val ReaderWhiteBg = Color(0xFFFFFFFF)
val ReaderWhiteCard = Color(0xFFF3F3F3)
val ReaderWhiteContainer = Color(0xFFF7F7F7)
val ReaderWhiteContainerHigh = Color(0xFFEBEBEB)
val ReaderWhiteInk = Color(0xFF121212)
val ReaderWhiteMuted = Color(0xFF5A5A5A)
val ReaderWhiteOutline = Color(0xFFD5D5D5)
val ReaderWhiteDivider = Color(0xFFE6E6E6)

// Reader Theme: Black ("Negro")
val ReaderBlackBg = Color(0xFF141414)
val ReaderBlackCard = Color(0xFF1E1E1E)
val ReaderBlackContainer = Color(0xFF1A1A1A)
val ReaderBlackContainerHigh = Color(0xFF262626)
val ReaderBlackInk = Color(0xFFEAE7E0)
val ReaderBlackMuted = Color(0xFFA09C94)
val ReaderBlackOutline = Color(0xFF33322F)
val ReaderBlackDivider = Color(0xFF272624)

// Reader Theme: AMOLED (Pure True Black #000000)
val ReaderAmoledBg = Color(0xFF000000)
val ReaderAmoledCard = Color(0xFF0D0D0D)
val ReaderAmoledContainer = Color(0xFF0A0A0A)
val ReaderAmoledContainerHigh = Color(0xFF161616)
val ReaderAmoledInk = Color(0xFFE6E4DF)
val ReaderAmoledMuted = Color(0xFF8F8D88)
val ReaderAmoledOutline = Color(0xFF262626)
val ReaderAmoledDivider = Color(0xFF1B1B1B)

// Matte editorial highlight tints
enum class HighlightTone(
    val id: String,
    val label: String,
    val lightTint: Color,
    val darkTint: Color,
    val swatch: Color
) {
    GRAPHITE(
        id = "graphite",
        label = "Grafito",
        lightTint = Color(0x33141414),
        darkTint = Color(0x44EAE7E0),
        swatch = Color(0xFF3A3A3A)
    ),
    SAND(
        id = "sand",
        label = "Arena",
        lightTint = Color(0x55C8A96A),
        darkTint = Color(0x44C8A96A),
        swatch = Color(0xFFB89758)
    ),
    SAGE(
        id = "sage",
        label = "Salvia",
        lightTint = Color(0x4D7B917E),
        darkTint = Color(0x447B917E),
        swatch = Color(0xFF6B806E)
    ),
    CLAY(
        id = "clay",
        label = "Arcilla",
        lightTint = Color(0x4AB37062),
        darkTint = Color(0x44B37062),
        swatch = Color(0xFFA05F52)
    ),
    SKY(
        id = "sky",
        label = "Cielo",
        lightTint = Color(0x4A5A87A8),
        darkTint = Color(0x446FA0C4),
        swatch = Color(0xFF5A87A8)
    ),
    LAVENDER(
        id = "lavender",
        label = "Lavanda",
        lightTint = Color(0x4A8771A6),
        darkTint = Color(0x449E88BF),
        swatch = Color(0xFF8771A6)
    );

    fun toResolved(): ResolvedHighlightTone = ResolvedHighlightTone(
        id = id,
        label = label,
        lightTint = lightTint,
        darkTint = darkTint,
        swatch = swatch,
        isCustom = false
    )

    companion object {
        const val CUSTOM_PREFIX = "custom:"

        fun fromId(id: String): HighlightTone =
            entries.firstOrNull { it.id == id } ?: SAND

        fun isCustomId(id: String): Boolean = id.startsWith(CUSTOM_PREFIX)

        fun customIdFor(color: Color): String {
            val r = (color.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            val g = (color.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            val b = (color.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
            return "$CUSTOM_PREFIX#${String.format(java.util.Locale.US, "%02X%02X%02X", r, g, b)}"
        }

        fun parseCustomColor(id: String): Color? {
            if (!id.startsWith(CUSTOM_PREFIX)) return null
            val hex = id.removePrefix(CUSTOM_PREFIX).trim()
            if (!Regex("^#[0-9A-Fa-f]{6}$").matches(hex)) return null
            return runCatching {
                Color(android.graphics.Color.parseColor(hex))
            }.getOrNull()
        }

        fun resolve(id: String): ResolvedHighlightTone {
            entries.firstOrNull { it.id == id }?.let { return it.toResolved() }
            val customColor = parseCustomColor(id)
            if (customColor != null) {
                val hex = id.removePrefix(CUSTOM_PREFIX).uppercase(java.util.Locale.US)
                return ResolvedHighlightTone(
                    id = "$CUSTOM_PREFIX$hex",
                    label = hex,
                    lightTint = customColor.copy(alpha = 0.36f),
                    darkTint = customColor.copy(alpha = 0.32f),
                    swatch = customColor,
                    isCustom = true
                )
            }
            return SAND.toResolved()
        }
    }
}

data class ResolvedHighlightTone(
    val id: String,
    val label: String,
    val lightTint: Color,
    val darkTint: Color,
    val swatch: Color,
    val isCustom: Boolean = false
)

