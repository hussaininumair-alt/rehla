using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Tiles, rows and heroes shared by several views.</summary>
public static class Parts
{
    public static Button SurahTile(Surah s, double size = 156) =>
        Ui.Tile(Art.Surah(s), s.NameSimple, s.NameTranslated, () => Nav.To(Route.Surah(s.Id)), Menus.ForSurah(s.Id), size, s.NameArabic, size / 5);

    public static Button ReciterTile(Reciter r, double size = 156)
    {
        var sub = r.Recordings.Count > 1 ? $"{r.Recordings.Count} recordings" : r.Recordings.FirstOrDefault()?.Label(false);
        return Ui.Tile(Art.Reciter(r.Id), r.NameEn, sub, () => Nav.To(Route.Reciter(r.Id)), Menus.ForReciter(r), size, r.ArabicInitial, size / 2.4);
    }

    public static Button TrackTile(Track t, double size = 156)
    {
        var s = Surahs.Get(t.SurahId)!;
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
        return Ui.Tile(Art.Surah(s), s.NameSimple, reciter?.NameEn ?? "", () => _ = Player.PlayAsync([t], resume: true), Menus.ForTrack(t), size, s.NameArabic, size / 5);
    }

    public static Grid SurahRow(Surah s, Action? click = null) => Ui.ListRow(
        Ui.Badge(s.Id.ToString()), s.NameSimple, $"{s.NameTranslated} · {Fmt.Revelation(s)} · {Fmt.Verses(s.VersesCount)}",
        new TextBlock { Text = s.NameArabic, FontFamily = Ui.QuranFont, FontSize = 22, FlowDirection = FlowDirection.RightToLeft },
        click ?? (() => Nav.To(Route.Surah(s.Id))), Menus.ForSurah(s.Id));

    public static Grid TrackRow(Track t, Action click, bool showSurah = true, bool showReciter = true, Action<IList<MenuFlyoutItemBase>>? extra = null)
    {
        var s = Surahs.Get(t.SurahId);
        var rec = Catalog.Recording(t.RecordingId);
        var reciter = rec == null ? null : Catalog.Reciter(rec.ReciterId);
        var title = showSurah ? s?.NameSimple ?? $"Surah {t.SurahId}" : reciter?.NameEn ?? "Unavailable recording";
        var sub = showSurah ? $"{reciter?.NameEn ?? "Unavailable recording"}{(rec != null ? " · " + rec.Label(false) : "")}" : rec?.Label(false) ?? "";
        UIElement lead = showSurah && s != null
            ? Ui.Artwork(Art.Surah(s), 44, 44, s.NameArabic, 11, 6)
            : Ui.Artwork(Art.Reciter(rec?.ReciterId ?? ""), 44, 44, reciter?.ArabicInitial, 20, 22);
        return Ui.ListRow(lead, title, sub, DownloadMark(t), click, Menus.ForTrack(t, showSurah, showReciter, extra));
    }

    /// <summary>A small tick when the track is saved for offline listening.</summary>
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
        var i = Ui.Icon(glyph, 14);
        ToolTipService.SetToolTip(i, tip);
        Ui.AutomationProperties(i, tip);
        return i;
    }

    /// <summary>A wide banner: artwork, a plum scrim for legibility, the Arabic title and English details.</summary>
    public static Grid Hero(ImageSource wideArt, string arabic, string title, string sub, double arabicSize = 64, double height = 260)
    {
        var g = new Grid { Height = height, CornerRadius = new CornerRadius(12), Margin = new Thickness(0, 8, 0, 16) };
        g.Children.Add(new Image { Source = wideArt, Stretch = Stretch.UniformToFill });
        var scrim = new LinearGradientBrush { StartPoint = new global::Windows.Foundation.Point(0, 0), EndPoint = new global::Windows.Foundation.Point(1, 0) };
        scrim.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(0xE0, 0x2A, 0x0F, 0x24), Offset = 0 });
        scrim.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(0x30, 0x2A, 0x0F, 0x24), Offset = 0.75 });
        g.Children.Add(new Border { Background = scrim });
        var text = Ui.Col(4,
            new TextBlock { Text = title, Style = Ui.S("TitleLargeTextBlockStyle"), Foreground = Ui.Blush, TextTrimming = TextTrimming.CharacterEllipsis },
            new TextBlock { Text = sub, Style = Ui.S("BodyTextBlockStyle"), Foreground = Ui.Blush, Opacity = 0.85, TextWrapping = TextWrapping.WrapWholeWords, MaxWidth = 560 });
        text.VerticalAlignment = VerticalAlignment.Bottom;
        text.Margin = new Thickness(32, 0, 32, 28);
        g.Children.Add(text);
        if (!string.IsNullOrEmpty(arabic))
            g.Children.Add(new TextBlock
            {
                Text = arabic, FontFamily = Ui.QuranFont, FontSize = arabicSize, Foreground = Ui.Blush, FlowDirection = FlowDirection.RightToLeft,
                HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(40, 0, 48, 0),
            });
        return g;
    }

    public static StackPanel Actions(params UIElement?[] items)
    {
        var r = Ui.Row(8, items);
        r.Margin = new Thickness(0, 0, 0, 8);
        return r;
    }

    public static ToggleButton FavouriteToggle(bool isFav, Action<bool> set)
    {
        var b = new ToggleButton { IsChecked = isFav, Content = Ui.Row(8, Ui.Icon(isFav ? Glyphs.HeartFill : Glyphs.Heart), new TextBlock { Text = isFav ? "Favourite" : "Add to favourites" }) };
        b.Click += (_, _) => set(b.IsChecked == true);
        return b;
    }

    public static Button MoreButton(MenuFlyout menu)
    {
        var b = new Button { Content = Ui.Icon(Glyphs.More), Flyout = menu, Padding = new Thickness(10, 8, 10, 8) };
        ToolTipService.SetToolTip(b, "More options");
        Ui.AutomationProperties(b, "More options");
        return b;
    }

    public static readonly (string Key, string Title, string Sub, string Art)[] Collections =
    [
        ("classical", "Classical masters", "The great reciters of the last century", "arcade"),
        ("haramain", "Imams of the Haramain", "Makkah and Madinah", "mihrab"),
        ("mujawwad", "Mujawwad", "Melodic, measured recitation", "ribbons"),
        ("muallim", "Learn with a teacher", "Recited for repeating and memorising", "ruled"),
        ("riwayat", "Other riwayat", "Warsh, Qalun, Ad-Duri and more", "interlace"),
        ("complete", "Complete Quran", "Reciters with all 114 Surahs", "stars"),
        ("short", "Short Surahs", "Juz 'Amma, 78 to 114", "grooves"),
        ("juz", "Browse by Juz", "Thirty parts of the Quran", "juz"),
    ];

    public static Button CollectionTile((string Key, string Title, string Sub, string Art) c, double size = 156) =>
        Ui.Tile(Art.Collection(c.Art), c.Title, c.Sub, () => Nav.To(c.Key == "juz" ? Route.Explore("juz") : Route.Collection(c.Key)), null, size);
}
