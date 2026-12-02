package app.rehla.core.designsystem

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** True when the user has turned animations off in system settings. */
@Composable
fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** Click that gently presses the element in, like a physical card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(interactionSource = interaction, indication = ripple(), onClick = onClick, onLongClick = onLongClick)
}

/** Heart that pops when favourited, with matching haptics. */
@Composable
fun FavoriteButton(favorite: Boolean, onToggle: () -> Unit, contentDescription: String, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val haptic = LocalHapticFeedback.current
    var pop by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pop) 1.28f else 1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMediumLow),
        finishedListener = { pop = false }, label = "heart")
    val tint by androidx.compose.animation.animateColorAsState(
        if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, tween(200), label = "heart-tint")
    IconButton(onClick = {
        haptic.performHapticFeedback(if (favorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        if (!favorite) pop = true
        onToggle()
    }, modifier = modifier) {
        Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription, tint = tint,
            modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale })
    }
}

/** Play/pause glyph that morphs between states instead of snapping. */
@Composable
fun PlayPauseIcon(playing: Boolean, contentDescription: String?, tint: Color, size: Dp) {
    AnimatedContent(
        playing,
        transitionSpec = { (scaleIn(tween(180), initialScale = 0.6f) + fadeIn(tween(180))) togetherWith (scaleOut(tween(120), targetScale = 0.6f) + fadeOut(tween(120))) },
        label = "playpause",
    ) { p ->
        Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription, tint = tint, modifier = Modifier.size(size))
    }
}

@Composable
fun rememberHaptics(): (HapticFeedbackType) -> Unit {
    val h = LocalHapticFeedback.current
    return remember(h) { { t: HapticFeedbackType -> h.performHapticFeedback(t) } }
}

@Composable
fun LaunchedHaptic(key: Any?, type: HapticFeedbackType) {
    val h = LocalHapticFeedback.current
    LaunchedEffect(key) { if (key != null) h.performHapticFeedback(type) }
}
