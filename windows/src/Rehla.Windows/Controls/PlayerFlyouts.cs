using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Controls;

/// <summary>The player's pop-ups, shared by the mini-player and the Now Playing screen.</summary>
public static class PlayerFlyouts
{
    public static readonly double[] Speeds = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];
    public static string SpeedLabel => Math.Abs(Player.Speed - 1) < 0.01 ? "1.0×" : $"{Player.Speed:0.0#}×";

    public static MenuFlyout Speed()
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) =>
        {
            m.Items.Clear();
            foreach (var s in Speeds)
            {
                var i = new RadioMenuFlyoutItem { Text = s == 1 ? "Normal" : $"{s:0.0#}×", GroupName = "speed", IsChecked = Math.Abs(Player.Speed - s) < 0.01 };
                i.Click += (_, _) => Player.SetSpeed(s);
                m.Items.Add(i);
            }
        };
        return m;
    }

    public static MenuFlyout Sleep()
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

    public static Flyout Volume(Action changed)
    {
        var slider = new Slider { Minimum = 0, Maximum = 100, Width = 220, Header = "Volume" };
        slider.ValueChanged += (_, e) => { Player.Volume = e.NewValue / 100; changed(); };
        var f = new Flyout { Content = slider };
        f.Opening += (_, _) => slider.Value = Math.Round(Player.Volume * 100);
        return f;
    }

    public static MenuFlyout More() => Dyn(m => { if (Player.Current is { } t) Menus.AddTrackItems(m.Items, [t], true, true); });

    private static MenuFlyout Dyn(Action<MenuFlyout> fill)
    {
        var m = new MenuFlyout();
        m.Opening += (_, _) => { m.Items.Clear(); fill(m); };
        return m;
    }

    /// <summary>The queue: drag to reorder, click to jump, right-click to remove.</summary>
    public static Flyout Queue()
    {
        var list = new ListView { ItemContainerStyle = Ui.S("StretchItem"), SelectionMode = ListViewSelectionMode.None, IsItemClickEnabled = true, CanReorderItems = true, AllowDrop = true, CanDragItems = true, MaxHeight = 480 };
        var clear = Ui.Link("Clear upcoming", () => { });
        var panel = Ui.Col(8, Ui.Columns((Ui.Star, Ui.T("Up next", "TitleLarge")), (Ui.Auto, clear)), list);
        panel.Width = 400;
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
                var art = s == null ? null : Ui.Artwork(Art.Surah(s), 44, 44, s.NameArabic, 11, 10);
                var row = Ui.ListRow(art, s?.NameSimple ?? $"Surah {t.SurahId}",
                    (current ? "Now playing · " : "") + (rec != null ? Catalog.Reciter(rec.ReciterId)?.NameEn : ""),
                    current ? Ui.Icon(Glyphs.Volume, 14, Ui.Res<Microsoft.UI.Xaml.Media.Brush>("RehlaAccentTextBrush")) : null, () => Player.SkipTo(index));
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

    public static string RepeatGlyph => Player.Repeat == RepeatSetting.One ? Glyphs.RepeatOne : Glyphs.Repeat;
    public static string RepeatName => Player.Repeat switch { RepeatSetting.All => "Repeat all", RepeatSetting.One => "Repeat this Surah", _ => "Repeat off" };
    public static void CycleRepeat() => Player.SetRepeat(Player.Repeat switch { RepeatSetting.Off => RepeatSetting.All, RepeatSetting.All => RepeatSetting.One, _ => RepeatSetting.Off });
}

/// <summary>A small icon button whose glyph and "on" colour can change; used in the player bars.</summary>
public sealed class PlayerIcon : Button
{
    private readonly FontIcon _icon;
    public PlayerIcon(string glyph, string name, Action? click = null, double size = 17)
    {
        Style = Ui.S("GhostButton");
        Padding = new Thickness(11);
        _icon = Ui.Icon(glyph, size);
        Content = _icon;
        SetName(name);
        if (click != null) Click += (_, _) => click();
    }
    public string Glyph { set => _icon.Glyph = value; }
    public bool On { set => _icon.Foreground = value ? Ui.Res<Microsoft.UI.Xaml.Media.Brush>("RehlaAccentTextBrush") : Ui.Res<Microsoft.UI.Xaml.Media.Brush>("RehlaTextBrush"); }
    public void SetName(string name) { ToolTipService.SetToolTip(this, name); Ui.AutomationProperties(this, name); }
}
