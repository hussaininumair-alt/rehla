using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Rehla.Core;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Helpers;

/// <summary>The right-click menus used everywhere a Surah, recording or reciter appears.</summary>
public static class Menus
{
    private static MenuFlyoutItem Item(string text, string glyph, Action click)
    {
        var i = new MenuFlyoutItem { Text = text, Icon = new FontIcon { Glyph = glyph } };
        i.Click += (_, _) => click();
        return i;
    }

    /// <summary>Builds the menu each time it opens, so favourites, downloads and playlists are always current.</summary>
    private static MenuFlyout Dynamic(Action<IList<MenuFlyoutItemBase>> build)
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) => { m.Items.Clear(); build(m.Items); };
        return m;
    }

    /// <summary>A Surah with whichever recording the listener prefers.</summary>
    public static MenuFlyout ForSurah(int surah) => Dynamic(items =>
    {
        var rec = Preferred(surah);
        if (rec != null) AddTrackItems(items, [new Track(rec.Id, surah)], showSurah: false, showReciter: false);
        items.Add(Item("Read", Glyphs.Read, () => Nav.To(Route.Reader(surah))));
        items.Add(new MenuFlyoutSeparator());
        var fav = Library.FavouriteSurahs.Contains(surah);
        items.Add(Item(fav ? "Remove from favourites" : "Add to favourites", fav ? Glyphs.HeartFill : Glyphs.Heart, () => Library.SetFavouriteSurah(surah, !fav)));
        items.Add(Item("Go to Surah", Glyphs.Info, () => Nav.To(Route.Surah(surah))));
    });

    public static MenuFlyout ForTrack(Track t, bool showSurah = true, bool showReciter = true, Action<IList<MenuFlyoutItemBase>>? extra = null) => Dynamic(items =>
    {
        AddTrackItems(items, [t], showSurah, showReciter);
        extra?.Invoke(items);
    });

    public static MenuFlyout ForTracks(Func<IReadOnlyList<Track>> tracks) => Dynamic(items => AddTrackItems(items, tracks(), false, false));

    public static void AddTrackItems(IList<MenuFlyoutItemBase> items, IReadOnlyList<Track> tracks, bool showSurah, bool showReciter)
    {
        if (tracks.Count == 0) return;
        items.Add(Item("Play", Glyphs.Play, () => _ = Player.PlayAsync(tracks)));
        items.Add(Item("Play next", Glyphs.PlayNext, () => _ = Player.PlayNextAsync(tracks)));
        items.Add(Item("Add to queue", Glyphs.Queue, () => _ = Player.AddToQueueAsync(tracks)));
        items.Add(PlaylistSubmenu(tracks));
        items.Add(new MenuFlyoutSeparator());

        if (tracks.Count == 1)
        {
            var t = tracks[0];
            var fav = Library.FavouriteTracks.Contains(t);
            items.Add(Item(fav ? "Remove from favourites" : "Favourite this recitation", fav ? Glyphs.HeartFill : Glyphs.Heart, () => Library.SetFavouriteTrack(t, !fav)));
        }
        if (tracks.All(t => Downloads.CanDownload(t.RecordingId)))
        {
            var done = tracks.All(t => Downloads.LocalFile(t) != null);
            items.Add(done
                ? Item(tracks.Count == 1 ? "Remove download" : "Remove downloads", Glyphs.Delete, () => Downloads.Remove(tracks))
                : Item("Download", Glyphs.Download, () => _ = DownloadAsync(tracks)));
        }
        if (tracks.Count == 1)
        {
            var t = tracks[0];
            items.Add(Item("Read along", Glyphs.Read, () => Nav.To(Route.Reader(t.SurahId))));
            if (showSurah) items.Add(Item("Go to Surah", Glyphs.Info, () => Nav.To(Route.Surah(t.SurahId))));
            if (showReciter && Catalog.Recording(t.RecordingId) is { } r) items.Add(Item("Go to reciter", Glyphs.Person, () => Nav.To(Route.Reciter(r.ReciterId))));
        }
    }

    public static async Task DownloadAsync(IReadOnlyList<Track> tracks)
    {
        try
        {
            var n = await Downloads.EnqueueAsync(tracks);
            Messages.Show(n == 0 ? "Already downloaded" : n == 1 ? "Downloading" : $"Downloading {n} Surahs");
        }
        catch (Exception e) when (e is HttpRequestException or TaskCanceledException) { Messages.Show("Couldn't start the download. Check your connection.", true); }
    }

    public static MenuFlyoutSubItem PlaylistSubmenu(IReadOnlyList<Track> tracks)
    {
        var sub = new MenuFlyoutSubItem { Text = "Add to playlist", Icon = new FontIcon { Glyph = Glyphs.Playlist } };
        sub.Items.Add(Item("New playlist…", Glyphs.Add, () => _ = NewPlaylistAsync(tracks)));
        var lists = Library.Playlists;
        if (lists.Count > 0) sub.Items.Add(new MenuFlyoutSeparator());
        foreach (var p in lists)
            sub.Items.Add(Item(p.Name, Glyphs.Playlist, () => { Library.AddToPlaylist(p.Id, tracks); Messages.Show($"Added to {p.Name}"); }));
        return sub;
    }

    public static async Task<Playlist?> NewPlaylistAsync(IReadOnlyList<Track>? tracks = null)
    {
        var name = await Ui.Prompt("New playlist", "Name", "", "Create");
        if (name == null) return null;
        var p = Library.CreatePlaylist(name, tracks);
        Messages.Show(tracks is { Count: > 0 } ? $"Added to {p.Name}" : $"Created {p.Name}");
        return p;
    }

    public static MenuFlyout ForReciter(Reciter r) => Dynamic(items =>
    {
        var rec = r.Recordings.FirstOrDefault(x => x.RiwayahKey == Curation.Hafs && x.IsComplete) ?? r.Recordings.FirstOrDefault();
        if (rec != null)
        {
            var all = rec.Surahs.Select(s => new Track(rec.Id, s)).ToList();
            items.Add(Item("Play all", Glyphs.Play, () => _ = Player.PlayAsync(all)));
            items.Add(Item("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(all.OrderBy(_ => Random.Shared.Next()).ToList())));
            items.Add(new MenuFlyoutSeparator());
        }
        var fav = Library.FavouriteReciters.Contains(r.Id);
        items.Add(Item(fav ? "Remove from favourites" : "Add to favourites", fav ? Glyphs.HeartFill : Glyphs.Heart, () => Library.SetFavouriteReciter(r.Id, !fav)));
        var isDefault = rec != null && Settings.Value.DefaultRecordingId == rec.Id;
        if (rec != null && !isDefault)
            items.Add(Item("Make default reciter", Glyphs.Star, () => { Settings.Update(s => s with { DefaultRecordingId = rec.Id }); Messages.Show($"{r.NameEn} is now your default reciter"); }));
        items.Add(Item("Go to reciter", Glyphs.Person, () => Nav.To(Route.Reciter(r.Id))));
    });
}

/// <summary>Segoe Fluent Icons code points.</summary>
public static class Glyphs
{
    public const string Play = "", Pause = "", Next = "", Previous = "", Shuffle = "", Repeat = "", RepeatOne = "",
        PlayNext = "", Queue = "", Playlist = "", Add = "", Heart = "", HeartFill = "", Download = "",
        Delete = "", Read = "", Info = "", Person = "", Star = "", Volume = "", Mute = "", Speed = "",
        Sleep = "", Home = "", Explore = "", Library = "", Prayer = "", Search = "", More = "",
        Copy = "", TextSize = "", Globe = "", Location = "", Bell = "", Ringer = "", Pin = "", Edit = "",
        Clock = "", Up = "", DownArrow = "", Refresh = "", Folder = "", Close = "", Back = "", Forward = "",
        Check = "", Pause2 = "", Error = "", History = "", Settings = "", MoreVertical = "", Chevron = "", Rewind = "", FastForward = "", Sliders = "", Headphones = "", ChevronDown = "", Translate = "", Follow = "";
}
