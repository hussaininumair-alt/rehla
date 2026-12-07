namespace Rehla.Core;

/// <summary>The reciter catalogue: cached on disk, refreshed from every provider. Reads never wait on the network.</summary>
public sealed class CatalogService(AppPaths paths, IReadOnlyList<IAudioProvider> providers)
{
    private readonly string _cache = paths.File("catalog.json");
    private readonly SemaphoreSlim _refresh = new(1, 1);
    private Dictionary<string, Recording> _recordings = new();
    private Dictionary<string, Reciter> _byId = new();

    public IReadOnlyList<Reciter> Reciters { get; private set; } = [];
    public DateTimeOffset RefreshedAt { get; private set; }
    public string? LastError { get; private set; }
    public event EventHandler? Changed;

    public Reciter? Reciter(string id) => _byId.GetValueOrDefault(id);
    public Recording? Recording(string id) => _recordings.GetValueOrDefault(id);
    public IAudioProvider Provider(ProviderId id) => providers.First(p => p.Id == id);

    public void LoadCache()
    {
        var c = Json.Read<CacheFile>(_cache);
        if (c != null) { Set(c.Reciters); RefreshedAt = c.RefreshedAt; }
    }

    public async Task RefreshIfStaleAsync(TimeSpan maxAge, CancellationToken ct = default)
    {
        if (Reciters.Count == 0 || DateTimeOffset.UtcNow - RefreshedAt > maxAge) await RefreshAsync(ct);
    }

    public async Task RefreshAsync(CancellationToken ct = default)
    {
        await _refresh.WaitAsync(ct);
        try
        {
            var merged = new Dictionary<string, (string En, string Ar, List<Recording> Recs)>();
            var any = false;
            // MP3Quran first: it owns reciter names; Quran.com attaches to them.
            foreach (var p in providers.OrderBy(p => p.Id))
            {
                try
                {
                    foreach (var r in await p.FetchCatalogueAsync(ct))
                    {
                        if (!merged.TryGetValue(r.Id, out var e)) merged[r.Id] = e = (r.NameEn, r.NameAr, []);
                        e.Recs.AddRange(r.Recordings);
                        if (string.IsNullOrWhiteSpace(e.Ar) && !string.IsNullOrWhiteSpace(r.NameAr)) merged[r.Id] = (e.En, r.NameAr, e.Recs);
                    }
                    any = true;
                }
                catch (Exception ex) when (ex is HttpRequestException or TaskCanceledException or System.Text.Json.JsonException)
                {
                    LastError = ex.Message;
                    // Keep this provider's previously cached recordings.
                    foreach (var r in Reciters)
                        foreach (var rec in r.Recordings.Where(x => x.Provider == p.Id))
                        {
                            if (!merged.TryGetValue(r.Id, out var e)) merged[r.Id] = e = (r.NameEn, r.NameAr, []);
                            e.Recs.Add(rec);
                        }
                }
            }
            if (!any) return;
            LastError = null;
            var list = merged.Select(kv => new Reciter(kv.Key, kv.Value.En, kv.Value.Ar, kv.Value.Recs.OrderBy(Order).ToList())).ToList();
            Set(list);
            RefreshedAt = DateTimeOffset.UtcNow;
            Json.Write(_cache, new CacheFile(list, RefreshedAt));
        }
        finally { _refresh.Release(); }
    }

    /// <summary>Hafs Murattal first, then other Hafs, then other riwayat; MP3Quran before Quran.com.</summary>
    private static (int, int, int, int) Order(Recording r) => (r.RiwayahKey == Curation.Hafs ? 0 : 1, (int)r.Style, (int)r.Provider, -r.Surahs.Count);

    private void Set(IReadOnlyList<Reciter> list)
    {
        Reciters = list.OrderBy(r => r.NameEn, StringComparer.OrdinalIgnoreCase).ToList();
        _byId = Reciters.ToDictionary(r => r.Id);
        _recordings = Reciters.SelectMany(r => r.Recordings).ToDictionary(r => r.Id);
        Changed?.Invoke(this, EventArgs.Empty);
    }

    /// <summary>The recording to use when the user plays a Surah without choosing: default, favourites, featured, anyone.</summary>
    public Recording? Preferred(int surah, string? defaultRecordingId, IEnumerable<string> favouriteReciters)
    {
        if (defaultRecordingId != null && Recording(defaultRecordingId) is { } d && d.Has(surah)) return d;
        foreach (var id in favouriteReciters)
            if (Reciter(id)?.Recordings.FirstOrDefault(x => x.Has(surah)) is { } f) return f;
        return Curation.Match(Reciters, Curation.Featured).SelectMany(r => r.Recordings).FirstOrDefault(x => x.Has(surah))
            ?? Reciters.SelectMany(r => r.Recordings).FirstOrDefault(x => x.Has(surah));
    }

    public Task<string> AudioUrlAsync(Recording r, int surah, CancellationToken ct = default) => Provider(r.Provider).AudioUrlAsync(r, surah, ct);

    private sealed record CacheFile(List<Reciter> Reciters, DateTimeOffset RefreshedAt);
}
