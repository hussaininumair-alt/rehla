using Microsoft.UI;
using Microsoft.UI.Composition;
using Microsoft.UI.Composition.SystemBackdrops;
using Microsoft.UI.Dispatching;
using Microsoft.UI.Windowing;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Input;
using Microsoft.UI.Xaml.Media;
using Rehla.Core;
using Rehla.Windows.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows;

public sealed partial class MainWindow : Window
{
    private readonly DispatcherQueueTimer _toastTimer;
    private readonly List<(string Tag, Button Button, TextBlock Label)> _nav = [];
    private bool _compact;

    public MainWindow()
    {
        InitializeComponent();
        ExtendsContentIntoTitleBar = true;
        SetTitleBar(AppTitleBar);
        AppWindow.TitleBar.PreferredHeightOption = TitleBarHeightOption.Tall;
        AppWindow.SetIcon(Path.Combine(AppContext.BaseDirectory, "Assets", "rehla.ico"));
        AppWindow.Resize(new global::Windows.Graphics.SizeInt32(1360, 880));
        if (AppWindow.Presenter is OverlappedPresenter p) { p.PreferredMinimumWidth = 720; p.PreferredMinimumHeight = 560; }

        AddNav(NavItems, "home", "Home", Glyphs.Home, () => Nav.Top(Route.Home));
        AddNav(NavItems, "explore", "Explore", Glyphs.Explore, () => Nav.Top(Route.Explore()));
        AddNav(NavItems, "library", "Library", Glyphs.Library, () => Nav.Top(Route.Library()));
        AddNav(NavItems, "prayer", "Prayer", Glyphs.Prayer, () => Nav.Top(Route.Prayer));
        AddNav(NavItems, "reader", "Read", Glyphs.Read, () => Nav.Top(Route.Reader(Settings.Value.LastSurah ?? 1, Settings.Value.LastVerse)));
        AddNav(NavFooter, "settings", "Settings", Glyphs.Settings, () => Nav.Top(Route.Settings));

        PlayerHost.Child = new MiniPlayer();
        _toastTimer = DispatcherQueue.CreateTimer();
        _toastTimer.Interval = TimeSpan.FromSeconds(3.5);
        _toastTimer.IsRepeating = false;
        _toastTimer.Tick += (_, _) => Toast.IsOpen = false;
        Messages.Posted += (text, error) => DispatcherQueue.TryEnqueue(() =>
        {
            Toast.Severity = error ? InfoBarSeverity.Error : InfoBarSeverity.Informational;
            Toast.Message = text; Toast.IsOpen = true;
            _toastTimer.Stop(); _toastTimer.Start();
        });

        Nav.Frame = ContentFrame;
        Nav.Navigated += OnNavigated;
        ContentFrame.Navigated += (_, _) => AppTitleBar.IsBackButtonEnabled = ContentFrame.CanGoBack;
        RootGrid.ActualThemeChanged += (_, _) => ApplyChrome();
        RootGrid.SizeChanged += (_, e) => SetCompact(e.NewSize.Width < 980);
        ApplyTheme(Settings.Value.Theme);
        Closed += (_, _) => PrayerNotifier.Stop();
        Nav.Top(Route.Home);
    }

    private void AddNav(Panel host, string tag, string label, string glyph, Action go)
    {
        var text = new TextBlock { Text = label, VerticalAlignment = VerticalAlignment.Center, FontSize = 15 };
        var b = new Button { Style = Ui.S("NavItem"), Content = Ui.Row(16, Ui.Icon(glyph, 18), text) };
        ToolTipService.SetToolTip(b, label);
        Ui.AutomationProperties(b, label);
        b.Click += (_, _) => go();
        host.Children.Add(b);
        _nav.Add((tag, b, text));
    }

    /// <summary>Narrow windows get an icon-only rail, like a tablet.</summary>
    private void SetCompact(bool compact)
    {
        if (compact == _compact) return;
        _compact = compact;
        SidebarColumn.Width = new GridLength(compact ? 84 : 248);
        Wordmark.Children[1].Visibility = SearchBox.Visibility = compact ? Visibility.Collapsed : Visibility.Visible;
        foreach (var (_, _, label) in _nav) label.Visibility = compact ? Visibility.Collapsed : Visibility.Visible;
    }

    public void ApplyTheme(ThemeMode mode)
    {
        RootGrid.RequestedTheme = mode switch { ThemeMode.Dark => ElementTheme.Dark, ThemeMode.Light => ElementTheme.Light, _ => ElementTheme.Default };
        ApplyChrome();
    }

    /// <summary>Caption buttons follow the app's theme rather than the system's.</summary>
    private void ApplyChrome()
    {
        var dark = RootGrid.ActualTheme == ElementTheme.Dark;
        var tb = AppWindow.TitleBar;
        tb.ButtonBackgroundColor = Colors.Transparent;
        tb.ButtonInactiveBackgroundColor = Colors.Transparent;
        tb.ButtonForegroundColor = dark ? global::Windows.UI.Color.FromArgb(255, 0xFC, 0xE7, 0xEE) : global::Windows.UI.Color.FromArgb(255, 0x2A, 0x0F, 0x24);
        tb.ButtonHoverBackgroundColor = dark ? global::Windows.UI.Color.FromArgb(0x30, 0xF4, 0x8F, 0xB1) : global::Windows.UI.Color.FromArgb(0x18, 0x4A, 0x1D, 0x3F);
        tb.ButtonHoverForegroundColor = tb.ButtonForegroundColor;
        Nav.Refresh();
    }

    private void OnNavigated(Route r)
    {
        var tag = r.Kind switch
        {
            "home" => "home", "explore" or "collection" or "search" => "explore", "reader" => "reader", "library" or "playlist" => "library",
            "prayer" or "prayersettings" => "prayer", "settings" or "credits" => "settings", _ => null,
        };
        foreach (var (t, b, _) in _nav) b.Style = Ui.S(t == tag ? "NavItemSelected" : "NavItem");
        PlayerHost.Visibility = r.Kind == "player" ? Visibility.Collapsed : Visibility.Visible;
    }

    private void OnBackRequested(TitleBar sender, object args) => Nav.Back();
    private void OnAltLeft(KeyboardAccelerator sender, KeyboardAcceleratorInvokedEventArgs args) { Nav.Back(); args.Handled = true; }
    private void OnFocusSearch(KeyboardAccelerator sender, KeyboardAcceleratorInvokedEventArgs args)
    {
        if (_compact) Nav.Top(Route.Explore("surahs"));
        else SearchBox.Focus(FocusState.Keyboard);
        args.Handled = true;
    }

    // ---- Search ----

    private sealed record Suggestion(string Text, Route Route)
    {
        public override string ToString() => Text;
    }

    private void OnSearchTextChanged(AutoSuggestBox sender, AutoSuggestBoxTextChangedEventArgs args)
    {
        if (args.Reason != AutoSuggestionBoxTextChangeReason.UserInput) return;
        var q = sender.Text.Trim();
        if (q.Length == 0) { sender.ItemsSource = null; return; }
        var surahs = Surahs.All.Where(s => s.Matches(q)).Take(5).Select(s => new Suggestion($"{s.Id}. {s.NameSimple} · {s.NameTranslated}", Route.Surah(s.Id)));
        var reciters = Catalog.Reciters.Where(r => r.Matches(q)).Take(5).Select(r => new Suggestion($"{r.NameEn} · reciter", Route.Reciter(r.Id)));
        var list = surahs.Concat(reciters).ToList();
        sender.ItemsSource = list.Count > 0 ? list : new List<string> { "No matches" };
    }

    private void OnSuggestionChosen(AutoSuggestBox sender, AutoSuggestBoxSuggestionChosenEventArgs args)
    {
        if (args.SelectedItem is Suggestion s) { Nav.To(s.Route); sender.Text = ""; sender.ItemsSource = null; }
    }

    private void OnQuerySubmitted(AutoSuggestBox sender, AutoSuggestBoxQuerySubmittedEventArgs args)
    {
        if (args.ChosenSuggestion is Suggestion) return;
        var q = args.QueryText.Trim();
        if (q.Length > 0) Nav.To(Route.Search(q));
    }
}

