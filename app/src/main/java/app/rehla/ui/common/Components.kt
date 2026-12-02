package app.rehla.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rehla.R
import app.rehla.core.designsystem.AmiriQuran
import app.rehla.core.designsystem.Manrope
import app.rehla.core.designsystem.NotoSansArabic
import app.rehla.core.designsystem.Rehla
import app.rehla.core.designsystem.RehlaPalette
import app.rehla.core.designsystem.Space
import app.rehla.data.local.DownloadEntity
import app.rehla.data.local.DownloadStatus
import app.rehla.data.model.Reciter
import app.rehla.data.model.Surah

@Composable
fun isArabicUi(): Boolean = LocalConfiguration.current.locales[0].language == "ar"

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.xs, top = Space.l, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = Rehla.colors.textSecondary)
            }
        } else Spacer(Modifier.height(40.dp))
    }
}

/**
 * Top bar for detail screens. With [scrolled], it settles onto a surface with a hairline
 * and fades the title in, so the header can own the top of the page until it scrolls away.
 */
@Composable
fun BackTopBar(
    title: String = "",
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrolled: Boolean? = null,
    actions: @Composable () -> Unit = {},
) {
    val raised by animateFloatAsState(if (scrolled == true) 1f else 0f, tween(220), label = "bar")
    val titleAlpha = if (scrolled == null) 1f else raised
    val barColor = MaterialTheme.colorScheme.background
    val lineColor = Rehla.colors.hairline
    Row(
        modifier.fillMaxWidth()
            .drawBehind {
                drawRect(barColor.copy(alpha = raised))
                drawRect(lineColor.copy(alpha = lineColor.alpha * raised), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
            }
            .height(56.dp).padding(horizontal = Space.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
        }
        Text(
            title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Space.xxs).graphicsLayer { alpha = titleAlpha },
        )
        actions()
    }
}

/**
 * Reciter monogram: the first letter of the family name in Arabic calligraphy, inside a fine ring.
 * Providers publish no licensed portraits, so none are shown.
 */
@Composable
fun ReciterAvatar(reciter: Reciter, size: Dp, modifier: Modifier = Modifier) {
    // Plum family, varied per reciter so a row of monograms has rhythm.
    val tones = listOf(
        Color(0xFF2A1024) to Color(0xFF4A1D3F),
        Color(0xFF26121F) to Color(0xFF5C2A4C),
        Color(0xFF1F0F1B) to Color(0xFF3E1A36),
        Color(0xFF2E1426) to Color(0xFF6A2F55),
        Color(0xFF241021) to Color(0xFF532445),
    )
    val (dark, light) = tones[(reciter.id.hashCode() and Int.MAX_VALUE) % tones.size]
    val gold = RehlaPalette.Pink
    val letter = if (reciter.nameAr.isNotBlank()) arabicInitial(reciter.nameAr) else reciter.nameEn.take(1)
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.radialGradient(listOf(light, dark), center = androidx.compose.ui.geometry.Offset.Unspecified))
            .drawBehind {
                // Inner hairline ring, inset slightly.
                drawCircle(gold.copy(alpha = 0.42f), radius = this.size.minDimension / 2 - this.size.minDimension * 0.07f,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (size.value / 96f).coerceAtLeast(0.6f) * density))
            },
        contentAlignment = Alignment.Center,
    ) {
        // Amiri's tall line metrics push glyphs down; trim them and lift slightly for optical centring.
        Text(
            letter, color = RehlaPalette.Blush,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = AmiriQuran, fontSize = (size.value * 0.40f).sp, lineHeight = (size.value * 0.40f).sp,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both),
            ),
            modifier = Modifier.offset(y = -(size.value * 0.09f).dp),
        )
    }
}

/** First letter of the family name, skipping honorifics and the definite article. */
private fun arabicInitial(name: String): String {
    val words = name.split(' ').filter { it.isNotBlank() && it != "شيخ" && it != "الشيخ" }
    val w = words.lastOrNull() ?: return name.take(1)
    return (if (w.startsWith("ال") && w.length > 2) w.substring(2) else w).take(1)
}

/** Surah number set inside a hairline eight-point star, the traditional numeral frame. */
@Composable
fun SurahNumber(number: Int, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    val line = if (highlighted) MaterialTheme.colorScheme.primary else Rehla.colors.textTertiary.copy(alpha = 0.55f)
    val fill = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent
    Box(
        modifier.size(42.dp).drawBehind {
            val s = this.size.minDimension * 0.70f
            val tl = androidx.compose.ui.geometry.Offset((this.size.width - s) / 2, (this.size.height - s) / 2)
            val sz = androidx.compose.ui.geometry.Size(s, s)
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            drawRect(fill, tl, sz)
            drawRect(line, tl, sz, style = stroke)
            rotate(45f) {
                drawRect(fill, tl, sz)
                drawRect(line, tl, sz, style = stroke)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(), style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) MaterialTheme.colorScheme.primary else Rehla.colors.textSecondary,
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SurahRow(
    surah: Surah,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    subtitle: String? = null,
    highlighted: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val arabic = isArabicUi()
    Row(
        modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = Space.gutter, end = if (onLongClick != null) Space.xxs else Space.gutter, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SurahNumber(surah.id, highlighted = highlighted)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(
                if (arabic) surah.nameArabic else surah.nameSimple,
                style = MaterialTheme.typography.titleMedium,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle ?: surahMeta(surah),
                style = MaterialTheme.typography.bodySmall, color = Rehla.colors.textSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (!arabic) {
            Text(surah.nameArabic, fontFamily = AmiriQuran, fontSize = 20.sp, color = Rehla.colors.textSecondary,
                modifier = Modifier.padding(horizontal = Space.xs))
        }
        trailing()
    }
}

@Composable
fun surahMeta(surah: Surah): String {
    val place = stringResource(if (surah.revelation == app.rehla.data.model.Revelation.Makkah) R.string.makki else R.string.madani)
    val verses = androidx.compose.ui.res.pluralStringResource(R.plurals.verses, surah.versesCount, surah.versesCount)
    return if (isArabicUi()) "$place · $verses" else "${surah.nameTranslated} · $place · $verses"
}

@Composable
fun Hairline(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = Rehla.colors.hairline)

/** Download control used everywhere a recording can be saved. */
@Composable
fun DownloadButton(
    state: DownloadEntity?,
    allowed: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!allowed) return
    val status = state?.status
    val cd = when (status) {
        null -> stringResource(R.string.cd_download)
        DownloadStatus.Completed -> stringResource(R.string.cd_downloaded)
        DownloadStatus.Running, DownloadStatus.Queued -> stringResource(R.string.cd_pause_download)
        DownloadStatus.Paused -> stringResource(R.string.cd_resume_download)
        DownloadStatus.Failed -> stringResource(R.string.cd_retry_download)
    }
    IconButton(
        onClick = {
            when (status) {
                null -> onDownload()
                DownloadStatus.Completed -> onRemove()
                DownloadStatus.Running, DownloadStatus.Queued -> onPause()
                DownloadStatus.Paused, DownloadStatus.Failed -> onResume()
            }
        },
        modifier = modifier.semantics { contentDescription = cd },
    ) {
        AnimatedContent(status, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "dl") { st ->
            when (st) {
                null -> Icon(Icons.Rounded.Download, null, tint = Rehla.colors.textSecondary)
                DownloadStatus.Completed -> Box(
                    Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp)) }
                DownloadStatus.Running, DownloadStatus.Queued -> DownloadRing(state)
                DownloadStatus.Paused -> Box(contentAlignment = Alignment.Center) {
                    DownloadRing(state, paused = true)
                }
                DownloadStatus.Failed -> Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun DownloadRing(state: DownloadEntity?, paused: Boolean = false, size: Dp = 22.dp) {
    val target = state?.let { if (it.totalBytes > 0) it.downloadedBytes.toFloat() / it.totalBytes else 0f } ?: 0f
    val progress by animateFloatAsState(target, tween(400), label = "ring")
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        if (state?.status == DownloadStatus.Queued || (target == 0f && !paused)) {
            CircularProgressIndicator(Modifier.size(size), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary,
                trackColor = Rehla.colors.hairline, strokeCap = StrokeCap.Round)
        } else {
            CircularProgressIndicator(
                progress = { progress }, modifier = Modifier.size(size), strokeWidth = 2.dp,
                color = if (paused) Rehla.colors.textSecondary else MaterialTheme.colorScheme.primary,
                trackColor = Rehla.colors.hairline, strokeCap = StrokeCap.Round,
            )
        }
        Icon(
            if (paused) Icons.Rounded.Download else Icons.Rounded.Pause, null,
            modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun EmptyState(title: String, body: String? = null, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(Space.xs))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Rehla.colors.textSecondary, textAlign = TextAlign.Center)
        }
        if (action != null && onAction != null) {
            Spacer(Modifier.height(Space.m))
            PrimaryButton(action, onAction)
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) =
    EmptyState(stringResource(R.string.error_title), message, modifier, stringResource(R.string.retry), onRetry)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "press")
    Surface(
        onClick = onClick, enabled = enabled, interactionSource = interaction,
        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.scale(scale).height(48.dp).widthIn(min = 120.dp),
    ) {
        Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(Space.xs)) }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50),
        color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.hairline),
        modifier = modifier.height(48.dp),
    ) {
        Row(Modifier.padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(Space.xs)) }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Selectable pill for filters. */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg = if (selected) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick, shape = RoundedCornerShape(50), color = bg, contentColor = fg,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Rehla.colors.hairline),
        modifier = modifier.height(34.dp).semantics { this.role = Role.Tab },
    ) {
        Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Gently pulsing block used while content loads. */
@Composable
fun Placeholder(modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)) {
    val t = rememberInfiniteTransition(label = "ph")
    val a by t.animateFloat(0.45f, 0.8f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "ph-a")
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = a)))
}

@Composable
fun PlaceholderList(rows: Int = 8, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = Space.gutter, vertical = Space.m), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        repeat(rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Placeholder(Modifier.size(40.dp), CircleShape)
                Spacer(Modifier.width(Space.m))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Placeholder(Modifier.width(160.dp).height(14.dp))
                    Placeholder(Modifier.width(100.dp).height(10.dp))
                }
            }
        }
    }
}

val ContentBottomPadding = PaddingValues(bottom = 24.dp)

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(java.util.Locale.US, h, m, s) else "%d:%02d".format(java.util.Locale.US, m, s)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024) else if (mb >= 10) "%.0f MB".format(java.util.Locale.US, mb) else "%.1f MB".format(java.util.Locale.US, mb)
}
