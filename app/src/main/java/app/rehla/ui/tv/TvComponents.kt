package app.rehla.ui.tv

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.core.artwork.SurahArt
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.data.model.Reciter
import app.rehla.data.model.Revelation
import app.rehla.data.model.Track
import app.rehla.ui.LocalApp
import app.rehla.ui.common.ReciterAvatar
import app.rehla.ui.common.isArabicUi

/** True on Android TV / Google TV (and Fire TV, which reports the same feature). */
fun isTelevision(context: Context): Boolean =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        context.packageManager.hasSystemFeature("android.software.leanback_only")

/** Safe area from the TV screen edges (overscan). */
val TvH = 48.dp
val TvV = 28.dp

/**
 * Focus treatment for everything a remote can land on: a gentle lift and a pink ring,
 * so the focused item is obvious from across the room.
 */
@Composable
fun Modifier.tvFocus(
    shape: Shape,
    onClick: () -> Unit,
    scale: Float = 1.06f,
    onFocused: (() -> Unit)? = null,
): Modifier {
    var focused by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (focused) scale else 1f, label = "tvFocus")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .then(if (focused) Modifier.border(3.dp, RehlaPalette.Pink, shape) else Modifier)
        .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused?.invoke() }
        .clip(shape)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

/** Pill button. The primary one is blush on plum, like the phone app's main actions. */
@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> RehlaPalette.Blush
        primary -> RehlaPalette.Pink
        else -> Rehla.colors.elevated
    }
    val fg = if (focused || primary) Color(0xFF2A0F24) else MaterialTheme.colorScheme.onSurface
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .tvFocus(CircleShape, onClick, scale = 1.08f)
            .background(bg, CircleShape)
            .padding(horizontal = 22.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** Round icon-only control for the player. */
@Composable
fun TvIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 52.dp, active: Boolean = false, primary: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> RehlaPalette.Blush
        primary -> RehlaPalette.Pink
        else -> Color.White.copy(alpha = 0.08f)
    }
    val fg = when {
        focused || primary -> Color(0xFF2A0F24)
        active -> RehlaPalette.Pink
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier.size(size)
            .onFocusChanged { focused = it.isFocused }
            .tvFocus(CircleShape, onClick, scale = 1.1f)
            .background(bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = fg, modifier = Modifier.size(size * 0.46f)) }
}

/** Section title above a row, in the phone app's type. */
@Composable
fun TvSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(start = TvH, top = 22.dp, bottom = 12.dp))
}

/** A titled horizontal row of cards. */
fun <T> LazyListScope.tvRow(title: String, items: List<T>, key: (T) -> Any, card: @Composable (T) -> Unit) {
    if (items.isEmpty()) return
    item(key = "title-$title") { TvSectionTitle(title) }
    item(key = "row-$title") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = TvH, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) { items(items, key = key) { card(it) } }
    }
}

/** Square Surah artwork card with its name underneath. */
@Composable
fun TvSurahCard(surahId: Int, onClick: () -> Unit, width: Dp = 150.dp, subtitle: String? = null) {
    val app = LocalApp.current
    val s = app.surahs.get(surahId) ?: return
    val arabic = isArabicUi()
    Column(Modifier.width(width)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).tvFocus(RoundedCornerShape(14.dp), onClick)) {
            SurahArt(s.id, s.revelation == Revelation.Makkah, Modifier.matchParentSize(), s.nameArabic, nameSize = (width.value / 6.5f).toInt())
            Text(s.id.toString(), style = MaterialTheme.typography.labelMedium, color = RehlaPalette.Pink,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(if (arabic) s.nameArabic else s.nameSimple, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle ?: s.nameTranslated, style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A recitation (Surah by a reciter): artwork with the Surah, the reciter underneath. */
@Composable
fun TvTrackCard(t: Track, onClick: () -> Unit, width: Dp = 150.dp) {
    val app = LocalApp.current
    val rec = app.catalog.value?.recordings?.get(t.recordingId)
    val reciter = rec?.let { app.catalog.value?.byId?.get(it.reciterId) }
    TvSurahCard(t.surahId, onClick, width, subtitle = reciter?.name(isArabicUi()) ?: "")
}

/** Round reciter monogram with the name below. */
@Composable
fun TvReciterCard(r: Reciter, onClick: () -> Unit, size: Dp = 120.dp) {
    Column(Modifier.width(size + 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ReciterAvatar(r, size, Modifier.tvFocus(CircleShape, onClick, scale = 1.08f))
        Spacer(Modifier.height(10.dp))
        Text(r.name(isArabicUi()), style = MaterialTheme.typography.titleSmall, maxLines = 2, textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis)
    }
}

/** Selectable chip (recording, filter). */
@Composable
fun TvChip(text: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg = when { focused -> RehlaPalette.Blush; selected -> RehlaPalette.Plum; else -> Rehla.colors.card }
    val fg = when { focused -> Color(0xFF2A0F24); selected -> RehlaPalette.Blush; else -> Rehla.colors.textSecondary }
    Text(text, color = fg, style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.onFocusChanged { focused = it.isFocused }.tvFocus(CircleShape, onClick)
            .background(bg, CircleShape).padding(horizontal = 16.dp, vertical = 8.dp))
}
