package app.rehla.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rehla.R

private const val AR_ASPECT = 506f / 324f      // logo_ar.png
private const val LATIN_ASPECT = 408f / 129f   // logo_latin.png

/** The رحلة wordmark, tinted to the theme. */
@Composable
fun LogoArabic(height: Dp, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Image(
        painterResource(R.drawable.logo_ar), contentDescription = stringResource(R.string.app_name),
        colorFilter = ColorFilter.tint(color), contentScale = ContentScale.Fit,
        modifier = modifier.height(height).width(height * AR_ASPECT),
    )
}

@Composable
fun LogoLatin(height: Dp, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Image(
        painterResource(R.drawable.logo_latin), contentDescription = "Rehla",
        colorFilter = ColorFilter.tint(color), contentScale = ContentScale.Fit,
        modifier = modifier.height(height).width(height * LATIN_ASPECT),
    )
}

/** Arabic wordmark | pink divider | Latin wordmark, as in the brand lockup. */
@Composable
fun BrandLockup(height: Dp, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LogoArabic(height)
        Spacer(Modifier.width(height * 0.28f))
        Box(Modifier.width((height.value * 0.045f).coerceAtLeast(1.5f).dp).height(height * 1.05f)
            .background(Rehla.colors.brandPink, RoundedCornerShape(50)))
        Spacer(Modifier.width(height * 0.28f))
        LogoLatin(height * 0.48f)
    }
}

/**
 * The app-icon composition: wordmark over a short pink bar. With [animate], the
 * wordmark settles in and the bar draws outward from the centre.
 */
@Composable
fun BrandMark(height: Dp, modifier: Modifier = Modifier, animate: Boolean = false) {
    val calm = reducedMotion()
    val appear = remember { Animatable(if (animate && !calm) 0f else 1f) }
    val bar = remember { Animatable(if (animate && !calm) 0f else 1f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        bar.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        LogoArabic(height, Modifier.graphicsLayer {
            alpha = appear.value; val s = 0.94f + 0.06f * appear.value; scaleX = s; scaleY = s
            translationY = (1f - appear.value) * 12.dp.toPx()
        })
        Spacer(Modifier.height(height * 0.12f))
        Box(Modifier.height((height.value * 0.08f).dp).width(height * 0.62f).graphicsLayer { scaleX = bar.value }
            .background(Rehla.colors.brandPink, RoundedCornerShape(50)))
    }
}
