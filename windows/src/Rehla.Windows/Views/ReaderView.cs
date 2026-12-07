using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using global::Windows.ApplicationModel.DataTransfer;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>
/// The Quran text with translations. When this Surah is playing and the recording has verse timings,
/// the current verse is highlighted and kept in view.
/// </summary>
public sealed class ReaderView(int surah, int startVerse) : View
{
    private readonly List<Border> _rows = [];
    private ListView _list = new();
    private DispatcherQueueTimer? _timer;
    private IReadOnlyList<VerseTiming>? _timings;
    private string? _timingsFor;
    private int _highlighted;
    private bool _loadingTimings;

    public override UIElement Build()
    {
        var s = Surahs.Get(surah)!;
        var settings = Settings.Value;
        if (settings.LastSurah != surah) Settings.Update(x => x with { LastSurah = surah, LastVerse = startVerse });

        var verses = Quran.Verses(surah);
        var translations = settings.SafeTranslations.Where(Quran.IsAvailable)
            .Select(id => (Info: QuranService.Catalog.First(c => c.Id == id), Text: Quran.Translation(id, surah)))
            .Where(t => t.Text != null).ToList();

        _rows.Clear();
        _list = new ListView { ItemContainerStyle = Ui.S("ReaderItem"), SelectionMode = ListViewSelectionMode.None, Padding = new Thickness(24, 0, 24, 48) };
        if (surah != 1 && surah != 9)
        {
            var bismillah = Ui.Arabic(Quran.Verses(1)[0].Arabic, settings.ArabicSize * 0.9);
            bismillah.TextAlignment = TextAlignment.Center;
            bismillah.HorizontalAlignment = HorizontalAlignment.Center;
            bismillah.Margin = new Thickness(0, 16, 0, 16);
            _list.Items.Add(bismillah);
        }
        foreach (var v in verses)
        {
            var col = Ui.Col(10);
            col.Children.Add(Ui.Arabic($"{QuranService.ForDisplay(v.Arabic)} {QuranService.AyahMarker(v.Number)}", settings.ArabicSize));
            foreach (var (info, text) in translations)
            {
                var t = text![v.Number - 1];
                col.Children.Add(info.Language == TranslationLanguage.Urdu
                    ? Ui.Arabic(t, Math.Max(16, settings.ArabicSize * 0.62), urdu: true)
                    : Ui.Wrap(t, "BodyTextBlockStyle"));
            }
            col.Children.Add(Ui.T($"{surah}:{v.Number}", "MetaText"));
            var row = new Border { Style = Ui.S("PlainBorder"), Child = col, Tag = v.Number, Margin = new Thickness(0, 2, 0, 2) };
            row.ContextFlyout = VerseMenu(s, v, translations.Select(t => t.Text![v.Number - 1]).ToList());
            _rows.Add(row);
            _list.Items.Add(row);
        }
        _list.Loaded += (_, _) =>
        {
            var target = _rows.ElementAtOrDefault(Math.Clamp(startVerse, 1, _rows.Count) - 1);
            if (target != null && startVerse > 1) _list.ScrollIntoView(target, ScrollIntoViewAlignment.Leading);
        };

        var grid = new Grid();
        grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        grid.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        var header = Header(s, settings);
        grid.Children.Add(header);
        Grid.SetRow(_list, 1);
        grid.Children.Add(_list);

        _highlighted = 0;
        _timer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _timer.Interval = TimeSpan.FromMilliseconds(300);
        _timer.Tick += (_, _) => Follow();
        _timer.Start();
        return grid;
    }

    private UIElement Header(Surah s, AppSettings settings)
    {
        var title = Ui.Col(0, Ui.T($"{s.Id}. {s.NameSimple}", "TitleTextBlockStyle"), Ui.T($"{s.NameTranslated} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}", "SecondaryText"));
        var arabic = new TextBlock { Text = s.NameArabic, FontFamily = Ui.QuranFont, FontSize = 36, FlowDirection = FlowDirection.RightToLeft, VerticalAlignment = VerticalAlignment.Center };

        var bar = new CommandBar { DefaultLabelPosition = CommandBarDefaultLabelPosition.Right, IsDynamicOverflowEnabled = true, Background = new Microsoft.UI.Xaml.Media.SolidColorBrush(Microsoft.UI.Colors.Transparent) };
        var listen = new AppBarButton { Label = "Listen", Icon = new FontIcon { Glyph = Glyphs.Play } };
        listen.Click += (_, _) => PlayFrom(1);
        bar.PrimaryCommands.Add(listen);

        var follow = new AppBarToggleButton { Label = "Follow audio", Icon = new FontIcon { Glyph = Glyphs.Follow }, IsChecked = settings.FollowAudio };
        ToolTipService.SetToolTip(follow, "Highlight and scroll to the verse being recited");
        follow.Click += (_, _) => Settings.Update(x => x with { FollowAudio = follow.IsChecked == true });
        bar.PrimaryCommands.Add(follow);

        var translations = new AppBarButton { Label = "Translations", Icon = new FontIcon { Glyph = Glyphs.Translate }, Flyout = TranslationsMenu() };
        bar.PrimaryCommands.Add(translations);

        var size = new Slider { Minimum = 20, Maximum = 60, StepFrequency = 2, Value = settings.ArabicSize, Width = 240, Header = "Arabic text size" };
        var sizeFlyout = new Flyout { Content = size };
        sizeFlyout.Closed += (_, _) => { if (Math.Abs(size.Value - Settings.Value.ArabicSize) > 0.5) { Settings.Update(x => x with { ArabicSize = size.Value }); Nav.Refresh(); } };
        bar.PrimaryCommands.Add(new AppBarButton { Label = "Text size", Icon = new FontIcon { Glyph = Glyphs.TextSize }, Flyout = sizeFlyout });

        bar.PrimaryCommands.Add(new AppBarSeparator());
        var prev = new AppBarButton { Label = "Previous Surah", Icon = new FontIcon { Glyph = Glyphs.Back }, IsEnabled = surah > 1 };
        prev.Click += (_, _) => Nav.To(Route.Reader(surah - 1));
        var next = new AppBarButton { Label = "Next Surah", Icon = new FontIcon { Glyph = Glyphs.Forward }, IsEnabled = surah < 114 };
        next.Click += (_, _) => Nav.To(Route.Reader(surah + 1));
        bar.SecondaryCommands.Add(prev);
        bar.SecondaryCommands.Add(next);
        var details = new AppBarButton { Label = "Surah details", Icon = new FontIcon { Glyph = Glyphs.Info } };
        details.Click += (_, _) => Nav.To(Route.Surah(surah));
        bar.SecondaryCommands.Add(details);

        var jump = new NumberBox { Header = null, PlaceholderText = "Go to verse", Minimum = 1, Maximum = s.VersesCount, Width = 130, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Hidden, VerticalAlignment = VerticalAlignment.Center };
        jump.ValueChanged += (_, e) =>
        {
            if (double.IsNaN(e.NewValue)) return;
            var v = (int)Math.Clamp(e.NewValue, 1, s.VersesCount);
            _list.ScrollIntoView(_rows[v - 1], ScrollIntoViewAlignment.Leading);
        };

        var g = Ui.Columns((Ui.Auto, title), (Ui.Star, bar), (Ui.Auto, jump), (Ui.Auto, arabic));
        g.Padding = new Thickness(32, 16, 32, 8);
        return g;
    }

    private static MenuFlyout TranslationsMenu()
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) =>
        {
            m.Items.Clear();
            var on = Settings.Value.SafeTranslations;
            foreach (var lang in new[] { TranslationLanguage.English, TranslationLanguage.Urdu })
            {
                if (m.Items.Count > 0) m.Items.Add(new MenuFlyoutSeparator());
                m.Items.Add(new MenuFlyoutItem { Text = lang == TranslationLanguage.English ? "English" : "Urdu", IsEnabled = false });
                foreach (var t in QuranService.Catalog.Where(c => c.Language == lang))
                {
                    var available = Quran.IsAvailable(t.Id);
                    var i = new ToggleMenuFlyoutItem { Text = available ? t.Name : $"{t.Name} (download)", IsChecked = on.Contains(t.Id) && available };
                    i.Click += async (_, _) =>
                    {
                        if (!available)
                        {
                            Messages.Show($"Downloading {t.Name}…");
                            if (!await Quran.DownloadAsync(t.Id)) { Messages.Show("Couldn't download that translation. Check your connection.", true); return; }
                        }
                        var add = !available || i.IsChecked;
                        Settings.Update(x =>
                        {
                            var list = x.SafeTranslations.Where(id => id != t.Id).ToList();
                            if (add) list.Add(t.Id);
                            return x with { Translations = list.ToArray() };
                        });
                        Nav.Refresh();
                    };
                    m.Items.Add(i);
                }
            }
            m.Items.Add(new MenuFlyoutSeparator());
            var none = new MenuFlyoutItem { Text = "Arabic only" };
            none.Click += (_, _) => { Settings.Update(x => x with { Translations = [] }); Nav.Refresh(); };
            m.Items.Add(none);
        };
        return m;
    }

    private CommandBarFlyout VerseMenu(Surah s, Verse v, IReadOnlyList<string> translations)
    {
        var f = new CommandBarFlyout();
        var reference = $"{s.NameSimple} {s.Id}:{v.Number}";
        AppBarButton B(string label, string glyph, Action a)
        {
            var b = new AppBarButton { Label = label, Icon = new FontIcon { Glyph = glyph } };
            ToolTipService.SetToolTip(b, label);
            b.Click += (_, _) => { a(); f.Hide(); };
            return b;
        }
        f.PrimaryCommands.Add(B("Play from here", Glyphs.Play, () => PlayFrom(v.Number)));
        f.PrimaryCommands.Add(B("Copy", Glyphs.Copy, () => Copy(string.Join("\n\n", new[] { v.Arabic }.Concat(translations).Append($"— {reference}")))));
        f.SecondaryCommands.Add(B("Copy Arabic only", Glyphs.Copy, () => Copy($"{v.Arabic}\n— {reference}")));
        if (translations.Count > 0) f.SecondaryCommands.Add(B("Copy translation only", Glyphs.Copy, () => Copy($"{string.Join("\n\n", translations)}\n— {reference}")));
        f.SecondaryCommands.Add(B("Copy reference", Glyphs.Copy, () => Copy(reference)));
        return f;
    }

    private static void Copy(string text)
    {
        var p = new DataPackage();
        p.SetText(text);
        Clipboard.SetContent(p);
        Messages.Show("Copied");
    }

    /// <summary>Plays this Surah from a verse; jumps there if it is already playing and the recording has timings.</summary>
    private async void PlayFrom(int verse)
    {
        var current = Player.Current;
        var rec = current is { } c && c.SurahId == surah ? Catalog.Recording(c.RecordingId) : Preferred(surah);
        if (rec == null) { Messages.Show("Reciters haven't loaded yet. Check your connection.", true); return; }
        TimeSpan at = TimeSpan.Zero;
        if (verse > 1)
        {
            var timings = await Timings.TimingsAsync(rec.Id, surah);
            var start = timings?.FirstOrDefault(t => t.Verse == verse);
            if (start == null) Messages.Show("This recording has no verse timings, so it starts from the beginning.");
            else at = TimeSpan.FromMilliseconds(start.StartMs);
        }
        if (current is { } cur && cur.SurahId == surah && cur.RecordingId == rec.Id)
        {
            Player.Seek(at);
            if (!Player.IsPlaying) Player.TogglePlay();
        }
        else await Player.PlayAsync([new Track(rec.Id, surah)], at: at);
    }

    private async void Follow()
    {
        if (Player.Current is not { } t || t.SurahId != surah) { SetHighlight(0); return; }
        if (_timingsFor != t.RecordingId)
        {
            if (_loadingTimings) return;
            _loadingTimings = true;
            try { _timings = await Timings.TimingsAsync(t.RecordingId, surah); }
            catch (Exception e) when (e is HttpRequestException or TaskCanceledException) { _timings = null; }
            finally { _loadingTimings = false; }
            _timingsFor = t.RecordingId;
        }
        if (_timings is not { Count: > 0 }) return;
        var verse = VerseTimingService.VerseAt(_timings, (long)Player.Position.TotalMilliseconds) ?? 0;
        if (verse == _highlighted) return;
        SetHighlight(verse);
        if (verse > 0 && Settings.Value.FollowAudio && Player.IsPlaying)
        {
            _list.ScrollIntoView(_rows[verse - 1], ScrollIntoViewAlignment.Default);
            Settings.Update(x => x with { LastVerse = verse });
        }
    }

    private void SetHighlight(int verse)
    {
        if (verse == _highlighted) return;
        if (_highlighted > 0 && _highlighted <= _rows.Count) _rows[_highlighted - 1].Style = Ui.S("PlainBorder");
        if (verse > 0 && verse <= _rows.Count) _rows[verse - 1].Style = Ui.S("HighlightBorder");
        _highlighted = verse;
    }

    public override void Detach() => _timer?.Stop();
}
