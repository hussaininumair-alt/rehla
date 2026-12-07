using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using global::Windows.ApplicationModel.DataTransfer;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>
/// The reader, as on mobile: centred Surah header and Bismillah, verse numbers with a ⋮ menu, Arabic then translations,
/// and a floating Listen button. While this Surah plays, the current verse is highlighted and kept in view.
/// </summary>
public sealed class ReaderView(int surah, int startVerse) : View
{
    private const double Column = 860;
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
        _list = new ListView { ItemContainerStyle = Ui.S("ReaderItem"), SelectionMode = ListViewSelectionMode.None, Padding = new Thickness(32, 0, 32, 200) };
        _list.Items.Add(Header(s, settings));
        foreach (var v in verses)
        {
            var menu = VerseMenu(s, v, translations.Select(t => t.Text![v.Number - 1]).ToList());
            var number = Ui.Columns((Ui.Star, Ui.T($"{surah}:{v.Number}", "MetaText")), (Ui.Auto, Ui.Kebab(menu)));
            var col = Ui.Col(14, number, Ui.Arabic($"{QuranService.ForDisplay(v.Arabic)} {QuranService.AyahMarker(v.Number)}", settings.ArabicSize));
            foreach (var (info, text) in translations)
            {
                var t = text![v.Number - 1];
                col.Children.Add(info.Language == TranslationLanguage.Urdu
                    ? Ui.Arabic(t, Math.Max(16, settings.ArabicSize * 0.62), urdu: true)
                    : Ui.Wrap(t, "BodyLarge"));
            }
            var row = new Border { Style = Ui.S("PlainBorder"), Child = col, Tag = v.Number, MaxWidth = Column, Margin = new Thickness(0, 4, 0, 4), ContextFlyout = menu };
            _rows.Add(row);
            _list.Items.Add(row);
        }
        _list.Loaded += (_, _) =>
        {
            var target = _rows.ElementAtOrDefault(Math.Clamp(startVerse, 1, _rows.Count) - 1);
            if (target != null && startVerse > 1) _list.ScrollIntoView(target, ScrollIntoViewAlignment.Leading);
        };

        // Floating Listen pill, centred above the mini-player.
        var listen = Ui.Primary(Player.Current?.SurahId == surah && Player.IsPlaying ? "Listening" : "Listen", Glyphs.Headphones, () => PlayFrom(1));
        listen.HorizontalAlignment = HorizontalAlignment.Center;
        listen.VerticalAlignment = VerticalAlignment.Bottom;
        listen.Margin = new Thickness(0, 0, 0, Player.Queue.Count > 0 ? 130 : 28);
        listen.Translation = new System.Numerics.Vector3(0, 0, 16);
        listen.Shadow = new ThemeShadow();

        var grid = new Grid();
        grid.Children.Add(_list);
        grid.Children.Add(TopBar(s));
        grid.Children.Add(listen);

        _highlighted = 0;
        _timer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _timer.Interval = TimeSpan.FromMilliseconds(300);
        _timer.Tick += (_, _) => Follow();
        _timer.Start();
        return grid;
    }

    private static UIElement Header(Surah s, AppSettings settings)
    {
        TextBlock C(TextBlock t) { t.HorizontalAlignment = HorizontalAlignment.Center; t.TextAlignment = TextAlignment.Center; return t; }
        var col = Ui.Col(6,
            C(new TextBlock { Text = s.NameArabic, FontFamily = Ui.QuranFont, FontSize = 72, FlowDirection = FlowDirection.RightToLeft, Foreground = Ui.Res<Brush>("RehlaTextBrush") }),
            C(Ui.T($"{s.NameSimple} · {s.NameTranslated}", "TitleLarge")),
            C(Ui.T($"{Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}", "MetaText")));
        col.Margin = new Thickness(0, 56, 0, 8);
        if (s.Id != 1 && s.Id != 9)
        {
            var b = Ui.Arabic(Quran.Verses(1)[0].Arabic, settings.ArabicSize * 0.95);
            b.TextAlignment = TextAlignment.Center;
            b.HorizontalAlignment = HorizontalAlignment.Center;
            b.Margin = new Thickness(0, 28, 0, 0);
            col.Children.Add(b);
        }
        col.Children.Add(new Border { Width = 48, Height = 1.5, Background = Ui.Res<Brush>("RehlaHairlineBrush"), Margin = new Thickness(0, 18, 0, 24), HorizontalAlignment = HorizontalAlignment.Center });
        return col;
    }

    /// <summary>Top-right tools: display settings (Tт) and Surah navigation.</summary>
    private UIElement TopBar(Surah s)
    {
        var display = Ui.Ghost(Glyphs.TextSize, "Display", () => { }, 20);
        display.Flyout = DisplayFlyout();
        var more = new MenuFlyout();
        void Add(string text, string glyph, bool enabled, Action a)
        {
            var i = new MenuFlyoutItem { Text = text, Icon = new FontIcon { Glyph = glyph }, IsEnabled = enabled };
            i.Click += (_, _) => a();
            more.Items.Add(i);
        }
        Add("Previous Surah", Glyphs.Back, surah > 1, () => Nav.To(Route.Reader(surah - 1)));
        Add("Next Surah", Glyphs.Forward, surah < 114, () => Nav.To(Route.Reader(surah + 1)));
        Add("Go to verse…", Glyphs.Search, true, () => _ = GoToVerse(s));
        Add("Surah details", Glyphs.Info, true, () => Nav.To(Route.Surah(surah)));
        var bar = Ui.Row(4, display, Ui.Kebab(more));
        bar.HorizontalAlignment = HorizontalAlignment.Right;
        bar.VerticalAlignment = VerticalAlignment.Top;
        bar.Margin = new Thickness(0, 8, 28, 0);
        return bar;
    }

    private async Task GoToVerse(Surah s)
    {
        var box = new NumberBox { Header = $"Verse (1–{s.VersesCount})", Minimum = 1, Maximum = s.VersesCount, Value = 1, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Inline, Width = 240 };
        if (await Ui.Dialog("Go to verse", box, "Go") != ContentDialogResult.Primary || double.IsNaN(box.Value)) return;
        _list.ScrollIntoView(_rows[(int)Math.Clamp(box.Value, 1, s.VersesCount) - 1], ScrollIntoViewAlignment.Leading);
    }

    /// <summary>Text size, translations and follow-audio in one pop-up, like the mobile display sheet.</summary>
    private static Flyout DisplayFlyout()
    {
        var panel = Ui.Col(14);
        panel.Width = 340;
        var f = new Flyout { Content = panel };
        f.Opening += (_, _) =>
        {
            panel.Children.Clear();
            var s = Settings.Value;
            panel.Children.Add(Ui.T("Display", "TitleLarge"));
            var size = new Slider { Minimum = 20, Maximum = 60, StepFrequency = 2, Value = s.ArabicSize, Header = "Arabic text size" };
            panel.Children.Add(size);
            var follow = new ToggleSwitch { Header = "Follow the recitation", IsOn = s.FollowAudio };
            follow.Toggled += (_, _) => Settings.Update(x => x with { FollowAudio = follow.IsOn });
            panel.Children.Add(follow);
            panel.Children.Add(Ui.T("Translations", "LabelText"));
            foreach (var t in QuranService.Catalog)
            {
                var available = Quran.IsAvailable(t.Id);
                var cb = new CheckBox
                {
                    Content = available ? t.Name : $"{t.Name} · download", IsChecked = available && s.SafeTranslations.Contains(t.Id),
                    FontFamily = t.Language == TranslationLanguage.Urdu ? Ui.UrduFont : Ui.Manrope(500), FontSize = t.Language == TranslationLanguage.Urdu ? 13 : 14,
                };
                cb.Click += async (_, _) =>
                {
                    var on = cb.IsChecked == true;
                    if (on && !Quran.IsAvailable(t.Id))
                    {
                        cb.IsEnabled = false;
                        Messages.Show($"Downloading {t.Name}…");
                        var ok = await Quran.DownloadAsync(t.Id);
                        cb.IsEnabled = true;
                        if (!ok) { cb.IsChecked = false; Messages.Show("Couldn't download that translation. Check your connection.", true); return; }
                        cb.Content = t.Name;
                    }
                    Settings.Update(x =>
                    {
                        var list = x.SafeTranslations.Where(id => id != t.Id).ToList();
                        if (on) list.Add(t.Id);
                        return x with { Translations = list.ToArray() };
                    });
                };
                panel.Children.Add(cb);
            }
            f.Closed += Apply;
            void Apply(object? sender, object e)
            {
                f.Closed -= Apply;
                if (Math.Abs(size.Value - Settings.Value.ArabicSize) > 0.5) Settings.Update(x => x with { ArabicSize = size.Value });
                Nav.Refresh();
            }
        };
        return f;
    }

    private MenuFlyout VerseMenu(Surah s, Verse v, IReadOnlyList<string> translations)
    {
        var m = new MenuFlyout();
        var reference = $"{s.NameSimple} {s.Id}:{v.Number}";
        void Add(string label, string glyph, Action a)
        {
            var i = new MenuFlyoutItem { Text = label, Icon = new FontIcon { Glyph = glyph } };
            i.Click += (_, _) => a();
            m.Items.Add(i);
        }
        Add("Play from this verse", Glyphs.Play, () => PlayFrom(v.Number));
        m.Items.Add(new MenuFlyoutSeparator());
        Add("Copy verse and translation", Glyphs.Copy, () => Copy(string.Join("\n\n", new[] { v.Arabic }.Concat(translations).Append($"— {reference}"))));
        Add("Copy Arabic only", Glyphs.Copy, () => Copy($"{v.Arabic}\n— {reference}"));
        if (translations.Count > 0) Add("Copy translation only", Glyphs.Copy, () => Copy($"{string.Join("\n\n", translations)}\n— {reference}"));
        Add("Copy reference", Glyphs.Copy, () => Copy(reference));
        return m;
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
        var at = TimeSpan.Zero;
        if (verse > 1)
        {
            IReadOnlyList<VerseTiming>? timings = null;
            try { timings = await Timings.TimingsAsync(rec.Id, surah); } catch (Exception e) when (e is HttpRequestException or TaskCanceledException) { }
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
