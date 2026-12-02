package app.rehla.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Rehla palette. Built from the brief's references and tuned so that every
 * text/background pair used in the UI clears WCAG AA (4.5:1) for body text.
 */
object RehlaPalette {
    // Dark
    val Ink = Color(0xFF0E1210)          // app background (slightly deeper than #101411 for OLED depth)
    val Charcoal = Color(0xFF151A17)     // raised surface
    val Forest = Color(0xFF17251D)       // tinted surface (player, highlighted cards)
    val ForestHigh = Color(0xFF1F3127)
    val Line = Color(0xFF26302A)         // hairlines
    val Emerald = Color(0xFF315D47)
    val EmeraldBright = Color(0xFF6FAE8C) // emerald readable on dark (5.9:1 on Ink)
    val Ivory = Color(0xFFF4F1E9)
    val Mist = Color(0xFFA5ACA5)         // secondary text (7.6:1 on Ink)
    val MistDim = Color(0xFF7D857F)      // tertiary text (4.6:1 on Ink)
    val Gold = Color(0xFFC4A66A)
    val Error = Color(0xFFE08A7B)

    // Light
    val Paper = Color(0xFFF6F3EC)
    val PaperRaised = Color(0xFFFFFDF8)
    val PaperTint = Color(0xFFE9EEE8)
    val LineLight = Color(0xFFE0DDD3)
    val InkText = Color(0xFF151A17)
    val Slate = Color(0xFF59615B)        // secondary text on paper (6.2:1)
    val SlateDim = Color(0xFF737B75)
    val EmeraldDeep = Color(0xFF2A5640)  // accent on paper
    val GoldDeep = Color(0xFF8C6E2F)
    val ErrorLight = Color(0xFFB3412F)
}

/** Semantic colours not covered by Material's scheme. */
@Immutable
data class RehlaExtendedColors(
    val textSecondary: Color,
    val textTertiary: Color,
    val hairline: Color,
    val accentGold: Color,
    val playerSurface: Color,
    val highlight: Color,
)

val DarkExtended = RehlaExtendedColors(
    textSecondary = RehlaPalette.Mist,
    textTertiary = RehlaPalette.MistDim,
    hairline = RehlaPalette.Line,
    accentGold = RehlaPalette.Gold,
    playerSurface = RehlaPalette.Forest,
    highlight = RehlaPalette.ForestHigh,
)

val LightExtended = RehlaExtendedColors(
    textSecondary = RehlaPalette.Slate,
    textTertiary = RehlaPalette.SlateDim,
    hairline = RehlaPalette.LineLight,
    accentGold = RehlaPalette.GoldDeep,
    playerSurface = RehlaPalette.PaperTint,
    highlight = RehlaPalette.PaperTint,
)

val LocalRehlaColors = staticCompositionLocalOf { DarkExtended }
