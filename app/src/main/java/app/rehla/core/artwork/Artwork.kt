package app.rehla.core.artwork

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.core.designsystem.AmiriQuran
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rehla's artwork system. Every piece is drawn, not photographed: geometry from Islamic
 * pattern-making (eight-point stars, arcades of pointed arches, mihrab frames) in the brand's
 * plum duotones with a fine grain, so artwork feels printed rather than flat.
 *
 * Arabic appears only as Surah names and reciter initials, never as Quranic verses.
 */
@Immutable
data class Duotone(val deep: Color, val mid: Color, val line: Color, val ink: Color)

object ArtPalette {
    private val Blush = Color(0xFFFCE7EE)
    private val Pink = Color(0xFFF48FB1)
    val tones = listOf(
        Duotone(Color(0xFF2A0F24), Color(0xFF4A1D3F), Pink, Blush),
        Duotone(Color(0xFF1F0B1A), Color(0xFF5C2A4C), Color(0xFFE7A6C2), Blush),
        Duotone(Color(0xFF331529), Color(0xFF6A2F55), Color(0xFFF7B9CF), Blush),
        Duotone(Color(0xFF241021), Color(0xFF3E1A36), Color(0xFFD98AAE), Blush),
        Duotone(Color(0xFF2E1426), Color(0xFF7A3A63), Color(0xFFFBC8DA), Blush),
    )
    fun of(seed: Int) = tones[((seed % tones.size) + tones.size) % tones.size]
}

// ---------- Geometry ----------

/** Eight-point star (khatam) as two overlapping squares. */
private fun DrawScope.khatam(c: Offset, r: Float, color: Color, width: Float) {
    val s = r * 1.414f
    val tl = Offset(c.x - s / 2, c.y - s / 2)
    drawRect(color, tl, Size(s, s), style = Stroke(width))
    rotate(45f, c) { drawRect(color, tl, Size(s, s), style = Stroke(width)) }
}

/** A pointed (Islamic) arch: straight jambs, two curves meeting at an apex. */
fun pointedArch(left: Float, right: Float, base: Float, spring: Float, apex: Float): Path = Path().apply {
    val mid = (left + right) / 2
    moveTo(left, base)
    lineTo(left, spring)
    cubicTo(left, spring - (spring - apex) * 0.55f, mid - (right - left) * 0.12f, apex + (spring - apex) * 0.15f, mid, apex)
    cubicTo(mid + (right - left) * 0.12f, apex + (spring - apex) * 0.15f, right, spring - (spring - apex) * 0.55f, right, spring)
    lineTo(right, base)
}

/** Tessellation of eight-point stars with small diamonds between them. */
private fun DrawScope.starField(cell: Float, offset: Offset, color: Color, width: Float) {
    var y = -cell + offset.y
    var row = 0
    while (y < size.height + cell) {
        var x = -cell + offset.x + if (row % 2 == 0) 0f else cell / 2
        while (x < size.width + cell) {
            khatam(Offset(x, y), cell * 0.30f, color, width)
            val d = Offset(x + cell / 2, y)
            rotate(45f, d) { drawRect(color, Offset(d.x - cell * 0.07f, d.y - cell * 0.07f), Size(cell * 0.14f, cell * 0.14f), style = Stroke(width)) }
            x += cell
        }
        y += cell * 0.5f; row++
    }
}

/** An arcade: a row of pointed arches, like a mosque's riwaq. */
private fun DrawScope.arcade(count: Int, base: Float, height: Float, color: Color, fill: Boolean, width: Float) {
    val w = size.width / count
    for (i in 0 until count) {
        val l = i * w + w * 0.12f; val r = (i + 1) * w - w * 0.12f
        val p = pointedArch(l, r, base, base - height * 0.55f, base - height)
        if (fill) drawPath(p, color) else drawPath(p, color, style = Stroke(width))
    }
}

/** Deterministic film grain. Cached per size; cheap to draw. */
private fun grainPoints(size: Size, seed: Int, density: Float = 0.0035f): List<Offset> {
    val rnd = Random(seed)
    val n = (size.width * size.height * density).toInt().coerceIn(60, 2400)
    return List(n) { Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height) }
}

/**
 * Draws background, [pattern], vignette and grain once per size into a bitmap, then just blits it.
 * Artwork appears in long scrolling lists, so re-running the geometry every frame is not an option.
 */
@Composable
private fun Modifier.artBase(tone: Duotone, seed: Int, angle: Float = 0.6f, key: Any? = null, pattern: DrawScope.() -> Unit = {}): Modifier {
    // Remembered so the cached bitmap survives recomposition; keys are everything that changes the picture.
    val m = androidx.compose.runtime.remember(tone, seed, angle, key) { Modifier.artBaseUncached(tone, seed, angle, pattern) }
    return this.then(m)
}

private fun Modifier.artBaseUncached(tone: Duotone, seed: Int, angle: Float, pattern: DrawScope.() -> Unit): Modifier = clipToBounds().drawWithCache {
    val w = size.width.toInt().coerceAtLeast(1); val h = size.height.toInt().coerceAtLeast(1)
    val image = ImageBitmap(w, h)
    val bg = Brush.linearGradient(listOf(tone.mid, tone.deep), start = Offset(0f, 0f), end = Offset(size.width * angle + size.width * 0.4f, size.height))
    val vignette = Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
        center = Offset(size.width * 0.5f, size.height * 0.45f), radius = maxOf(size.width, size.height) * 0.85f)
    CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(image), size) {
        drawRect(bg)
        pattern()
        drawRect(vignette)
        drawPoints(grainPoints(size, seed, 0.002f), PointMode.Points, Color.White.copy(alpha = 0.06f), strokeWidth = 1.2f, cap = StrokeCap.Round)
    }
    onDrawWithContent {
        drawImage(image)
        drawContent()
    }
}

// ---------- Families ----------

/**
 * Surah artwork. Makki Surahs sit on a field of eight-point stars, Madani Surahs under an
 * arcade, so the two families are recognisable at a glance. Scale, offset and tone vary by
 * Surah number. [name] is the Surah's name, never verse text.
 */
@Composable
fun SurahArt(
    surahId: Int, makki: Boolean, modifier: Modifier = Modifier, name: String? = null, nameSize: Int = 22,
    shape: Shape? = null, content: @Composable BoxScope.() -> Unit = {},
) {
    val tone = ArtPalette.of(surahId)
    Box(modifier.let { if (shape != null) it.clip(shape) else it }.artBase(tone, surahId, key = makki) {
            val w = 0.8.dp.toPx()
            if (makki) {
                val cell = size.minDimension * (0.42f + (surahId % 5) * 0.05f)
                starField(cell, Offset((surahId * 13 % 29) / 29f * cell, (surahId * 7 % 17) / 17f * cell), tone.line.copy(alpha = 0.22f), w)
            } else {
                val n = 2 + surahId % 3
                arcade(n, size.height * 1.02f, size.height * 0.78f, tone.line.copy(alpha = 0.24f), false, w)
                arcade(n + 2, size.height * 1.02f, size.height * 0.46f, tone.line.copy(alpha = 0.14f), false, w)
            }
            }) {
        if (name != null) {
            Text(name, style = TextStyle(fontFamily = AmiriQuran, fontSize = nameSize.sp, lineHeight = (nameSize * 1.7f).sp, textAlign = TextAlign.Center),
                color = tone.ink, maxLines = 1, modifier = Modifier.align(Alignment.Center))
        }
        content()
    }
}

/** Reciter artwork: a mihrab frame with nested arches around the reciter's calligraphic initial. */
@Composable
fun ReciterArt(seed: Int, initial: String, modifier: Modifier = Modifier, initialSize: Int = 56, content: @Composable BoxScope.() -> Unit = {}) {
    val tone = ArtPalette.of(seed)
    Box(modifier.artBase(tone, seed, angle = 0.2f) {
            val w = 1.dp.toPx()
            // Vertical rhythm of fine stripes behind the frame.
            val step = size.width / 18
            for (i in 0..18) drawLine(tone.line.copy(alpha = 0.06f), Offset(i * step, 0f), Offset(i * step, size.height), w)
            val cx = size.width / 2; val fw = min(size.width, size.height * 0.9f) * 0.52f
            for (k in 0..3) {
                val inset = k * fw * 0.09f
                val p = pointedArch(cx - fw / 2 + inset, cx + fw / 2 - inset, size.height * 1.02f, size.height * 0.48f + inset * 0.4f, size.height * 0.14f + inset * 1.3f)
                drawPath(p, tone.line.copy(alpha = if (k == 0) 0.55f else 0.22f - k * 0.04f), style = Stroke(w))
            }
            }) {
        Text(initial, style = TextStyle(fontFamily = AmiriQuran, fontSize = initialSize.sp, lineHeight = (initialSize * 1.2f).sp),
            color = tone.ink,
            // Optically centred inside the arch, which sits low in the frame.
            modifier = Modifier.align(Alignment.Center).offset(y = (initialSize * 0.18f).dp))
        content()
    }
}

enum class CollectionMotif { Arcade, Grooves, Ribbons, Ruled, Juz, Interlace, Stars, Mihrab }

/** One motif per collection, each telling what the collection is about. */
@Composable
fun CollectionArt(motif: CollectionMotif, seed: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val tone = ArtPalette.of(seed)
    Box(modifier.artBase(tone, seed * 31 + motif.ordinal) {
            val w = 1.dp.toPx()
            val line = tone.line
            when (motif) {
                // Imams of the Two Holy Mosques: layered arcades receding into depth.
                CollectionMotif.Arcade -> {
                    arcade(3, size.height * 1.01f, size.height * 0.92f, line.copy(alpha = 0.10f), true, w)
                    arcade(5, size.height * 1.01f, size.height * 0.62f, line.copy(alpha = 0.16f), true, w)
                    arcade(7, size.height * 1.01f, size.height * 0.38f, line.copy(alpha = 0.32f), false, w)
                }
                // Classical recordings: the grooves of a record, with a label.
                CollectionMotif.Grooves -> {
                    val c = Offset(size.width * 0.72f, size.height * 0.62f); val R = size.minDimension * 0.62f
                    var r = R * 0.34f
                    while (r < R) { drawCircle(line.copy(alpha = 0.16f), r, c, style = Stroke(w * 0.8f)); r += R * 0.045f }
                    drawCircle(line.copy(alpha = 0.55f), R * 0.3f, c)
                    drawCircle(tone.deep, R * 0.03f, c)
                }
                // Mujawwad: ribbons of melody.
                CollectionMotif.Ribbons -> for (k in 0..5) {
                    val p = Path(); val amp = size.height * (0.08f + k * 0.018f); val base = size.height * (0.35f + k * 0.08f)
                    p.moveTo(0f, base)
                    var x = 0f
                    while (x <= size.width) { p.lineTo(x, base + amp * sin((x / size.width) * 2.4f * PI.toFloat() + k * 0.7f)); x += 6f }
                    drawPath(p, line.copy(alpha = 0.12f + k * 0.06f), style = Stroke(w * 1.2f))
                }
                // Muallim (teaching): ruled lines with a reading marker.
                CollectionMotif.Ruled -> {
                    val gap = size.height / 9
                    for (i in 1..8) drawLine(line.copy(alpha = 0.16f), Offset(size.width * 0.38f, i * gap), Offset(size.width * 0.92f, i * gap), w)
                    drawRect(line.copy(alpha = 0.35f), Offset(size.width * 0.38f, gap * 4 - gap * 0.32f), Size(size.width * 0.42f, gap * 0.64f))
                }
                // Complete Quran: thirty segments, one per juz.
                CollectionMotif.Juz -> {
                    val c = Offset(size.width * 0.7f, size.height * 0.5f); val r = size.minDimension * 0.4f
                    for (i in 0 until 30) {
                        val a0 = (i * 12f + 1.5f) * PI.toFloat() / 180f; val a1 = (i * 12f + 10.5f) * PI.toFloat() / 180f
                        val p = Path().apply {
                            moveTo(c.x + cos(a0) * r * 0.62f, c.y + sin(a0) * r * 0.62f); lineTo(c.x + cos(a0) * r, c.y + sin(a0) * r)
                            lineTo(c.x + cos(a1) * r, c.y + sin(a1) * r); lineTo(c.x + cos(a1) * r * 0.62f, c.y + sin(a1) * r * 0.62f); close()
                        }
                        drawPath(p, line.copy(alpha = 0.14f + 0.5f * (i / 30f)))
                    }
                }
                // Other riwayat: interlaced frames, many ways of one recitation.
                CollectionMotif.Interlace -> {
                    val c = Offset(size.width * 0.7f, size.height * 0.5f); val s = size.minDimension * 0.5f
                    for (k in 0 until 4) rotate(k * 22.5f, c) {
                        drawRoundRect(line.copy(alpha = 0.22f + k * 0.06f), Offset(c.x - s / 2, c.y - s / 2), Size(s, s),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.18f), style = Stroke(w * 1.2f))
                    }
                }
                // Short Surahs: a field of stars, one for each of Juz' ʿAmma's 37 Surahs.
                CollectionMotif.Stars -> {
                    val cols = 7; val cell = size.width / cols
                    for (i in 0 until 37) {
                        val cxy = Offset(cell * (i % cols + 0.5f), cell * (i / cols + 0.6f))
                        if (cxy.y > size.height + cell) continue
                        khatam(cxy, cell * 0.26f, line.copy(alpha = 0.12f + 0.5f * (i / 37f)), w)
                    }
                }
                // Featured: a single mihrab.
                CollectionMotif.Mihrab -> {
                    val cx = size.width * 0.72f
                    for (k in 0..4) {
                        val inset = k * size.width * 0.03f
                        drawPath(pointedArch(cx - size.width * 0.22f + inset, cx + size.width * 0.22f - inset, size.height * 1.02f,
                            size.height * 0.5f, size.height * 0.1f + inset * 1.4f), line.copy(alpha = 0.4f - k * 0.07f), style = Stroke(w))
                    }
                }
            }
            }) {
        content()
    }
}

/** Playlist artwork: a 2×2 mosaic of its first four Surahs, like a cover sleeve. */
@Composable
fun PlaylistArt(surahs: List<Pair<Int, Boolean>>, seed: Int, modifier: Modifier = Modifier) {
    if (surahs.size < 4) {
        CollectionArt(CollectionMotif.Stars, seed + 11, modifier)
        return
    }
    Box(modifier) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            for (r in 0..1) androidx.compose.foundation.layout.Row(Modifier.weight(1f)) {
                for (c in 0..1) {
                    val (id, makki) = surahs[r * 2 + c]
                    SurahArt(id, makki, Modifier.weight(1f).fillMaxSize())
                }
            }
        }
    }
}

/** Read-along experience: a page of lines with one highlighted, as the reader does. */
@Composable
fun ReadAlongArt(seed: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val tone = ArtPalette.of(seed)
    Box(modifier.artBase(tone, seed) {
            val left = size.width * 0.44f; val right = size.width * 0.9f; val gap = size.height / 8
            clipRect(left, 0f, right, size.height) {
                for (i in 1..7) {
                    val y = i * gap
                    val l = if (i % 3 == 0) left + (right - left) * 0.25f else left
                    if (i == 3) drawRoundRect(tone.line.copy(alpha = 0.35f), Offset(left - 6f, y - gap * 0.34f), Size(right - left + 12f, gap * 0.68f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(gap * 0.2f))
                    drawLine(tone.ink.copy(alpha = if (i == 3) 0.85f else 0.25f), Offset(l, y), Offset(right, y), gap * 0.12f, cap = StrokeCap.Round)
                }
            }
            }) {
        content()
    }
}
