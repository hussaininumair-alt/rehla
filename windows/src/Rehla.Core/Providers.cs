using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;

namespace Rehla.Core;

public interface IAudioProvider
{
    ProviderId Id { get; }
    Task<IReadOnlyList<Reciter>> FetchCatalogueAsync(CancellationToken ct = default);
    Task<string> AudioUrlAsync(Recording recording, int surah, CancellationToken ct = default);
}

/// <summary>MP3Quran.net API v3. Audio lives at {server}{NNN}.mp3 (verified against the live CDN).</summary>
public sealed class Mp3QuranProvider(HttpClient http) : IAudioProvider
{
    public const string Base = "https://www.mp3quran.net/api/v3";
    public ProviderId Id => ProviderId.Mp3Quran;

    /// <summary>Personal offline listening in app storage; never re-hosted. Confirm with MP3Quran before a commercial release.</summary>
    private const DownloadPolicy Policy = DownloadPolicy.PersonalOffline;

    public async Task<IReadOnlyList<Reciter>> FetchCatalogueAsync(CancellationToken ct = default)
    {
        var en = http.GetStringAsync($"{Base}/reciters?language=eng", ct);
        var ar = http.GetStringAsync($"{Base}/reciters?language=ar", ct);
        var types = http.GetStringAsync($"{Base}/moshaf?language=eng", ct);
        await Task.WhenAll(en, ar, types);
        return Map(en.Result, ar.Result, types.Result);
    }

    public Task<string> AudioUrlAsync(Recording recording, int surah, CancellationToken ct = default) =>
        Task.FromResult(recording.Server + surah.ToString("000") + ".mp3");

    public IReadOnlyList<Reciter> Map(string enJson, string arJson, string typesJson)
    {
        var en = JsonSerializer.Deserialize<RecitersDto>(enJson, Json.Options)?.Reciters ?? [];
        var ar = (JsonSerializer.Deserialize<RecitersDto>(arJson, Json.Options)?.Reciters ?? []).ToDictionary(r => r.Id);
        var styleIdByType = (JsonSerializer.Deserialize<MoshafTypesDto>(typesJson, Json.Options)?.Riwayat ?? [])
            .GroupBy(t => t.Id).ToDictionary(g => g.Key, g => g.First().MoshafId);
        var result = new List<Reciter>();
        foreach (var r in en)
        {
            ar.TryGetValue(r.Id, out var arR);
            var arMoshaf = (arR?.Moshaf ?? []).GroupBy(m => m.Id).ToDictionary(g => g.Key, g => g.First());
            var reciterId = $"mp3quran:{r.Id}";
            var recs = new List<Recording>();
            foreach (var m in r.Moshaf)
            {
                var surahs = (m.SurahList ?? "").Split(',').Select(s => int.TryParse(s.Trim(), out var n) ? n : 0)
                    .Where(n => n is >= 1 and <= 114).Distinct().Order().ToList();
                if (surahs.Count == 0 || string.IsNullOrWhiteSpace(m.Server)) continue;
                var labelEn = m.Name.Trim();
                var labelAr = arMoshaf.TryGetValue(m.Id, out var am) && !string.IsNullOrWhiteSpace(am.Name) ? am.Name.Trim() : labelEn;
                recs.Add(new Recording(
                    $"mp3quran:{r.Id}:{m.Id}", reciterId, ProviderId.Mp3Quran, m.Id.ToString(),
                    $"mp3quran-rw-{m.RewayaId}", CleanRiwayahEn(Before(labelEn)), Before(labelAr).Trim(),
                    (styleIdByType.TryGetValue(m.MoshafType, out var sid) ? sid : 0) switch
                    {
                        1 => RecitationStyle.Murattal, 2 => RecitationStyle.Mujawwad, 3 => RecitationStyle.Muallim, _ => RecitationStyle.Other,
                    },
                    CleanStyleEn(After(labelEn)), After(labelAr), surahs,
                    m.Server.Trim().EndsWith('/') ? m.Server.Trim() : m.Server.Trim() + "/", Policy));
            }
            if (recs.Count > 0) result.Add(new Reciter(reciterId, Squash(r.Name), Squash(arR?.Name ?? ""), recs));
        }
        return result;
    }

    private static string Before(string s) { var i = s.IndexOf(" - ", StringComparison.Ordinal); return i < 0 ? s : s[..i]; }
    private static string After(string s) { var i = s.IndexOf(" - ", StringComparison.Ordinal); return i < 0 ? "" : s[(i + 3)..].Trim(); }
    private static string Squash(string s) => Regex.Replace(s, @"\s+", " ").Trim();

    /// <summary>"Rewayat Hafs A'n Assem" → "Hafs an Assem". Wording only; never changes which riwayah.</summary>
    public static string CleanRiwayahEn(string s) => Squash(s.Trim().Replace("Rewayat ", "").Replace(" A'n ", " an "));
    public static string CleanStyleEn(string s) => s switch
    {
        "Almusshaf Al Mojawwad" => "Mujawwad",
        "Almusshaf Al Mo'lim" => "Muallim (teaching)",
        _ => s,
    };

    private sealed record RecitersDto(List<ReciterDto> Reciters);
    private sealed record ReciterDto(int Id, string Name, List<MoshafDto> Moshaf);
    private sealed record MoshafDto(
        int Id, string Name, string Server,
        [property: JsonPropertyName("moshaf_type")] int MoshafType,
        [property: JsonPropertyName("rewaya_id")] int RewayaId,
        [property: JsonPropertyName("surah_list")] string? SurahList);
    private sealed record MoshafTypesDto(List<MoshafTypeDto> Riwayat);
    private sealed record MoshafTypeDto(int Id, [property: JsonPropertyName("moshaf_id")] int MoshafId);
}

/// <summary>Quran.com chapter recitations, attached to the matching MP3Quran reciter by a hand-checked table.</summary>
public sealed class QuranComProvider(HttpClient http) : IAudioProvider
{
    public const string Base = "https://api.quran.com/api/v4";
    public const string HafsKey = "mp3quran-rw-1";
    public ProviderId Id => ProviderId.QuranCom;

    public static readonly IReadOnlyDictionary<int, int> SameReciter = new Dictionary<int, int>
    {
        [97] = 92, [1] = 51, [2] = 51, [3] = 54, [4] = 4, [5] = 89, [6] = 118, [12] = 118, [10] = 31, [7] = 123, [9] = 112,
    };
    /// <summary>168: children's repetition track; 173: duplicate streaming copy of 7.</summary>
    public static readonly ISet<int> Excluded = new HashSet<int> { 168, 173 };

    private readonly Dictionary<string, Dictionary<int, string>> _urls = new();
    private readonly SemaphoreSlim _lock = new(1, 1);

    public async Task<IReadOnlyList<Reciter>> FetchCatalogueAsync(CancellationToken ct = default) =>
        Map(await http.GetStringAsync($"{Base}/resources/chapter_reciters?language=en", ct));

    public IReadOnlyList<Reciter> Map(string json)
    {
        var dtos = JsonSerializer.Deserialize<RecitersDto>(json, Json.Options)?.Reciters ?? [];
        return dtos.Where(d => !Excluded.Contains(d.Id))
            .GroupBy(d => SameReciter.TryGetValue(d.Id, out var mp) ? $"mp3quran:{mp}" : $"qurancom:{d.Id}")
            .Select(g => new Reciter(g.Key, g.First().TranslatedName?.Name ?? g.First().Name, "", g.Select(d =>
            {
                var style = d.Style?.Name ?? ""; var hafs = string.Equals(d.Qirat?.Name, "Hafs", StringComparison.OrdinalIgnoreCase);
                return new Recording($"qurancom:{d.Id}", g.Key, ProviderId.QuranCom, d.Id.ToString(),
                    hafs ? HafsKey : $"qurancom-q-{d.Qirat?.Name}", hafs ? "Hafs an Assem" : d.Qirat?.Name ?? "", hafs ? "حفص عن عاصم" : d.Qirat?.Name ?? "",
                    style.ToLowerInvariant() switch { "murattal" => RecitationStyle.Murattal, "mujawwad" => RecitationStyle.Mujawwad, "muallim" => RecitationStyle.Muallim, _ => RecitationStyle.Other },
                    style, style.ToLowerInvariant() switch { "murattal" => "مرتل", "mujawwad" => "مجود", "muallim" => "معلم", _ => style },
                    Enumerable.Range(1, 114).ToList(), "", DownloadPolicy.StreamOnly);
            }).ToList()))
            .ToList();
    }

    public async Task<string> AudioUrlAsync(Recording recording, int surah, CancellationToken ct = default)
    {
        await _lock.WaitAsync(ct);
        try
        {
            if (!_urls.TryGetValue(recording.ProviderRecordingId, out var files))
            {
                var json = await http.GetStringAsync($"{Base}/chapter_recitations/{recording.ProviderRecordingId}", ct);
                files = (JsonSerializer.Deserialize<AudioFilesDto>(json, Json.Options)?.AudioFiles ?? []).ToDictionary(f => f.ChapterId, f => f.AudioUrl);
                _urls[recording.ProviderRecordingId] = files;
            }
            return files.TryGetValue(surah, out var url) ? url : throw new InvalidOperationException($"No audio for Surah {surah}");
        }
        finally { _lock.Release(); }
    }

    private sealed record Named(string Name);
    private sealed record ReciterDto(int Id, string Name, Named? Style, Named? Qirat, [property: JsonPropertyName("translated_name")] Named? TranslatedName);
    private sealed record RecitersDto(List<ReciterDto> Reciters);
    private sealed record AudioFileDto([property: JsonPropertyName("chapter_id")] int ChapterId, [property: JsonPropertyName("audio_url")] string AudioUrl);
    private sealed record AudioFilesDto([property: JsonPropertyName("audio_files")] List<AudioFileDto> AudioFiles);
}
