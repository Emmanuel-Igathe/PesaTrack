package com.example.pesatrack.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily

enum class AppFontChoice(
    val code: String,
    val displayName: String,
    val description: String,
    val fontFamily: FontFamily
) {
    DEFAULT("DEFAULT", "Default", "Standard Android system font", FontFamily.Default),
    SANS_SERIF("SANS_SERIF", "Modern Sans", "Clean geometric sans-serif", FontFamily.SansSerif),
    SERIF("SERIF", "Classic Serif", "Editorial book-style serif", FontFamily.Serif),
    MONOSPACE("MONOSPACE", "Crisp Mono", "Aligned numbers & ledger feel", FontFamily.Monospace),
    CURSIVE("CURSIVE", "Script / Cursive", "Flowing expressive handwriting", FontFamily.Cursive);

    companion object {
        fun fromCode(code: String): AppFontChoice =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DEFAULT
    }
}

fun buildAppTypography(fontChoice: AppFontChoice): Typography {
    val base = Typography()
    val family = fontChoice.fontFamily
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}

val Typography = buildAppTypography(AppFontChoice.DEFAULT)
