package app.rehla.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import app.rehla.data.prefs.ThemeMode

private val DarkScheme = darkColorScheme(
    primary = RehlaPalette.EmeraldBright,
    onPrimary = RehlaPalette.Ink,
    primaryContainer = RehlaPalette.Emerald,
    onPrimaryContainer = RehlaPalette.Ivory,
    secondary = RehlaPalette.Gold,
    onSecondary = RehlaPalette.Ink,
    tertiary = RehlaPalette.Gold,
    background = RehlaPalette.Ink,
    onBackground = RehlaPalette.Ivory,
    surface = RehlaPalette.Ink,
    onSurface = RehlaPalette.Ivory,
    surfaceVariant = RehlaPalette.Charcoal,
    onSurfaceVariant = RehlaPalette.Mist,
    surfaceContainerLowest = RehlaPalette.Ink,
    surfaceContainerLow = RehlaPalette.Charcoal,
    surfaceContainer = RehlaPalette.Charcoal,
    surfaceContainerHigh = RehlaPalette.Forest,
    surfaceContainerHighest = RehlaPalette.ForestHigh,
    outline = RehlaPalette.MistDim,
    outlineVariant = RehlaPalette.Line,
    error = RehlaPalette.Error,
    onError = RehlaPalette.Ink,
    inverseSurface = RehlaPalette.Ivory,
    inverseOnSurface = RehlaPalette.Ink,
)

private val LightScheme = lightColorScheme(
    primary = RehlaPalette.EmeraldDeep,
    onPrimary = RehlaPalette.PaperRaised,
    primaryContainer = RehlaPalette.PaperTint,
    onPrimaryContainer = RehlaPalette.EmeraldDeep,
    secondary = RehlaPalette.GoldDeep,
    onSecondary = RehlaPalette.PaperRaised,
    tertiary = RehlaPalette.GoldDeep,
    background = RehlaPalette.Paper,
    onBackground = RehlaPalette.InkText,
    surface = RehlaPalette.Paper,
    onSurface = RehlaPalette.InkText,
    surfaceVariant = RehlaPalette.PaperRaised,
    onSurfaceVariant = RehlaPalette.Slate,
    surfaceContainerLowest = RehlaPalette.PaperRaised,
    surfaceContainerLow = RehlaPalette.PaperRaised,
    surfaceContainer = RehlaPalette.PaperRaised,
    surfaceContainerHigh = RehlaPalette.PaperTint,
    surfaceContainerHighest = RehlaPalette.PaperTint,
    outline = RehlaPalette.SlateDim,
    outlineVariant = RehlaPalette.LineLight,
    error = RehlaPalette.ErrorLight,
    onError = RehlaPalette.PaperRaised,
    inverseSurface = RehlaPalette.InkText,
    inverseOnSurface = RehlaPalette.Paper,
)

/** Restrained corner radii: soft, never pill-shaped by default. */
val RehlaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RehlaTheme(
    themeMode: ThemeMode = ThemeMode.System,
    arabicUi: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }
    CompositionLocalProvider(LocalRehlaColors provides if (dark) DarkExtended else LightExtended) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = rehlaTypography(arabicUi),
            shapes = RehlaShapes,
            content = content,
        )
    }
}

object Rehla {
    val colors: RehlaExtendedColors
        @Composable get() = LocalRehlaColors.current
}
