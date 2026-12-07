using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Media.Imaging;

namespace Rehla.Windows.Helpers;

/// <summary>Small builders so views read as layout rather than plumbing. Themed colours come from styles, never from brushes looked up in code.</summary>
public static class Ui
{
    public static T Res<T>(string key) => (T)Application.Current.Resources[key];
    public static Style S(string key) => Res<Style>(key);
    public static FontFamily QuranFont => Res<FontFamily>("QuranFont");
    public static FontFamily UrduFont => Res<FontFamily>("UrduFont");
    public static readonly SolidColorBrush Blush = new(global::Windows.UI.Color.FromArgb(255, 0xFC, 0xE7, 0xEE));
    public static readonly SolidColorBrush Pink = new(global::Windows.UI.Color.FromArgb(255, 0xF4, 0x8F, 0xB1));

    public static TextBlock T(string text, string? style = null, int? lines = null)
    {
        var t = new TextBlock { Text = text, TextTrimming = TextTrimming.CharacterEllipsis };
        if (style != null) t.Style = S(style);
        if (lines is { } n) { t.MaxLines = n; t.TextWrapping = TextWrapping.WrapWholeWords; }
        return t;
    }

    public static TextBlock Wrap(string text, string? style = null)
    {
        var t = new TextBlock { Text = text, TextWrapping = TextWrapping.WrapWholeWords, IsTextSelectionEnabled = true };
        if (style != null) t.Style = S(style);
        return t;
    }

    public static TextBlock Arabic(string text, double size, bool urdu = false) => new()
    {
        Text = text, FontFamily = urdu ? UrduFont : QuranFont, FontSize = size, FlowDirection = FlowDirection.RightToLeft,
        TextWrapping = TextWrapping.Wrap, TextAlignment = TextAlignment.Right, IsTextSelectionEnabled = true,
        LineHeight = size * (urdu ? 2.1 : 1.9), LineStackingStrategy = LineStackingStrategy.BlockLineHeight,
    };

    public static StackPanel Col(double spacing, params UIElement?[] children) => Panel(new StackPanel { Spacing = spacing }, children);
    public static StackPanel Row(double spacing, params UIElement?[] children) => Panel(new StackPanel { Spacing = spacing, Orientation = Orientation.Horizontal }, children);
    private static StackPanel Panel(StackPanel p, UIElement?[] children)
    {
        foreach (var c in children) if (c != null) p.Children.Add(c);
        return p;
    }

    public static Grid Columns(params (GridLength width, UIElement? child)[] cols)
    {
        var g = new Grid { ColumnSpacing = 12 };
        for (var i = 0; i < cols.Length; i++)
        {
            g.ColumnDefinitions.Add(new ColumnDefinition { Width = cols[i].width });
            if (cols[i].child is { } c) { Grid.SetColumn((FrameworkElement)c, i); g.Children.Add(c); }
        }
        return g;
    }
    public static GridLength Star => new(1, GridUnitType.Star);
    public static GridLength Auto => GridLength.Auto;

    public static Border Card(UIElement child, string style = "CardBorder") => new() { Style = S(style), Child = child };

    public static FontIcon Icon(string glyph, double size = 16) => new() { Glyph = glyph, FontSize = size };

    public static Button Button(string label, string? glyph, Action click, bool accent = false, string? tip = null)
    {
        var b = new Button
        {
            Content = glyph == null ? label : Row(8, Icon(glyph), new TextBlock { Text = label }),
            Style = accent ? S("AccentButtonStyle") : S("DefaultButtonStyle"),
        };
        if (tip != null) ToolTipService.SetToolTip(b, tip);
        b.Click += (_, _) => click();
        return b;
    }

    public static Button IconButton(string glyph, string tip, Action click)
    {
        var b = new Button { Content = Icon(glyph), Padding = new Thickness(10, 8, 10, 8) };
        ToolTipService.SetToolTip(b, tip);
        AutomationProperties(b, tip);
        b.Click += (_, _) => click();
        return b;
    }

    public static void AutomationProperties(UIElement e, string name) => Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(e, name);

    /// <summary>Artwork with an optional Arabic overlay (surah or reciter name) in brand blush on plum.</summary>
    public static Grid Artwork(ImageSource art, double width, double height, string? arabic = null, double arabicSize = 30, double radius = 8)
    {
        var g = new Grid { Width = width, Height = height, CornerRadius = new CornerRadius(radius) };
        g.Children.Add(new Image { Source = art, Stretch = Stretch.UniformToFill });
        if (!string.IsNullOrEmpty(arabic))
            g.Children.Add(new TextBlock
            {
                Text = arabic, FontFamily = QuranFont, FontSize = arabicSize, Foreground = Blush, FlowDirection = FlowDirection.RightToLeft,
                HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, TextAlignment = TextAlignment.Center,
                TextWrapping = TextWrapping.Wrap, Margin = new Thickness(10),
            });
        return g;
    }

    /// <summary>A square tile: artwork, title and subtitle. Right-click opens <paramref name="menu"/>.</summary>
    public static Button Tile(ImageSource art, string title, string? sub, Action click, FlyoutBase? menu = null, double size = 156, string? arabic = null, double arabicSize = 30)
    {
        var b = new Button
        {
            Style = S("TileButton"), Width = size + 16,
            Content = new StackPanel
            {
                Padding = new Thickness(8), Spacing = 2,
                Children =
                {
                    Artwork(art, size, size, arabic, arabicSize),
                    new TextBlock { Text = title, Style = S("BodyStrongTextBlockStyle"), TextTrimming = TextTrimming.CharacterEllipsis, Margin = new Thickness(0, 8, 0, 0) },
                },
            },
        };
        if (sub != null) ((StackPanel)b.Content).Children.Add(T(sub, "MetaText"));
        AutomationProperties(b, sub == null ? title : $"{title}, {sub}");
        b.Click += (_, _) => click();
        if (menu != null) b.ContextFlyout = menu;
        return b;
    }

    /// <summary>A section heading with an optional "See all" link.</summary>
    public static UIElement Header(string title, Action? seeAll = null, string seeAllText = "See all")
    {
        var t = new TextBlock { Text = title, Style = S("SectionTitle") };
        if (seeAll == null) return t;
        var link = new HyperlinkButton { Content = seeAllText, VerticalAlignment = VerticalAlignment.Bottom, Margin = new Thickness(0, 0, 0, 6) };
        link.Click += (_, _) => seeAll();
        return Columns((Star, t), (Auto, link));
    }

    /// <summary>A horizontally scrolling shelf of tiles.</summary>
    public static UIElement Shelf(IEnumerable<UIElement> items)
    {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, Margin = new Thickness(-8, 0, 0, 0) };
        foreach (var i in items) row.Children.Add(i);
        return new ScrollViewer
        {
            Content = row, HorizontalScrollMode = ScrollMode.Enabled, HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
            VerticalScrollMode = ScrollMode.Disabled, VerticalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(0, 0, 0, 12),
        };
    }

    /// <summary>Tiles that wrap to the window width.</summary>
    public static UIElement Wrap(IEnumerable<UIElement> items)
    {
        var p = new VariableSizedWrapGrid { Orientation = Orientation.Horizontal, Margin = new Thickness(-8, 0, 0, 0) };
        foreach (var i in items) p.Children.Add(i);
        return p;
    }

    /// <summary>A clickable list; each row carries its action in Tag. Rows are ordinary elements, so they keep their own context menus.</summary>
    public static ListView List(IEnumerable<FrameworkElement> rows, bool reorder = false)
    {
        var lv = new ListView { ItemContainerStyle = S("StretchItem"), SelectionMode = ListViewSelectionMode.None, IsItemClickEnabled = true, CanReorderItems = reorder, AllowDrop = reorder, CanDragItems = reorder };
        foreach (var r in rows) lv.Items.Add(r);
        lv.ItemClick += (_, e) => { if (e.ClickedItem is FrameworkElement { Tag: Action a }) a(); };
        // Let the page scroll; the list sizes to its content.
        ScrollViewer.SetVerticalScrollMode(lv, ScrollMode.Disabled);
        ScrollViewer.SetVerticalScrollBarVisibility(lv, ScrollBarVisibility.Disabled);
        return lv;
    }

    /// <summary>A list row: leading element, title + subtitle, trailing element.</summary>
    public static Grid ListRow(UIElement? lead, string title, string? sub, UIElement? trail, Action click, FlyoutBase? menu = null)
    {
        var text = Col(0, T(title, "BodyStrongTextBlockStyle"), sub == null ? null : T(sub, "MetaText"));
        text.VerticalAlignment = VerticalAlignment.Center;
        if (lead is FrameworkElement fl) fl.VerticalAlignment = VerticalAlignment.Center;
        if (trail is FrameworkElement ft) ft.VerticalAlignment = VerticalAlignment.Center;
        var g = Columns((Auto, lead), (Star, text), (Auto, trail));
        g.Padding = new Thickness(0, 8, 0, 8);
        g.Tag = click;
        if (menu != null) g.ContextFlyout = menu;
        AutomationProperties(g, sub == null ? title : $"{title}, {sub}");
        return g;
    }

    public static Border Badge(string text) => new()
    {
        Style = S("NumberBadge"),
        Child = new TextBlock { Text = text, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, Style = S("CaptionTextBlockStyle"), FontWeight = FontWeights.SemiBold },
    };

    public static UIElement Empty(string glyph, string title, string body, UIElement? action = null)
    {
        var c = Col(8, Icon(glyph, 40), T(title, "SubtitleTextBlockStyle"), Wrap(body, "SecondaryText"), action);
        c.HorizontalAlignment = HorizontalAlignment.Center; c.MaxWidth = 420; c.Margin = new Thickness(0, 48, 0, 48);
        foreach (var x in c.Children) if (x is FrameworkElement f) f.HorizontalAlignment = HorizontalAlignment.Center;
        foreach (var x in c.Children) if (x is TextBlock tb) tb.TextAlignment = TextAlignment.Center;
        return c;
    }

    public static async Task<ContentDialogResult> Dialog(string title, object content, string primary, string? close = "Cancel", bool destructive = false, string? secondary = null)
    {
        var d = new ContentDialog
        {
            XamlRoot = Nav.XamlRoot, Title = title, Content = content, PrimaryButtonText = primary, CloseButtonText = close, SecondaryButtonText = secondary ?? "",
            DefaultButton = destructive ? ContentDialogButton.Close : ContentDialogButton.Primary, RequestedTheme = Nav.Theme,
        };
        return await d.ShowAsync();
    }

    public static async Task<string?> Prompt(string title, string label, string initial, string primary)
    {
        var box = new TextBox { Header = label, Text = initial, SelectionStart = initial.Length, MinWidth = 320 };
        return await Dialog(title, box, primary) == ContentDialogResult.Primary && !string.IsNullOrWhiteSpace(box.Text) ? box.Text.Trim() : null;
    }
}
