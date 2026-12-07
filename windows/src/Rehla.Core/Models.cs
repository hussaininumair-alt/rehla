namespace Rehla.Core;

public enum Revelation { Makkah, Madinah }

public sealed record Surah(int Id, string NameArabic, string NameSimple, string NameTranslated, Revelation Revelation, int RevelationOrder, int VersesCount)
{
    public bool IsMakki => Revelation == Revelation.Makkah;
}

public sealed record Juz(int Number, int Surah, int Verse, int Verses);

public enum ProviderId { Mp3Quran, QuranCom }

public static class ProviderIds
{
    public static string Key(this ProviderId p) => p == ProviderId.Mp3Quran ? "mp3quran" : "qurancom";
    public static string DisplayName(this ProviderId p) => p == ProviderId.Mp3Quran ? "MP3Quran.net" : "Quran.com (Quran Foundation)";
}

/// <summary>What a provider permits for offline use. A stream URL alone never implies download rights.</summary>
public enum DownloadPolicy { PersonalOffline, StreamOnly }

public enum RecitationStyle { Murattal, Mujawwad, Muallim, Other }

/// <summary>A complete recording set ("moshaf") by one reciter in one riwayah and style, as the provider labels it.</summary>
public sealed record Recording(
    string Id, string ReciterId, ProviderId Provider, string ProviderRecordingId,
    string RiwayahKey, string RiwayahEn, string RiwayahAr, RecitationStyle Style,
    string LabelEn, string LabelAr, IReadOnlyList<int> Surahs, string Server, DownloadPolicy DownloadPolicy)
{
    public bool IsComplete => Surahs.Count == 114;
    public bool Has(int surah) => Surahs.Contains(surah);
    public string Label(bool arabic) => string.Join(" · ", new[] { arabic ? LabelAr : LabelEn, arabic ? RiwayahAr : RiwayahEn }
        .Where(s => !string.IsNullOrWhiteSpace(s)).Distinct());
}

public sealed record Reciter(string Id, string NameEn, string NameAr, IReadOnlyList<Recording> Recordings)
{
    public string Name(bool arabic) => arabic ? (string.IsNullOrWhiteSpace(NameAr) ? NameEn : NameAr) : (string.IsNullOrWhiteSpace(NameEn) ? NameAr : NameEn);
    public IEnumerable<RecitationStyle> Styles => Recordings.Select(r => r.Style).Distinct();
    public IEnumerable<string> Riwayat => Recordings.Select(r => r.RiwayahKey).Distinct();
    public int SurahCount => Recordings.SelectMany(r => r.Surahs).Distinct().Count();

    /// <summary>First letter of the family name, skipping honorifics and the definite article.</summary>
    public string ArabicInitial
    {
        get
        {
            var words = NameAr.Split(' ', StringSplitOptions.RemoveEmptyEntries).Where(w => w != "شيخ" && w != "الشيخ").ToList();
            var w = words.LastOrDefault() ?? NameEn;
            if (w.StartsWith("ال") && w.Length > 2) w = w[2..];
            return w.Length > 0 ? w[..1] : "";
        }
    }
}

/// <summary>One playable item: a Surah from a specific recording.</summary>
public readonly record struct Track(string RecordingId, int SurahId)
{
    public string Key => $"{RecordingId}|{SurahId}";
    public static Track? FromKey(string key)
    {
        var i = key.LastIndexOf('|');
        if (i <= 0 || !int.TryParse(key[(i + 1)..], out var s)) return null;
        return new Track(key[..i], s);
    }
}
