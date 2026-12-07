using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Explore, as on mobile: search, chips (Browse, Surahs, Reciters, Juz), category cards, collections and the Surah list.</summary>
public sealed class ExploreView(string tab) : View
{
    private string _tab = tab == "surahs" || tab == "reciters" || tab == "juz" ? tab : "browse";
    private ContentControl _body = new();
    private StackPanel _filters = new();
    private DispatcherQueueTimer? _debounce;
    private bool _typing;
    private string _query = "";
    private int _surahOrder, _revelation, _style, _riwayah;
    private bool _favOnly;

    public override Watch Watches => Watch.Catalog | Watch.Library;
    public override bool Paused => _typing;

    public override UIElement Build()
    {
        _body = new ContentControl { HorizontalContentAlignment = HorizontalAlignment.Stretch };
        _filters = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10 };
        var title = Ui.T("Explore", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 18);

        var search = new TextBox { PlaceholderText = "Find a Surah or reciter", Text = _query, FontSize = 15, Padding = new Thickness(16, 12, 16, 12), CornerRadius = new CornerRadius(16), MaxWidth = 720, HorizontalAlignment = HorizontalAlignment.Left, MinWidth = 420 };
        search.TextChanged += (_, _) => { _query = search.Text; _typing = true; Debounce(); };
        search.LostFocus += (_, _) => _typing = false;
        search.Loaded += (_, _) => { if (tab == "search") search.Focus(FocusState.Programmatic); };

        var chips = Ui.Chips(new[] { ("browse", "Browse"), ("surahs", "Surahs"), ("reciters", "Reciters"), ("juz", "Juz") }
            .Select(c => (c.Item2, c.Item1 == _tab, (Action)(() => { _tab = c.Item1; Nav.Refresh(); }))));
        chips.Margin = new Thickness(0, 16, 0, 14);
        Fill();
        return Page(title, search, chips, _filters, _body);
    }

    private static ComboBox Combo(string[] items, int selected, Action<int> changed)
    {
        var c = new ComboBox { ItemsSource = items, SelectedIndex = selected, MinWidth = 170, CornerRadius = new CornerRadius(20) };
        c.SelectionChanged += (_, _) => changed(c.SelectedIndex);
        return c;
    }

    private void Debounce()
    {
        _debounce ??= DispatcherQueue.GetForCurrentThread().CreateTimer();
        _debounce.IsRepeating = false;
        _debounce.Interval = TimeSpan.FromMilliseconds(200);
        _debounce.Tick -= OnTick; _debounce.Tick += OnTick;
        _debounce.Stop(); _debounce.Start();
    }
    private void OnTick(DispatcherQueueTimer t, object o) => Fill();

    private void Fill()
    {
        var q = _query.Trim();
        _filters.Children.Clear();
        _filters.Margin = new Thickness(0, 0, 0, 8);
        if (_tab == "surahs")
        {
            _filters.Children.Add(Combo(["Mushaf order", "Revelation order", "Shortest first", "Longest first"], _surahOrder, i => { _surahOrder = i; Fill(); }));
            _filters.Children.Add(Combo(["Makki and Madani", "Makki", "Madani"], _revelation, i => { _revelation = i; Fill(); }));
        }
        else if (_tab == "reciters")
        {
            _filters.Children.Add(Combo(["All styles", "Murattal", "Mujawwad", "Mu'allim"], _style, i => { _style = i; Fill(); }));
            _filters.Children.Add(Combo(["All riwayat", "Hafs an Asim", "Other riwayat"], _riwayah, i => { _riwayah = i; Fill(); }));
            _filters.Children.Add(Ui.Chip("Favourites", _favOnly, () => { _favOnly = !_favOnly; Fill(); }));
        }
        else _filters.Margin = new Thickness(0);

        _body.Content = _tab switch
        {
            "surahs" => SurahList(q),
            "reciters" => ReciterGrid(q),
            "juz" => JuzGrid(),
            _ => q.Length > 0 ? Results(q) : Browse(),
        };
    }

    private UIElement Browse()
    {
        var makki = Surahs.All.Count(s => s.IsMakki);
        var cards = new List<FrameworkElement>
        {
            Category("Surahs", Surahs.All.Count.ToString(), Art.Surah(Surahs.Get(1)!, wide: true), () => { _tab = "surahs"; _revelation = 0; Nav.Refresh(); }),
            Category("Reciters", Catalog.Reciters.Count.ToString(), Art.Reciter("featured", wide: true), () => { _tab = "reciters"; Nav.Refresh(); }),
            Category("Juz", "30", Art.Collection("juz", wide: true), () => { _tab = "juz"; Nav.Refresh(); }),
            Category("Short Surahs", Curation.ShortSurahs.Length.ToString(), Art.Collection("stars", wide: true), () => Nav.To(Route.Collection("short"))),
            Category("Makki Surahs", makki.ToString(), Art.Surah(Surahs.Get(6)!, wide: true), () => { _tab = "surahs"; _revelation = 1; Nav.Refresh(); }),
            Category("Madani Surahs", (Surahs.All.Count - makki).ToString(), Art.Surah(Surahs.Get(2)!, wide: true), () => { _tab = "surahs"; _revelation = 2; Nav.Refresh(); }),
        };
        return Ui.Col(0,
            Ui.Grid(3, cards),
            Ui.Header("Curated collections"),
            Ui.Shelf(Parts.Collections.Select(c => (UIElement)Parts.CollectionTile(c))),
            Ui.Header("Surahs", () => { _tab = "surahs"; Nav.Refresh(); }, $"All {Surahs.All.Count}"),
            Ui.List(Surahs.All.Select(s => Parts.SurahRow(s))));
    }

    private static Button Category(string title, string count, ImageSource art, Action click)
    {
        var g = Ui.Artwork(art, double.NaN, 120, radius: 16);
        g.Width = double.NaN;
        var text = Ui.Col(0, new TextBlock { Text = title, Style = Ui.S("TitleMedium"), Foreground = Ui.Blush }, new TextBlock { Text = count, Style = Ui.S("LabelText"), Foreground = Ui.Pink });
        text.VerticalAlignment = VerticalAlignment.Bottom;
        text.Margin = new Thickness(18, 0, 0, 16);
        g.Children.Add(text);
        var b = new Button { Style = Ui.S("TileButton"), Content = g, HorizontalAlignment = HorizontalAlignment.Stretch };
        Ui.AutomationProperties(b, $"{title}, {count}");
        b.Click += (_, _) => click();
        return b;
    }

    private static UIElement Results(string q)
    {
        var reciters = Catalog.Reciters.Where(r => r.Matches(q)).ToList();
        var surahs = Surahs.All.Where(s => s.Matches(q)).ToList();
        if (reciters.Count == 0 && surahs.Count == 0)
            return Ui.Empty(Glyphs.Search, "No matches", "Try a Surah number, its English or Arabic name, or a reciter's name.");
        return Ui.Col(0,
            reciters.Count > 0 ? Ui.Header($"Reciters · {reciters.Count}") : null,
            reciters.Count > 0 ? Ui.Shelf(reciters.Take(24).Select(r => (UIElement)Parts.ReciterCircle(r, 110)), 16) : null,
            surahs.Count > 0 ? Ui.Header($"Surahs · {surahs.Count}") : null,
            surahs.Count > 0 ? Ui.List(surahs.Select(s => Parts.SurahRow(s))) : null);
    }

    private UIElement SurahList(string q)
    {
        IEnumerable<Surah> list = Surahs.All.Where(s => q.Length == 0 || s.Matches(q));
        if (_revelation == 1) list = list.Where(s => s.IsMakki);
        if (_revelation == 2) list = list.Where(s => !s.IsMakki);
        list = _surahOrder switch
        {
            1 => list.OrderBy(s => s.RevelationOrder), 2 => list.OrderBy(s => s.VersesCount), 3 => list.OrderByDescending(s => s.VersesCount), _ => list,
        };
        var rows = list.Select(s => Parts.SurahRow(s)).ToList();
        return rows.Count == 0 ? Ui.Empty(Glyphs.Search, "No Surahs match", "Try a number, or the English or Arabic name.") : Ui.List(rows);
    }

    private UIElement ReciterGrid(string q)
    {
        IEnumerable<Reciter> list = Catalog.Reciters.Where(r => q.Length == 0 || r.Matches(q));
        if (_style > 0)
        {
            var style = _style switch { 1 => RecitationStyle.Murattal, 2 => RecitationStyle.Mujawwad, _ => RecitationStyle.Muallim };
            list = list.Where(r => r.Styles.Contains(style));
        }
        if (_riwayah == 1) list = list.Where(r => r.Riwayat.Contains(Curation.Hafs));
        if (_riwayah == 2) list = list.Where(r => r.Riwayat.Any(x => x != Curation.Hafs));
        if (_favOnly) list = list.Where(r => Library.FavouriteReciters.Contains(r.Id));
        var featured = Collection.Featured.Reciters(Catalog.Reciters).Select(r => r.Id).ToList();
        var ordered = list.OrderBy(r => Library.FavouriteReciters.Contains(r.Id) ? 0 : featured.Contains(r.Id) ? 1 : 2).ThenBy(r => r.NameEn).ToList();
        if (ordered.Count == 0)
            return Ui.Empty(Glyphs.Person, Catalog.Reciters.Count == 0 ? "Reciters haven't loaded" : "No reciters match",
                Catalog.Reciters.Count == 0 ? "Rehla needs an internet connection the first time." : "Try fewer filters.");
        return Ui.Wrap(ordered.Select(r => (UIElement)Parts.ReciterCircle(r, 120)));
    }

    private static UIElement JuzGrid() => Ui.Wrap(Surahs.Juz.Select(j =>
    {
        var s = Surahs.Get(j.Surah)!;
        var col = Ui.Col(3, Ui.Artwork(Art.Collection("juz"), 160, 160, QuranService.ArabicNumber(j.Number), 54, 16, j.Number.ToString()),
            Parts.Spacer(6), Ui.T($"Juz {j.Number}", "TitleMedium"), Ui.T($"{s.NameSimple} {j.Surah}:{j.Verse}", "MetaText"));
        var b = new Button { Style = Ui.S("TileButton"), Content = col, Width = 160 };
        Ui.AutomationProperties(b, $"Juz {j.Number}, from {s.NameSimple} {j.Surah}:{j.Verse}");
        b.Click += (_, _) => Nav.To(Route.Reader(j.Surah, j.Verse));
        return (UIElement)b;
    }));

    public override void Detach() => _debounce?.Stop();
}

public sealed class CollectionView(string key) : View
{
    public override Watch Watches => Watch.Catalog | Watch.Library;

    public override UIElement Build()
    {
        if (key == "short")
        {
            var surahs = Curation.ShortSurahs.Select(Surahs.Get).OfType<Surah>().ToList();
            var tracks = surahs.Select(s => Preferred(s.Id) is { } r ? new Track(r.Id, s.Id) : (Track?)null).OfType<Track>().ToList();
            return Page(Parts.Banner(Art.Collection("stars", wide: true), "جزء عمّ", 72, 240),
                Parts.TitleBlock("Short Surahs", null, $"Juz 'Amma · {surahs.Count} Surahs"),
                Parts.Actions(Ui.Primary("Play all", Glyphs.Play, () => _ = Player.PlayAsync(tracks)), Ui.Outline("Shuffle", Glyphs.Shuffle, () => _ = Player.PlayAsync(tracks.OrderBy(_ => Random.Shared.Next()).ToList()))),
                Ui.List(surahs.Select(s => Parts.SurahRow(s))));
        }
        var c = Parts.Collections.FirstOrDefault(x => x.Key == key);
        var reciters = (Parts.CollectionFor(key) ?? Collection.Featured).Reciters(Catalog.Reciters).OrderBy(r => r.NameEn).ToList();
        return Page(Parts.Banner(Art.Collection(c.Art ?? "stars", wide: true), "", height: 240),
            Parts.TitleBlock(c.Title ?? "Collection", null, $"{c.Sub} · {reciters.Count} reciters"),
            reciters.Count == 0 ? Ui.Empty(Glyphs.Person, "No reciters yet", "The reciter list hasn't loaded. Check your connection.") : Ui.Wrap(reciters.Select(r => (UIElement)Parts.ReciterCircle(r, 120))));
    }
}

/// <summary>Search from the sidebar opens Explore with the query.</summary>
public sealed class SearchView(string query) : View
{
    public override Watch Watches => Watch.Catalog;

    public override UIElement Build()
    {
        var reciters = Catalog.Reciters.Where(r => r.Matches(query)).ToList();
        var surahs = Surahs.All.Where(s => s.Matches(query)).ToList();
        var title = Ui.T($"Results for “{query}”", "HeadlineText");
        title.Margin = new Thickness(0, 4, 0, 8);
        if (reciters.Count == 0 && surahs.Count == 0)
            return Page(title, Ui.Empty(Glyphs.Search, "No matches", "Try a Surah number, its English or Arabic name, or a reciter's name."));
        return Page(title,
            reciters.Count > 0 ? Ui.Header($"Reciters · {reciters.Count}") : null,
            reciters.Count > 0 ? Ui.Wrap(reciters.Take(40).Select(r => (UIElement)Parts.ReciterCircle(r, 110))) : null,
            surahs.Count > 0 ? Ui.Header($"Surahs · {surahs.Count}") : null,
            surahs.Count > 0 ? Ui.List(surahs.Select(s => Parts.SurahRow(s))) : null);
    }
}
