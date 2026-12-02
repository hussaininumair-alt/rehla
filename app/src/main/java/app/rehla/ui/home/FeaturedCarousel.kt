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
import app.rehla.core.artwork.SurahArt
import app.rehla.core.artwork.CollectionArt
import app.rehla.core.artwork.CollectionMotif
import app.rehla.core.artwork.ReadAlongArt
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
    data class SurahOfDay(val surahId: Int, val nameArabic: String, val makki: Boolean, override val title: String, override val subtitle: String, override val meta: String,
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
            modifier = Modifier.fillMaxWidth().height(168.dp),
        ) { page ->
            val item = items[page]
            // Neighbouring cards sit slightly smaller and dimmer, so the focused one leads.
            val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { val s = lerp(1f, 0.94f, offset); scaleY = s; alpha = lerp(1f, 0.7f, offset) }
                    .clip(Radius.m)
                    .pressable { onOpen(item) },
            ) {
                when (item) {
                    is Featured.SurahOfDay -> SurahArt(item.surahId, item.makki, Modifier.fillMaxSize()) {
                        Text(item.nameArabic, fontFamily = AmiriQuran, fontSize = 46.sp, lineHeight = 80.sp, color = CardInk, maxLines = 1,
                            modifier = Modifier.align(Alignment.TopEnd).padding(end = Space.l, top = Space.xxs))
                    }
                    is Featured.ReciterSpot -> Box(Modifier.fillMaxSize()) {
                        CollectionArt(CollectionMotif.Mihrab, item.reciter.id.hashCode(), Modifier.fillMaxSize())
                        ReciterAvatar(item.reciter, 104.dp, Modifier.align(Alignment.CenterEnd).padding(end = Space.l, bottom = Space.m))
                    }
                    is Featured.Imams -> Box(Modifier.fillMaxSize()) {
                        CollectionArt(CollectionMotif.Arcade, 1, Modifier.fillMaxSize())
                        Row(Modifier.align(Alignment.TopEnd).padding(top = Space.m, end = Space.m), horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                            item.reciters.take(4).forEach { r -> ReciterAvatar(r, 44.dp) }
                        }
                    }
                    is Featured.ReadAlong -> ReadAlongArt(4, Modifier.fillMaxSize())
                    is Featured.JuzAmma -> CollectionArt(CollectionMotif.Stars, 7, Modifier.fillMaxSize())
                }
                // Scrim keeps text legible over any artwork.
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                    0f to RehlaPalette.Plum.copy(alpha = 0.78f), 0.55f to RehlaPalette.Plum.copy(alpha = 0.15f), 1f to Color.Transparent)))
                CardText(item, Modifier.align(Alignment.BottomStart))
                Row(Modifier.align(Alignment.BottomEnd).padding(Space.s), verticalAlignment = Alignment.CenterVertically) {
                    val fav = when (item) { is Featured.SurahOfDay -> item.favourite; is Featured.ReciterSpot -> item.favourite; else -> null }
                    if (fav != null) {
                        androidx.compose.material3.MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(onSurface = CardInk, primary = RehlaPalette.Pink)) {
                            FavoriteButton(fav, { onFavourite(item) }, if (fav) favouriteLabel.second else favouriteLabel.first, size = 20.dp)
                        }
                    }
                    androidx.compose.material3.Surface(onClick = { onPlay(item) }, shape = androidx.compose.foundation.shape.CircleShape,
                        color = CardInk, modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(Icons.Rounded.PlayArrow, null, tint = RehlaPalette.Plum, modifier = Modifier.size(22.dp))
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
    Column(modifier.padding(start = Space.m, end = 104.dp, bottom = Space.m).width(220.dp)) {
        Text(item.meta.uppercase(), style = MaterialTheme.typography.labelSmall, color = RehlaPalette.Pink, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(item.title, style = MaterialTheme.typography.titleLarge, color = CardInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = CardMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

