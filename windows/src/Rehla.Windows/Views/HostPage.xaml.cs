using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Navigation;
using Rehla.Windows.Helpers;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

[Flags]
public enum Watch { None = 0, Library = 1, Catalog = 2, Settings = 4, Downloads = 8 }

/// <summary>Hosts every view. Views are rebuilt when the data they show changes; the scroll position is kept.</summary>
public sealed partial class HostPage : Page
{
    private Route _route = Route.Home;
    private View? _view;
    private Watch _watching;
    private DispatcherQueueTimer? _debounce;

    public HostPage() => InitializeComponent();

    protected override void OnNavigatedTo(NavigationEventArgs e)
    {
        _route = e.Parameter as Route ?? Route.Home;
        Nav.OnNavigated(_route);
        _view = View.Create(_route);
        Build(0);
    }

    protected override void OnNavigatedFrom(NavigationEventArgs e)
    {
        _view?.Detach();
        Unwatch();
        _debounce?.Stop();
    }

    public void Rebuild()
    {
        var offset = (Content as ScrollViewer)?.VerticalOffset ?? 0;
        _view?.Detach();
        Build(offset);
    }

    private void Build(double offset)
    {
        Unwatch();
        _view ??= View.Create(_route);
        Content = _view.Build();
        _watching = _view.Watches;
        if (_watching.HasFlag(Watch.Library)) Library.Changed += OnData;
        if (_watching.HasFlag(Watch.Catalog)) Catalog.Changed += OnData;
        if (_watching.HasFlag(Watch.Settings)) Settings.Changed += OnSettings;
        if (_watching.HasFlag(Watch.Downloads)) { Downloads.ListChanged += OnData; Downloads.Updated += OnDownload; }
        if (offset > 0 && Content is ScrollViewer sv)
            sv.Loaded += (_, _) => sv.ChangeView(null, offset, null, true);
    }

    private void Unwatch()
    {
        Library.Changed -= OnData; Catalog.Changed -= OnData; Settings.Changed -= OnSettings;
        Downloads.ListChanged -= OnData; Downloads.Updated -= OnDownload;
    }

    private void OnData(object? sender, EventArgs e) => Schedule(150);
    private void OnSettings(object? sender, Core.AppSettings e) => Schedule(150);
    private void OnDownload(object? sender, Core.DownloadEntry e) => Schedule(600);

    private void Schedule(int ms) => DispatcherQueue.TryEnqueue(() =>
    {
        if (_view?.Paused == true) return;
        _debounce ??= DispatcherQueue.CreateTimer();
        _debounce.IsRepeating = false;
        _debounce.Interval = TimeSpan.FromMilliseconds(ms);
        _debounce.Tick -= OnTick; _debounce.Tick += OnTick;
        if (!_debounce.IsRunning) _debounce.Start();
    });

    private void OnTick(DispatcherQueueTimer t, object o) => Rebuild();
}

/// <summary>A screen built in code. <see cref="Build"/> may run many times; <see cref="Detach"/> releases timers.</summary>
public abstract class View
{
    public virtual Watch Watches => Watch.None;
    /// <summary>True while the user is typing or dragging, when a rebuild would get in the way.</summary>
    public virtual bool Paused => false;
    public abstract UIElement Build();
    public virtual void Detach() { }

    /// <summary>The standard scrolling page with Rehla's margins.</summary>
    protected static ScrollViewer Page(params UIElement?[] children)
    {
        var col = Ui.Col(0, children);
        col.Padding = Ui.Res<Thickness>("PagePadding");
        col.Padding = new Thickness(col.Padding.Left, col.Padding.Top, col.Padding.Right, 150); // room for the floating mini-player
        return new ScrollViewer { Content = col, VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
    }

    /// <summary>A centred, width-limited page for detail screens (Surah, reciter, reader, settings).</summary>
    protected static ScrollViewer Narrow(double maxWidth, params UIElement?[] children)
    {
        var sv = Page(children);
        var col = (StackPanel)sv.Content;
        col.MaxWidth = maxWidth + col.Padding.Left + col.Padding.Right;
        col.HorizontalAlignment = HorizontalAlignment.Center;
        return sv;
    }

    public static View Create(Route r) => r.Kind switch
    {
        "explore" => new ExploreView(r.Arg as string ?? "surahs"),
        "library" => new LibraryView(r.Arg as string ?? "favourites"),
        "prayer" => new PrayerView(),
        "settings" => new SettingsView(),
        "credits" => new CreditsView(),
        "surah" => new SurahView((int)r.Arg!),
        "reciter" => new ReciterView((string)r.Arg!),
        "reader" => new ReaderView((((int, int))r.Arg!).Item1, (((int, int))r.Arg!).Item2),
        "playlist" => new PlaylistView((long)r.Arg!),
        "collection" => new CollectionView((string)r.Arg!),
        "search" => new SearchView((string)r.Arg!),
        "player" => new NowPlayingView(),
        "prayersettings" => new PrayerSettingsView(),
        _ => new HomeView(),
    };
}
