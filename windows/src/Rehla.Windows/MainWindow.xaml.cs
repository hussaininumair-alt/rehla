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
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows;

public sealed partial class MainWindow : Window
{
    private readonly TintedMica? _mica;
    private readonly DispatcherQueueTimer _toastTimer;

    public MainWindow()
    {
        InitializeComponent();
        ExtendsContentIntoTitleBar = true;
        SetTitleBar(AppTitleBar);
        AppWindow.TitleBar.PreferredHeightOption = TitleBarHeightOption.Tall;
        AppWindow.SetIcon(Path.Combine(AppContext.BaseDirectory, "Assets", "rehla.ico"));
        AppWindow.Resize(new global::Windows.Graphics.SizeInt32(1320, 860));
        if (AppWindow.Presenter is OverlappedPresenter p) { p.PreferredMinimumWidth = 760; p.PreferredMinimumHeight = 560; }

        if (MicaController.IsSupported()) SystemBackdrop = _mica = new TintedMica();
        else if (DesktopAcrylicController.IsSupported()) SystemBackdrop = new DesktopAcrylicBackdrop();

        PlayerHost.Child = new PlayerBar();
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
        ApplyTheme(Settings.Value.Theme);
        Closed += (_, _) => PrayerNotifier.Stop();
        Nav.Top(Route.Home);
    }

    public void ApplyTheme(ThemeMode mode)
    {
        RootGrid.RequestedTheme = mode switch { ThemeMode.Dark => ElementTheme.Dark, ThemeMode.Light => ElementTheme.Light, _ => ElementTheme.Default };
        ApplyChrome();
    }

    /// <summary>Caption buttons and the Mica tint follow the app's theme rather than the system's.</summary>
    private void ApplyChrome()
    {
        var dark = RootGrid.ActualTheme == ElementTheme.Dark;
        var tb = AppWindow.TitleBar;
        tb.ButtonBackgroundColor = Colors.Transparent;
        tb.ButtonInactiveBackgroundColor = Colors.Transparent;
        tb.ButtonForegroundColor = dark ? Colors.White : Colors.Black;
        tb.ButtonHoverBackgroundColor = dark ? global::Windows.UI.Color.FromArgb(0x20, 0xFF, 0xFF, 0xFF) : global::Windows.UI.Color.FromArgb(0x14, 0, 0, 0);
        tb.ButtonHoverForegroundColor = tb.ButtonForegroundColor;
        _mica?.SetDark(dark);
        Nav.Refresh();
    }

    private void OnNavigated(Route r)
    {
        var tag = r.Kind switch
        {
            "home" => "home", "explore" or "collection" => "explore", "reader" => "reader", "library" or "playlist" => "library",
            "prayer" => "prayer", "settings" or "credits" => "settings", _ => null,
        };
        if (tag == "settings") NavView.SelectedItem = NavView.SettingsItem;
        else NavView.SelectedItem = NavView.MenuItems.OfType<NavigationViewItem>().FirstOrDefault(i => (string)i.Tag == tag);
    }

    private void OnNavItemInvoked(NavigationView sender, NavigationViewItemInvokedEventArgs args)
    {
        if (args.IsSettingsInvoked) { Nav.Top(Route.Settings); return; }
        Nav.Top((args.InvokedItemContainer?.Tag as string) switch
        {
            "explore" => Route.Explore(),
            "reader" => Route.Reader(Settings.Value.LastSurah ?? 1, Settings.Value.LastVerse),
            "library" => Route.Library(),
            "prayer" => Route.Prayer,
            _ => Route.Home,
        });
    }

    private void OnBackRequested(TitleBar sender, object args) => Nav.Back();
    private void OnPaneToggleRequested(TitleBar sender, object args) => NavView.IsPaneOpen = !NavView.IsPaneOpen;
    private void OnAltLeft(KeyboardAccelerator sender, KeyboardAcceleratorInvokedEventArgs args) { Nav.Back(); args.Handled = true; }
    private void OnFocusSearch(KeyboardAccelerator sender, KeyboardAcceleratorInvokedEventArgs args) { SearchBox.Focus(FocusState.Keyboard); args.Handled = true; }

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

/// <summary>Mica tinted with Rehla's plum (dark) or blush (light). Setting a tint stops Mica following the theme itself, so the window tells it.</summary>
public sealed class TintedMica : SystemBackdrop
{
    private MicaController? _controller;
    private bool _dark = true;

    public void SetDark(bool dark) { _dark = dark; Apply(); }

    private void Apply()
    {
        if (_controller == null) return;
        _controller.TintColor = _dark ? global::Windows.UI.Color.FromArgb(255, 0x24, 0x0E, 0x1F) : global::Windows.UI.Color.FromArgb(255, 0xFB, 0xF0, 0xF4);
        _controller.TintOpacity = _dark ? 0.72f : 0.6f;
        _controller.LuminosityOpacity = _dark ? 0.9f : 0.85f;
        _controller.FallbackColor = _dark ? global::Windows.UI.Color.FromArgb(255, 0x17, 0x0A, 0x14) : global::Windows.UI.Color.FromArgb(255, 0xFB, 0xF3, 0xF6);
    }

    protected override void OnTargetConnected(ICompositionSupportsSystemBackdrop connectedTarget, XamlRoot xamlRoot)
    {
        base.OnTargetConnected(connectedTarget, xamlRoot);
        _controller = new MicaController { Kind = MicaKind.Base };
        _controller.SetSystemBackdropConfiguration(GetDefaultSystemBackdropConfiguration(connectedTarget, xamlRoot));
        _controller.AddSystemBackdropTarget(connectedTarget);
        Apply();
    }

    protected override void OnTargetDisconnected(ICompositionSupportsSystemBackdrop disconnectedTarget)
    {
        base.OnTargetDisconnected(disconnectedTarget);
        _controller?.RemoveSystemBackdropTarget(disconnectedTarget);
        _controller?.Dispose();
        _controller = null;
    }
}
