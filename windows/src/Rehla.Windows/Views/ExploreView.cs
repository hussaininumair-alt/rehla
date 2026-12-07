using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Rehla.Core;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Every Surah, reciter and Juz, with filters. Switching tabs and filtering happen in place.</summary>
public sealed class ExploreView(string tab) : View
{
    private string _tab = tab;
    private ContentControl _body = new();
    private StackPanel _filters = new();
    private DispatcherQueueTimer? _debounce;
    private bool _typing;

    // Filter state survives tab switches within the view.
    private string _query = "";
    private int _surahOrder, _revelation, _style, _riwayah;
    private bool _favOnly;

    public override Watch Watches => Watch.Catalog | Watch.Library;
    public override bool Paused => _typing;

    public override UIElement Build()
    {
        _body = new ContentControl { HorizontalContentAlignment = HorizontalAlignment.Stretch };
        _filters = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, Margin = new Thickness(0, 12, 0, 8) };
        var bar = new SelectorBar();
        foreach (var (key, label) in new[] { ("surahs", "Surahs"), ("reciters", "Reciters"), ("juz", "Juz") })
        {
            var item = new SelectorBarItem { Text = label, Tag = key, IsSelected = key == _tab };
            bar.Items.Add(item);
        }
        bar.SelectionChanged += (s, _) => { _tab = (string)s.SelectedItem.Tag; _query = ""; Show(); };
        var title = Ui.T("Explore", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 4);
        Show();
        return Page(title, bar, _filters, _body);
    }

    private void Show()
    {
        _filters.Children.Clear();
        if (_tab != "juz")
        {
            var box = new TextBox { PlaceholderText = _tab == "surahs" ? "Filter by name or number" : "Filter reciters", Width = 260, Text = _query };
            box.TextChanged += (_, _) => { _query = box.Text; _typing = true; Debounce(); };
            box.LostFocus += (_, _) => _typing = false;
            _filters.Children.Add(box);
        }
        if (_tab == "surahs")
        {
            _filters.Children.Add(Combo(["Mushaf order", "Revelation order", "Shortest first", "Longest first"], _surahOrder, i => { _surahOrder = i; Fill(); }));
            _filters.Children.Add(Combo(["Makki and Madani", "Makki", "Madani"], _revelation, i => { _revelation = i; Fill(); }));
        }
        else if (_tab == "reciters")
        {
            _filters.Children.Add(Combo(["All styles", "Murattal", "Mujawwad", "Mu'allim"], _style, i => { _style = i; Fill(); }));
            _filters.Children.Add(Combo(["All riwayat", "Hafs an Asim", "Other riwayat"], _riwayah, i => { _riwayah = i; Fill(); }));
            var fav = new ToggleButton { Content = Ui.Row(8, Ui.Icon(Glyphs.Heart), new TextBlock { Text = "Favourites" }), IsChecked = _favOnly };
            fav.Click += (_, _) => { _favOnly = fav.IsChecked == true; Fill(); };
            _filters.Children.Add(fav);
        }
        Fill();
    }

    private static ComboBox Combo(string[] items, int selected, Action<int> changed)
    {
        var c = new ComboBox { ItemsSource = items, SelectedIndex = selected, MinWidth = 160 };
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
        switch (_tab)
        {
            case "surahs":
            {
                IEnumerable<Surah> list = Surahs.All.Where(s => q.Length == 0 || s.Matches(q));
                if (_revelation == 1) list = list.Where(s => s.IsMakki);
                if (_revelation == 2) list = list.Where(s => !s.IsMakki);
                list = _surahOrder switch
                {
                    1 => list.OrderBy(s => s.RevelationOrder), 2 => list.OrderBy(s => s.VersesCount), 3 => list.OrderByDescending(s => s.VersesCount), _ => list,
                };
                var rows = list.Select(s => Parts.SurahRow(s)).ToList();
                _body.Content = rows.Count == 0 ? Ui.Empty(Glyphs.Search, "No Surahs match", "Try a number, or the English or Arabic name.") : Ui.List(rows);
                break;
            }
            case "reciters":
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
                _body.Content = ordered.Count == 0
                    ? Ui.Empty(Glyphs.Person, Catalog.Reciters.Count == 0 ? "Reciters haven't loaded" : "No reciters match",
                        Catalog.Reciters.Count == 0 ? "Rehla needs an internet connection the first time." : "Try fewer filters.")
                    : Ui.Wrap(ordered.Select(r => (UIElement)Parts.ReciterTile(r, 140)));
                break;
            }
            default:
                _body.Content = Ui.Wrap(Surahs.Juz.Select(j =>
                {
                    var s = Surahs.Get(j.Surah)!;
                    return (UIElement)Ui.Tile(Art.Collection("juz"), $"Juz {j.Number}", $"From {s.NameSimple} {j.Surah}:{j.Verse}",
                        () => Nav.To(Route.Reader(j.Surah, j.Verse)), null, 140, Core.QuranService.ArabicNumber(j.Number), 52);
                }));
                break;
        }
    }

    public override void Detach() => _debounce?.Stop();
}
