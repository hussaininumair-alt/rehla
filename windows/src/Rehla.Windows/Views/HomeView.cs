using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

public sealed class HomeView : View
{
    public override Watch Watches => Watch.Library | Watch.Catalog;

    public override UIElement Build()
    {
        var s = Settings.Value;
        var greeting = string.IsNullOrWhiteSpace(s.UserName) ? "Assalamu alaikum" : $"Assalamu alaikum, {s.UserName.Trim()}";
        var today = DateOnly.FromDateTime(DateTime.Now);
        var hijri = Fmt.Hijri(PrayerCalculator.Hijri(today, s.SafePrayer.HijriOffsetDays));

        var header = Ui.Columns(
            (Ui.Star, Ui.Col(2, Ui.T(greeting, "TitleTextBlockStyle"), Ui.T($"{DateTime.Now:dddd d MMMM} · {hijri}", "SecondaryText"))),
            (Ui.Auto, PrayerPill(s.SafePrayer)));
        header.Margin = new Thickness(0, 16, 0, 8);

        return Page(header, Continue(), QuickAccess(), Shelves());
    }

    private static UIElement PrayerPill(PrayerSettings p)
    {
        if (p.Location == null)
            return Ui.Button("Set up prayer times", Glyphs.Prayer, () => Nav.Top(Route.Prayer));
        var next = PrayerCalculator.Next(p, DateTimeOffset.Now, TimeZoneInfo.Local);
        if (next is not { } n) return new Border();
        var b = Ui.Button($"{n.Prayer} {Fmt.Time(n.At, p.Use24h)} · {Fmt.Until(n.At - DateTimeOffset.Now)}", Glyphs.Prayer, () => Nav.Top(Route.Prayer));
        b.VerticalAlignment = VerticalAlignment.Center;
        return b;
    }

    /// <summary>The last thing listened to, as a wide card that resumes where it stopped.</summary>
    private static UIElement? Continue()
    {
        if (Library.LastProgress is not { } p || Surahs.Get(p.Track.SurahId) is not { } s) return null;
        var rec = Catalog.Recording(p.Track.RecordingId);
        if (rec == null) return null;
        var reciter = Catalog.Reciter(rec.ReciterId);
        var hero = Parts.Hero(Art.Surah(s, wide: true), s.NameArabic, s.NameSimple,
            $"Continue with {reciter?.NameEn} · {Fmt.Duration(TimeSpan.FromMilliseconds(p.PositionMs))} of {Fmt.Duration(TimeSpan.FromMilliseconds(p.DurationMs))}", 56, 200);
        var bar = new ProgressBar { Maximum = Math.Max(1, p.DurationMs), Value = p.PositionMs, VerticalAlignment = VerticalAlignment.Bottom, Margin = new Thickness(32, 0, 32, 14) };
        hero.Children.Add(bar);
        var button = new Button { Style = Ui.S("TileButton"), Content = hero, ContextFlyout = Menus.ForTrack(p.Track) };
        Ui.AutomationProperties(button, $"Continue {s.NameSimple} with {reciter?.NameEn}");
        button.Click += (_, _) => _ = Player.PlayAsync([p.Track], resume: true);
        return button;
    }

    private static UIElement QuickAccess()
    {
        var s = Settings.Value;
        var row = Ui.Row(8,
            Ui.Button(s.LastSurah is { } ls ? $"Continue reading {Surahs.Get(ls)?.NameSimple}" : "Read the Quran", Glyphs.Read, () => Nav.Top(Route.Reader(s.LastSurah ?? 1, s.LastVerse)), accent: true),
            Ui.Button("Favourites", Glyphs.Heart, () => Nav.Top(Route.Library("favourites"))),
            Ui.Button("Downloads", Glyphs.Download, () => Nav.Top(Route.Library("downloads"))),
            Ui.Button("All Surahs", Glyphs.Explore, () => Nav.Top(Route.Explore("surahs"))));
        row.Margin = new Thickness(0, 12, 0, 0);
        return new ScrollViewer { Content = row, HorizontalScrollBarVisibility = ScrollBarVisibility.Hidden, HorizontalScrollMode = ScrollMode.Auto, VerticalScrollMode = ScrollMode.Disabled };
    }

    private static UIElement Shelves()
    {
        var col = Ui.Col(0);
        var reciters = Catalog.Reciters;
        if (reciters.Count == 0)
        {
            var retry = Ui.Button("Try again", Glyphs.Refresh, () => _ = Catalog.RefreshAsync());
            col.Children.Add(Catalog.LastError == null
                ? Ui.Card(Ui.Row(12, new ProgressRing { IsActive = true, Width = 20, Height = 20 }, Ui.T("Loading reciters. The first time needs an internet connection.", "SecondaryText")))
                : Ui.Empty(Glyphs.Globe, "Couldn't load reciters", "Rehla needs an internet connection the first time, to fetch the list of reciters.", retry));
            col.Children.Last().SetValue(FrameworkElement.MarginProperty, new Thickness(0, 24, 0, 0));
        }

        var favs = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>().ToList();
        if (favs.Count > 0)
        {
            col.Children.Add(Ui.Header("Your reciters", () => Nav.Top(Route.Library("favourites"))));
            col.Children.Add(Ui.Shelf(favs.Select(r => Parts.ReciterTile(r))));
        }

        var recent = Library.Recent(12).Where(t => Catalog.Recording(t.RecordingId) != null).ToList();
        if (recent.Count > 0)
        {
            col.Children.Add(Ui.Header("Recently played", () => Nav.Top(Route.Library("history"))));
            col.Children.Add(Ui.Shelf(recent.Select(t => Parts.TrackTile(t))));
        }

        var featured = Collection.Featured.Reciters(reciters);
        if (featured.Count > 0)
        {
            col.Children.Add(Ui.Header("Featured reciters", () => Nav.Top(Route.Explore("reciters"))));
            col.Children.Add(Ui.Shelf(featured.Select(r => Parts.ReciterTile(r))));
        }

        col.Children.Add(Ui.Header("Well-loved Surahs", () => Nav.Top(Route.Explore("surahs"))));
        col.Children.Add(Ui.Shelf(Curation.WellLoved.Select(Surahs.Get).OfType<Surah>().Select(s => Parts.SurahTile(s))));

        col.Children.Add(Ui.Header("Collections"));
        col.Children.Add(Ui.Shelf(Parts.Collections.Select(c => Parts.CollectionTile(c))));

        var lists = Library.Playlists;
        if (lists.Count > 0)
        {
            col.Children.Add(Ui.Header("Your playlists", () => Nav.Top(Route.Library("playlists"))));
            col.Children.Add(Ui.Shelf(lists.Select(p => PlaylistTile(p))));
        }
        return col;
    }

    public static Button PlaylistTile(Playlist p)
    {
        var first = p.Items.Select(t => Surahs.Get(t.SurahId)).FirstOrDefault(s => s != null);
        var art = first != null ? Art.Surah(first) : Art.Collection("grooves");
        return Ui.Tile(art, p.Name, p.Items.Count == 1 ? "1 Surah" : $"{p.Items.Count} Surahs", () => Nav.To(Route.Playlist(p.Id)),
            Menus.ForTracks(() => p.Items), arabic: first?.NameArabic, arabicSize: 30);
    }
}

public sealed class CollectionView(string key) : View
{
    public override Watch Watches => Watch.Catalog | Watch.Library;

    public override UIElement Build()
    {
        var c = Parts.Collections.FirstOrDefault(x => x.Key == key);
        var hero = Parts.Hero(Art.Collection(c.Art ?? "stars", wide: true), "", c.Title ?? "Collection", c.Sub ?? "", height: 200);
        if (key == "short")
        {
            var surahs = Curation.ShortSurahs.Select(Surahs.Get).OfType<Surah>().ToList();
            var play = Ui.Button("Play all", Glyphs.Play, () =>
            {
                var tracks = surahs.Select(s => Preferred(s.Id) is { } r ? new Track(r.Id, s.Id) : (Track?)null).OfType<Track>().ToList();
                _ = Player.PlayAsync(tracks);
            }, accent: true);
            return Page(hero, Parts.Actions(play), Ui.List(surahs.Select(s => Parts.SurahRow(s))));
        }
        var which = key switch
        {
            "classical" => Collection.Classical, "haramain" => Collection.Haramain, "mujawwad" => Collection.Mujawwad,
            "muallim" => Collection.Muallim, "riwayat" => Collection.OtherRiwayat, "complete" => Collection.Complete, _ => Collection.Featured,
        };
        var reciters = which.Reciters(Catalog.Reciters).OrderBy(r => r.NameEn).ToList();
        return Page(hero, reciters.Count == 0 ? Ui.Empty(Glyphs.Person, "No reciters yet", "The reciter list hasn't loaded. Check your connection.") : Ui.Wrap(reciters.Select(r => (UIElement)Parts.ReciterTile(r))));
    }
}

public sealed class SearchView(string query) : View
{
    public override Watch Watches => Watch.Catalog;

    public override UIElement Build()
    {
        var surahs = Surahs.All.Where(s => s.Matches(query)).ToList();
        var reciters = Catalog.Reciters.Where(r => r.Matches(query)).ToList();
        var title = Ui.T($"Results for “{query}”", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 0);
        if (surahs.Count == 0 && reciters.Count == 0)
            return Page(title, Ui.Empty(Glyphs.Search, "No matches", "Try a Surah number, its English or Arabic name, or a reciter's name."));
        return Page(title,
            reciters.Count > 0 ? Ui.Header($"Reciters ({reciters.Count})") : null,
            reciters.Count > 0 ? Ui.Wrap(reciters.Take(40).Select(r => (UIElement)Parts.ReciterTile(r, 132))) : null,
            surahs.Count > 0 ? Ui.Header($"Surahs ({surahs.Count})") : null,
            surahs.Count > 0 ? Ui.List(surahs.Select(s => Parts.SurahRow(s))) : null);
    }
}
