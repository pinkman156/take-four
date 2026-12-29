package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

enum class TakeFourEdition(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val paper: Color,
    val ink: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val mutedInk: Color,
    val hairline: Color,
    val surfaceAlt: Color,
    val stageBg: Color,
    val stageInk: Color,
    val stageAccent: Color,
    val stageOnAccent: Color,
    val stageHairline: Color,
    val stageMutedInk: Color,
) {
    BOOTLEG(
        displayName = "Bootleg",
        subtitle = "Electric blue on warm stock",
        isDark = false,
        paper = Color(0xFFFFF9EF),
        ink = Color(0xFF101010),
        accent = Color(0xFF1900E8),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFF1900E8),
        mutedInk = Color(0xFF55524C),
        hairline = Color(0xFFD5CFC4),
        surfaceAlt = Color(0xFFF3ECE0),
        stageBg = Color(0xFF000000),
        stageInk = Color(0xFFFAF9F4),
        stageAccent = Color(0xFF1900E8),
        stageOnAccent = Color(0xFFFFFFFF),
        stageHairline = Color(0xFF2E2E2B),
        stageMutedInk = Color(0xFFA8A69E),
    ),
    REISSUE(
        displayName = "Reissue",
        subtitle = "Vermilion ink on aged cream",
        isDark = false,
        paper = Color(0xFFFFF2D6),
        ink = Color(0xFF17110D),
        accent = Color(0xFFEF3714),
        onAccent = Color(0xFF17110D), // 4.66:1 contrast on #EF3714 for small text
        accentText = Color(0xFFC42407), // 5.51:1 contrast on #FFF2D6 paper
        mutedInk = Color(0xFF5C4D41),
        hairline = Color(0xFFD9CBB0),
        surfaceAlt = Color(0xFFF4E4C3),
        stageBg = Color(0xFF000000),
        stageInk = Color(0xFFFAF9F4),
        stageAccent = Color(0xFFEF3714),
        stageOnAccent = Color(0xFF17110D),
        stageHairline = Color(0xFF332924),
        stageMutedInk = Color(0xFFB5A89F),
    ),
    XEROX(
        displayName = "Xerox",
        subtitle = "Pure black toner on bond",
        isDark = false,
        paper = Color(0xFFFFFFFF),
        ink = Color(0xFF000000),
        accent = Color(0xFF000000),
        onAccent = Color(0xFFFFFFFF),
        accentText = Color(0xFF000000),
        mutedInk = Color(0xFF4A4A4A),
        hairline = Color(0xFFC8C8C8),
        surfaceAlt = Color(0xFFF0F0F0),
        stageBg = Color(0xFF000000),
        stageInk = Color(0xFFFFFFFF),
        stageAccent = Color(0xFFFFFFFF),
        stageOnAccent = Color(0xFF000000),
        stageHairline = Color(0xFF3A3A3A),
        stageMutedInk = Color(0xFFB8B8B8),
    ),
    ENCORE(
        displayName = "Encore",
        subtitle = "Acid lime on stage black",
        isDark = true,
        paper = Color(0xFF000000),
        ink = Color(0xFFFAF9F4),
        accent = Color(0xFFBBFF23),
        onAccent = Color(0xFF000000),
        accentText = Color(0xFFBBFF23),
        mutedInk = Color(0xFFA6A59D),
        hairline = Color(0xFF2C2C2A),
        surfaceAlt = Color(0xFF141412),
        stageBg = Color(0xFF000000),
        stageInk = Color(0xFFFAF9F4),
        stageAccent = Color(0xFFBBFF23),
        stageOnAccent = Color(0xFF000000),
        stageHairline = Color(0xFF2C2C2A),
        stageMutedInk = Color(0xFFA6A59D),
    ),
    AFTER_HOURS(
        displayName = "After Hours",
        subtitle = "Soft lilac on blackout",
        isDark = true,
        paper = Color(0xFF000000),
        ink = Color(0xFFFAF9F4),
        accent = Color(0xFFCEB2FF),
        onAccent = Color(0xFF000000),
        accentText = Color(0xFFCEB2FF),
        mutedInk = Color(0xFFA6A4AD),
        hairline = Color(0xFF2C2A31),
        surfaceAlt = Color(0xFF141318),
        stageBg = Color(0xFF000000),
        stageInk = Color(0xFFFAF9F4),
        stageAccent = Color(0xFFCEB2FF),
        stageOnAccent = Color(0xFF000000),
        stageHairline = Color(0xFF2C2A31),
        stageMutedInk = Color(0xFFA6A4AD),
    );

    companion object {
        val lightEditions: List<TakeFourEdition> = listOf(BOOTLEG, REISSUE, XEROX)
        val darkEditions: List<TakeFourEdition> = listOf(ENCORE, AFTER_HOURS)

        fun fromNameOrDefault(name: String?): TakeFourEdition =
            entries.firstOrNull { it.name == name } ?: BOOTLEG
    }
}

/** WCAG 2.1 relative luminance and contrast helpers (also unit tested). */
fun Color.relativeLuminance(): Double {
    fun channel(c: Float): Double {
        val d = c.toDouble()
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue)
}

fun contrastRatio(foreground: Color, background: Color): Double {
    val l1 = foreground.relativeLuminance()
    val l2 = background.relativeLuminance()
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}
