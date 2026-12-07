using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Views;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Controls;

/// <summary>
/// The floating mini-player from the mobile app, widened for desktop: artwork and title on the left
/// (click to open Now Playing), transport and seek in the middle, the player's tools on the right.
/// </summary>
public sealed class MiniPlayer : UserControl
{
    private readonly Grid _art = new() { Width = 60, Height = 60 };
    private readonly TextBlock _title = Ui.T("", "TitleMedium");
    private readonly TextBlock _sub = Ui.T("", "MetaText");
    private readonly Button _play;
    private readonly FontIcon _playIcon = Ui.Icon(Glyphs.Play, 18, Ui.PlumInk);
    private readonly PlayerIcon _fav, _repeat, _shuffle, _sleep, _volume;
    private readonly Button _speed;
    private readonly Slider _seek = new() { Minimum = 0, IsThumbToolTipEnabled = false, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, -6, 0, -6) };
    private readonly TextBlock _pos = new() { Style = Ui.S("MetaText"), Width = 46, TextAlignment = TextAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
    private readonly TextBlock _dur = new() { Style = Ui.S("MetaText"), Width = 46, VerticalAlignment = VerticalAlignment.Center };
    private readonly ProgressRing _buffering = new() { Width = 16, Height = 16, IsActive = false, Visibility = Visibility.Collapsed };
    private readonly DispatcherQueueTimer _tick;
    private readonly Grid _layout;
    private readonly StackPanel _tools;
    private bool _dragging;

    public MiniPlayer()
    {
        var card = new Border { Style = Ui.S("PlayerCard"), Background = Ui.Res<Brush>("RehlaElevatedBrush"), Padding = new Thickness(12, 10, 16, 10) };
        card.Translation = new System.Numerics.Vector3(0, 0, 24);
        card.Shadow = new ThemeShadow();
        Visibility = Visibility.Collapsed;

        // Left: what's playing. Clicking opens the full player, as tapping the mini-player does on mobile.
        var info = Ui.Col(2, _title, _sub);
        info.VerticalAlignment = VerticalAlignment.Center;
        var open = new Button { Style = Ui.S("TileButton"), Content = Ui.Columns((Ui.Auto, _art), (Ui.Star, info)), Padding = new Thickness(0, 0, 8, 0) };
        ToolTipService.SetToolTip(open, "Open Now Playing");
        Ui.AutomationProperties(open, "Open Now Playing");
        open.Click += (_, _) => Nav.To(new Route("player"));
        _fav = new PlayerIcon(Glyphs.Heart, "Favourite this recitation", () =>
        {
            if (Player.Current is { } t) Library.SetFavouriteTrack(t, !Library.FavouriteTracks.Contains(t));
        });
        var left = Ui.Columns((Ui.Star, open), (Ui.Auto, _fav));
        left.ColumnSpacing = 2;

        // Centre: transport and seek.
        _play = Parts.PlayCircle(() => Player.TogglePlay(), 44);
        _play.Content = _playIcon;
        _play.KeyboardAccelerators.Add(new KeyboardAccelerator { Key = global::Windows.System.VirtualKey.P, Modifiers = global::Windows.System.VirtualKeyModifiers.Control });
        ToolTipService.SetToolTip(_play, "Play or pause (Ctrl+P)");
        var prev = new PlayerIcon(Glyphs.Previous, "Previous (Ctrl+Left)", () => Player.Previous());
        prev.KeyboardAccelerators.Add(new KeyboardAccelerator { Key = global::Windows.System.VirtualKey.Left, Modifiers = global::Windows.System.VirtualKeyModifiers.Control });
        var next = new PlayerIcon(Glyphs.Next, "Next (Ctrl+Right)", () => Player.Next());
        next.KeyboardAccelerators.Add(new KeyboardAccelerator { Key = global::Windows.System.VirtualKey.Right, Modifiers = global::Windows.System.VirtualKeyModifiers.Control });
        var back10 = new PlayerIcon(Glyphs.Rewind, "Back 10 seconds", () => Player.SkipBy(-10));
        var fwd10 = new PlayerIcon(Glyphs.FastForward, "Forward 10 seconds", () => Player.SkipBy(10));
        var transport = Ui.Row(6, back10, prev, _play, next, fwd10);
        transport.HorizontalAlignment = HorizontalAlignment.Center;

        _seek.AddHandler(PointerPressedEvent, new PointerEventHandler((_, _) => _dragging = true), true);
        _seek.AddHandler(PointerReleasedEvent, new PointerEventHandler((_, _) => { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; }), true);
        _seek.AddHandler(PointerCaptureLostEvent, new PointerEventHandler((_, _) => { if (_dragging) { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; } }), true);
        _seek.ValueChanged += (_, e) => { if (_dragging) _pos.Text = Fmt.Duration(TimeSpan.FromSeconds(e.NewValue)); };
        _seek.KeyUp += (_, _) => Player.Seek(TimeSpan.FromSeconds(_seek.Value));
        Ui.AutomationProperties(_seek, "Seek");
        var seekRow = Ui.Columns((Ui.Auto, _pos), (Ui.Star, _seek), (Ui.Auto, _dur));
        seekRow.ColumnSpacing = 10;
        var centre = Ui.Col(0, transport, seekRow);
        centre.VerticalAlignment = VerticalAlignment.Center;

        // Right: the same tools as the mobile player's bottom bar.
        _speed = new Button { Style = Ui.S("GhostButton"), Content = new TextBlock { Text = "1.0×", Style = Ui.S("LabelText"), FontSize = 13.5 }, Flyout = PlayerFlyouts.Speed(), Padding = new Thickness(10) };
        ToolTipService.SetToolTip(_speed, "Playback speed");
        _repeat = new PlayerIcon(Glyphs.Repeat, "Repeat", PlayerFlyouts.CycleRepeat);
        _shuffle = new PlayerIcon(Glyphs.Shuffle, "Shuffle", () => Player.SetShuffle(!Player.Shuffle));
        _sleep = new PlayerIcon(Glyphs.Sleep, "Sleep timer") { Flyout = PlayerFlyouts.Sleep() };
        var read = new PlayerIcon(Glyphs.Read, "Read along", () => { if (Player.Current is { } t) Nav.To(Route.Reader(t.SurahId)); });
        var queue = new PlayerIcon(Glyphs.Queue, "Queue") { Flyout = PlayerFlyouts.Queue() };
        _volume = new PlayerIcon(Glyphs.Volume, "Volume");
        _volume.Flyout = PlayerFlyouts.Volume(UpdateVolume);
        var more = new PlayerIcon(Glyphs.More, "More") { Flyout = PlayerFlyouts.More() };
        _tools = Ui.Row(0, _buffering, _speed, _repeat, _shuffle, _sleep, read, queue, _volume, more);
        _tools.HorizontalAlignment = HorizontalAlignment.Right;
        _tools.VerticalAlignment = VerticalAlignment.Center;
        _buffering.Margin = new Thickness(0, 0, 8, 0);

        _layout = new Grid { ColumnSpacing = 18 };
        _layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(3, GridUnitType.Star), MinWidth = 220 });
        _layout.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(4, GridUnitType.Star), MinWidth = 280 });
        _layout.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        Add(left, 0); Add(centre, 1); Add(_tools, 2);
        card.Child = _layout;
        Content = card;
        SizeChanged += (_, e) => Fit(e.NewSize.Width);

        Player.StateChanged += (_, _) => Update();
        Library.Changed += (_, _) => DispatcherQueue.TryEnqueue(Update);
        _tick = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _tick.Interval = TimeSpan.FromMilliseconds(250);
        _tick.Tick += (_, _) => Tick();
        _tick.Start();
        Update();
    }

    private void Add(FrameworkElement e, int col) { Grid.SetColumn(e, col); _layout.Children.Add(e); }

    /// <summary>On narrow windows the less-used tools move into the More menu's neighbours: show only the essentials.</summary>
    private void Fit(double width)
    {
        var narrow = width < 1080;
        for (var i = 0; i < _tools.Children.Count; i++)
        {
            var keep = _tools.Children[i] == _buffering || _tools.Children[i] == _volume || _tools.Children[i] == _tools.Children[^1] || _tools.Children[i] == _tools.Children[6];
            _tools.Children[i].Visibility = narrow && !keep ? Visibility.Collapsed : Visibility.Visible;
        }
        if (_buffering.IsActive) _buffering.Visibility = Visibility.Visible; else _buffering.Visibility = Visibility.Collapsed;
    }

    private void UpdateVolume() => _volume.Glyph = Player.Volume < 0.01 ? Glyphs.Mute : Glyphs.Volume;

    private void Update()
    {
        var t = Player.Current;
        Visibility = t == null && Player.Queue.Count == 0 ? Visibility.Collapsed : Visibility.Visible;
        if (t is { } track)
        {
            var s = Surahs.Get(track.SurahId);
            var rec = Catalog.Recording(track.RecordingId);
            _title.Text = s?.NameSimple ?? "";
            _sub.Text = rec == null ? "" : Catalog.Reciter(rec.ReciterId)?.NameEn ?? "";
            _art.Children.Clear();
            if (s != null) _art.Children.Add(Ui.Artwork(Art.Surah(s), 60, 60, s.NameArabic, 17, 12));
            var fav = Library.FavouriteTracks.Contains(track);
            _fav.Glyph = fav ? Glyphs.HeartFill : Glyphs.Heart;
            _fav.On = fav;
            _fav.SetName(fav ? "Remove from favourites" : "Favourite this recitation");
        }
        _playIcon.Glyph = Player.IsPlaying ? Glyphs.Pause : Glyphs.Play;
        Ui.AutomationProperties(_play, Player.IsPlaying ? "Pause" : "Play");
        _shuffle.On = Player.Shuffle;
        _repeat.On = Player.Repeat != RepeatSetting.Off;
        _repeat.Glyph = PlayerFlyouts.RepeatGlyph;
        _repeat.SetName(PlayerFlyouts.RepeatName);
        ((TextBlock)_speed.Content).Text = PlayerFlyouts.SpeedLabel;
        _sleep.On = Player.SleepAt != null || Player.SleepAtEndOfSurah;
        UpdateVolume();
        Tick();
    }

    private void Tick()
    {
        if (Visibility != Visibility.Visible) return;
        _buffering.IsActive = Player.IsBuffering;
        _buffering.Visibility = Player.IsBuffering ? Visibility.Visible : Visibility.Collapsed;
        if (_dragging) return;
        var d = Player.Duration;
        _seek.Maximum = Math.Max(1, d.TotalSeconds);
        _seek.Value = Math.Min(_seek.Maximum, Player.Position.TotalSeconds);
        _pos.Text = Fmt.Duration(Player.Position);
        _dur.Text = d > TimeSpan.Zero ? Fmt.Duration(d) : "-:--";
    }
}
