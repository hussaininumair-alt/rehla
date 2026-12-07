using Rehla.Core;
using Xunit;

namespace Rehla.Core.Tests;

/// <summary>Provider mapping over real API responses captured on 2026-12-02 (shared with the Android tests).</summary>
public class CatalogTests
{
    private static Reciter ById(int id) => Fx.Mp3Catalog.First(r => r.Id == $"mp3quran:{id}");

    [Fact] public void WholeCatalogueIsMapped()
    {
        Assert.True(Fx.Mp3Catalog.Count >= 240);
        var recs = Fx.Mp3Catalog.SelectMany(r => r.Recordings).ToList();
        Assert.True(recs.Count >= 295);
        Assert.All(recs, r =>
        {
            Assert.NotEmpty(r.Surahs); Assert.All(r.Surahs, s => Assert.InRange(s, 1, 114));
            Assert.StartsWith("https://", r.Server); Assert.EndsWith("/", r.Server);
            Assert.False(string.IsNullOrWhiteSpace(r.RiwayahEn)); Assert.False(string.IsNullOrWhiteSpace(r.RiwayahAr));
        });
        Assert.All(Fx.Mp3Catalog, r => { Assert.False(string.IsNullOrWhiteSpace(r.NameEn)); Assert.False(string.IsNullOrWhiteSpace(r.NameAr)); });
    }

    [Fact] public void RiwayahAndStyleComeFromTheProvider()
    {
        var husary = ById(118);
        Assert.Equal("محمود خليل الحصري", husary.NameAr);
        var riwayat = husary.Recordings.Select(r => r.RiwayahEn).ToHashSet();
        Assert.Contains("Hafs an Assem", riwayat); Assert.Contains("Warsh an Nafi'", riwayat); Assert.Contains("Qalon an Nafi'", riwayat);
        var minshawi = ById(112);
        Assert.Contains(RecitationStyle.Muallim, minshawi.Styles);
        var dated = minshawi.Recordings.Single(r => r.LabelEn.Contains("1387"));
        Assert.Equal(RecitationStyle.Other, dated.Style);
    }

    [Fact] public async Task AudioUrlMatchesTheLiveCdn()
    {
        var hafs = ById(123).Recordings.First(r => r.RiwayahKey == Curation.Hafs);
        var p = new Mp3QuranProvider(new HttpClient());
        Assert.Equal("https://cdn.mp3quran.net/audio/mishary-alafasy/r1/018.mp3", await p.AudioUrlAsync(hafs, 18));
    }

    [Fact] public void QuranComAttachesToTheRightReciters()
    {
        var mapped = new QuranComProvider(new HttpClient()).Map(Fx.Read("qurancom_chapter_reciters.json"));
        var basit = mapped.Single(r => r.Id == "mp3quran:51");
        Assert.Equal(new[] { RecitationStyle.Mujawwad, RecitationStyle.Murattal }.Order(), basit.Styles.Order());
        Assert.DoesNotContain(mapped.SelectMany(r => r.Recordings), r => r.ProviderRecordingId is "168" or "173");
        Assert.All(mapped.SelectMany(r => r.Recordings), r => Assert.Equal(DownloadPolicy.StreamOnly, r.DownloadPolicy));
        foreach (var id in QuranComProvider.SameReciter.Values) Assert.Contains(Fx.Mp3Catalog, r => r.Id == $"mp3quran:{id}");
    }

    [Fact] public void FeaturedListResolvesAgainstTheLiveCatalogue()
    {
        var featured = Curation.Match(Fx.Mp3Catalog, Curation.Featured);
        var missing = Curation.Featured.Where(n => featured.All(r => Search.Normalize(r.NameAr) != Search.Normalize(n))).ToList();
        Assert.Equal(new[] { "محمود الخالدي" }, missing);
        Assert.Equal(27, featured.Count);
    }
}

public class SearchTests
{
    private static readonly Surah Fatiha = new(1, "الفاتحة", "Al-Fatihah", "The Opener", Revelation.Makkah, 5, 7);
    private static readonly Surah Kahf = new(18, "الكهف", "Al-Kahf", "The Cave", Revelation.Makkah, 69, 110);
    private static readonly Surah Ikhlas = new(112, "الإخلاص", "Al-Ikhlas", "The Sincerity", Revelation.Makkah, 22, 4);

    [Fact] public void SurahSearchToleratesSpellingAndScript()
    {
        Assert.True(Fatiha.Matches("fatiha")); Assert.True(Fatiha.Matches("الفاتحه")); Assert.True(Fatiha.Matches("opener"));
        Assert.True(Kahf.Matches("18")); Assert.True(Ikhlas.Matches("اخلاص")); Assert.True(Ikhlas.Matches("ikhlaas"));
        Assert.False(Kahf.Matches("fatiha"));
    }

    [Fact] public void ReciterSearchWorksInBothLanguages()
    {
        var r = new Reciter("mp3quran:123", "Mishary Alafasi", "مشاري العفاسي", []);
        Assert.True(r.Matches("alafasy")); Assert.True(r.Matches("العفاسى")); Assert.False(r.Matches("sudais"));
        Assert.Equal("ع", r.ArabicInitial);
    }

    [Fact] public void TrackKeysRoundTrip() => Assert.Equal(new Track("mp3quran:123:5", 18), Track.FromKey(new Track("mp3quran:123:5", 18).Key));
}
