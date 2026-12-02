package app.rehla.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Rehla brand palette: plum, blush and pink from the logo, extended into
 * neutrals for dark and light themes. Text pairs meet WCAG AA (4.5:1).
 */
object RehlaPalette {
    // Brand
    val Plum = Color(0xFF4A1D3F)
    val Blush = Color(0xFFFCE7EE)
    val Pink = Color(0xFFF48FB1)

    // Dark theme
    val Night = Color(0xFF170A14)        // background: plum-black, restful for long reading
    val NightRaised = Color(0xFF221020)  // cards
    val PlumDeep = Color(0xFF331529)     // player and highlighted surfaces
    val LineDark = Color(0xFF3A2235)     // hairlines
    val Mauve = Color(0xFFCDB3C2)        // secondary text (10:1 on Night)
    val MauveDim = Color(0xFF9C8293)     // tertiary text (5.3:1 on Night)
    val ErrorDark = Color(0xFFFF8A80)

    // Light theme
    val Paper = Color(0xFFFFFFFF)
    val PaperBlush = Color(0xFFFBF3F6)   // cards
    val PaperBlushHigh = Color(0xFFF5E4EC)
    val PaperBlushHighest = Color(0xFFEFD8E3)
    val LineLight = Color(0xFFEEDDE5)
    val PlumMuted = Color(0xFF6F4F65)    // secondary text (7.6:1 on white)
    val PlumDim = Color(0xFF826576)      // tertiary text (5.2:1 on white)
    val PinkDeep = Color(0xFFB23C6E)     // pink for text on white (5.4:1)
    val ErrorLight = Color(0xFFB3261E)
}

/** Semantic colours not covered by Material's scheme. */
@Immutable
data class RehlaExtendedColors(
    val textSecondary: Color,
    val textTertiary: Color,
    val hairline: Color,
    /** Brand accent for small labels, rings and highlights. */
    val accent: Color,
    /** Brand pink for decorative marks (bars, dividers) where it is never body text. */
    val brandPink: Color,
    val playerSurface: Color,
    val highlight: Color,
)

val DarkExtended = RehlaExtendedColors(
    textSecondary = RehlaPalette.Mauve,
    textTertiary = RehlaPalette.MauveDim,
    hairline = RehlaPalette.LineDark,
    accent = RehlaPalette.Pink,
    brandPink = RehlaPalette.Pink,
    playerSurface = RehlaPalette.PlumDeep,
    highlight = RehlaPalette.Plum,
)

val LightExtended = RehlaExtendedColors(
    textSecondary = RehlaPalette.PlumMuted,
    textTertiary = RehlaPalette.PlumDim,
    hairline = RehlaPalette.LineLight,
    accent = RehlaPalette.PinkDeep,
    brandPink = RehlaPalette.Pink,
    playerSurface = RehlaPalette.PaperBlushHigh,
    highlight = RehlaPalette.PaperBlushHigh,
)

val LocalRehlaColors = staticCompositionLocalOf { DarkExtended }
