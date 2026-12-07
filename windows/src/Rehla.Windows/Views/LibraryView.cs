using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Library, as on mobile: a list of destinations, your collections, then recently played. Each destination is its own page.</summary>
public sealed class LibraryView(string tab) : View
{
    public override Watch Watches => Watch.Library | Watch.Catalog | (tab is "home" or "downloads" ? Watch.Downloads : Watch.None);

    public override UIElement Build() => tab switch
    {
        "downloads" => Downloads_(),
        "reciters" => Sub("Favourite reciters", FavReciters()),
        "surahs" => Sub("Favourite Surahs", FavSurahs()),
        "recitations" => Sub("Favourite recitations", FavRecitations()),
        "favourites" => Sub("Favourites", Ui.Col(0, Ui.Header("Reciters"), FavReciters(), Ui.Header("Surahs"), FavSurahs(), Ui.Header("Recitations"), FavRecitations())),
        "history" => Sub("Listening history", History()),
        _ => Home(),
    };

    private static ScrollViewer Sub(string title, UIElement body)
    {
        var t = Ui.T(title, "DisplayText");
        t.Margin = new Thickness(0, 4, 0, 12);
        return Narrow(1100, t, body);
    }

    private static UIElement Home()
    {
        var title = Ui.T("Library", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 16);
        var all = Downloads.All;
        var done = all.Where(e => e.Status == DownloadStatus.Completed).ToList();
        var running = all.Count(e => e.Status is DownloadStatus.Running or DownloadStatus.Queued);
        var dl = $"{done.Count} Surahs · {Fmt.Bytes(Downloads.UsedBytes())}" + (running > 0 ? $" · {running} in progress" : "");

        Grid Dest(string glyph, string name, string sub, string key) =>
            Ui.ListRow(Ui.IconTile(glyph), name, sub, Ui.Icon(Glyphs.Chevron, 12), () => Nav.To(Route.Library(key)));
        var dests = Ui.List([
            Dest(Glyphs.Check, "Downloads", dl, "downloads"),
            Dest(Glyphs.Person, "Favourite reciters", Count(Library.FavouriteReciters.Count, "reciter"), "reciters"),
            Dest(Glyphs.Library, "Favourite Surahs", Count(Library.FavouriteSurahs.Count, "Surah"), "surahs"),
            Dest(Glyphs.HeartFill, "Favourite recitations", Count(Library.FavouriteTracks.Count, "recitation"), "recitations"),
            Dest(Glyphs.History, "Listening history", "Everything you've played", "history"),
        ]);

        var lists = Library.Playlists;
        var collections = lists.Count == 0
            ? (UIElement)Ui.Wrap("Gather recitations for a time of day or a mood. Right-click any recitation and choose Add to playlist.", "SecondaryText")
            : Ui.List(lists.Select(p => Ui.ListRow(Ui.Artwork(Art.Collection("ruled"), 56, 56, radius: 12), p.Name, Count(p.Items.Count, "recitation"),
                Ui.Kebab(Menus.ForTracks(() => p.Items)), () => Nav.To(Route.Playlist(p.Id)), Menus.ForTracks(() => p.Items))));

        var recent = Library.Recent(10).Where(t => Catalog.Recording(t.RecordingId) != null).ToList();
        return Narrow(1100, title, dests,
            Ui.Header("Your collections", () => _ = Menus.NewPlaylistAsync(), "New collection"), collections,
            recent.Count > 0 ? Ui.Header("Recently played", () => Nav.To(Route.Library("history"))) : null,
            recent.Count > 0 ? Ui.List(recent.Select(t => Parts.SurahTrackRow(t, () => _ = Player.PlayAsync([t], resume: true), showArabic: false))) : null);
    }

    private static string Count(int n, string noun) => n == 1 ? $"1 {noun}" : $"{n} {noun}s";

    private static UIElement FavReciters()
    {
        var list = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>().ToList();
        return list.Count == 0
            ? Ui.Empty(Glyphs.Person, "No favourite reciters", "Open a reciter and tap the heart.", Ui.Primary("Explore reciters", Glyphs.Explore, () => Nav.Top(Route.Explore("reciters"))))
            : Ui.Wrap(list.Select(r => (UIElement)Parts.ReciterCircle(r, 120)));
    }

    private static UIElement FavSurahs()
    {
        var list = Library.FavouriteSurahs.Select(Surahs.Get).OfType<Surah>().ToList();
        return list.Count == 0
            ? Ui.Empty(Glyphs.Library, "No favourite Surahs", "Open a Surah and tap the heart.")
            : Ui.List(list.Select(s => Parts.SurahRow(s)));
    }

    private static UIElement FavRecitations()
    {
        var tracks = Library.FavouriteTracks.Where(t => Catalog.Recording(t.RecordingId) != null).ToList();
        if (tracks.Count == 0) return Ui.Empty(Glyphs.Heart, "No favourite recitations", "Tap the heart in the player to keep a recitation here.");
        return Ui.Col(8, Ui.Primary("Play all", Glyphs.Play, () => _ = Player.PlayAsync(tracks)),
            Ui.List(tracks.Select((t, i) => Parts.SurahTrackRow(t, () => _ = Player.PlayAsync(tracks, i, resume: true)))));
    }

    private static UIElement History()
    {
        var history = Library.History.Where(h => Catalog.Recording(h.Track.RecordingId) != null).ToList();
        if (history.Count == 0) return Ui.Empty(Glyphs.History, "Nothing played yet", "Surahs you listen to appear here.");
        var clear = Ui.Outline("Clear history", Glyphs.Delete, async () =>
        {
            if (await Ui.Dialog("Clear listening history?", Ui.Wrap("Your recently played list will be emptied. Favourites, collections and downloads stay."), "Clear", destructive: true) == ContentDialogResult.Primary)
                Library.ClearHistory();
        });
        var col = Ui.Col(0, clear);
        var today = DateTime.Now.Date;
        foreach (var g in history.Take(300).GroupBy(h => h.PlayedAt.ToLocalTime().Date))
        {
            var label = g.Key == today ? "Today" : g.Key == today.AddDays(-1) ? "Yesterday" : g.Key.ToString("dddd d MMMM yyyy");
            col.Children.Add(Ui.Header(label));
            col.Children.Add(Ui.List(g.Select(h => Parts.SurahTrackRow(h.Track, () => _ = Player.PlayAsync([h.Track], resume: true),
                $"{Catalog.Reciter(Catalog.Recording(h.Track.RecordingId)!.ReciterId)?.NameEn} · {h.PlayedAt.ToLocalTime():HH:mm}", showArabic: false))));
        }
        return col;
    }

    /// <summary>Downloads, as on mobile: storage used, what's downloading, then saved Surahs grouped by recording.</summary>
    private static UIElement Downloads_()
    {
        var all = Downloads.All;
        var used = Downloads.UsedBytes();
        var title = Ui.T("Downloads", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 16);
        var open = Ui.Outline("Open folder", Glyphs.Folder, () =>
        {
            Directory.CreateDirectory(Paths.Audio);
            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo { FileName = Paths.Audio, UseShellExecute = true });
        });
        if (all.Count == 0)
            return Narrow(1100, title, Ui.Empty(Glyphs.Download, "No downloads", "Download Surahs to listen without a connection. Right-click a recitation and choose Download. Some sources are for streaming only.", open));

        long free = 0;
        try { free = new DriveInfo(Path.GetPathRoot(Paths.Root)!).AvailableFreeSpace; } catch (Exception) { }
        var bar = new ProgressBar { Maximum = Math.Max(1, used + free), Value = used, Height = 6, CornerRadius = new CornerRadius(3), Margin = new Thickness(0, 10, 0, 6) };
        var storage = Ui.Col(0, Ui.T($"{Fmt.Bytes(used)} used by Rehla", "TitleLarge"), bar,
            Ui.T(free > 0 ? $"{Fmt.Bytes(free)} free on this PC" : "", "MetaText"));

        var col = Ui.Col(0, storage, Ui.Row(10, open, Ui.Outline("Remove all", Glyphs.Delete, async () =>
        {
            if (await Ui.Dialog("Remove all downloads?", Ui.Wrap("Downloaded Surahs will be deleted from this PC. You can still stream them."), "Remove all", destructive: true) == ContentDialogResult.Primary)
                Downloads.Remove(Downloads.All.Select(e => e.Track));
        })));
        ((FrameworkElement)col.Children[1]).Margin = new Thickness(0, 14, 0, 0);

        var active = all.Where(e => e.Status != DownloadStatus.Completed).ToList();
        if (active.Count > 0)
        {
            col.Children.Add(Ui.Header("Downloading"));
            col.Children.Add(Ui.List(active.Select(ActiveRow)));
        }

        foreach (var g in all.Where(e => e.Status == DownloadStatus.Completed).GroupBy(e => e.Track.RecordingId))
        {
            var rec = Catalog.Recording(g.Key);
            var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
            var tracks = g.OrderBy(e => e.Track.SurahId).Select(e => e.Track).ToList();
            var head = Ui.Columns(
                (Ui.Auto, Ui.Avatar(reciter?.ArabicInitial ?? "", 44)),
                (Ui.Star, Ui.Col(2, Ui.T(reciter?.NameEn ?? "Recording", "TitleLarge"), Ui.T($"{rec?.Label(false)} · {Count(tracks.Count, "Surah")} · {Fmt.Bytes(g.Sum(e => e.TotalBytes))}", "MetaText"))),
                (Ui.Auto, Ui.Row(4, Ui.Link("Play", () => _ = Player.PlayAsync(tracks)), Ui.Ghost(Glyphs.Delete, "Remove these downloads", () => Downloads.Remove(tracks)))));
            head.Margin = new Thickness(0, 30, 0, 6);
            foreach (var c in head.Children.OfType<FrameworkElement>()) c.VerticalAlignment = VerticalAlignment.Center;
            col.Children.Add(head);
            col.Children.Add(Ui.List(g.OrderBy(e => e.Track.SurahId).Select(e => Ui.ListRow(Ui.Diamond(e.Track.SurahId), Surahs.Get(e.Track.SurahId)?.NameSimple ?? "", Fmt.Bytes(e.TotalBytes),
                Ui.Ghost(Glyphs.Delete, "Remove download", () => Downloads.Remove([e.Track]), 16), () => _ = Player.PlayAsync(tracks, tracks.IndexOf(e.Track), resume: true), Menus.ForTrack(e.Track)))));
        }
        return Narrow(1100, title, col);
    }

    private static Grid ActiveRow(DownloadEntry e)
    {
        var s = Surahs.Get(e.Track.SurahId);
        var reciter = Catalog.Reciter(e.ReciterId);
        var status = e.Status switch
        {
            DownloadStatus.Running => e.TotalBytes > 0 ? $"{e.Fraction:P0} · {Fmt.Bytes(e.DownloadedBytes)} / {Fmt.Bytes(e.TotalBytes)}" : "Starting",
            DownloadStatus.Queued => "Waiting",
            DownloadStatus.Paused => "Paused",
            _ => "Failed" + (e.Error != null ? $" · {e.Error}" : ""),
        };
        var trail = Ui.Row(2,
            e.Status is DownloadStatus.Running or DownloadStatus.Queued
                ? Ui.Ghost(Glyphs.Pause, "Pause", () => Downloads.Pause(e.Track), 16)
                : Ui.Ghost(Glyphs.Refresh, "Resume", () => Downloads.Resume(e.Track), 16),
            Ui.Ghost(Glyphs.Close, "Cancel", () => Downloads.Remove([e.Track]), 16));
        var row = Ui.ListRow(null, s?.NameSimple ?? "", $"{reciter?.NameEn} · {status}", trail, () => { });
        var text = (StackPanel)row.Children.First(c => c is StackPanel);
        text.Children.Add(new ProgressBar { Maximum = 1, Value = e.Fraction, IsIndeterminate = e.Status == DownloadStatus.Running && e.TotalBytes == 0, Margin = new Thickness(0, 8, 0, 0) });
        return row;
    }
}

/// <summary>A collection (playlist): banner, title, Play and Shuffle, reorderable list.</summary>
public sealed class PlaylistView(long id) : View
{
    public override Watch Watches => Watch.Library | Watch.Catalog | Watch.Downloads;

    public override UIElement Build()
    {
        var p = Library.Playlists.FirstOrDefault(x => x.Id == id);
        if (p == null) return Page(Ui.Empty(Glyphs.Playlist, "Collection deleted", "This collection no longer exists."));

        var more = new MenuFlyout();
        var rename = new MenuFlyoutItem { Text = "Rename", Icon = new FontIcon { Glyph = Glyphs.Edit } };
        rename.Click += async (_, _) => { if (await Ui.Prompt("Rename collection", "Name", p.Name, "Rename") is { } name) Library.RenamePlaylist(p.Id, name); };
        var delete = new MenuFlyoutItem { Text = "Delete collection", Icon = new FontIcon { Glyph = Glyphs.Delete } };
        delete.Click += async (_, _) =>
        {
            if (await Ui.Dialog($"Delete {p.Name}?", Ui.Wrap("The collection is removed. Downloads and favourites stay."), "Delete", destructive: true) == ContentDialogResult.Primary)
            { Library.DeletePlaylist(p.Id); Nav.Back(); }
        };
        more.Items.Add(rename); more.Items.Add(delete);

        var actions = Parts.Actions(
            Ui.Primary("Play", Glyphs.Play, () => _ = Player.PlayAsync(p.Items)),
            Ui.Outline("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(p.Items.OrderBy(_ => Random.Shared.Next()).ToList())),
            Parts.MoreButton(more));
        var head = Parts.TitleBlock(p.Name, null, p.Items.Count == 1 ? "1 recitation" : $"{p.Items.Count} recitations");
        var banner = Parts.Banner(Art.Collection("ruled", wide: true), "", height: 200);

        if (p.Items.Count == 0)
            return Narrow(900, banner, head, actions, Ui.Empty(Glyphs.Playlist, "This collection is empty", "Right-click any recitation and choose Add to playlist."));

        var indexOf = new Dictionary<object, int>();
        var rows = p.Items.Select((t, i) =>
        {
            var row = Parts.SurahTrackRow(t, () => _ = Player.PlayAsync(p.Items, i, resume: true), extra: items =>
            {
                items.Add(new MenuFlyoutSeparator());
                var remove = new MenuFlyoutItem { Text = "Remove from collection", Icon = new FontIcon { Glyph = Glyphs.Delete } };
                remove.Click += (_, _) => Library.RemoveFromPlaylist(p.Id, i);
                items.Add(remove);
                if (i > 0) { var up = new MenuFlyoutItem { Text = "Move up", Icon = new FontIcon { Glyph = Glyphs.Up } }; up.Click += (_, _) => Library.MovePlaylistItem(p.Id, i, i - 1); items.Add(up); }
                if (i < p.Items.Count - 1) { var down = new MenuFlyoutItem { Text = "Move down", Icon = new FontIcon { Glyph = Glyphs.DownArrow } }; down.Click += (_, _) => Library.MovePlaylistItem(p.Id, i, i + 1); items.Add(down); }
            });
            indexOf[row] = i;
            return row;
        }).ToList();
        var list = Ui.List(rows, reorder: true);
        list.DragItemsCompleted += (_, e) =>
        {
            if (e.Items.FirstOrDefault() is { } item && indexOf.TryGetValue(item, out var from))
                Library.MovePlaylistItem(p.Id, from, list.Items.IndexOf(item));
        };
        return Narrow(900, banner, head, actions, Ui.T("Drag to reorder. Right-click for more.", "MetaText"), list);
    }
}
