using System.Globalization;
using Batoulapps.Adhan;
using Batoulapps.Adhan.Internal;

namespace Rehla.Core;

public enum PrayerName { Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha }
public enum PrayerMethod { UmmAlQura, MuslimWorldLeague, Egyptian, Karachi, NorthAmerica, Dubai, Kuwait, Qatar, Singapore, Turkey, MoonsightingCommittee }
public enum AsrMethod { Standard, Hanafi }
public enum HighLatitude { Auto, MiddleOfNight, SeventhOfNight, TwilightAngle }

public sealed record SavedLocation(double Latitude, double Longitude, string Name);

public sealed record PrayerSettings(
    SavedLocation? Location = null,
    PrayerMethod Method = PrayerMethod.MuslimWorldLeague,
    AsrMethod Asr = AsrMethod.Standard,
    HighLatitude HighLatitude = HighLatitude.Auto,
    int[]? Adjustments = null,
    bool Use24h = false,
    int HijriOffsetDays = 0,
    PrayerName[]? Notify = null)
{
    public int[] SafeAdjustments => Adjustments is { Length: 6 } a ? a : new int[6];
    public IReadOnlyCollection<PrayerName> SafeNotify => Notify ?? [];
}

public sealed record DayTimes(DateOnly Date, IReadOnlyList<(PrayerName Prayer, DateTimeOffset At)> Times);
public sealed record HijriDate(int Day, int Month, int Year);

/// <summary>Prayer times on the device with the Adhan library, so they work offline and change as soon as settings do.</summary>
public static class PrayerCalculator
{
    public static DayTimes? Day(PrayerSettings s, DateOnly date, TimeZoneInfo zone)
    {
        if (s.Location is not { } loc) return null;
        var pt = new PrayerTimes(new Coordinates(loc.Latitude, loc.Longitude), new DateComponents(date.Year, date.Month, date.Day), Parameters(s, date));
        DateTimeOffset Local(DateTime utc) => TimeZoneInfo.ConvertTime(new DateTimeOffset(DateTime.SpecifyKind(utc, DateTimeKind.Utc)), zone);
        return new DayTimes(date, [
            (PrayerName.Fajr, Local(pt.Fajr)), (PrayerName.Sunrise, Local(pt.Sunrise)), (PrayerName.Dhuhr, Local(pt.Dhuhr)),
            (PrayerName.Asr, Local(pt.Asr)), (PrayerName.Maghrib, Local(pt.Maghrib)), (PrayerName.Isha, Local(pt.Isha)),
        ]);
    }

    /// <summary>The next prayer (Sunrise excluded) after <paramref name="now"/>, looking into tomorrow if needed.</summary>
    public static (PrayerName Prayer, DateTimeOffset At)? Next(PrayerSettings s, DateTimeOffset now, TimeZoneInfo zone)
    {
        var today = DateOnly.FromDateTime(TimeZoneInfo.ConvertTime(now, zone).DateTime);
        for (var d = 0; d <= 1; d++)
        {
            var day = Day(s, today.AddDays(d), zone); if (day == null) return null;
            foreach (var t in day.Times) if (t.Prayer != PrayerName.Sunrise && t.At > now) return t;
        }
        return null;
    }

    public static CalculationParameters Parameters(PrayerSettings s, DateOnly date)
    {
        CalculationParameters p = s.Method switch
        {
            PrayerMethod.UmmAlQura => CalculationMethod.UMM_AL_QURA.GetParameters(),
            PrayerMethod.Egyptian => CalculationMethod.EGYPTIAN.GetParameters(),
            PrayerMethod.Karachi => CalculationMethod.KARACHI.GetParameters(),
            PrayerMethod.NorthAmerica => CalculationMethod.NORTH_AMERICA.GetParameters(),
            PrayerMethod.Dubai => CalculationMethod.DUBAI.GetParameters(),
            PrayerMethod.Kuwait => CalculationMethod.KUWAIT.GetParameters(),
            PrayerMethod.Qatar => CalculationMethod.QATAR.GetParameters(),
            PrayerMethod.Singapore => CalculationMethod.SINGAPORE.GetParameters(),
            PrayerMethod.MoonsightingCommittee => CalculationMethod.MOON_SIGHTING_COMMITTEE.GetParameters(),
            // Diyanet (Türkiye): 18°/17° with the Diyanet's published offsets, as in the Adhan project's newer releases.
            PrayerMethod.Turkey => new CalculationParameters(18.0, 17.0, CalculationMethod.OTHER).withMethodAdjustments(new PrayerAdjustments(0, -7, 5, 4, 7, 0)),
            _ => CalculationMethod.MUSLIM_WORLD_LEAGUE.GetParameters(),
        };
        // Umm al-Qura: Isha is 120 minutes after Maghrib in Ramadan, 90 otherwise.
        if (s.Method == PrayerMethod.UmmAlQura && Hijri(date, 0).Month == 9) p.IshaInterval = 120;
        p.Madhab = s.Asr == AsrMethod.Hanafi ? Madhab.HANAFI : Madhab.SHAFI;
        p.HighLatitudeRule = s.HighLatitude switch
        {
            HighLatitude.MiddleOfNight => HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
            HighLatitude.SeventhOfNight => HighLatitudeRule.SEVENTH_OF_THE_NIGHT,
            HighLatitude.TwilightAngle => HighLatitudeRule.TWILIGHT_ANGLE,
            _ => Math.Abs(s.Location?.Latitude ?? 0) > 48 ? HighLatitudeRule.SEVENTH_OF_THE_NIGHT : HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
        };
        var a = s.SafeAdjustments;
        p.Adjustments = new PrayerAdjustments(a[0], a[1], a[2], a[3], a[4], a[5]);
        return p;
    }

    private static readonly UmAlQuraCalendar UmmAlQura = new();

    /// <summary>Umm al-Qura Hijri date (.NET's built-in calendar), shifted by the user's ±days.</summary>
    public static HijriDate Hijri(DateOnly date, int offsetDays)
    {
        var d = date.AddDays(offsetDays).ToDateTime(TimeOnly.MinValue);
        return new HijriDate(UmmAlQura.GetDayOfMonth(d), UmmAlQura.GetMonth(d), UmmAlQura.GetYear(d));
    }

    /// <summary>A sensible default by country; the user always confirms or changes it.</summary>
    public static (PrayerMethod, AsrMethod) Suggested(string country) => country.ToUpperInvariant() switch
    {
        "SA" or "YE" or "BH" or "OM" => (PrayerMethod.UmmAlQura, AsrMethod.Standard),
        "EG" or "SY" or "LB" or "IQ" or "SD" or "LY" or "JO" or "PS" => (PrayerMethod.Egyptian, AsrMethod.Standard),
        "PK" or "IN" or "BD" or "AF" => (PrayerMethod.Karachi, AsrMethod.Hanafi),
        "US" or "CA" => (PrayerMethod.NorthAmerica, AsrMethod.Standard),
        "AE" => (PrayerMethod.Dubai, AsrMethod.Standard),
        "KW" => (PrayerMethod.Kuwait, AsrMethod.Standard),
        "QA" => (PrayerMethod.Qatar, AsrMethod.Standard),
        "SG" or "MY" or "ID" or "BN" => (PrayerMethod.Singapore, AsrMethod.Standard),
        "TR" => (PrayerMethod.Turkey, AsrMethod.Hanafi),
        "GB" or "IE" => (PrayerMethod.MoonsightingCommittee, AsrMethod.Standard),
        _ => (PrayerMethod.MuslimWorldLeague, AsrMethod.Standard),
    };
}
