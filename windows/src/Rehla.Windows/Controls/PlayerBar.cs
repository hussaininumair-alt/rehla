using Microsoft.UI.Dispatching;
using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Input;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Controls;

/// <summary>The now-playing bar: transport in the middle, queue, speed, sleep timer and volume as flyouts on the right.</summary>
public sealed class PlayerBar : Grid
{
    private readonly Grid _art = new() { Width = 56, Height = 56, CornerRadius = new CornerRadius(6) };
    private readonly TextBlock _title = new() { Style = Ui.S("BodyStrongTextBlockStyle"), TextTrimming = TextTrimming.CharacterEllipsis };
    private readonly TextBlock _sub = new() { Style = Ui.S("MetaText") };
    private readonly Button _play, _prev, _next, _fav;
    private readonly ToggleButton _shuffle, _repeat;
    private readonly Slider _seek = new() { Minimum = 0, IsThumbToolTipEnabled = false, VerticalAlignment = VerticalAlignment.Center };
    private readonly TextBlock _pos = new() { Style = Ui.S("MetaText"), Width = 52, TextAlignment = TextAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
    private readonly TextBlock _dur = new() { Style = Ui.S("MetaText"), Width = 52, VerticalAlignment = VerticalAlignment.Center };
    private readonly ProgressRing _buffering = new() { Width = 16, Height = 16, IsActive = false };
    private readonly DropDownButton _speed;
    private readonly Button _sleep, _queue, _volume;
    private readonly FontIcon _playIcon = new() { Glyph = Glyphs.Play, FontSize = 18 };
    private readonly FontIcon _favIcon = new() { Glyph = Glyphs.Heart, FontSize = 16 };
    private readonly FontIcon _repeatIcon = new() { Glyph = Glyphs.Repeat, FontSize = 16 };
    private readonly FontIcon _volIcon = new() { Glyph = Glyphs.Volume, FontSize = 16 };
    private readonly DispatcherQueueTimer _tick;
    private bool _dragging;

    public PlayerBar()
    {
        Padding = new Thickness(16, 10, 16, 10);
        ColumnSpacing = 16;
        BorderThickness = new Thickness(0, 1, 0, 0);
        BorderBrush = (Microsoft.UI.Xaml.Media.Brush)Application.Current.Resources["CardStrokeColorDefaultBrush"];
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(3, GridUnitType.Star), MinWidth = 200 });
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(4, GridUnitType.Star), MinWidth = 300 });
        ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(3, GridUnitType.Star), MinWidth = 220 });
        Visibility = Visibility.Collapsed;

        // Left: what's playing.
        var info = Ui.Col(0, _title, _sub);
        info.VerticalAlignment = VerticalAlignment.Center;
        var infoButton = new Button { Style = Ui.S("TileButton"), Content = Ui.Columns((Ui.Auto, _art), (Ui.Star, info)), Padding = new Thickness(4) };
        ToolTipService.SetToolTip(infoButton, "Read along");
        infoButton.Click += (_, _) => { if (Player.Current is { } t) Nav.To(Route.Reader(t.SurahId)); };
        _fav = Flat(_favIcon, "Favourite this recitation", () =>
        {
            if (Player.Current is not { } t) return;
            Library.SetFavouriteTrack(t, !Library.FavouriteTracks.Contains(t)); Update();
        });
        var left = Ui.Columns((Ui.Star, infoButton), (Ui.Auto, _fav));
        left.ColumnSpacing = 4;
        Add(left, 0);

        // Centre: transport and seek.
        _shuffle = new ToggleButton { Content = Ui.Icon(Glyphs.Shuffle), Padding = new Thickness(10, 8, 10, 8) };
        ToolTipService.SetToolTip(_shuffle, "Shuffle");
        _shuffle.Click += (_, _) => Player.SetShuffle(_shuffle.IsChecked == true);
        _prev = Flat(Ui.Icon(Glyphs.Previous), "Previous (Ctrl+Left)", Player.Previous, global::Windows.System.VirtualKey.Left);
        _play = new Button { Content = _playIcon, Style = Ui.S("AccentButtonStyle"), Width = 44, Height = 44, CornerRadius = new CornerRadius(22), Padding = new Thickness(0) };
        ToolTipService.SetToolTip(_play, "Play or pause (Ctrl+P)");
        _play.KeyboardAccelerators.Add(new KeyboardAccelerator { Key = global::Windows.System.VirtualKey.P, Modifiers = global::Windows.System.VirtualKeyModifiers.Control });
        _play.Click += (_, _) => Player.TogglePlay();
        _next = Flat(Ui.Icon(Glyphs.Next), "Next (Ctrl+Right)", Player.Next, global::Windows.System.VirtualKey.Right);
        _repeat = new ToggleButton { Content = _repeatIcon, Padding = new Thickness(10, 8, 10, 8) };
        ToolTipService.SetToolTip(_repeat, "Repeat");
        _repeat.Click += (_, _) => Player.SetRepeat(Player.Repeat switch { RepeatSetting.Off => RepeatSetting.All, RepeatSetting.All => RepeatSetting.One, _ => RepeatSetting.Off });
        var transport = Ui.Row(8, _shuffle, _prev, _play, _next, _repeat);
        transport.HorizontalAlignment = HorizontalAlignment.Center;

        _seek.ValueChanged += (_, e) => { if (_dragging) _pos.Text = Fmt.Duration(TimeSpan.FromSeconds(e.NewValue)); };
        _seek.AddHandler(PointerPressedEvent, new PointerEventHandler((_, _) => _dragging = true), true);
        _seek.AddHandler(PointerReleasedEvent, new PointerEventHandler((_, _) => { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; }), true);
        _seek.AddHandler(PointerCaptureLostEvent, new PointerEventHandler((_, _) => { if (_dragging) { Player.Seek(TimeSpan.FromSeconds(_seek.Value)); _dragging = false; } }), true);
        _seek.KeyUp += (_, _) => Player.Seek(TimeSpan.FromSeconds(_seek.Value));
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(_seek, "Seek");
        var seekRow = Ui.Columns((Ui.Auto, _pos), (Ui.Star, _seek), (Ui.Auto, _dur));
        seekRow.ColumnSpacing = 10;
        var centre = Ui.Col(2, transport, seekRow);
        centre.VerticalAlignment = VerticalAlignment.Center;
        Add(centre, 1);

        // Right: flyouts.
        _speed = new DropDownButton { Content = "1×", Flyout = SpeedMenu(), Padding = new Thickness(10, 6, 8, 6) };
        ToolTipService.SetToolTip(_speed, "Playback speed");
        _sleep = Flat(Ui.Icon(Glyphs.Sleep), "Sleep timer", () => { });
        _sleep.Flyout = SleepMenu();
        _queue = Flat(Ui.Icon(Glyphs.Queue), "Queue", () => { });
        _queue.Flyout = QueueFlyout();
        _volume = Flat(_volIcon, "Volume", () => { });
        _volume.Flyout = VolumeFlyout();
        var more = Flat(Ui.Icon(Glyphs.More), "More", () => { });
        more.Flyout = new MenuFlyout();
        ((MenuFlyout)more.Flyout).Opening += (_, _) =>
        {
            var m = (MenuFlyout)more.Flyout;
            m.Items.Clear();
            if (Player.Current is not { } t) return;
            Menus.AddTrackItems(m.Items, [t], true, true);
        };
        var right = Ui.Row(4, _buffering, _speed, _sleep, _queue, _volume, more);
        right.HorizontalAlignment = HorizontalAlignment.Right;
        right.VerticalAlignment = VerticalAlignment.Center;
        Add(right, 2);

        Player.StateChanged += (_, _) => Update();
        Library.Changed += (_, _) => DispatcherQueue.TryEnqueue(Update);
        _tick = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _tick.Interval = TimeSpan.FromMilliseconds(250);
        _tick.Tick += (_, _) => Tick();
        _tick.Start();
        Update();
    }

    private void Add(FrameworkElement e, int col) { SetColumn(e, col); Children.Add(e); }

    private static Button Flat(UIElement content, string tip, Action click, global::Windows.System.VirtualKey? ctrlKey = null)
    {
        var b = new Button { Content = content, Background = new Microsoft.UI.Xaml.Media.SolidColorBrush(Microsoft.UI.Colors.Transparent), BorderThickness = new Thickness(0), Padding = new Thickness(10, 8, 10, 8) };
        ToolTipService.SetToolTip(b, tip);
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(b, tip);
        if (ctrlKey is { } k) b.KeyboardAccelerators.Add(new KeyboardAccelerator { Key = k, Modifiers = global::Windows.System.VirtualKeyModifiers.Control });
        b.Click += (_, _) => click();
        return b;
    }

    private static readonly double[] Speeds = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];

    private MenuFlyout SpeedMenu()
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) =>
        {
            m.Items.Clear();
            foreach (var s in Speeds)
            {
                var i = new RadioMenuFlyoutItem { Text = s == 1 ? "Normal" : $"{s:0.##}×", GroupName = "speed", IsChecked = Math.Abs(Player.Speed - s) < 0.01 };
                i.Click += (_, _) => Player.SetSpeed(s);
                m.Items.Add(i);
            }
        };
        return m;
    }

    private MenuFlyout SleepMenu()
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) =>
        {
            m.Items.Clear();
            if (Player.SleepAt is { } at)
                m.Items.Add(new MenuFlyoutItem { Text = $"Stops at {Fmt.Time(at, Settings.Value.SafePrayer.Use24h)}", IsEnabled = false });
            else if (Player.SleepAtEndOfSurah)
                m.Items.Add(new MenuFlyoutItem { Text = "Stops at the end of this Surah", IsEnabled = false });
            foreach (var (label, minutes) in new (string, int?)[] { ("15 minutes", 15), ("30 minutes", 30), ("45 minutes", 45), ("1 hour", 60), ("End of this Surah", 0) })
            {
                var i = new MenuFlyoutItem { Text = label };
                i.Click += (_, _) => { Player.SetSleepTimer(minutes); Messages.Show(minutes == 0 ? "Stopping at the end of this Surah" : $"Stopping in {label}"); };
                m.Items.Add(i);
            }
            if (Player.SleepAt != null || Player.SleepAtEndOfSurah)
            {
                m.Items.Add(new MenuFlyoutSeparator());
                var off = new MenuFlyoutItem { Text = "Turn off sleep timer", Icon = new FontIcon { Glyph = Glyphs.Close } };
                off.Click += (_, _) => Player.SetSleepTimer(null);
                m.Items.Add(off);
            }
        };
        return m;
    }

    private Flyout VolumeFlyout()
    {
        var slider = new Slider { Minimum = 0, Maximum = 100, Width = 200, Header = "Volume" };
        slider.ValueChanged += (_, e) => { Player.Volume = e.NewValue / 100; UpdateVolumeIcon(); };
        var f = new Flyout { Content = slider };
        f.Opening += (_, _) => slider.Value = Math.Round(Player.Volume * 100);
        return f;
    }

    private void UpdateVolumeIcon() => _volIcon.Glyph = Player.Volume < 0.01 ? Glyphs.Mute : Glyphs.Volume;

    /// <summary>The queue as a reorderable list; drag to reorder, right-click to remove.</summary>
    private Flyout QueueFlyout()
    {
        var list = new ListView { ItemContainerStyle = Ui.S("StretchItem"), SelectionMode = ListViewSelectionMode.None, IsItemClickEnabled = true, CanReorderItems = true, AllowDrop = true, CanDragItems = true, MaxHeight = 460 };
        var header = Ui.T("Up next", "SubtitleTextBlockStyle");
        var clear = new HyperlinkButton { Content = "Clear upcoming" };
        var panel = Ui.Col(8, Ui.Columns((Ui.Star, header), (Ui.Auto, clear)), list);
        panel.Width = 380;
        var f = new Flyout { Content = panel, Placement = FlyoutPlacementMode.TopEdgeAlignedRight };
        var rows = new Dictionary<object, int>();

        void Fill()
        {
            list.Items.Clear(); rows.Clear();
            var q = Player.Queue;
            for (var i = 0; i < q.Count; i++)
            {
                var index = i;
                var t = q[i];
                var s = Surahs.Get(t.SurahId);
                var rec = Catalog.Recording(t.RecordingId);
                var current = i == Player.CurrentIndex;
                var art = s == null ? null : Ui.Artwork(Art.Surah(s), 40, 40, radius: 4);
                var row = Ui.ListRow(art, s?.NameSimple ?? $"Surah {t.SurahId}",
                    (current ? "Now playing · " : "") + (rec != null ? Catalog.Reciter(rec.ReciterId)?.NameEn : ""),
                    current ? Ui.Icon(Glyphs.Volume) : null, () => Player.SkipTo(index));
                var menu = new MenuFlyout();
                var remove = new MenuFlyoutItem { Text = "Remove from queue", Icon = new FontIcon { Glyph = Glyphs.Delete }, IsEnabled = !current };
                remove.Click += (_, _) => { Player.RemoveAt(index); Fill(); };
                var go = new MenuFlyoutItem { Text = "Go to Surah", Icon = new FontIcon { Glyph = Glyphs.Info } };
                go.Click += (_, _) => { f.Hide(); Nav.To(Route.Surah(t.SurahId)); };
                menu.Items.Add(remove); menu.Items.Add(go);
                row.ContextFlyout = menu;
                rows[row] = i;
                list.Items.Add(row);
            }
            if (q.Count == 0) list.Items.Add(Ui.T("Nothing queued", "SecondaryText"));
        }
        list.ItemClick += (_, e) => { if (e.ClickedItem is FrameworkElement { Tag: Action a }) a(); Fill(); };
        list.DragItemsCompleted += (_, e) =>
        {
            if (e.Items.FirstOrDefault() is not { } item || !rows.TryGetValue(item, out var from)) return;
            Player.Move(from, list.Items.IndexOf(item));
            Fill();
        };
        clear.Click += (_, _) => { Player.ClearUpcoming(); Fill(); };
        f.Opening += (_, _) => Fill();
        return f;
    }

    private void Update()
    {
        var t = Player.Current;
        Visibility = t == null && Player.Queue.Count == 0 ? Visibility.Collapsed : Visibility.Visible;
        if (t is { } track)
        {
            var s = Surahs.Get(track.SurahId);
            var rec = Catalog.Recording(track.RecordingId);
            _title.Text = s == null ? "" : $"{s.NameSimple} · {s.NameTranslated}";
            _sub.Text = rec == null ? "" : $"{Catalog.Reciter(rec.ReciterId)?.NameEn} · {rec.Label(false)}";
            _art.Children.Clear();
            if (s != null) _art.Children.Add(Ui.Artwork(Art.Surah(s), 56, 56, s.NameArabic, 16, 6));
            var fav = Library.FavouriteTracks.Contains(track);
            _favIcon.Glyph = fav ? Glyphs.HeartFill : Glyphs.Heart;
            ToolTipService.SetToolTip(_fav, fav ? "Remove from favourites" : "Favourite this recitation");
        }
        _playIcon.Glyph = Player.IsPlaying ? Glyphs.Pause : Glyphs.Play;
        Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(_play, Player.IsPlaying ? "Pause" : "Play");
        _shuffle.IsChecked = Player.Shuffle;
        _repeat.IsChecked = Player.Repeat != RepeatSetting.Off;
        _repeatIcon.Glyph = Player.Repeat == RepeatSetting.One ? Glyphs.RepeatOne : Glyphs.Repeat;
        ToolTipService.SetToolTip(_repeat, Player.Repeat switch { RepeatSetting.All => "Repeat all", RepeatSetting.One => "Repeat this Surah", _ => "Repeat off" });
        _speed.Content = Math.Abs(Player.Speed - 1) < 0.01 ? "1×" : $"{Player.Speed:0.##}×";
        _sleep.Opacity = Player.SleepAt != null || Player.SleepAtEndOfSurah ? 1 : 0.75;
        UpdateVolumeIcon();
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
        _dur.Text = d > TimeSpan.Zero ? Fmt.Duration(d) : "--:--";
    }
}
