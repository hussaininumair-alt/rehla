using System.Text.Json;
using System.Text.RegularExpressions;

namespace Rehla.Core;

public enum TranslationLanguage { English, Urdu }
public sealed record TranslationInfo(int Id, TranslationLanguage Language, string Name, bool Bundled);
public sealed record Verse(int Surah, int Number, string Arabic);

/// <summary>Surah and Juz metadata, bundled from the Quran.com API.</summary>
public sealed class SurahRepository
{
    public SurahRepository(AppPaths paths)
    {
        All = JsonSerializer.Deserialize<List<SurahDto>>(File.ReadAllText(Path.Combine(paths.DataDir, "surahs.json")), Json.Options)!
            .Select(d => new Surah(d.Id, d.NameArabic, d.NameSimple, d.NameTranslated,
                d.RevelationPlace.Equals("madinah", StringComparison.OrdinalIgnoreCase) ? Revelation.Madinah : Revelation.Makkah, d.RevelationOrder, d.VersesCount))
            .ToList();
        if (All.Count != 114) throw new InvalidDataException("Surah metadata is incomplete");
        Juz = JsonSerializer.Deserialize<List<JuzDto>>(File.ReadAllText(Path.Combine(paths.DataDir, "juz.json")), Json.Options)!
            .Select(j => new Juz(j.Juz, j.Surah, j.Verse, j.Verses)).ToList();
    }
    public IReadOnlyList<Surah> All { get; }
    public IReadOnlyList<Juz> Juz { get; }
    public Surah? Get(int id) => id is >= 1 and <= 114 ? All[id - 1] : null;

    private sealed record SurahDto(int Id, string NameArabic, string NameSimple, string NameTranslated, string RevelationPlace, int RevelationOrder, int VersesCount);
    private sealed record JuzDto(int Juz, int Surah, int Verse, int Verses);
}

/// <summary>Uthmani text and translations. Arabic and two translations ship with the app; others download on request.</summary>
public sealed class QuranService(AppPaths paths, SurahRepository surahs, HttpClient http)
{
    public const int TotalVerses = 6236, Saheeh = 20, Jalandhari = 234;
    public static readonly IReadOnlyList<TranslationInfo> Catalog =
    [
        new(Saheeh, TranslationLanguage.English, "Saheeh International", true),
        new(85, TranslationLanguage.English, "M.A.S. Abdel Haleem", false),
        new(84, TranslationLanguage.English, "Mufti Taqi Usmani", false),
        new(19, TranslationLanguage.English, "M. Pickthall", false),
        new(Jalandhari, TranslationLanguage.Urdu, "فتح محمد جالندھری", true),
        new(54, TranslationLanguage.Urdu, "مولانا محمد جوناگڑھی", false),
        new(97, TranslationLanguage.Urdu, "سید ابوالاعلیٰ مودودی", false),
    ];

    private readonly Dictionary<int, string[]> _cache = new();
    private string[]? _arabic;
    private int[]? _offsets;

    private string[] Arabic => _arabic ??= ReadList(Path.Combine(paths.DataDir, "quran", "uthmani.json"));
    private int[] Offsets => _offsets ??= BuildOffsets();

    private int[] BuildOffsets()
    {
        var o = new int[115];
        for (var s = 2; s <= 114; s++) o[s] = o[s - 1] + surahs.Get(s - 1)!.VersesCount;
        return o;
    }

    public IReadOnlyList<Verse> Verses(int surah)
    {
        var s = surahs.Get(surah); if (s == null) return [];
        var start = Offsets[surah];
        return Enumerable.Range(0, s.VersesCount).Select(i => new Verse(surah, i + 1, Arabic[start + i])).ToList();
    }

    public bool IsAvailable(int id) => Catalog.FirstOrDefault(c => c.Id == id) is { } i && (i.Bundled || File.Exists(DownloadedPath(id)));

    public IReadOnlyList<string>? Translation(int id, int surah)
    {
        var all = Load(id); var s = surahs.Get(surah);
        if (all == null || s == null) return null;
        return new ArraySegment<string>(all, Offsets[surah], s.VersesCount);
    }

    private string[]? Load(int id)
    {
        lock (_cache)
        {
            if (_cache.TryGetValue(id, out var c)) return c;
            var info = Catalog.FirstOrDefault(x => x.Id == id); if (info == null) return null;
            var path = info.Bundled ? Path.Combine(paths.DataDir, "quran", $"tr_{id}.json") : DownloadedPath(id);
            if (!File.Exists(path)) return null;
            var t = ReadList(path);
            if (t.Length != TotalVerses) return null;
            return _cache[id] = t;
        }
    }

    public async Task<bool> DownloadAsync(int id, CancellationToken ct = default)
    {
        try
        {
            using var doc = JsonDocument.Parse(await http.GetStringAsync($"https://api.quran.com/api/v4/quran/translations/{id}", ct));
            var lines = doc.RootElement.GetProperty("translations").EnumerateArray().Select(e => CleanTranslation(e.GetProperty("text").GetString() ?? "")).ToArray();
            if (lines.Length != TotalVerses || lines.Any(string.IsNullOrWhiteSpace)) return false;
            Json.Write(DownloadedPath(id), lines);
            return true;
        }
        catch (Exception e) when (e is HttpRequestException or TaskCanceledException or JsonException or KeyNotFoundException) { return false; }
    }

    private string DownloadedPath(int id) => Path.Combine(paths.Translations, $"{id}.json");
    private static string[] ReadList(string path) => JsonSerializer.Deserialize<string[]>(File.ReadAllText(path))!;

    public static string CleanTranslation(string t) =>
        Regex.Replace(Regex.Replace(Regex.Replace(t, "<sup[^>]*>.*?</sup>", ""), "<[^>]+>", ""), @"\s+", " ").Trim();

    public static string ArabicNumber(int n) => string.Concat(n.ToString().Select(c => "٠١٢٣٤٥٦٧٨٩"[c - '0']));

    /// <summary>End-of-ayah sign with the verse number, drawn as one ornament by Quran fonts.</summary>
    public static string AyahMarker(int n) => "۝" + ArabicNumber(n);

    /// <summary>Attaches pause marks (U+06D6–U+06DC) to the preceding word, where the mushaf shows them. Display only.</summary>
    public static string ForDisplay(string arabic) => Regex.Replace(arabic, " (?=[ۖ-ۜ])", "");
}

public sealed record VerseTiming(int Verse, long StartMs, long EndMs);

/// <summary>Per-verse timings from MP3Quran's ayat_timing API and Quran.com's segments, cached on disk.</summary>
public sealed class VerseTimingService(AppPaths paths, HttpClient http, CatalogService catalog)
{
    private readonly Dictionary<string, IReadOnlyList<VerseTiming>?> _memory = new();
    private Dictionary<string, int>? _mp3Reads;

    public static int? VerseAt(IReadOnlyList<VerseTiming> t, long positionMs) =>
        t.LastOrDefault(x => x.StartMs <= positionMs) is { Verse: > 0 } v ? v.Verse : null;

    public async Task<IReadOnlyList<VerseTiming>?> TimingsAsync(string recordingId, int surah, CancellationToken ct = default)
    {
        var key = $"{recordingId.Replace(':', '_')}_{surah}";
        lock (_memory) if (_memory.TryGetValue(key, out var m)) return m;
        var file = Path.Combine(paths.Timings, key + ".json");
        var result = Json.Read<List<VerseTiming>>(file);
        if (result == null && catalog.Recording(recordingId) is { } rec)
        {
            try { result = await FetchAsync(rec, surah, ct); } catch (Exception e) when (e is HttpRequestException or TaskCanceledException or JsonException) { }
            if (result is { Count: > 0 }) Json.Write(file, result);
        }
        lock (_memory) _memory[key] = result;
        return result;
    }

    private async Task<List<VerseTiming>?> FetchAsync(Recording rec, int surah, CancellationToken ct)
    {
        if (rec.Provider == ProviderId.Mp3Quran)
        {
            _mp3Reads ??= JsonDocument.Parse(await http.GetStringAsync($"{Mp3QuranProvider.Base}/ayat_timing/reads", ct)).RootElement.EnumerateArray()
                .GroupBy(e => e.GetProperty("folder_url").GetString()!.TrimEnd('/') + "/").ToDictionary(g => g.Key, g => g.First().GetProperty("id").GetInt32());
            if (!_mp3Reads.TryGetValue(rec.Server.TrimEnd('/') + "/", out var read)) return null;
            using var doc = JsonDocument.Parse(await http.GetStringAsync($"{Mp3QuranProvider.Base}/ayat_timing?surah={surah}&read={read}", ct));
            return doc.RootElement.EnumerateArray().Select(e => new VerseTiming(e.GetProperty("ayah").GetInt32(),
                e.GetProperty("start_time").GetInt64(), e.GetProperty("end_time").GetInt64())).ToList();
        }
        using var qc = JsonDocument.Parse(await http.GetStringAsync($"{QuranComProvider.Base}/chapter_recitations/{rec.ProviderRecordingId}/{surah}?segments=true", ct));
        return qc.RootElement.GetProperty("audio_file").GetProperty("timestamps").EnumerateArray()
            .Select(e => new VerseTiming(int.Parse(e.GetProperty("verse_key").GetString()!.Split(':')[1]),
                e.GetProperty("timestamp_from").GetInt64(), e.GetProperty("timestamp_to").GetInt64())).ToList();
    }
}
