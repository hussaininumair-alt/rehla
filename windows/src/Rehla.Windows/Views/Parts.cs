using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>The mobile app's components, sized for a desktop window.</summary>
public static class Parts
{
    // ---- Tiles ----

    /// <summary>Square Surah tile: artwork with the number in pink and the Arabic name, then English name and meaning.</summary>
    public static Button SurahSquare(Surah s, double size = 180)
    {
        var col = Ui.Col(3, Ui.Artwork(Art.Surah(s), size, size, s.NameArabic, size / 4.6, 16, s.Id.ToString()),
            Spacer(6), Ui.T(s.NameSimple, "TitleMedium"), Ui.T(s.NameTranslated, "MetaText"));
        return Tile(col, size, () => Nav.To(Route.Surah(s.Id)), Menus.ForSurah(s.Id), $"{s.NameSimple}, {s.NameTranslated}");
    }

    /// <summary>Round reciter avatar with the name underneath.</summary>
    public static Button ReciterCircle(Reciter r, double size = 128)
    {
        var name = new TextBlock { Text = r.NameEn, Style = Ui.S("TitleMedium"), TextAlignment = TextAlignment.Center, TextWrapping = TextWrapping.WrapWholeWords, MaxLines = 2, HorizontalAlignment = HorizontalAlignment.Center };
        var col = Ui.Col(10, Ui.Avatar(r.ArabicInitial, size), name);
        col.HorizontalAlignment = HorizontalAlignment.Center;
        return Tile(col, size + 16, () => Nav.To(Route.Reciter(r.Id)), Menus.ForReciter(r), r.NameEn);
    }

    public static Button TrackSquare(Track t, double size = 180)
    {
        var s = Surahs.Get(t.SurahId)!;
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
        var col = Ui.Col(3, Ui.Artwork(Art.Surah(s), size, size, s.NameArabic, size / 4.6, 16, s.Id.ToString()),
            Spacer(6), Ui.T(s.NameSimple, "TitleMedium"), Ui.T(reciter?.NameEn ?? "", "MetaText"));
        return Tile(col, size, () => _ = Player.PlayAsync([t], resume: true), Menus.ForTrack(t), $"{s.NameSimple}, {reciter?.NameEn}");
    }

    private static Button Tile(UIElement content, double width, Action click, FlyoutBase? menu, string name)
    {
        var b = new Button { Style = Ui.S("TileButton"), Content = content, Width = width, Padding = new Thickness(0), VerticalAlignment = VerticalAlignment.Top };
        Ui.AutomationProperties(b, name);
        b.Click += (_, _) => click();
        if (menu != null) b.ContextFlyout = menu;
        return b;
    }

    public static FrameworkElement Spacer(double h) => new Border { Height = h };

    /// <summary>The compact two-line cards under the carousel (continue reading, recently played).</summary>
    public static Button CompactCard(UIElement art, string title, string sub, Action click, FlyoutBase? menu = null)
    {
        var text = Ui.Col(3, Ui.T(title, "TitleMedium"), Ui.T(sub, "MetaText"));
        text.VerticalAlignment = VerticalAlignment.Center;
        var g = Ui.Columns((Ui.Auto, art), (Ui.Star, text));
        g.Height = 72;
        g.Padding = new Thickness(0, 0, 14, 0);
        var b = new Button { Style = Ui.S("CardButton"), Content = g, HorizontalAlignment = HorizontalAlignment.Stretch };
        Ui.AutomationProperties(b, $"{title}, {sub}");
        b.Click += (_, _) => click();
        if (menu != null) b.ContextFlyout = menu;
        return b;
    }

    // ---- Rows ----

    public static Grid SurahRow(Surah s, Action? click = null)
    {
        var menu = Menus.ForSurah(s.Id);
        var arabic = new TextBlock { Text = s.NameArabic, FontFamily = Ui.QuranFont, FontSize = 22, FlowDirection = FlowDirection.RightToLeft, Foreground = Ui.Res<Brush>("RehlaText2Brush") };
        return Ui.ListRow(Ui.Diamond(s.Id), s.NameSimple, $"{s.NameTranslated} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}",
            Ui.Row(6, arabic, Ui.Kebab(Menus.ForSurah(s.Id))), click ?? (() => Nav.To(Route.Surah(s.Id))), menu);
    }

    /// <summary>A reciter's recording of one Surah (Surah page): avatar, reciter, recording label.</summary>
    public static Grid ReciterTrackRow(Track t, Action click, bool isDefault)
    {
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
        var row = Ui.ListRow(Ui.Avatar(reciter?.ArabicInitial ?? "", 44), reciter?.NameEn ?? "Unavailable recording", rec?.Label(false),
            Ui.Row(4, isDefault ? Check() : DownloadMark(t), Ui.Kebab(Menus.ForTrack(t, showSurah: false))), click, Menus.ForTrack(t, showSurah: false));
        if (isDefault && row.Children.OfType<StackPanel>().FirstOrDefault()?.Children[0] is TextBlock tb) tb.Style = Ui.S("AccentText");
        return row;
    }

    /// <summary>A Surah of a recording (reciter page, playlists, history): number badge, Surah, subtitle, Arabic.</summary>
    public static Grid SurahTrackRow(Track t, Action click, string? sub = null, bool showArabic = true, Action<IList<MenuFlyoutItemBase>>? extra = null)
    {
        var s = Surahs.Get(t.SurahId);
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
        sub ??= reciter?.NameEn ?? "Unavailable recording";
        var arabic = showArabic && s != null
            ? new TextBlock { Text = s.NameArabic, FontFamily = Ui.QuranFont, FontSize = 22, FlowDirection = FlowDirection.RightToLeft, Foreground = Ui.Res<Brush>("RehlaText2Brush") }
            : null;
        return Ui.ListRow(Ui.Diamond(t.SurahId), s?.NameSimple ?? $"Surah {t.SurahId}", sub,
            Ui.Row(6, arabic, DownloadMark(t), Ui.Kebab(Menus.ForTrack(t, extra: extra))), click, Menus.ForTrack(t, extra: extra));
    }

    private static UIElement Check()
    {
        var g = new Grid { Width = 26, Height = 26 };
        g.Children.Add(new Microsoft.UI.Xaml.Shapes.Ellipse { Fill = Ui.Pink });
        g.Children.Add(Ui.Icon(Glyphs.Check, 12, Ui.PlumInk));
        ToolTipService.SetToolTip(g, "Your default reciter");
        return g;
    }

    /// <summary>A download icon showing the state of a track.</summary>
    public static UIElement? DownloadMark(Track t)
    {
        var e = Downloads.Get(t);
        if (e == null) return null;
        var (glyph, tip) = e.Status switch
        {
            DownloadStatus.Completed => (Glyphs.Check, "Downloaded"),
            DownloadStatus.Failed => (Glyphs.Error, "Download failed"),
            DownloadStatus.Paused => (Glyphs.Pause, "Download paused"),
            _ => (Glyphs.Download, "Downloading"),
        };
        var i = Ui.Icon(glyph, 14, e.Status == DownloadStatus.Completed ? Ui.Res<Brush>("RehlaAccentTextBrush") : null);
        i.Margin = new Thickness(6, 0, 6, 0);
        ToolTipService.SetToolTip(i, tip);
        Ui.AutomationProperties(i, tip);
        return i;
    }

    // ---- Heroes ----

    /// <summary>The artwork banner at the top of Surah and reciter pages, with large Arabic in the middle.</summary>
    public static Grid Banner(ImageSource wideArt, string arabic, double arabicSize = 84, double height = 280)
    {
        var g = Ui.Artwork(wideArt, double.NaN, height, null, radius: 24);
        g.HorizontalAlignment = HorizontalAlignment.Stretch;
        g.Width = double.NaN;
        if (!string.IsNullOrEmpty(arabic))
            g.Children.Add(new TextBlock
            {
                Text = arabic, FontFamily = Ui.QuranFont, FontSize = arabicSize, Foreground = Ui.Blush, FlowDirection = FlowDirection.RightToLeft,
                HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, TextAlignment = TextAlignment.Center,
            });
        return g;
    }

    /// <summary>A carousel card: wide art, pink eyebrow, title, subtitle, Arabic on the right, heart and a blush play button.</summary>
    public static Grid FeatureCard(ImageSource art, string eyebrow, string title, string sub, string? arabic, Action? play, Action? open, (bool On, Action<bool> Set)? fav = null)
    {
        var g = Ui.Artwork(art, double.NaN, 300, null, radius: 24);
        g.Width = double.NaN;
        var scrim = new LinearGradientBrush { StartPoint = new global::Windows.Foundation.Point(0, 1), EndPoint = new global::Windows.Foundation.Point(0.6, 0) };
        scrim.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(0xD0, 0x21, 0x0B, 0x1C), Offset = 0 });
        scrim.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(0x00, 0x21, 0x0B, 0x1C), Offset = 1 });
        g.Children.Add(new Border { Background = scrim });
        var text = Ui.Col(6,
            new TextBlock { Text = eyebrow.ToUpperInvariant(), Style = Ui.S("Eyebrow"), Foreground = Ui.Pink },
            new TextBlock { Text = title, Style = Ui.S("HeadlineText"), Foreground = Ui.Blush },
            new TextBlock { Text = sub, Style = Ui.S("BodyText"), Foreground = Ui.BlushDim, TextWrapping = TextWrapping.WrapWholeWords, MaxLines = 2, MaxWidth = 520 });
        text.VerticalAlignment = VerticalAlignment.Bottom;
        text.HorizontalAlignment = HorizontalAlignment.Left;
        text.Margin = new Thickness(36, 0, 220, 34);
        if (open != null)
        {
            var hit = new Button { Style = Ui.S("TileButton"), Background = Ui.Transparent };
            Ui.AutomationProperties(hit, $"{title}. {sub}");
            hit.Click += (_, _) => open();
            g.Children.Add(hit);
        }
        g.Children.Add(text);
        if (!string.IsNullOrEmpty(arabic))
            g.Children.Add(new TextBlock
            {
                Text = arabic, FontFamily = Ui.QuranFont, FontSize = 76, Foreground = Ui.Blush, FlowDirection = FlowDirection.RightToLeft, IsHitTestVisible = false,
                HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Top, Margin = new Thickness(0, 34, 44, 0),
            });
        var actions = Ui.Row(18);
        actions.HorizontalAlignment = HorizontalAlignment.Right; actions.VerticalAlignment = VerticalAlignment.Bottom; actions.Margin = new Thickness(0, 0, 36, 30);
        if (fav is { } f)
        {
            var heart = new Button { Style = Ui.S("GhostButton"), Foreground = Ui.Blush, Content = Ui.Icon(f.On ? Glyphs.HeartFill : Glyphs.Heart, 22, Ui.Blush) };
            ToolTipService.SetToolTip(heart, f.On ? "Remove from favourites" : "Add to favourites");
            heart.Click += (_, _) => f.Set(!f.On);
            heart.VerticalAlignment = VerticalAlignment.Center;
            actions.Children.Add(heart);
        }
        if (play != null) actions.Children.Add(PlayCircle(play, 64));
        g.Children.Add(actions);
        return g;
    }

    /// <summary>The round blush play button.</summary>
    public static Button PlayCircle(Action click, double size = 64, string glyph = Glyphs.Play, string name = "Play")
    {
        var b = new Button
        {
            Width = size, Height = size, CornerRadius = new CornerRadius(size / 2), Padding = new Thickness(0), BorderThickness = new Thickness(0),
            Background = Ui.Blush, Foreground = Ui.PlumInk, Content = Ui.Icon(glyph, size * 0.32, Ui.PlumInk),
        };
        ToolTipService.SetToolTip(b, name);
        Ui.AutomationProperties(b, name);
        b.Click += (_, _) => click();
        return b;
    }

    /// <summary>Centred page title block under a banner (Surah and reciter pages).</summary>
    public static StackPanel TitleBlock(string title, string? arabic, params string?[] lines)
    {
        var c = Ui.Col(4, Ui.T(title, "DisplayText"));
        if (!string.IsNullOrEmpty(arabic)) c.Children.Add(new TextBlock { Text = arabic, FontFamily = Ui.QuranFont, FontSize = 24, Foreground = Ui.Res<Brush>("RehlaText2Brush"), FlowDirection = FlowDirection.RightToLeft, HorizontalAlignment = HorizontalAlignment.Left });
        foreach (var l in lines) if (l != null) c.Children.Add(Ui.T(l, "SecondaryText"));
        c.Margin = new Thickness(0, 22, 0, 18);
        return c;
    }

    public static ToggleButton FavouriteToggle(bool isFav, Action<bool> set)
    {
        var b = new ToggleButton { IsChecked = isFav, Content = Ui.Icon(isFav ? Glyphs.HeartFill : Glyphs.Heart, 18), CornerRadius = new CornerRadius(24), Padding = new Thickness(14, 11, 14, 11) };
        var tip = isFav ? "Remove from favourites" : "Add to favourites";
        ToolTipService.SetToolTip(b, tip); Ui.AutomationProperties(b, tip);
        b.Click += (_, _) => set(b.IsChecked == true);
        return b;
    }

    public static Button MoreButton(MenuFlyout menu)
    {
        var b = new Button { Style = Ui.S("PillOutline"), Content = Ui.Icon(Glyphs.More, 16), Flyout = menu, Padding = new Thickness(14, 11, 14, 11) };
        ToolTipService.SetToolTip(b, "More options");
        Ui.AutomationProperties(b, "More options");
        return b;
    }

    public static StackPanel Actions(params UIElement?[] items)
    {
        var r = Ui.Row(10, items);
        r.Margin = new Thickness(0, 0, 0, 8);
        return r;
    }

    // ---- Collections ----

    public static readonly (string Key, string Title, string Sub, string Art)[] Collections =
    [
        ("haramain", "Imams of the Two Holy Mosques", "Makkah and Madinah", "mihrab"),
        ("classical", "The great Egyptian school", "The masters of the last century", "grooves"),
        ("mujawwad", "Mujawwad recitations", "Melodic, measured recitation", "ribbons"),
        ("muallim", "Learn with a teacher", "Recited for repeating and memorising", "ruled"),
        ("riwayat", "Other riwayat", "Warsh, Qalun, Ad-Duri and more", "interlace"),
        ("complete", "Complete Quran", "Reciters with all 114 Surahs", "stars"),
    ];

    public static Collection? CollectionFor(string key) => key switch
    {
        "classical" => Collection.Classical, "haramain" => Collection.Haramain, "mujawwad" => Collection.Mujawwad,
        "muallim" => Collection.Muallim, "riwayat" => Collection.OtherRiwayat, "complete" => Collection.Complete, _ => null,
    };

    public static Button CollectionTile((string Key, string Title, string Sub, string Art) c, double size = 180)
    {
        var n = CollectionFor(c.Key)?.Reciters(Catalog.Reciters).Count ?? 0;
        var title = new TextBlock { Text = c.Title, Style = Ui.S("TitleMedium"), TextWrapping = TextWrapping.WrapWholeWords, MaxLines = 2 };
        var col = Ui.Col(3, Ui.Artwork(Art.Collection(c.Art), size, size, radius: 16), Spacer(6), title, Ui.T(n == 1 ? "1 reciter" : $"{n} reciters", "MetaText"));
        return Tile(col, size, () => Nav.To(Route.Collection(c.Key)), null, c.Title);
    }
}
