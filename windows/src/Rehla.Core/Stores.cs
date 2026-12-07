namespace Rehla.Core;

public enum ThemeMode { System, Dark, Light }
public enum RepeatSetting { Off, All, One }

public sealed record AppSettings(
    string UserName = "",
    ThemeMode Theme = ThemeMode.System,
    string? DefaultRecordingId = null,
    double PlaybackSpeed = 1.0,
    bool AutoplayNext = true,
    RepeatSetting Repeat = RepeatSetting.Off,
    double Volume = 0.8,
    bool AutoDownloadFavourites = false,
    double ArabicSize = 30,
    int[]? Translations = null,
    bool FollowAudio = true,
    int? LastSurah = null,
    int LastVerse = 1,
    PrayerSettings? Prayer = null,
    bool OnboardingDone = false)
{
    public int[] SafeTranslations => Translations ?? [QuranService.Saheeh];
    public PrayerSettings SafePrayer => Prayer ?? new PrayerSettings();
}

/// <summary>Preferences as one JSON file. Every change is saved immediately and raises <see cref="Changed"/>.</summary>
public sealed class SettingsStore(AppPaths paths)
{
    private readonly string _file = paths.File("settings.json");
    private AppSettings? _value;
    public event EventHandler<AppSettings>? Changed;
    public AppSettings Value => _value ??= Json.Read<AppSettings>(_file) ?? new AppSettings();

    public void Update(Func<AppSettings, AppSettings> change)
    {
        lock (_file) { _value = change(Value); Json.Write(_file, _value); }
        Changed?.Invoke(this, _value);
    }
}

public sealed record Playlist(long Id, string Name, List<Track> Items, DateTimeOffset UpdatedAt);
public sealed record HistoryEntry(Track Track, DateTimeOffset PlayedAt);
public sealed record Progress(Track Track, long PositionMs, long DurationMs, DateTimeOffset UpdatedAt);

/// <summary>Favourites, playlists, listening history and per-track progress.</summary>
public sealed class LibraryStore(AppPaths paths)
{
    private readonly string _file = paths.File("library.json");
    private Data? _data;
    private Data D => _data ??= Json.Read<Data>(_file) ?? new Data();
    public event EventHandler? Changed;

    public IReadOnlyList<string> FavouriteReciters => D.FavouriteReciters;
    public IReadOnlyList<int> FavouriteSurahs => D.FavouriteSurahs;
    public IReadOnlyList<Track> FavouriteTracks => D.FavouriteTracks;
    public IReadOnlyList<Playlist> Playlists => D.Playlists.OrderByDescending(p => p.UpdatedAt).ToList();
    public Progress? LastProgress => D.Progress.Values.MaxBy(p => p.UpdatedAt);
    public Progress? ProgressFor(Track t) => D.Progress.GetValueOrDefault(t.Key);

    /// <summary>Most recent first, one entry per track.</summary>
    public IReadOnlyList<Track> Recent(int limit = 20) => D.History.OrderByDescending(h => h.PlayedAt).Select(h => h.Track).Distinct().Take(limit).ToList();
    public IReadOnlyList<HistoryEntry> History => D.History.OrderByDescending(h => h.PlayedAt).ToList();

    private void Save() { lock (_file) Json.Write(_file, D); Changed?.Invoke(this, EventArgs.Empty); }

    public void SetFavouriteReciter(string id, bool fav) { D.FavouriteReciters.Remove(id); if (fav) D.FavouriteReciters.Insert(0, id); Save(); }
    public void SetFavouriteSurah(int id, bool fav) { D.FavouriteSurahs.Remove(id); if (fav) D.FavouriteSurahs.Insert(0, id); Save(); }
    public void SetFavouriteTrack(Track t, bool fav) { D.FavouriteTracks.Remove(t); if (fav) D.FavouriteTracks.Insert(0, t); Save(); }

    public Playlist CreatePlaylist(string name, IEnumerable<Track>? tracks = null)
    {
        var p = new Playlist(D.NextId++, name.Trim(), tracks?.ToList() ?? [], DateTimeOffset.UtcNow);
        D.Playlists.Add(p); Save(); return p;
    }
    public void AddToPlaylist(long id, IEnumerable<Track> tracks) => Mutate(id, p => p with { Items = [.. p.Items, .. tracks] });
    public void RemoveFromPlaylist(long id, int index) => Mutate(id, p => p with { Items = p.Items.Where((_, i) => i != index).ToList() });
    public void MovePlaylistItem(long id, int from, int to) => Mutate(id, p =>
    {
        var items = p.Items.ToList(); if (from < 0 || from >= items.Count || to < 0 || to >= items.Count) return p;
        var x = items[from]; items.RemoveAt(from); items.Insert(to, x); return p with { Items = items };
    });
    public void RenamePlaylist(long id, string name) => Mutate(id, p => p with { Name = name.Trim() });
    public void DeletePlaylist(long id) { D.Playlists.RemoveAll(p => p.Id == id); Save(); }
    private void Mutate(long id, Func<Playlist, Playlist> f)
    {
        var i = D.Playlists.FindIndex(p => p.Id == id); if (i < 0) return;
        D.Playlists[i] = f(D.Playlists[i]) with { UpdatedAt = DateTimeOffset.UtcNow }; Save();
    }

    public void RecordPlay(Track t)
    {
        D.History.Add(new HistoryEntry(t, DateTimeOffset.UtcNow));
        D.History.RemoveAll(h => h.PlayedAt < DateTimeOffset.UtcNow.AddDays(-180));
        Save();
    }
    public void ClearHistory() { D.History.Clear(); Save(); }
    public void SaveProgress(Track t, long positionMs, long durationMs)
    {
        D.Progress[t.Key] = new Progress(t, positionMs, durationMs, DateTimeOffset.UtcNow);
        lock (_file) Json.Write(_file, D); // frequent; don't broadcast
    }

    private sealed class Data
    {
        public long NextId { get; set; } = 1;
        public List<string> FavouriteReciters { get; set; } = [];
        public List<int> FavouriteSurahs { get; set; } = [];
        public List<Track> FavouriteTracks { get; set; } = [];
        public List<Playlist> Playlists { get; set; } = [];
        public List<HistoryEntry> History { get; set; } = [];
        public Dictionary<string, Progress> Progress { get; set; } = [];
    }
}
