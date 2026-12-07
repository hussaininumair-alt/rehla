using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Home, laid out like the mobile app: greeting, chips, carousel, quick access, then shelves.</summary>
public sealed class HomeView : View
{
    private string _chip = "all";
    private DispatcherQueueTimer? _carouselTimer;

    public override Watch Watches => Watch.Library | Watch.Catalog;

    public override UIElement Build()
    {
        var chips = Ui.Chips(new[] { ("all", "All"), ("surahs", "Surahs"), ("reciters", "Reciters"), ("collections", "Collections"), ("playlists", "Playlists") }
            .Select(c => (c.Item2, c.Item1 == _chip, (Action)(() => { _chip = c.Item1; Nav.Refresh(); }))));
        chips.Margin = new Thickness(0, 4, 0, 22);

        UIElement body = _chip switch
        {
            "surahs" => SurahsChip(),
            "reciters" => RecitersChip(),
            "collections" => Ui.Wrap(Parts.Collections.Select(c => (UIElement)Parts.CollectionTile(c)).Append(ShortSurahsTile())),
            "playlists" => PlaylistsChip(),
            _ => All(),
        };
        return Page(Header(), chips, body);
    }

    private static UIElement Header()
    {
        var s = Settings.Value;
        var name = s.UserName.Trim();
        var avatar = new Grid { Width = 56, Height = 56 };
        avatar.Children.Add(new Microsoft.UI.Xaml.Shapes.Ellipse { Fill = Ui.Plum });
        avatar.Children.Add(new TextBlock { Text = name.Length > 0 ? name[..1].ToUpperInvariant() : "R", Style = Ui.S("TitleLarge"), Foreground = Ui.Blush, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center });
        var greet = name.Length > 0
            ? Ui.Col(0, Ui.T("Assalamu Alaikum", "SecondaryText"), Ui.T(name, "HeadlineText"))
            : Ui.Col(0, Ui.T("Assalamu Alaikum", "HeadlineText"), Ui.T(Fmt.Hijri(PrayerCalculator.Hijri(DateOnly.FromDateTime(DateTime.Now), s.SafePrayer.HijriOffsetDays)), "SecondaryText"));
        greet.VerticalAlignment = VerticalAlignment.Center;

        var right = Ui.Row(6, PrayerPill(s.SafePrayer), Ui.Ghost(Glyphs.Search, "Search", () => Nav.Top(Route.Explore("surahs")), 20), Ui.Ghost(Glyphs.Heart, "Favourites", () => Nav.Top(Route.Library("favourites")), 20));
        right.VerticalAlignment = VerticalAlignment.Center;
        var g = Ui.Columns((Ui.Auto, avatar), (Ui.Star, greet), (Ui.Auto, right));
        g.ColumnSpacing = 16;
        g.Margin = new Thickness(0, 4, 0, 20);
        return g;
    }

    private static UIElement PrayerPill(PrayerSettings p)
    {
        string text;
        if (p.Location == null) text = "Prayer times";
        else if (PrayerCalculator.Next(p, DateTimeOffset.Now, TimeZoneInfo.Local) is { } n) text = $"{n.Prayer} {Fmt.Time(n.At, p.Use24h)}";
        else text = "Prayer times";
        var b = new Button
        {
            Style = Ui.S("PillOutline"), Padding = new Thickness(18, 9, 18, 9), Margin = new Thickness(0, 0, 8, 0),
            Content = new TextBlock { Text = text, Style = Ui.S("LabelText"), FontSize = 14, Foreground = Ui.Res<Brush>("RehlaAccentTextBrush") },
        };
        b.Click += (_, _) => Nav.Top(Route.Prayer);
        return b;
    }

    // ---- All ----

    private UIElement All()
    {
        var col = Ui.Col(0, Carousel(), QuickAccess());
        var reciters = Catalog.Reciters;
        if (reciters.Count == 0) col.Children.Add(Loading());

        var featured = Collection.Featured.Reciters(reciters);
        if (featured.Count > 0)
        {
            col.Children.Add(Ui.Header("Featured reciters", () => Nav.Top(Route.Explore("reciters"))));
            col.Children.Add(Ui.Shelf(featured.Select(r => (UIElement)Parts.ReciterCircle(r)), 18));
        }

        col.Children.Add(Ui.Header("Well-loved Surahs", () => { _chip = "surahs"; Nav.Refresh(); }));
        col.Children.Add(Ui.Shelf(Curation.WellLoved.Select(Surahs.Get).OfType<Surah>().Select(s => (UIElement)Parts.SurahSquare(s))));

        col.Children.Add(Ui.Header("Curated collections", () => { _chip = "collections"; Nav.Refresh(); }));
        col.Children.Add(Ui.Shelf(Parts.Collections.Select(c => (UIElement)Parts.CollectionTile(c)).Append(ShortSurahsTile())));

        var rec = Recommended();
        if (rec.Count > 0)
        {
            col.Children.Add(Ui.Header("Recommended recitations"));
            col.Children.Add(Ui.Grid(3, rec.Select(RecommendedRow)));
        }

        var lists = Library.Playlists;
        if (lists.Count > 0)
        {
            col.Children.Add(Ui.Header("Your collections", () => Nav.Top(Route.Library("library"))));
            col.Children.Add(Ui.Shelf(lists.Select(p => (UIElement)PlaylistTile(p))));
        }

        var favs = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>().ToList();
        if (favs.Count > 0)
        {
            col.Children.Add(Ui.Header("Your reciters", () => Nav.Top(Route.Library("reciters"))));
            col.Children.Add(Ui.Shelf(favs.Select(r => (UIElement)Parts.ReciterCircle(r)), 18));
        }
        return col;
    }

    private static UIElement Loading()
    {
        var retry = Ui.Primary("Try again", Glyphs.Refresh, () => _ = Catalog.RefreshAsync());
        var e = Catalog.LastError == null
            ? Ui.Card(Ui.Row(14, new ProgressRing { IsActive = true, Width = 20, Height = 20 }, Ui.T("Loading reciters. The first time needs an internet connection.", "SecondaryText")))
            : Ui.Empty(Glyphs.Globe, "Couldn't load reciters", "Rehla needs an internet connection the first time, to fetch the list of reciters.", retry);
        if (e is FrameworkElement f) f.Margin = new Thickness(0, 24, 0, 0);
        return e;
    }

    /// <summary>The featured carousel: Surah of the day, a featured reciter, a collection, read-along and Juz 'Amma.</summary>
    private UIElement Carousel()
    {
        var day = DateTime.Now.DayOfYear;
        var slides = new List<UIElement>();

        var surah = Surahs.Get(Curation.WellLoved[day % Curation.WellLoved.Length])!;
        slides.Add(Parts.FeatureCard(Art.Surah(surah, wide: true), "Surah of the day", surah.NameSimple, "A Surah to return to today.", surah.NameArabic,
            Preferred(surah.Id) is { } pr ? () => _ = Player.PlayAsync([new Track(pr.Id, surah.Id)], resume: true) : null,
            () => Nav.To(Route.Surah(surah.Id)), (Library.FavouriteSurahs.Contains(surah.Id), v => Library.SetFavouriteSurah(surah.Id, v))));

        var featured = Collection.Featured.Reciters(Catalog.Reciters);
        if (featured.Count > 0)
        {
            var r = featured[day % featured.Count];
            var rec = r.Recordings.FirstOrDefault(x => x.RiwayahKey == Curation.Hafs && x.IsComplete) ?? r.Recordings[0];
            var all = rec.Surahs.Order().Select(x => new Track(rec.Id, x)).ToList();
            slides.Add(Parts.FeatureCard(Art.Reciter(r.Id, wide: true), "Featured reciter", r.NameEn, rec.Label(false), r.NameAr,
                () => _ = Player.PlayAsync(all), () => Nav.To(Route.Reciter(r.Id)), (Library.FavouriteReciters.Contains(r.Id), v => Library.SetFavouriteReciter(r.Id, v))));
        }

        var imams = Collection.Haramain.Reciters(Catalog.Reciters).Count;
        slides.Add(Parts.FeatureCard(Art.Collection("mihrab", wide: true), "Collection", "Imams of the Two Holy Mosques",
            imams > 0 ? $"{imams} reciters from Makkah and Madinah" : "Reciters from Makkah and Madinah", null, null, () => Nav.To(Route.Collection("haramain"))));
        slides.Add(Parts.FeatureCard(Art.Collection("readalong", wide: true), "Read along", "Follow every verse",
            "The reader highlights each verse as it is recited.", null, null, () => Nav.Top(Route.Reader(Settings.Value.LastSurah ?? 1, Settings.Value.LastVerse))));
        slides.Add(Parts.FeatureCard(Art.Collection("grooves", wide: true), "Collection", "Juz 'Amma",
            "The short Surahs of the last part, 78 to 114.", null, null, () => Nav.To(Route.Collection("short"))));

        var flip = new FlipView { Height = 300, Background = Ui.Transparent, CornerRadius = new CornerRadius(24) };
        foreach (var s in slides) flip.Items.Add(s);
        var pips = new PipsPager { NumberOfPages = slides.Count, HorizontalAlignment = HorizontalAlignment.Center, Margin = new Thickness(0, 10, 0, 18) };
        pips.SelectedIndexChanged += (p, _) => { if (flip.SelectedIndex != p.SelectedPageIndex) flip.SelectedIndex = p.SelectedPageIndex; };
        flip.SelectionChanged += (_, _) => pips.SelectedPageIndex = Math.Max(0, flip.SelectedIndex);

        var hovering = false;
        flip.PointerEntered += (_, _) => hovering = true;
        flip.PointerExited += (_, _) => hovering = false;
        _carouselTimer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _carouselTimer.Interval = TimeSpan.FromSeconds(8);
        _carouselTimer.Tick += (_, _) => { if (!hovering) flip.SelectedIndex = (flip.SelectedIndex + 1) % slides.Count; };
        _carouselTimer.Start();
        return Ui.Col(0, flip, pips);
    }

    /// <summary>Four compact cards: continue reading, then recently played (or well-loved Surahs to start with).</summary>
    private static UIElement QuickAccess()
    {
        var s = Settings.Value;
        var cards = new List<Button>();
        var lastSurah = Surahs.Get(s.LastSurah ?? 18)!;
        cards.Add(Parts.CompactCard(Ui.Artwork(Art.Collection("readalong"), 72, 72, radius: 0), lastSurah.NameSimple,
            s.LastSurah == null ? "Start reading" : $"Reading · verse {s.LastVerse}", () => Nav.Top(Route.Reader(lastSurah.Id, s.LastSurah == null ? 1 : s.LastVerse))));
        foreach (var t in Library.Recent(6).Where(t => Catalog.Recording(t.RecordingId) != null).Take(3))
        {
            var su = Surahs.Get(t.SurahId)!;
            var reciter = Catalog.Reciter(Catalog.Recording(t.RecordingId)!.ReciterId);
            cards.Add(Parts.CompactCard(Ui.Artwork(Art.Surah(su), 72, 72, su.NameArabic, 16, 0), su.NameSimple, reciter?.NameEn ?? "",
                () => _ = Player.PlayAsync([t], resume: true), Menus.ForTrack(t)));
        }
        foreach (var id in new[] { 67, 36, 55, 18 })
        {
            if (cards.Count >= 4) break;
            var su = Surahs.Get(id)!;
            cards.Add(Parts.CompactCard(Ui.Artwork(Art.Surah(su), 72, 72, su.NameArabic, 16, 0), su.NameSimple, su.NameTranslated,
                () => Nav.To(Route.Surah(id)), Menus.ForSurah(id)));
        }
        foreach (var c in cards) c.CornerRadius = new CornerRadius(14);
        return Ui.Grid(2, cards.Cast<FrameworkElement>());
    }

    /// <summary>Well-loved Surahs, each with a different featured reciter, rotating daily.</summary>
    private static List<Track> Recommended()
    {
        var featured = Collection.Featured.Reciters(Catalog.Reciters);
        if (featured.Count == 0) return [];
        var day = DateTime.Now.DayOfYear;
        var list = new List<Track>();
        for (var i = 0; i < 9; i++)
        {
            var surah = Curation.WellLoved[(day + i) % Curation.WellLoved.Length];
            var r = featured[(day + i * 3) % featured.Count];
            var rec = r.Recordings.FirstOrDefault(x => x.Has(surah) && x.RiwayahKey == Curation.Hafs);
            if (rec != null) list.Add(new Track(rec.Id, surah));
        }
        return list.DistinctBy(t => t.SurahId).Take(9).ToList();
    }

    private static FrameworkElement RecommendedRow(Track t)
    {
        var s = Surahs.Get(t.SurahId)!;
        var reciter = Catalog.Reciter(Catalog.Recording(t.RecordingId)!.ReciterId);
        var play = Ui.Icon(Glyphs.Play, 14, Ui.Res<Brush>("RehlaText2Brush"));
        var text = Ui.Col(2, Ui.T(s.NameSimple, "TitleMedium"), Ui.T(reciter?.NameEn ?? "", "MetaText"));
        text.VerticalAlignment = VerticalAlignment.Center;
        play.VerticalAlignment = VerticalAlignment.Center;
        var g = Ui.Columns((Ui.Auto, Ui.Artwork(Art.Surah(s), 56, 56, s.NameArabic, 13, 12)), (Ui.Star, text), (Ui.Auto, play));
        g.Padding = new Thickness(8, 8, 16, 8);
        var b = new Button { Style = Ui.S("TileButton"), Content = g, ContextFlyout = Menus.ForTrack(t) };
        Ui.AutomationProperties(b, $"Play {s.NameSimple} with {reciter?.NameEn}");
        b.Click += (_, _) => _ = Player.PlayAsync([t]);
        return b;
    }

    private static Button ShortSurahsTile()
    {
        var title = new TextBlock { Text = "Short Surahs", Style = Ui.S("TitleMedium") };
        var col = Ui.Col(3, Ui.Artwork(Art.Collection("stars"), 180, 180, radius: 16), Parts.Spacer(6), title, Ui.T($"{Curation.ShortSurahs.Length} Surahs", "MetaText"));
        var b = new Button { Style = Ui.S("TileButton"), Content = col, Width = 180, VerticalAlignment = VerticalAlignment.Top };
        b.Click += (_, _) => Nav.To(Route.Collection("short"));
        return b;
    }

    // ---- Other chips ----

    private static UIElement SurahsChip() => Ui.Col(0,
        Ui.Header("Well-loved Surahs"),
        Ui.Shelf(Curation.WellLoved.Select(Surahs.Get).OfType<Surah>().Select(s => (UIElement)Parts.SurahSquare(s))),
        Ui.Header("All Surahs", () => Nav.Top(Route.Explore("surahs")), "Filter"),
        Ui.List(Surahs.All.Select(s => Parts.SurahRow(s))));

    private static UIElement RecitersChip()
    {
        var favs = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>().ToList();
        var col = Ui.Col(0);
        if (favs.Count > 0) { col.Children.Add(Ui.Header("Your reciters")); col.Children.Add(Ui.Wrap(favs.Select(r => (UIElement)Parts.ReciterCircle(r)))); }
        col.Children.Add(Ui.Header("Featured reciters", () => Nav.Top(Route.Explore("reciters")), "All reciters"));
        col.Children.Add(Ui.Wrap(Collection.Featured.Reciters(Catalog.Reciters).Select(r => (UIElement)Parts.ReciterCircle(r))));
        return col;
    }

    private static UIElement PlaylistsChip()
    {
        var lists = Library.Playlists;
        var create = Ui.Primary("New collection", Glyphs.Add, () => _ = Menus.NewPlaylistAsync());
        if (lists.Count == 0) return Ui.Empty(Glyphs.Playlist, "No collections yet", "Gather recitations for a time of day or a mood. Right-click any recitation and choose Add to playlist.", create);
        create.Margin = new Thickness(0, 0, 0, 18);
        return Ui.Col(0, create, Ui.Wrap(lists.Select(p => (UIElement)PlaylistTile(p))));
    }

    public static Button PlaylistTile(Playlist p)
    {
        var title = new TextBlock { Text = p.Name, Style = Ui.S("TitleMedium") };
        var col = Ui.Col(3, Ui.Artwork(Art.Collection("ruled"), 180, 180, radius: 16), Parts.Spacer(6), title, Ui.T(p.Items.Count == 1 ? "1 recitation" : $"{p.Items.Count} recitations", "MetaText"));
        var b = new Button { Style = Ui.S("TileButton"), Content = col, Width = 180, VerticalAlignment = VerticalAlignment.Top, ContextFlyout = Menus.ForTracks(() => p.Items) };
        b.Click += (_, _) => Nav.To(Route.Playlist(p.Id));
        return b;
    }

    public override void Detach() => _carouselTimer?.Stop();
}
