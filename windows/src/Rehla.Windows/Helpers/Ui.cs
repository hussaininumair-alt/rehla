using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;

namespace Rehla.Windows.Helpers;

/// <summary>Builders for Rehla's components (pills, chips, avatars, badges), matching the mobile app. Themed colours come from styles.</summary>
public static class Ui
{
    public static T Res<T>(string key) => (T)Application.Current.Resources[key];
    public static Style S(string key) => Res<Style>(key);
    public static FontFamily QuranFont => Res<FontFamily>("QuranFont");
    public static FontFamily UrduFont => Res<FontFamily>("UrduFont");
    public static FontFamily Manrope(int weight) => Res<FontFamily>($"Manrope{weight}");
    public static readonly SolidColorBrush Blush = new(global::Windows.UI.Color.FromArgb(255, 0xFC, 0xE7, 0xEE));
    public static readonly SolidColorBrush BlushDim = new(global::Windows.UI.Color.FromArgb(0xB8, 0xFC, 0xE7, 0xEE));
    public static readonly SolidColorBrush Pink = new(global::Windows.UI.Color.FromArgb(255, 0xF4, 0x8F, 0xB1));
    public static readonly SolidColorBrush PinkSoft = new(global::Windows.UI.Color.FromArgb(0x70, 0xF4, 0x8F, 0xB1));
    public static readonly SolidColorBrush Plum = new(global::Windows.UI.Color.FromArgb(255, 0x4A, 0x1D, 0x3F));
    public static readonly SolidColorBrush PlumInk = new(global::Windows.UI.Color.FromArgb(255, 0x2A, 0x0F, 0x24));
    public static readonly SolidColorBrush Transparent = new(Microsoft.UI.Colors.Transparent);

    public static TextBlock T(string text, string style = "BodyText", int? lines = null)
    {
        var t = new TextBlock { Text = text, Style = S(style) };
        if (lines is { } n) { t.MaxLines = n; t.TextWrapping = TextWrapping.WrapWholeWords; }
        return t;
    }

    public static TextBlock Wrap(string text, string style = "BodyText") =>
        new() { Text = text, Style = S(style), TextWrapping = TextWrapping.WrapWholeWords, TextTrimming = TextTrimming.None, IsTextSelectionEnabled = true };

    public static TextBlock Arabic(string text, double size, bool urdu = false) => new()
    {
        Text = text, FontFamily = urdu ? UrduFont : QuranFont, FontSize = size, FlowDirection = FlowDirection.RightToLeft,
        TextWrapping = TextWrapping.Wrap, TextAlignment = TextAlignment.Right, IsTextSelectionEnabled = true,
        LineHeight = size * (urdu ? 2.1 : 1.9), LineStackingStrategy = LineStackingStrategy.BlockLineHeight,
        Foreground = Res<Brush>("RehlaTextBrush"),
    };

    public static StackPanel Col(double spacing, params UIElement?[] children) => Panel(new StackPanel { Spacing = spacing }, children);
    public static StackPanel Row(double spacing, params UIElement?[] children) => Panel(new StackPanel { Spacing = spacing, Orientation = Orientation.Horizontal }, children);
    private static StackPanel Panel(StackPanel p, UIElement?[] children)
    {
        foreach (var c in children) if (c != null) p.Children.Add(c);
        return p;
    }

    public static Microsoft.UI.Xaml.Controls.Grid Columns(params (GridLength width, UIElement? child)[] cols)
    {
        var g = new Microsoft.UI.Xaml.Controls.Grid { ColumnSpacing = 14 };
        for (var i = 0; i < cols.Length; i++)
        {
            g.ColumnDefinitions.Add(new ColumnDefinition { Width = cols[i].width });
            if (cols[i].child is FrameworkElement c) { Microsoft.UI.Xaml.Controls.Grid.SetColumn(c, i); g.Children.Add(c); }
        }
        return g;
    }
    public static GridLength Star => new(1, GridUnitType.Star);
    public static GridLength Auto => GridLength.Auto;
    public static GridLength Px(double v) => new(v);

    /// <summary>Equal columns that share the width, like the mobile two-up grids.</summary>
    public static Microsoft.UI.Xaml.Controls.Grid Grid(int columns, IEnumerable<FrameworkElement> items, double spacing = 12)
    {
        var g = new Microsoft.UI.Xaml.Controls.Grid { ColumnSpacing = spacing, RowSpacing = spacing };
        for (var c = 0; c < columns; c++) g.ColumnDefinitions.Add(new ColumnDefinition { Width = Star });
        var i = 0;
        foreach (var item in items)
        {
            if (i % columns == 0) g.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
            Microsoft.UI.Xaml.Controls.Grid.SetRow(item, i / columns);
            Microsoft.UI.Xaml.Controls.Grid.SetColumn(item, i % columns);
            g.Children.Add(item); i++;
        }
        return g;
    }

    public static Border Card(UIElement child, string style = "CardBorder") => new() { Style = S(style), Child = child };

    public static FontIcon Icon(string glyph, double size = 16, Brush? color = null)
    {
        var i = new FontIcon { Glyph = glyph, FontSize = size };
        if (color != null) i.Foreground = color;
        return i;
    }

    private static Button Make(string style, object content, Action click, string? name)
    {
        var b = new Button { Style = S(style), Content = content };
        if (name != null) { ToolTipService.SetToolTip(b, name); AutomationProperties(b, name); }
        b.Click += (_, _) => click();
        return b;
    }

    /// <summary>The blush pill used for the main action on a screen (Play, Play all).</summary>
    public static Button Primary(string label, string? glyph, Action click) =>
        Make("PillPrimary", glyph == null ? label : Row(10, Icon(glyph, 14), new TextBlock { Text = label }), click, null);

    public static Button Outline(string label, string? glyph, Action click) =>
        Make("PillOutline", glyph == null ? label : Row(10, Icon(glyph, 14), new TextBlock { Text = label }), click, null);

    public static Button Chip(string label, bool selected, Action click) => Make(selected ? "ChipSelected" : "Chip", label, click, null);

    public static StackPanel Chips(IEnumerable<(string Label, bool Selected, Action Click)> chips)
    {
        var r = Row(8);
        foreach (var c in chips) r.Children.Add(Chip(c.Label, c.Selected, c.Click));
        return r;
    }

    public static Button Ghost(string glyph, string name, Action click, double size = 18) => Make("GhostButton", Icon(glyph, size), click, name);

    public static HyperlinkButton Link(string text, Action click)
    {
        var l = new HyperlinkButton { Content = new TextBlock { Text = text, Style = S("LabelText"), FontSize = 14, Foreground = Res<Brush>("RehlaText2Brush") }, Padding = new Thickness(6, 4, 6, 4) };
        l.Click += (_, _) => click();
        return l;
    }

    public static void AutomationProperties(UIElement e, string name) => Microsoft.UI.Xaml.Automation.AutomationProperties.SetName(e, name);

    /// <summary>Square or wide artwork with the Arabic name in blush and an optional pink number, as on mobile.</summary>
    public static Microsoft.UI.Xaml.Controls.Grid Artwork(ImageSource art, double width, double height, string? arabic = null, double arabicSize = 30, double radius = 14, string? number = null)
    {
        var g = new Microsoft.UI.Xaml.Controls.Grid { Width = width, Height = height, CornerRadius = new CornerRadius(radius) };
        g.Children.Add(new Image { Source = art, Stretch = Stretch.UniformToFill });
        if (!string.IsNullOrEmpty(arabic))
            g.Children.Add(new TextBlock
            {
                Text = arabic, FontFamily = QuranFont, FontSize = arabicSize, Foreground = Blush, FlowDirection = FlowDirection.RightToLeft,
                HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, TextAlignment = TextAlignment.Center,
                TextWrapping = TextWrapping.Wrap, Margin = new Thickness(8),
            });
        if (number != null)
            g.Children.Add(new TextBlock
            {
                Text = number, FontFamily = Manrope(600), FontSize = Math.Max(11, width / 14), Foreground = Pink,
                HorizontalAlignment = HorizontalAlignment.Left, VerticalAlignment = VerticalAlignment.Top, Margin = new Thickness(width / 18 + 4),
            });
        return g;
    }

    /// <summary>The round reciter avatar: plum disc, a fine pink ring and the family-name initial.</summary>
    public static Microsoft.UI.Xaml.Controls.Grid Avatar(string initial, double size)
    {
        var fill = new LinearGradientBrush { StartPoint = new global::Windows.Foundation.Point(0, 0), EndPoint = new global::Windows.Foundation.Point(1, 1) };
        fill.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(255, 0x5A, 0x25, 0x4C), Offset = 0 });
        fill.GradientStops.Add(new GradientStop { Color = global::Windows.UI.Color.FromArgb(255, 0x33, 0x15, 0x29), Offset = 1 });
        var g = new Microsoft.UI.Xaml.Controls.Grid { Width = size, Height = size };
        g.Children.Add(new Ellipse { Fill = fill });
        g.Children.Add(new Ellipse { Stroke = PinkSoft, StrokeThickness = Math.Max(1, size / 90), Margin = new Thickness(size * 0.07) });
        g.Children.Add(new TextBlock
        {
            Text = initial, FontFamily = QuranFont, FontSize = size * 0.38, Foreground = Blush,
            HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 0, size * 0.06),
        });
        return g;
    }

    /// <summary>The eight-pointed number badge used in Surah lists.</summary>
    public static Microsoft.UI.Xaml.Controls.Grid Diamond(int number, double size = 36)
    {
        var line = Res<Brush>("RehlaText3Brush");
        var g = new Microsoft.UI.Xaml.Controls.Grid { Width = size, Height = size };
        var side = size * 0.7;
        g.Children.Add(new Rectangle { Width = side, Height = side, Stroke = line, StrokeThickness = 1, Opacity = 0.7 });
        g.Children.Add(new Rectangle
        {
            Width = side, Height = side, Stroke = line, StrokeThickness = 1, Opacity = 0.7,
            RenderTransformOrigin = new global::Windows.Foundation.Point(0.5, 0.5), RenderTransform = new RotateTransform { Angle = 45 },
        });
        g.Children.Add(new TextBlock { Text = number.ToString(), Style = S("LabelText"), FontSize = number > 99 ? 10.5 : 12, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center });
        return g;
    }

    /// <summary>A square icon tile (Library rows).</summary>
    public static Border IconTile(string glyph, double size = 44) => new()
    {
        Width = size, Height = size, CornerRadius = new CornerRadius(12), Background = Res<Brush>("RehlaPlayerBrush"),
        Child = Icon(glyph, size * 0.4),
    };

    public static UIElement Header(string title, Action? seeAll = null, string seeAllText = "See all")
    {
        var t = new TextBlock { Text = title, Style = S("SectionTitle") };
        if (seeAll == null) return t;
        var link = Link(seeAllText, seeAll);
        link.VerticalAlignment = VerticalAlignment.Bottom;
        link.Margin = new Thickness(0, 0, 0, 10);
        return Columns((Star, t), (Auto, link));
    }

    /// <summary>A horizontally scrolling shelf.</summary>
    public static UIElement Shelf(IEnumerable<UIElement> items, double spacing = 14)
    {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = spacing };
        foreach (var i in items) row.Children.Add(i);
        return new ScrollViewer
        {
            Content = row, HorizontalScrollMode = ScrollMode.Enabled, HorizontalScrollBarVisibility = ScrollBarVisibility.Auto,
            VerticalScrollMode = ScrollMode.Disabled, VerticalScrollBarVisibility = ScrollBarVisibility.Disabled, Padding = new Thickness(0, 0, 0, 14),
        };
    }

    /// <summary>Tiles that wrap to the window width.</summary>
    public static UIElement Wrap(IEnumerable<UIElement> items)
    {
        var p = new VariableSizedWrapGrid { Orientation = Orientation.Horizontal };
        foreach (var i in items) { if (i is FrameworkElement f) f.Margin = new Thickness(0, 0, 14, 14); p.Children.Add(i); }
        return p;
    }

    /// <summary>A clickable list; each row carries its action in Tag and keeps its own context menu.</summary>
    public static ListView List(IEnumerable<FrameworkElement> rows, bool reorder = false)
    {
        var lv = new ListView
        {
            ItemContainerStyle = S("StretchItem"), SelectionMode = ListViewSelectionMode.None, IsItemClickEnabled = true,
            CanReorderItems = reorder, AllowDrop = reorder, CanDragItems = reorder, Margin = new Thickness(-12, 0, -12, 0),
        };
        foreach (var r in rows) lv.Items.Add(r);
        lv.ItemClick += (_, e) => { if (e.ClickedItem is FrameworkElement { Tag: Action a }) a(); };
        ScrollViewer.SetVerticalScrollMode(lv, ScrollMode.Disabled);
        ScrollViewer.SetVerticalScrollBarVisibility(lv, ScrollBarVisibility.Disabled);
        return lv;
    }

    /// <summary>A list row: leading element, title and subtitle, then trailing elements.</summary>
    public static Microsoft.UI.Xaml.Controls.Grid ListRow(UIElement? lead, string title, string? sub, UIElement? trail, Action click, FlyoutBase? menu = null, string titleStyle = "TitleMedium")
    {
        var text = Col(3, T(title, titleStyle), sub == null ? null : T(sub, "MetaText"));
        text.VerticalAlignment = VerticalAlignment.Center;
        if (lead is FrameworkElement fl) fl.VerticalAlignment = VerticalAlignment.Center;
        if (trail is FrameworkElement ft) ft.VerticalAlignment = VerticalAlignment.Center;
        var g = Columns((Auto, lead), (Star, text), (Auto, trail));
        g.Padding = new Thickness(0, 10, 0, 10);
        g.Tag = click;
        if (menu != null) g.ContextFlyout = menu;
        AutomationProperties(g, sub == null ? title : $"{title}, {sub}");
        return g;
    }

    /// <summary>The ⋮ button at the end of a row; opens the same menu as right-click.</summary>
    public static Button Kebab(FlyoutBase menu)
    {
        var b = new Button { Style = S("GhostButton"), Content = Icon(Glyphs.MoreVertical, 16), Flyout = menu };
        ToolTipService.SetToolTip(b, "More options");
        AutomationProperties(b, "More options");
        return b;
    }

    public static UIElement Empty(string glyph, string title, string body, UIElement? action = null)
    {
        var c = Col(10, Icon(glyph, 36, Res<Brush>("RehlaAccentTextBrush")), T(title, "TitleLarge"), Wrap(body, "SecondaryText"), action);
        c.HorizontalAlignment = HorizontalAlignment.Center; c.MaxWidth = 420; c.Margin = new Thickness(0, 56, 0, 56);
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
            Style = Res<Style>("DefaultContentDialogStyle"),
        };
        return await d.ShowAsync();
    }

    public static async Task<string?> Prompt(string title, string label, string initial, string primary)
    {
        var box = new TextBox { Header = label, Text = initial, SelectionStart = initial.Length, MinWidth = 320 };
        return await Dialog(title, box, primary) == ContentDialogResult.Primary && !string.IsNullOrWhiteSpace(box.Text) ? box.Text.Trim() : null;
    }
}
