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
    primary = RehlaPalette.Pink,
    onPrimary = RehlaPalette.Plum,
    primaryContainer = RehlaPalette.Plum,
    onPrimaryContainer = RehlaPalette.Blush,
    secondary = RehlaPalette.Pink,
    onSecondary = RehlaPalette.Plum,
    tertiary = RehlaPalette.Pink,
    background = RehlaPalette.Night,
    onBackground = RehlaPalette.Blush,
    surface = RehlaPalette.Night,
    onSurface = RehlaPalette.Blush,
    surfaceVariant = RehlaPalette.NightRaised,
    onSurfaceVariant = RehlaPalette.Mauve,
    surfaceContainerLowest = RehlaPalette.Night,
    surfaceContainerLow = RehlaPalette.NightRaised,
    surfaceContainer = RehlaPalette.NightRaised,
    surfaceContainerHigh = RehlaPalette.PlumDeep,
    surfaceContainerHighest = RehlaPalette.Plum,
    outline = RehlaPalette.MauveDim,
    outlineVariant = RehlaPalette.LineDark,
    error = RehlaPalette.ErrorDark,
    onError = RehlaPalette.Night,
    inverseSurface = RehlaPalette.Blush,
    inverseOnSurface = RehlaPalette.Plum,
)

private val LightScheme = lightColorScheme(
    primary = RehlaPalette.Plum,
    onPrimary = RehlaPalette.Blush,
    primaryContainer = RehlaPalette.PaperBlushHigh,
    onPrimaryContainer = RehlaPalette.Plum,
    secondary = RehlaPalette.PinkDeep,
    onSecondary = RehlaPalette.Paper,
    tertiary = RehlaPalette.PinkDeep,
    background = RehlaPalette.Paper,
    onBackground = RehlaPalette.Plum,
    surface = RehlaPalette.Paper,
    onSurface = RehlaPalette.Plum,
    surfaceVariant = RehlaPalette.PaperBlush,
    onSurfaceVariant = RehlaPalette.PlumMuted,
    surfaceContainerLowest = RehlaPalette.Paper,
    surfaceContainerLow = RehlaPalette.PaperBlush,
    surfaceContainer = RehlaPalette.PaperBlush,
    surfaceContainerHigh = RehlaPalette.PaperBlushHigh,
    surfaceContainerHighest = RehlaPalette.PaperBlushHighest,
    outline = RehlaPalette.PlumDim,
    outlineVariant = RehlaPalette.LineLight,
    error = RehlaPalette.ErrorLight,
    onError = RehlaPalette.Paper,
    inverseSurface = RehlaPalette.Plum,
    inverseOnSurface = RehlaPalette.Blush,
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
