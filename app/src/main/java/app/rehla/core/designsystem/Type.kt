package app.rehla.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.rehla.R

val Manrope = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal),
    Font(R.font.manrope_500, FontWeight.Medium),
    Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold),
    Font(R.font.manrope_800, FontWeight.ExtraBold),
)

val NotoSansArabic = FontFamily(
    Font(R.font.noto_sans_arabic_400, FontWeight.Normal),
    Font(R.font.noto_sans_arabic_500, FontWeight.Medium),
    Font(R.font.noto_sans_arabic_600, FontWeight.SemiBold),
    Font(R.font.noto_sans_arabic_700, FontWeight.Bold),
)

/** Urdu translations: Nastaliq is the script form Urdu readers expect. */
val NotoNastaliqUrdu = FontFamily(Font(R.font.noto_nastaliq_urdu, FontWeight.Normal))

/** Used only for Quranic text and Surah names. */
val AmiriQuran = FontFamily(Font(R.font.amiri_quran, FontWeight.Normal))

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun rehlaTypography(arabicUi: Boolean): Typography {
    val ui = if (arabicUi) NotoSansArabic else Manrope
    // Arabic script needs more vertical room and no negative tracking.
    val lh = if (arabicUi) 1.25f else 1f
    val track = { v: Double -> if (arabicUi) 0.em else v.em }
    fun s(size: Int, line: Int, w: FontWeight, ls: Double = 0.0) = TextStyle(
        fontFamily = ui, fontWeight = w, fontSize = size.sp,
        lineHeight = (line * lh).sp, letterSpacing = track(ls), lineHeightStyle = trim,
    )
    return Typography(
        displayLarge = s(44, 50, FontWeight.ExtraBold, -0.03),
        displayMedium = s(36, 42, FontWeight.ExtraBold, -0.025),
        displaySmall = s(30, 36, FontWeight.Bold, -0.02),
        headlineLarge = s(28, 34, FontWeight.Bold, -0.02),
        headlineMedium = s(24, 30, FontWeight.Bold, -0.015),
        headlineSmall = s(20, 26, FontWeight.Bold, -0.01),
        titleLarge = s(18, 24, FontWeight.Bold, -0.01),
        titleMedium = s(16, 22, FontWeight.SemiBold, -0.005),
        titleSmall = s(14, 20, FontWeight.SemiBold),
        bodyLarge = s(16, 24, FontWeight.Normal),
        bodyMedium = s(14, 20, FontWeight.Normal),
        bodySmall = s(12, 16, FontWeight.Normal),
        labelLarge = s(14, 20, FontWeight.SemiBold),
        labelMedium = s(12, 16, FontWeight.SemiBold, 0.01),
        labelSmall = s(11, 14, FontWeight.SemiBold, 0.04),
    )
}

/** Text roles beyond Material's scale, used for Arabic and metadata. */
object RehlaType {
    /** Surah names in Quranic script, in lists and cards. */
    val surahNameSmall = TextStyle(fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 34.sp)
    val surahNameMedium = TextStyle(fontFamily = AmiriQuran, fontSize = 30.sp, lineHeight = 50.sp)
    val surahNameDisplay = TextStyle(fontFamily = AmiriQuran, fontSize = 56.sp, lineHeight = 96.sp)
    /** Urdu translation text. */
    val urdu = TextStyle(fontFamily = NotoNastaliqUrdu, fontSize = 17.sp, lineHeight = 40.sp)
}

val QuranTitle = TextStyle(fontFamily = AmiriQuran, fontSize = 30.sp, lineHeight = 52.sp)
val QuranLarge = TextStyle(fontFamily = AmiriQuran, fontSize = 44.sp, lineHeight = 76.sp)
val QuranInline = TextStyle(fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 34.sp)
