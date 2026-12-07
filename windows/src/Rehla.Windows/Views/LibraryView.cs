using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

public sealed class LibraryView(string tab) : View
{
    private string _tab = tab;
    private ContentControl _body = new();

    public override Watch Watches => Watch.Library | Watch.Catalog | (_tab == "downloads" ? Watch.Downloads : Watch.None);

    public override UIElement Build()
    {
        _body = new ContentControl { HorizontalContentAlignment = HorizontalAlignment.Stretch };
        var bar = new SelectorBar();
        foreach (var (key, label) in new[] { ("favourites", "Favourites"), ("playlists", "Playlists"), ("downloads", "Downloads"), ("history", "History") })
            bar.Items.Add(new SelectorBarItem { Text = label, Tag = key, IsSelected = key == _tab });
        bar.SelectionChanged += (s, _) => { _tab = (string)s.SelectedItem.Tag; Nav.Refresh(); };
        var title = Ui.T("Library", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 4);
        _body.Content = _tab switch { "playlists" => Playlists(), "downloads" => DownloadsTab(), "history" => History(), _ => Favourites() };
        _body.Margin = new Thickness(0, 8, 0, 0);
        return Page(title, bar, _body);
    }

    private static UIElement Favourites()
    {
        var reciters = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>().ToList();
        var surahs = Library.FavouriteSurahs.Select(Surahs.Get).OfType<Surah>().ToList();
        var tracks = Library.FavouriteTracks.Where(t => Catalog.Recording(t.RecordingId) != null).ToList();
        if (reciters.Count + surahs.Count + tracks.Count == 0)
            return Ui.Empty(Glyphs.Heart, "Nothing saved yet", "Right-click any Surah, reciter or recitation and choose Add to favourites.",
                Ui.Button("Explore reciters", Glyphs.Explore, () => Nav.Top(Route.Explore("reciters")), accent: true));
        return Ui.Col(0,
            reciters.Count > 0 ? Ui.Header("Reciters") : null,
            reciters.Count > 0 ? Ui.Shelf(reciters.Select(r => Parts.ReciterTile(r))) : null,
            surahs.Count > 0 ? Ui.Header("Surahs") : null,
            surahs.Count > 0 ? Ui.Shelf(surahs.Select(s => Parts.SurahTile(s))) : null,
            tracks.Count > 0 ? Ui.Header("Recitations", () => _ = Player.PlayAsync(tracks), "Play all") : null,
            tracks.Count > 0 ? Ui.List(tracks.Select((t, i) => Parts.TrackRow(t, () => _ = Player.PlayAsync(tracks, i, resume: true)))) : null);
    }

    private static UIElement Playlists()
    {
        var lists = Library.Playlists;
        var create = Ui.Button("New playlist", Glyphs.Add, () => _ = Menus.NewPlaylistAsync(), accent: true);
        if (lists.Count == 0)
            return Ui.Empty(Glyphs.Playlist, "No playlists yet", "Make one here, or right-click any recitation and choose Add to playlist.", create);
        create.Margin = new Thickness(0, 8, 0, 8);
        return Ui.Col(0, create, Ui.Wrap(lists.Select(p => (UIElement)HomeView.PlaylistTile(p))));
    }

    private static UIElement DownloadsTab()
    {
        var all = Downloads.All;
        var open = Ui.Button("Open folder", Glyphs.Folder, () =>
        {
            Directory.CreateDirectory(Paths.Audio);
            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo { FileName = Paths.Audio, UseShellExecute = true });
        });
        if (all.Count == 0)
            return Ui.Empty(Glyphs.Download, "No downloads", "Download Surahs to listen without a connection. Right-click a recitation and choose Download. Some sources are for streaming only.", open);

        var done = all.Count(e => e.Status == DownloadStatus.Completed);
        var summary = Ui.Columns(
            (Ui.Star, Ui.T($"{done} downloaded · {Fmt.Bytes(Downloads.UsedBytes())}", "SecondaryText")),
            (Ui.Auto, Ui.Row(8, open, Ui.Button("Remove all", Glyphs.Delete, async () =>
            {
                if (await Ui.Dialog("Remove all downloads?", Ui.Wrap("Downloaded Surahs will be deleted from this PC. You can still stream them.", null), "Remove all", destructive: true) == ContentDialogResult.Primary)
                    Downloads.Remove(Downloads.All.Select(e => e.Track));
            }))));
        summary.Margin = new Thickness(0, 8, 0, 8);

        var rows = all.Select(e =>
        {
            var s = Surahs.Get(e.Track.SurahId);
            var reciter = Catalog.Reciter(e.ReciterId);
            var status = e.Status switch
            {
                DownloadStatus.Completed => Fmt.Bytes(e.TotalBytes),
                DownloadStatus.Running => e.TotalBytes > 0 ? $"{e.Fraction:P0} of {Fmt.Bytes(e.TotalBytes)}" : "Starting",
                DownloadStatus.Queued => "Waiting",
                DownloadStatus.Paused => "Paused",
                _ => "Failed" + (e.Error != null ? $" · {e.Error}" : ""),
            };
            var trail = Ui.Row(4);
            if (e.Status is DownloadStatus.Running or DownloadStatus.Queued)
            {
                trail.Children.Add(new ProgressBar { Width = 120, Maximum = 1, Value = e.Fraction, IsIndeterminate = e.TotalBytes == 0, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 8, 0) });
                trail.Children.Add(Ui.IconButton(Glyphs.Pause, "Pause", () => Downloads.Pause(e.Track)));
            }
            else if (e.Status is DownloadStatus.Paused or DownloadStatus.Failed)
                trail.Children.Add(Ui.IconButton(Glyphs.Refresh, "Resume", () => Downloads.Resume(e.Track)));
            trail.Children.Add(Ui.IconButton(Glyphs.Delete, "Remove", () => Downloads.Remove([e.Track])));
            var lead = s == null ? null : Ui.Artwork(Art.Surah(s), 44, 44, s.NameArabic, 11, 6);
            return Ui.ListRow(lead, $"{s?.NameSimple} · {reciter?.NameEn}", status, trail,
                () => { if (e.Status == DownloadStatus.Completed) _ = Player.PlayAsync([e.Track], resume: true); }, Menus.ForTrack(e.Track));
        });
        return Ui.Col(0, summary, Ui.List(rows));
    }

    private static UIElement History()
    {
        var history = Library.History.Where(h => Catalog.Recording(h.Track.RecordingId) != null).ToList();
        if (history.Count == 0)
            return Ui.Empty(Glyphs.History, "Nothing played yet", "Surahs you listen to appear here.");
        var clear = Ui.Button("Clear history", Glyphs.Delete, async () =>
        {
            if (await Ui.Dialog("Clear listening history?", Ui.Wrap("Your recently played list will be emptied. Favourites, playlists and downloads stay.", null), "Clear", destructive: true) == ContentDialogResult.Primary)
                Library.ClearHistory();
        });
        clear.Margin = new Thickness(0, 8, 0, 0);
        var col = Ui.Col(0, clear);
        var today = DateTime.Now.Date;
        foreach (var g in history.Take(300).GroupBy(h => h.PlayedAt.ToLocalTime().Date))
        {
            var label = g.Key == today ? "Today" : g.Key == today.AddDays(-1) ? "Yesterday" : g.Key.ToString("dddd d MMMM yyyy");
            col.Children.Add(Ui.Header(label));
            col.Children.Add(Ui.List(g.Select(h => Parts.TrackRow(h.Track, () => _ = Player.PlayAsync([h.Track], resume: true)))));
        }
        return col;
    }
}

public sealed class PlaylistView(long id) : View
{
    public override Watch Watches => Watch.Library | Watch.Catalog | Watch.Downloads;

    public override UIElement Build()
    {
        var p = Library.Playlists.FirstOrDefault(x => x.Id == id);
        if (p == null) return Page(Ui.Empty(Glyphs.Playlist, "Playlist deleted", "This playlist no longer exists."));
        var first = p.Items.Select(t => Surahs.Get(t.SurahId)).FirstOrDefault(s => s != null);
        var hero = Parts.Hero(first != null ? Art.Surah(first, wide: true) : Art.Collection("grooves", wide: true), first?.NameArabic ?? "", p.Name,
            p.Items.Count == 1 ? "1 Surah" : $"{p.Items.Count} Surahs", 48, 200);

        var actions = Parts.Actions(
            Ui.Button("Play", Glyphs.Play, () => _ = Player.PlayAsync(p.Items), accent: true),
            Ui.Button("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(p.Items.OrderBy(_ => Random.Shared.Next()).ToList())),
            Ui.Button("Rename", Glyphs.Edit, async () =>
            {
                if (await Ui.Prompt("Rename playlist", "Name", p.Name, "Rename") is { } name) Library.RenamePlaylist(p.Id, name);
            }),
            Ui.Button("Delete", Glyphs.Delete, async () =>
            {
                if (await Ui.Dialog($"Delete {p.Name}?", Ui.Wrap("The playlist is removed. Downloads and favourites stay.", null), "Delete", destructive: true) == ContentDialogResult.Primary)
                {
                    Library.DeletePlaylist(p.Id); Nav.Back();
                }
            }));

        if (p.Items.Count == 0)
            return Page(hero, actions, Ui.Empty(Glyphs.Playlist, "This playlist is empty", "Right-click any recitation and choose Add to playlist."));

        var indexOf = new Dictionary<object, int>();
        var rows = p.Items.Select((t, i) =>
        {
            var row = Parts.TrackRow(t, () => _ = Player.PlayAsync(p.Items, i, resume: true), extra: items =>
            {
                items.Add(new MenuFlyoutSeparator());
                var remove = new MenuFlyoutItem { Text = "Remove from playlist", Icon = new FontIcon { Glyph = Glyphs.Delete } };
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
        var hint = Ui.T("Drag to reorder. Right-click for more.", "MetaText");
        return Page(hero, actions, hint, list);
    }
}
