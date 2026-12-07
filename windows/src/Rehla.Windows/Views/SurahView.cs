using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>A Surah: banner, centred title, Play and Read, then "Choose a reciter".</summary>
public sealed class SurahView(int id) : View
{
    private string _filter = "";
    private ContentControl _list = new();
    private bool _typing;

    public override Watch Watches => Watch.Catalog | Watch.Library | Watch.Downloads | Watch.Settings;
    public override bool Paused => _typing;

    public override UIElement Build()
    {
        _list = new ContentControl { HorizontalContentAlignment = HorizontalAlignment.Stretch };
        var s = Surahs.Get(id)!;
        var preferred = Preferred(id);
        var reciterName = preferred == null ? null : Catalog.Reciter(preferred.ReciterId)?.NameEn;

        var fav = Library.FavouriteSurahs.Contains(id);
        var top = Ui.Columns((Ui.Star, null), (Ui.Auto, Ui.Ghost(fav ? Glyphs.HeartFill : Glyphs.Heart, fav ? "Remove from favourites" : "Add to favourites", () => Library.SetFavouriteSurah(id, !fav), 20)),
            (Ui.Auto, Ui.Kebab(Menus.ForSurah(id))));

        var title = Ui.Col(4,
            Centre(Ui.T(s.NameSimple, "DisplayText")),
            Centre(Ui.T(s.NameTranslated, "BodyLarge")),
            Centre(Ui.T($"Surah {s.Id} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}", "SecondaryText")));
        title.Margin = new Thickness(0, 22, 0, 18);

        var play = Ui.Primary("Play", Glyphs.Play, () => { if (Preferred(id) is { } r) _ = Player.PlayAsync([new Track(r.Id, id)], resume: true); });
        play.IsEnabled = preferred != null;
        var actions = Ui.Row(12, play, Ui.Outline("Read", Glyphs.Read, () => Nav.To(Route.Reader(id))));
        actions.HorizontalAlignment = HorizontalAlignment.Center;
        var with = Centre(Ui.T(reciterName ?? "Reciters are loading", "MetaText"));
        with.Margin = new Thickness(0, 10, 0, 0);

        var count = Catalog.Reciters.Sum(r => r.Recordings.Count(x => x.Has(id)));
        var header = Ui.Row(10, Ui.T("Choose a reciter", "SectionTitle"), Ui.T(count.ToString(), "SectionTitle"));
        ((TextBlock)header.Children[1]).Foreground = Ui.Res<Microsoft.UI.Xaml.Media.Brush>("RehlaText3Brush");
        var filter = new TextBox { PlaceholderText = "Filter reciters", Text = _filter, FontSize = 15, Padding = new Thickness(16, 11, 16, 11), CornerRadius = new CornerRadius(16), Margin = new Thickness(0, 0, 0, 8) };
        filter.TextChanged += (_, _) => { _filter = filter.Text; _typing = true; Fill(); };
        filter.LostFocus += (_, _) => _typing = false;
        Fill();

        var neighbours = Ui.Columns(
            (Ui.Star, id > 1 ? Ui.Outline($"{Surahs.Get(id - 1)!.NameSimple}", Glyphs.Back, () => Nav.To(Route.Surah(id - 1))) : null),
            (Ui.Auto, id < 114 ? Ui.Outline($"{Surahs.Get(id + 1)!.NameSimple}", Glyphs.Forward, () => Nav.To(Route.Surah(id + 1))) : null));
        neighbours.Margin = new Thickness(0, 28, 0, 0);

        return Narrow(900, top, Parts.Banner(Art.Surah(s, wide: true), s.NameArabic, 104, 280), title, actions, with, header, filter, _list, neighbours);
    }

    private static FrameworkElement Centre(TextBlock t) { t.HorizontalAlignment = HorizontalAlignment.Center; t.TextAlignment = TextAlignment.Center; return t; }

    private void Fill()
    {
        var q = _filter.Trim();
        var favs = Library.FavouriteReciters;
        var featured = Collection.Featured.Reciters(Catalog.Reciters).Select(r => r.Id).ToList();
        var defaultId = Preferred(id)?.Id;
        var tracks = Catalog.Reciters
            .Where(r => q.Length == 0 || r.Matches(q))
            .SelectMany(r => r.Recordings.Where(x => x.Has(id)).Select(x => (r, x)))
            .OrderBy(p => p.x.Id == defaultId ? 0 : favs.Contains(p.r.Id) ? 1 : featured.Contains(p.r.Id) ? 2 : 3)
            .ThenBy(p => p.r.NameEn)
            .Take(q.Length == 0 ? 80 : 240)
            .Select(p => new Track(p.x.Id, id))
            .ToList();
        _list.Content = tracks.Count == 0
            ? Ui.Empty(Glyphs.Person, "No recitations found", Catalog.Reciters.Count == 0 ? "Reciters haven't loaded yet. Check your connection." : "Try another name.")
            : Ui.List(tracks.Select(t => Parts.ReciterTrackRow(t, () => _ = Player.PlayAsync([t], resume: true), t.RecordingId == defaultId)));
    }
}

/// <summary>A reciter: banner with the initial, name in English and Arabic, recordings as chips, then the Surahs.</summary>
public sealed class ReciterView(string id) : View
{
    private string? _recordingId;

    public override Watch Watches => Watch.Catalog | Watch.Library | Watch.Downloads | Watch.Settings;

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
        var fav = Library.FavouriteReciters.Contains(r.Id);

        var top = Ui.Columns((Ui.Star, null), (Ui.Auto, Ui.Ghost(fav ? Glyphs.HeartFill : Glyphs.Heart, fav ? "Remove from favourites" : "Add to favourites", () => Library.SetFavouriteReciter(r.Id, !fav), 20)));
        if (fav && top.Children[0] is Button hb && hb.Content is FontIcon fi) fi.Foreground = Ui.Pink;

        var title = Parts.TitleBlock(r.NameEn, r.NameAr == r.NameEn ? null : r.NameAr,
            $"{(r.Recordings.Count == 1 ? "1 recording" : $"{r.Recordings.Count} recordings")} · {r.SurahCount} Surahs");

        var canDownload = Downloads.CanDownload(rec.Id);
        var actions = Parts.Actions(
            Ui.Primary("Play all", Glyphs.Play, () => _ = Player.PlayAsync(tracks)),
            canDownload ? Ui.Outline("Download all", Glyphs.Download, async () =>
            {
                if (await Ui.Dialog($"Download {tracks.Count} Surahs?", Ui.Wrap("A complete recitation is usually 1 to 3 GB. Downloads continue while Rehla is open."), "Download") == ContentDialogResult.Primary)
                    await Menus.DownloadAsync(tracks);
            }) : null,
            Ui.Outline("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(tracks.OrderBy(_ => Random.Shared.Next()).ToList())),
            Parts.MoreButton(More(r, rec, tracks)));

        UIElement? chips = null;
        if (r.Recordings.Count > 1)
        {
            var c = Ui.Chips(r.Recordings.Select(x => (x.Label(false), x.Id == rec.Id, (Action)(() => { _recordingId = x.Id; Nav.Refresh(); }))));
            chips = new ScrollViewer { Content = c, HorizontalScrollMode = ScrollMode.Enabled, HorizontalScrollBarVisibility = ScrollBarVisibility.Auto, VerticalScrollMode = ScrollMode.Disabled, Padding = new Thickness(0, 0, 0, 10) };
        }

        var isDefault = Settings.Value.DefaultRecordingId == rec.Id;
        var useDefault = isDefault
            ? (UIElement)Ui.T("Your default reciter", "AccentText")
            : Ui.Link("Use as my default", () => { Settings.Update(s => s with { DefaultRecordingId = rec.Id }); Messages.Show($"{r.NameEn} is now your default reciter"); });
        if (useDefault is FrameworkElement ud) ud.Margin = new Thickness(-6, 6, 0, 0);
        if (isDefault && useDefault is FrameworkElement ud2) ud2.Margin = new Thickness(0, 8, 0, 4);
        var details = Ui.Col(2,
            Ui.T(rec.Label(false), "TitleMedium"),
            Ui.T($"{rec.Surahs.Count} Surahs · Source: {rec.Provider.DisplayName()}{(canDownload ? "" : " · Streaming only")}", "MetaText"),
            useDefault);
        details.Margin = new Thickness(0, 6, 0, 10);

        var rows = tracks.Select((t, i) =>
        {
            var s = Surahs.Get(t.SurahId)!;
            return (FrameworkElement)Parts.SurahTrackRow(t, () => _ = Player.PlayAsync(tracks, i, resume: true), $"{s.NameTranslated} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}");
        });

        return Narrow(900, top, Parts.Banner(Art.Reciter(r.Id, wide: true), r.ArabicInitial, 120, 260), title, actions,
            r.Recordings.Count > 1 ? Ui.T("Recordings", "MetaText") : null, chips, details, Ui.List(rows));
    }

    private static MenuFlyout More(Reciter r, Recording rec, List<Track> tracks)
    {
        var more = new MenuFlyout();
        more.Items.Add(Menus.PlaylistSubmenu(tracks));
        var q = new MenuFlyoutItem { Text = "Add all to queue", Icon = new FontIcon { Glyph = Glyphs.Queue } };
        q.Click += (_, _) => _ = Player.AddToQueueAsync(tracks);
        more.Items.Add(q);
        if (!Downloads.CanDownload(rec.Id)) more.Items.Add(new MenuFlyoutItem { Text = "This source is for streaming only", IsEnabled = false });
        return more;
    }
}
