using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

public sealed class SurahView(int id) : View
{
    private string _filter = "";
    private ContentControl _list = new();
    private bool _typing;

    public override Watch Watches => Watch.Catalog | Watch.Library | Watch.Downloads;
    public override bool Paused => _typing;

    public override UIElement Build()
    {
        _list = new ContentControl { HorizontalContentAlignment = HorizontalAlignment.Stretch };
        var s = Surahs.Get(id)!;
        var hero = Parts.Hero(Art.Surah(s, wide: true), s.NameArabic, $"{s.Id}. {s.NameSimple}",
            $"{s.NameTranslated} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)} · Revelation order {s.RevelationOrder}");

        var preferred = Preferred(id);
        var play = new SplitButton
        {
            Content = Ui.Row(8, Ui.Icon(Glyphs.Play), new TextBlock { Text = "Play" }),
            Flyout = PlayWith(s),
            IsEnabled = preferred != null,
        };
        ToolTipService.SetToolTip(play, preferred == null ? "Reciters haven't loaded" : $"Play with {Catalog.Reciter(preferred.ReciterId)?.NameEn}");
        play.Click += (_, _) => { if (Preferred(id) is { } r) _ = Player.PlayAsync([new Track(r.Id, id)], resume: true); };

        var actions = Parts.Actions(
            play,
            Ui.Button("Read", Glyphs.Read, () => Nav.To(Route.Reader(id))),
            Parts.FavouriteToggle(Library.FavouriteSurahs.Contains(id), v => Library.SetFavouriteSurah(id, v)),
            Parts.MoreButton(Menus.ForSurah(id)));

        var filter = new TextBox { PlaceholderText = "Filter reciters", Width = 260, Text = _filter, Margin = new Thickness(0, 0, 0, 8) };
        filter.TextChanged += (_, _) => { _filter = filter.Text; _typing = true; Fill(); };
        filter.LostFocus += (_, _) => _typing = false;
        Fill();

        var neighbours = Ui.Row(8,
            id > 1 ? Ui.Button($"{id - 1}. {Surahs.Get(id - 1)!.NameSimple}", Glyphs.Back, () => Nav.To(Route.Surah(id - 1))) : null,
            id < 114 ? Ui.Button($"{id + 1}. {Surahs.Get(id + 1)!.NameSimple}", Glyphs.Forward, () => Nav.To(Route.Surah(id + 1))) : null);
        neighbours.Margin = new Thickness(0, 24, 0, 0);

        return Page(hero, actions, Ui.Header("Recitations"), filter, _list, neighbours);
    }

    /// <summary>Favourite reciters first, then the featured list.</summary>
    private static MenuFlyout PlayWith(Surah s)
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) =>
        {
            m.Items.Clear();
            var favs = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>();
            var featured = Collection.Featured.Reciters(Catalog.Reciters);
            foreach (var r in favs.Concat(featured).DistinctBy(r => r.Id).Take(14))
            {
                var rec = r.Recordings.FirstOrDefault(x => x.Has(s.Id) && x.RiwayahKey == Curation.Hafs) ?? r.Recordings.FirstOrDefault(x => x.Has(s.Id));
                if (rec == null) continue;
                var i = new MenuFlyoutItem { Text = r.NameEn };
                i.Click += (_, _) => _ = Player.PlayAsync([new Track(rec.Id, s.Id)], resume: true);
                m.Items.Add(i);
            }
        };
        return m;
    }

    private void Fill()
    {
        var q = _filter.Trim();
        var favs = Library.FavouriteReciters;
        var featured = Collection.Featured.Reciters(Catalog.Reciters).Select(r => r.Id).ToList();
        var defaultId = Settings.Value.DefaultRecordingId;
        var tracks = Catalog.Reciters
            .Where(r => q.Length == 0 || r.Matches(q))
            .SelectMany(r => r.Recordings.Where(x => x.Has(id)).Select(x => (r, x)))
            .OrderBy(p => p.x.Id == defaultId ? 0 : favs.Contains(p.r.Id) ? 1 : featured.Contains(p.r.Id) ? 2 : 3)
            .ThenBy(p => p.r.NameEn)
            .Take(q.Length == 0 ? 80 : 200)
            .Select(p => new Track(p.x.Id, id))
            .ToList();
        _list.Content = tracks.Count == 0
            ? Ui.Empty(Glyphs.Person, "No recitations found", Catalog.Reciters.Count == 0 ? "Reciters haven't loaded yet. Check your connection." : "Try another name.")
            : Ui.List(tracks.Select(t => Parts.TrackRow(t, () => _ = Player.PlayAsync([t], resume: true), showSurah: false)));
    }
}

public sealed class ReciterView(string id) : View
{
    private string? _recordingId;

    public override Watch Watches => Watch.Catalog | Watch.Library | Watch.Downloads;

    public override UIElement Build()
    {
        var r = Catalog.Reciter(id);
        if (r == null) return Page(Ui.Empty(Glyphs.Person, "Reciter unavailable", "This reciter is no longer offered by the audio source."));
        var rec = r.Recordings.FirstOrDefault(x => x.Id == _recordingId)
                  ?? r.Recordings.FirstOrDefault(x => x.Id == Settings.Value.DefaultRecordingId)
                  ?? r.Recordings.FirstOrDefault(x => x.RiwayahKey == Curation.Hafs && x.IsComplete)
                  ?? r.Recordings[0];
        _recordingId = rec.Id;
        var tracks = rec.Surahs.Order().Select(s => new Track(rec.Id, s)).ToList();

        var styles = string.Join(", ", r.Styles.Select(Fmt.Style));
        var hero = Parts.Hero(Art.Reciter(r.Id, wide: true), r.NameAr, r.NameEn,
            $"{(r.Recordings.Count == 1 ? "1 recording" : $"{r.Recordings.Count} recordings")} · {styles} · {rec.Provider.DisplayName()}", 52);

        UIElement? picker = null;
        if (r.Recordings.Count > 1)
        {
            var combo = new ComboBox { Header = "Recording", MinWidth = 320, ItemsSource = r.Recordings.Select(x => $"{x.Label(false)} · {x.Surahs.Count} Surahs").ToList() };
            combo.SelectedIndex = r.Recordings.ToList().IndexOf(rec);
            combo.SelectionChanged += (_, _) => { _recordingId = r.Recordings[combo.SelectedIndex].Id; Nav.Refresh(); };
            picker = combo;
        }

        var canDownload = Downloads.CanDownload(rec.Id);
        var isDefault = Settings.Value.DefaultRecordingId == rec.Id;
        var more = new MenuFlyout();
        var makeDefault = new MenuFlyoutItem { Text = isDefault ? "Your default reciter" : "Make default reciter", Icon = new FontIcon { Glyph = Glyphs.Star }, IsEnabled = !isDefault };
        makeDefault.Click += (_, _) => { Settings.Update(s => s with { DefaultRecordingId = rec.Id }); Messages.Show($"{r.NameEn} is now your default reciter"); };
        more.Items.Add(makeDefault);
        more.Items.Add(Menus.PlaylistSubmenu(tracks));
        if (canDownload)
        {
            var all = new MenuFlyoutItem { Text = $"Download all {tracks.Count}", Icon = new FontIcon { Glyph = Glyphs.Download } };
            all.Click += async (_, _) =>
            {
                if (await Ui.Dialog($"Download {tracks.Count} Surahs?", Ui.Wrap("A complete recitation is usually 1 to 3 GB. Downloads continue while Rehla is open.", null), "Download") == ContentDialogResult.Primary)
                    await Menus.DownloadAsync(tracks);
            };
            more.Items.Add(all);
        }
        else more.Items.Add(new MenuFlyoutItem { Text = "This source is for streaming only", IsEnabled = false });

        var actions = Parts.Actions(
            Ui.Button("Play all", Glyphs.Play, () => _ = Player.PlayAsync(tracks), accent: true),
            Ui.Button("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(tracks.OrderBy(_ => Random.Shared.Next()).ToList())),
            Parts.FavouriteToggle(Library.FavouriteReciters.Contains(r.Id), v => Library.SetFavouriteReciter(r.Id, v)),
            Parts.MoreButton(more));

        var rows = tracks.Select((t, i) =>
        {
            var s = Surahs.Get(t.SurahId)!;
            var row = Parts.TrackRow(t, () => _ = Player.PlayAsync(tracks, i, resume: true), showReciter: false);
            // Number and Arabic name read better than artwork in a long list.
            row.Children.RemoveAt(0);
            var badge = Ui.Badge(s.Id.ToString());
            row.Children.Insert(0, badge);
            return row;
        });

        return Page(hero, actions, picker, Ui.Header($"{tracks.Count} Surahs"), Ui.List(rows));
    }
}
