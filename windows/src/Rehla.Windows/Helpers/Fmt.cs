using Rehla.Core;

namespace Rehla.Windows.Helpers;

public static class Fmt
{
    public static string Duration(TimeSpan t) => t.TotalHours >= 1 ? t.ToString(@"h\:mm\:ss") : t.ToString(@"m\:ss");
    public static string Time(DateTimeOffset t, bool h24) => t.ToString(h24 ? "HH:mm" : "h:mm tt");
    public static string Bytes(long b) => b >= 1L << 30 ? $"{b / (double)(1L << 30):0.0} GB" : $"{b / (double)(1L << 20):0} MB";
    public static string Until(TimeSpan t) => t.TotalHours >= 1 ? $"in {(int)t.TotalHours}h {t.Minutes}m" : t.TotalMinutes >= 1 ? $"in {t.Minutes}m" : "now";
    public static string Revelation(Surah s) => s.IsMakki ? "Makki" : "Madani";
    public static string Verses(int n) => n == 1 ? "1 verse" : $"{n} verses";
    public static string Style(RecitationStyle s) => s switch
    {
        RecitationStyle.Mujawwad => "Mujawwad", RecitationStyle.Muallim => "Mu'allim (teaching)", RecitationStyle.Murattal => "Murattal", _ => "Other",
    };

    public static readonly string[] HijriMonths =
        ["Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah"];
    public static string Hijri(HijriDate h) => $"{h.Day} {HijriMonths[Math.Clamp(h.Month - 1, 0, 11)]} {h.Year} AH";

    public static string Method(PrayerMethod m) => m switch
    {
        PrayerMethod.UmmAlQura => "Umm al-Qura, Makkah",
        PrayerMethod.MuslimWorldLeague => "Muslim World League",
        PrayerMethod.Egyptian => "Egyptian General Authority",
        PrayerMethod.Karachi => "University of Islamic Sciences, Karachi",
        PrayerMethod.NorthAmerica => "ISNA (North America)",
        PrayerMethod.Dubai => "Dubai",
        PrayerMethod.Kuwait => "Kuwait",
        PrayerMethod.Qatar => "Qatar",
        PrayerMethod.Singapore => "Singapore",
        PrayerMethod.Turkey => "Diyanet, Türkiye",
        PrayerMethod.MoonsightingCommittee => "Moonsighting Committee",
        _ => m.ToString(),
    };
}
