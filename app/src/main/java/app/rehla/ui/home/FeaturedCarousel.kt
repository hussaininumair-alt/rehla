package app.rehla.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.FavoriteButton
import app.rehla.core.designsystem.Radius
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.core.designsystem.Size
import app.rehla.core.designsystem.Space
import app.rehla.core.designsystem.pressable
import app.rehla.data.model.Reciter
import app.rehla.ui.common.ReciterAvatar
import kotlin.math.absoluteValue

/** One card in the featured carousel. Each kind has its own composition. */
@Immutable
sealed interface Featured {
    val title: String
    val subtitle: String
    val meta: String
    data class SurahOfDay(val surahId: Int, val nameArabic: String, override val title: String, override val subtitle: String, override val meta: String,
                          val favourite: Boolean) : Featured
    data class ReciterSpot(val reciter: Reciter, override val title: String, override val subtitle: String, override val meta: String,
                           val favourite: Boolean) : Featured
    data class Imams(val reciters: List<Reciter>, override val title: String, override val subtitle: String, override val meta: String) : Featured
    data class ReadAlong(val verse: String, override val title: String, override val subtitle: String, override val meta: String) : Featured
    data class JuzAmma(override val title: String, override val subtitle: String, override val meta: String) : Featured
}

// Cards are always dark plum with blush text, in both themes: they are artwork, not chrome.
private val CardInk = RehlaPalette.Blush
private val CardMuted = Color(0xFFD9BCCB)

@Composable
fun FeaturedCarousel(
    items: List<Featured>,
    onOpen: (Featured) -> Unit,
    onPlay: (Featured) -> Unit,
    onFavourite: (Featured) -> Unit,
    favouriteLabel: Pair<String, String>,
) {
    if (items.isEmpty()) return
    val pager = rememberPagerState { items.size }
    Column {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = Space.gutter),
            pageSpacing = Space.s,
            modifier = Modifier.fillMaxWidth().height(Size.featuredHeight),
        ) { page ->
            val item = items[page]
            // Neighbouring cards sit slightly smaller and dimmer, so the focused one leads.
            val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { val s = lerp(1f, 0.94f, offset); scaleY = s; alpha = lerp(1f, 0.7f, offset) }
                    .clip(Radius.l)
                    .pressable { onOpen(item) },
            ) {
                when (item) {
                    is Featured.SurahOfDay -> SurahOfDayArt(item)
                    is Featured.ReciterSpot -> ReciterArt(item)
                    is Featured.Imams -> ImamsArt(item)
                    is Featured.ReadAlong -> ReadAlongArt(item)
                    is Featured.JuzAmma -> JuzAmmaArt()
                }
                CardText(item, Modifier.align(Alignment.BottomStart))
                Row(Modifier.align(Alignment.BottomEnd).padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                    val fav = when (item) { is Featured.SurahOfDay -> item.favourite; is Featured.ReciterSpot -> item.favourite; else -> null }
                    if (fav != null) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides CardInk,
                        ) {
                            androidx.compose.material3.MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(onSurface = CardInk, primary = RehlaPalette.Pink)) {
                                FavoriteButton(fav, { onFavourite(item) }, if (fav) favouriteLabel.second else favouriteLabel.first)
                            }
                        }
                    }
                    Spacer(Modifier.width(Space.xxs))
                    androidx.compose.material3.Surface(onClick = { onPlay(item) }, shape = androidx.compose.foundation.shape.CircleShape,
                        color = CardInk, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(Icons.Rounded.PlayArrow, null,
                                tint = RehlaPalette.Plum, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
        // Page indicator
        Row(Modifier.fillMaxWidth().padding(top = Space.s), horizontalArrangement = Arrangement.Center) {
            repeat(items.size) { i ->
                val selected = i == pager.currentPage
                Box(Modifier.padding(horizontal = 3.dp).height(5.dp).width(if (selected) 18.dp else 5.dp).clip(Radius.pill)
                    .background(if (selected) Rehla.colors.accent else Rehla.colors.border))
            }
        }
    }
}

@Composable
private fun CardText(item: Featured, modifier: Modifier) {
    Column(modifier.padding(start = Space.l, end = 120.dp, bottom = Space.l)) {
        Text(item.meta.uppercase(), style = MaterialTheme.typography.labelSmall, color = RehlaPalette.Pink, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(item.title, style = MaterialTheme.typography.headlineSmall, color = CardInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = CardMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun plumField(a: Long, b: Long) = Brush.linearGradient(listOf(Color(a), Color(b)), start = Offset.Zero, end = Offset.Infinite)

/** Calligraphic Surah name, large and cropped by the card edge, over concentric arcs. */
@Composable
private fun BoxScope.SurahOfDayArt(item: Featured.SurahOfDay) {
    Box(Modifier.fillMaxSize().background(plumField(0xFF4A1D3F, 0xFF2A0F24)))
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(size.width * 0.82f, size.height * 0.32f)
        for (i in 1..5) drawCircle(RehlaPalette.Pink.copy(alpha = 0.10f + 0.02f * i), radius = size.height * 0.16f * i, center = c, style = Stroke(1.dp.toPx()))
    }
    Text(item.nameArabic, fontFamily = AmiriQuran, fontSize = 64.sp, lineHeight = 110.sp, color = CardInk.copy(alpha = 0.92f),
        maxLines = 1, modifier = Modifier.align(Alignment.TopEnd).padding(top = Space.xxs, end = Space.l))
}

/** A large monogram bleeding off the left edge, with the reciter's name at the bottom. */
@Composable
private fun BoxScope.ReciterArt(item: Featured.ReciterSpot) {
    Box(Modifier.fillMaxSize().background(plumField(0xFF331529, 0xFF5C2A4C)))
    Box(Modifier.align(Alignment.TopEnd).offset(x = 36.dp, y = (-36).dp)) {
        ReciterAvatar(item.reciter, 190.dp)
    }
}

/** Overlapping monograms of the imams, like a row of faces. */
@Composable
private fun BoxScope.ImamsArt(item: Featured.Imams) {
    Box(Modifier.fillMaxSize().background(plumField(0xFF2A0F24, 0xFF4A1D3F)))
    Row(Modifier.align(Alignment.TopEnd).padding(top = Space.l, end = Space.l), horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
        item.reciters.take(4).forEach { r -> ReciterAvatar(r, 64.dp) }
    }
}

/** A verse framed like a page, with a highlight bar standing for read-along. */
@Composable
private fun BoxScope.ReadAlongArt(item: Featured.ReadAlong) {
    Box(Modifier.fillMaxSize().background(plumField(0xFF3A1632, 0xFF1F0B1A)))
    Column(Modifier.align(Alignment.TopEnd).padding(top = Space.l, end = Space.l).width(190.dp), horizontalAlignment = Alignment.End) {
        Box(Modifier.fillMaxWidth().clip(Radius.xs).background(RehlaPalette.Pink.copy(alpha = 0.18f)).padding(horizontal = Space.xs)) {
            Text(item.verse, fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 36.sp, color = CardInk, maxLines = 1,
                modifier = Modifier.align(Alignment.CenterEnd))
        }
        Spacer(Modifier.height(6.dp))
        repeat(2) { Box(Modifier.padding(top = 8.dp).height(6.dp).fillMaxWidth(if (it == 0) 0.9f else 0.6f).clip(Radius.pill).background(CardMuted.copy(alpha = 0.25f))) }
    }
}

/** A field of hairline stars, one for each short Surah. */
@Composable
private fun BoxScope.JuzAmmaArt() {
    Box(Modifier.fillMaxSize().background(plumField(0xFF43203B, 0xFF241021)))
    Canvas(Modifier.fillMaxHeight().width(200.dp).align(Alignment.TopEnd)) {
        val cols = 6; val rows = 5; val cell = size.width / cols
        for (r in 0 until rows) for (c in 0 until cols) {
            val idx = r * cols + c
            if (idx >= 37) continue // An-Naba' to An-Nas
            val center = Offset(cell * (c + 0.5f), cell * (r + 0.6f))
            val s = cell * 0.42f
            val stroke = Stroke(0.8.dp.toPx())
            val col = RehlaPalette.Pink.copy(alpha = 0.18f + 0.6f * (idx / 37f) * (idx % 7 == 0).let { if (it) 1f else 0.4f })
            drawRect(col, Offset(center.x - s / 2, center.y - s / 2), GSize(s, s), style = stroke)
            rotate(45f, center) { drawRect(col, Offset(center.x - s / 2, center.y - s / 2), GSize(s, s), style = stroke) }
        }
    }
}
