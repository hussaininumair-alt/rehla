using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Controls;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>
/// The full player from the mobile app: "Playing from", large artwork, title and reciter, seek, transport with
/// ten-second skips, and the bottom tool pill (speed, repeat, shuffle, sleep, read, queue). Side by side on desktop.
/// </summary>
public sealed class NowPlayingView : View
{
    private DispatcherQueueTimer? _timer;
    private Track? _shown;
    private Slider _seek = new();
    private TextBlock _pos = new(), _dur = new();
    private FontIcon _playIcon = new();
    private PlayerIcon? _repeat, _shuffle, _sleep;
    private Button? _speed;
    private bool _dragging;

    public override Watch Watches => Watch.Library | Watch.Downloads;

    public override UIElement Build()
    {
        Player.StateChanged -= OnState;
        Player.StateChanged += OnState;
        _shown = Player.Current;
        if (Player.Current is not { } t || Surahs.Get(t.SurahId) is not { } s)
            return Page(Ui.Empty(Glyphs.Play, "Nothing playing", "Choose a Surah or a reciter to start listening.", Ui.Primary("Explore", Glyphs.Explore, () => Nav.Top(Route.Explore()))));
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);

        var root = new Grid();
        root.Children.Add(new Image { Source = Art.Surah(s, wide: true), Stretch = Stretch.UniformToFill, Opacity = 0.22 });
        root.Children.Add(new Border { Background = Fade() });

        // Top: close, "Playing from", more.
        var from = Ui.Col(2, Centre(Ui.T("PLAYING FROM", "Eyebrow")), Centre(Ui.T(rec?.Label(false) ?? "", "TitleMedium")));
        var top = Ui.Columns((Ui.Auto, Ui.Ghost(Glyphs.ChevronDown, "Close Now Playing", Nav.Back, 20)), (Ui.Star, from), (Ui.Auto, new PlayerIcon(Glyphs.More, "More") { Flyout = PlayerFlyouts.More() }));
        top.Margin = new Thickness(28, 8, 28, 0);
        top.VerticalAlignment = VerticalAlignment.Top;

        // Artwork.
        var art = new Viewbox { Child = Ui.Artwork(Art.Surah(s), 520, 520, s.NameArabic, 120, 28, s.Id.ToString()), MaxWidth = 520, MaxHeight = 520, Stretch = Stretch.Uniform };

        // Title, reciter, favourite.
        var reciterLink = new HyperlinkButton { Padding = new Thickness(0), Content = new TextBlock { Text = reciter?.NameEn ?? "", Style = Ui.S("AccentText"), FontSize = 18 } };
        reciterLink.Click += (_, _) => { if (rec != null) Nav.To(Route.Reciter(rec.ReciterId)); };
        var fav = Library.FavouriteTracks.Contains(t);
        var heart = new PlayerIcon(fav ? Glyphs.HeartFill : Glyphs.Heart, fav ? "Remove from favourites" : "Favourite this recitation", () => Library.SetFavouriteTrack(t, !fav), 22) { On = fav };
        var titleRow = Ui.Columns((Ui.Star, Ui.Col(4, Ui.T(s.NameSimple, "DisplayText"), reciterLink)), (Ui.Auto, Ui.Row(4, heart, Parts.DownloadMark(t))));
        foreach (var c in ((StackPanel)titleRow.Children[1]).Children.OfType<FrameworkElement>()) c.VerticalAlignment = VerticalAlignment.Center;
        titleRow.Children[1].SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);

        // Seek.
        _seek = new Slider { Minimum = 0, IsThumbToolTipEnabled = false };
        _seek.AddHandler(UIElement.PointerPressedEvent, new PointerEventHandler((_, _) => _dragging = true), true);
        _seek.AddHandler(UIElement.PointerReleasedEvent, new PointerEventHandler((_, _) => { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; }), true);
        _seek.AddHandler(UIElement.PointerCaptureLostEvent, new PointerEventHandler((_, _) => { if (_dragging) { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; } }), true);
        _seek.ValueChanged += (_, e) => { if (_dragging) _pos.Text = Fmt.Duration(TimeSpan.FromSeconds(e.NewValue)); };
        _seek.KeyUp += (_, _) => Player.Seek(TimeSpan.FromSeconds(_seek.Value));
        Ui.AutomationProperties(_seek, "Seek");
        _pos = Ui.T("0:00", "MetaText");
        _dur = Ui.T("-:--", "MetaText");
        var times = Ui.Columns((Ui.Star, _pos), (Ui.Auto, _dur));
        times.Margin = new Thickness(0, -6, 0, 0);

        // Transport.
        _playIcon = Ui.Icon(Player.IsPlaying ? Glyphs.Pause : Glyphs.Play, 30, Ui.PlumInk);
        var play = Parts.PlayCircle(Player.TogglePlay, 84);
        play.Content = _playIcon;
        var transport = Ui.Columns(
            (Ui.Star, new PlayerIcon(Glyphs.Rewind, "Back 10 seconds", () => Player.SkipBy(-10), 24)),
            (Ui.Star, new PlayerIcon(Glyphs.Previous, "Previous", Player.Previous, 26)),
            (Ui.Auto, play),
            (Ui.Star, new PlayerIcon(Glyphs.Next, "Next", Player.Next, 26)),
            (Ui.Star, new PlayerIcon(Glyphs.FastForward, "Forward 10 seconds", () => Player.SkipBy(10), 24)));
        foreach (var c in transport.Children.OfType<FrameworkElement>()) { c.HorizontalAlignment = HorizontalAlignment.Center; c.VerticalAlignment = VerticalAlignment.Center; }
        transport.Margin = new Thickness(0, 14, 0, 20);

        // The tool pill.
        _speed = new Button { Style = Ui.S("GhostButton"), Content = new TextBlock { Text = PlayerFlyouts.SpeedLabel, Style = Ui.S("LabelText"), FontSize = 15 }, Flyout = PlayerFlyouts.Speed(), Padding = new Thickness(12) };
        ToolTipService.SetToolTip(_speed, "Playback speed");
        _repeat = new PlayerIcon(PlayerFlyouts.RepeatGlyph, PlayerFlyouts.RepeatName, PlayerFlyouts.CycleRepeat, 20);
        _shuffle = new PlayerIcon(Glyphs.Shuffle, "Shuffle", () => Player.SetShuffle(!Player.Shuffle), 20);
        _sleep = new PlayerIcon(Glyphs.Sleep, "Sleep timer", null, 20) { Flyout = PlayerFlyouts.Sleep() };
        var read = new PlayerIcon(Glyphs.Read, "Read along", () => Nav.To(Route.Reader(t.SurahId)), 20);
        var queue = new PlayerIcon(Glyphs.Queue, "Queue", null, 20) { Flyout = PlayerFlyouts.Queue() };
        var volume = new PlayerIcon(Player.Volume < 0.01 ? Glyphs.Mute : Glyphs.Volume, "Volume", null, 20);
        volume.Flyout = PlayerFlyouts.Volume(() => volume.Glyph = Player.Volume < 0.01 ? Glyphs.Mute : Glyphs.Volume);
        var tools = Ui.Columns((Ui.Star, _speed), (Ui.Star, _repeat), (Ui.Star, _shuffle), (Ui.Star, _sleep), (Ui.Star, read), (Ui.Star, queue), (Ui.Star, volume));
        tools.ColumnSpacing = 0;
        foreach (var c in tools.Children.OfType<FrameworkElement>()) c.HorizontalAlignment = HorizontalAlignment.Center;
        var pill = new Border { Child = tools, CornerRadius = new CornerRadius(34), Padding = new Thickness(10, 6, 10, 6), BorderThickness = new Thickness(1), BorderBrush = Ui.Res<Brush>("RehlaHairlineBrush"), Background = Ui.Res<Brush>("RehlaCardBrush") };

        // Up next.
        var upcoming = Player.Queue.Skip(Player.CurrentIndex + 1).Take(3).ToList();
        UIElement? next = null;
        if (upcoming.Count > 0)
        {
            var start = Player.CurrentIndex + 1;
            next = Ui.Col(0, Ui.Header("Up next"), Ui.List(upcoming.Select((x, i) => Parts.SurahTrackRow(x, () => Player.SkipTo(start + i), showArabic: false))));
        }

        var controls = Ui.Col(14, titleRow, _seek, times, transport, pill, next);
        controls.VerticalAlignment = VerticalAlignment.Center;
        controls.MaxWidth = 560;

        var body = new Grid { ColumnSpacing = 64, MaxWidth = 1280, Padding = new Thickness(56, 96, 56, 48) };
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        body.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        art.VerticalAlignment = VerticalAlignment.Center;
        Grid.SetColumn(controls, 1);
        body.Children.Add(art);
        body.Children.Add(controls);

        root.Children.Add(new ScrollViewer { Content = body, VerticalScrollBarVisibility = ScrollBarVisibility.Auto });
        root.Children.Add(top);

        _timer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _timer.Interval = TimeSpan.FromMilliseconds(250);
        _timer.Tick += (_, _) => Tick();
        _timer.Start();
        Tick();
        return root;
    }

    private static Brush Fade()
    {
        var page = Ui.Res<Brush>("RehlaPageBrush") is SolidColorBrush b ? b.Color : Microsoft.UI.Colors.Black;
        var g = new LinearGradientBrush { StartPoint = new global::Windows.Foundation.Point(0, 0), EndPoint = new global::Windows.Foundation.Point(0, 1) };
        g.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(0x60, page.R, page.G, page.B), Offset = 0 });
        g.GradientStops.Add(new GradientStop { Color = page, Offset = 0.9 });
        return g;
    }

    private static TextBlock Centre(TextBlock t) { t.HorizontalAlignment = HorizontalAlignment.Center; return t; }

    private void OnState(object? sender, EventArgs e)
    {
        if (Player.Current != _shown) { Nav.Refresh(); return; }
        Tick();
    }

    private void Tick()
    {
        _playIcon.Glyph = Player.IsPlaying ? Glyphs.Pause : Glyphs.Play;
        if (_repeat != null) { _repeat.Glyph = PlayerFlyouts.RepeatGlyph; _repeat.On = Player.Repeat != RepeatSetting.Off; _repeat.SetName(PlayerFlyouts.RepeatName); }
        if (_shuffle != null) _shuffle.On = Player.Shuffle;
        if (_sleep != null) _sleep.On = Player.SleepAt != null || Player.SleepAtEndOfSurah;
        if (_speed?.Content is TextBlock sp) sp.Text = PlayerFlyouts.SpeedLabel;
        if (_dragging) return;
        var d = Player.Duration;
        _seek.Maximum = Math.Max(1, d.TotalSeconds);
        _seek.Value = Math.Min(_seek.Maximum, Player.Position.TotalSeconds);
        _pos.Text = Fmt.Duration(Player.Position);
        _dur.Text = d > TimeSpan.Zero ? Fmt.Duration(d) : "-:--";
    }

    public override void Detach()
    {
        _timer?.Stop();
        Player.StateChanged -= OnState;
    }
}
