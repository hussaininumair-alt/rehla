package app.rehla.prayer

import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import app.rehla.data.prefs.AsrMethod
import app.rehla.data.prefs.HighLatitude
import app.rehla.data.prefs.PrayerMethod
import app.rehla.data.prefs.PrayerName
import app.rehla.data.prefs.PrayerSettings
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerAdjustments
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.TimeZone

data class DayTimes(val date: LocalDate, val times: Map<PrayerName, Instant>)

data class HijriDate(val day: Int, val month: Int, val year: Int)

/**
 * Prayer times are computed on the device with the Adhan library
 * (https://github.com/batoulapps/adhan-java), so they work offline once a
 * location is known and change immediately when settings change.
 */
object PrayerCalculator {

    fun day(settings: PrayerSettings, date: LocalDate, zone: ZoneId): DayTimes? {
        val loc = settings.location ?: return null
        val coords = Coordinates(loc.latitude, loc.longitude)
        val params = parameters(settings, date, zone)
        val pt = PrayerTimes(coords, DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
        fun Date.i() = toInstant()
        return DayTimes(date, linkedMapOf(
            PrayerName.Fajr to pt.fajr.i(), PrayerName.Sunrise to pt.sunrise.i(), PrayerName.Dhuhr to pt.dhuhr.i(),
            PrayerName.Asr to pt.asr.i(), PrayerName.Maghrib to pt.maghrib.i(), PrayerName.Isha to pt.isha.i(),
        ))
    }

    /** The next prayer (Sunrise excluded) at or after [now], looking into tomorrow if needed. */
    fun next(settings: PrayerSettings, now: Instant, zone: ZoneId): Pair<PrayerName, Instant>? {
        val today = LocalDate.ofInstant(now, zone)
        for (d in 0..1) {
            val day = day(settings, today.plusDays(d.toLong()), zone) ?: return null
            day.times.entries.firstOrNull { it.key != PrayerName.Sunrise && it.value.isAfter(now) }
                ?.let { return it.key to it.value }
        }
        return null
    }

    fun parameters(settings: PrayerSettings, date: LocalDate, zone: ZoneId): CalculationParameters {
        val p: CalculationParameters = when (settings.method) {
            PrayerMethod.UmmAlQura -> CalculationMethod.UMM_AL_QURA.parameters.also {
                // Umm al-Qura: Isha is 120 minutes after Maghrib during Ramadan, 90 otherwise.
                if (hijri(date, 0).month == 9) it.ishaInterval = 120
            }
            PrayerMethod.MuslimWorldLeague -> CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
            PrayerMethod.Egyptian -> CalculationMethod.EGYPTIAN.parameters
            PrayerMethod.Karachi -> CalculationMethod.KARACHI.parameters
            PrayerMethod.NorthAmerica -> CalculationMethod.NORTH_AMERICA.parameters
            PrayerMethod.Dubai -> CalculationMethod.DUBAI.parameters
            PrayerMethod.Kuwait -> CalculationMethod.KUWAIT.parameters
            PrayerMethod.Qatar -> CalculationMethod.QATAR.parameters
            PrayerMethod.Singapore -> CalculationMethod.SINGAPORE.parameters
            PrayerMethod.MoonsightingCommittee -> CalculationMethod.MOON_SIGHTING_COMMITTEE.parameters
            // Diyanet İşleri Başkanlığı (Turkey): 18°/17° with the Diyanet's published offsets,
            // as defined in the Adhan project's newer releases.
            PrayerMethod.Turkey -> CalculationParameters(18.0, 17.0, CalculationMethod.OTHER)
                .withMethodAdjustments(PrayerAdjustments(0, -7, 5, 4, 7, 0))
        }
        p.madhab = if (settings.asr == AsrMethod.Hanafi) Madhab.HANAFI else Madhab.SHAFI
        p.highLatitudeRule = when (settings.highLatitude) {
            HighLatitude.MiddleOfNight -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
            HighLatitude.SeventhOfNight -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            HighLatitude.TwilightAngle -> HighLatitudeRule.TWILIGHT_ANGLE
            HighLatitude.Auto -> recommendedHighLatitudeRule(settings.location?.latitude ?: 0.0)
        }
        val a = settings.adjustments
        p.adjustments = PrayerAdjustments(a[0], a[1], a[2], a[3], a[4], a[5])
        return p
    }

    /** Above 48° the twilight angles may not be reached in summer. */
    fun recommendedHighLatitudeRule(lat: Double): HighLatitudeRule =
        if (kotlin.math.abs(lat) > 48) HighLatitudeRule.SEVENTH_OF_THE_NIGHT else HighLatitudeRule.MIDDLE_OF_THE_NIGHT

    /** Umm al-Qura Hijri date from ICU, shifted by the user's ±days correction. */
    fun hijri(date: LocalDate, offsetDays: Int): HijriDate {
        val cal = IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), ULocale.ENGLISH)
        cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        cal.timeInMillis = date.plusDays(offsetDays.toLong()).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        return HijriDate(
            day = cal.get(IslamicCalendar.DAY_OF_MONTH),
            month = cal.get(IslamicCalendar.MONTH) + 1,
            year = cal.get(IslamicCalendar.YEAR),
        )
    }
}
