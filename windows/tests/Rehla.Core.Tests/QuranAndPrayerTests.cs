using System.Text.Json;
using Rehla.Core;
using Xunit;
using Xunit.Abstractions;

namespace Rehla.Core.Tests;

public class QuranTests
{
    private readonly QuranService _quran;
    public QuranTests() { var p = Fx.Paths(); _quran = new QuranService(p, new SurahRepository(p), new HttpClient()); }

    [Fact] public void BundledTextHasEveryVerse()
    {
        Assert.Equal(6236, Enumerable.Range(1, 114).Sum(s => _quran.Verses(s).Count));
        Assert.Equal("قل هو الله احد", Search.Normalize(_quran.Verses(112)[0].Arabic));
        Assert.Equal(110, _quran.Verses(18).Count);
    }

    [Fact] public void BundledTranslationsLineUp()
    {
        Assert.StartsWith("Say,", _quran.Translation(QuranService.Saheeh, 112)![0]);
        Assert.Equal("شروع الله کا نام لے کر جو بڑا مہربان نہایت رحم والا ہے", _quran.Translation(QuranService.Jalandhari, 1)![0]);
    }

    [Fact] public void PauseMarksStayWithTheirWord() =>
        Assert.EndsWith("عِوَجَاۜ", QuranService.ForDisplay(_quran.Verses(18)[0].Arabic));

    [Fact] public void AyahMarker() => Assert.Equal("۝١١٠", QuranService.AyahMarker(110));

    [Fact] public void JuzDataIsComplete()
    {
        var p = Fx.Paths(); var s = new SurahRepository(p);
        Assert.Equal(30, s.Juz.Count); Assert.Equal((2, 142), (s.Juz[1].Surah, s.Juz[1].Verse)); Assert.Equal(78, s.Juz[29].Surah);
    }

    [Fact] public void VerseAtUsesTimings()
    {
        var t = new List<VerseTiming> { new(0, 0, 5000), new(1, 5000, 9000), new(2, 9000, 12000) };
        Assert.Null(VerseTimingService.VerseAt(t, 100)); Assert.Equal(1, VerseTimingService.VerseAt(t, 6000)); Assert.Equal(2, VerseTimingService.VerseAt(t, 20000));
    }
}

/// <summary>Cross-checks the .NET Adhan port against AlAdhan for 6 cities × 6 methods × 3 seasons (shared fixtures).</summary>
public class PrayerTests(ITestOutputHelper output)
{
    private sealed record Ref(string Name, double Lat, double Lng, string Tz, int Method, int School, string Date, Dictionary<string, string> Times, H Hijri);
    private sealed record H(int Day, int Month, int Year);
    private static readonly List<Ref> Refs = JsonSerializer.Deserialize<List<Ref>>(Fx.Read("aladhan_reference.json"), Json.Options)!;

    private static PrayerSettings Settings(Ref r) => new(new SavedLocation(r.Lat, r.Lng, r.Name),
        r.Method switch { 4 => PrayerMethod.UmmAlQura, 3 => PrayerMethod.MuslimWorldLeague, 1 => PrayerMethod.Karachi, 2 => PrayerMethod.NorthAmerica, 5 => PrayerMethod.Egyptian, _ => PrayerMethod.Turkey },
        r.School == 1 ? AsrMethod.Hanafi : AsrMethod.Standard, HighLatitude.TwilightAngle);

    private static DateOnly Date(string d) => DateOnly.ParseExact(d, "dd-MM-yyyy");

    [Fact] public void TimesAgreeWithAlAdhanWithinThreeMinutes()
    {
        var failures = new List<string>(); var worst = 0.0;
        foreach (var r in Refs)
        {
            var zone = TimeZoneInfo.FindSystemTimeZoneById(r.Tz);
            var day = PrayerCalculator.Day(Settings(r), Date(r.Date), zone)!;
            foreach (var (p, at) in day.Times)
            {
                var theirs = TimeOnly.Parse(r.Times[p.ToString()][..5]);
                var diff = Math.Abs((TimeOnly.FromDateTime(at.DateTime) - theirs).TotalMinutes);
                diff = Math.Min(diff, 1440 - diff);
                worst = Math.Max(worst, diff);
                if (diff > 3) failures.Add($"{r.Name} {r.Date} {p}: ours={at:HH:mm} aladhan={theirs:HH:mm}");
            }
        }
        output.WriteLine($"Worst difference vs AlAdhan: {worst:F1} min over {Refs.Count * 6} times");
        Assert.Empty(failures);
    }

    [Fact] public void HijriIsWithinADayOfAlAdhan()
    {
        foreach (var r in Refs)
        {
            var h = PrayerCalculator.Hijri(Date(r.Date), 0);
            var same = h.Year == r.Hijri.Year && h.Month == r.Hijri.Month && Math.Abs(h.Day - r.Hijri.Day) <= 1;
            Assert.True(same || Math.Abs(h.Day - r.Hijri.Day) >= 28, $"{r.Date}: ours={h} aladhan={r.Hijri}");
        }
    }

    [Fact] public void NextPrayerRollsOverToTomorrowsFajr()
    {
        var r = Refs.First(x => x.Name == "makkah"); var zone = TimeZoneInfo.FindSystemTimeZoneById(r.Tz);
        var late = new DateTimeOffset(2026, 12, 2, 23, 30, 0, TimeSpan.FromHours(3));
        var next = PrayerCalculator.Next(Settings(r), late, zone)!.Value;
        Assert.Equal(PrayerName.Fajr, next.Prayer);
        Assert.Equal(3, TimeZoneInfo.ConvertTime(next.At, zone).Day);
    }
}
