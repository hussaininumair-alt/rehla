package app.rehla.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import app.rehla.R
import kotlin.math.max
import kotlin.math.min

/**
 * Drawing helpers for widgets. Widgets cannot use app fonts, so Quranic Arabic and Urdu are
 * rendered to bitmaps with the same typefaces the app uses (Amiri Quran, Noto Nastaliq Urdu).
 */
object WidgetArt {
    const val PLUM = 0xFF4A1D3F.toInt()
    const val PLUM_DEEP = 0xFF2A0F24.toInt()
    const val BLUSH = 0xFFFCE7EE.toInt()
    const val PINK = 0xFFF48FB1.toInt()
    const val MAUVE = 0xFFD9BCCB.toInt()

    /** Keep widget bitmaps small: RemoteViews have a tight memory budget. */
    fun scale(context: Context) = min(context.resources.displayMetrics.density, 2f)

    /** Plum field with a faint eight-point-star tessellation, matching the app's Makki artwork. */
    fun background(context: Context, widthDp: Float, heightDp: Float, seed: Int = 0): Bitmap {
        val s = scale(context)
        val w = max(1, (widthDp * s).toInt()); val h = max(1, (heightDp * s).toInt())
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val bg = Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), PLUM, PLUM_DEEP, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f * s; color = PINK; alpha = 40 }
        val cell = 64f * s
        var y = -cell + (seed % 7) * 5f; var row = 0
        while (y < h + cell) {
            var x = -cell + if (row % 2 == 0) 0f else cell / 2
            while (x < w + cell) {
                val r = cell * 0.30f * 1.414f / 2
                c.drawRect(x - r, y - r, x + r, y + r, line)
                c.save(); c.rotate(45f, x, y); c.drawRect(x - r, y - r, x + r, y + r, line); c.restore()
                x += cell
            }
            y += cell * 0.5f; row++
        }
        return bmp
    }

    /** Renders right-to-left text with an app font into a bitmap that fits [widthDp]. */
    fun text(
        context: Context, text: String, widthDp: Float, sizeSp: Float, color: Int, font: Int = R.font.amiri_quran,
        maxLines: Int = 4, lineSpacing: Float = 1.25f, alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ): Bitmap {
        val s = scale(context)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, font)
            textSize = sizeSp * s * context.resources.configuration.fontScale
            this.color = color
        }
        val width = max(1, (widthDp * s).toInt())
        fun build(t: String) = StaticLayout.Builder.obtain(t, 0, t.length, paint, width)
            .setAlignment(alignment)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, lineSpacing)
            .setIncludePad(true)
            .build()
        // Truncate at word boundaries: the platform ellipsizer can cut right-to-left words mid-letter.
        var layout = build(text)
        if (layout.lineCount > maxLines) {
            val words = text.split(' ').toMutableList()
            while (words.size > 1 && layout.lineCount > maxLines) {
                words.removeAt(words.lastIndex)
                layout = build(words.joinToString(" ") + " …")
            }
        }
        val bmp = createBitmap(width, max(1, layout.height))
        layout.draw(Canvas(bmp))
        return bmp
    }
}
