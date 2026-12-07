using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media.Animation;
using Rehla.Windows.Views;

namespace Rehla.Windows.Helpers;

/// <summary>Where a page goes. Every page is hosted by <see cref="HostPage"/>, so back navigation keeps the route.</summary>
public sealed record Route(string Kind, object? Arg = null)
{
    public static Route Home => new("home");
    public static Route Explore(string tab = "surahs") => new("explore", tab);
    public static Route Library(string tab = "favourites") => new("library", tab);
    public static Route Prayer => new("prayer");
    public static Route Settings => new("settings");
    public static Route Surah(int id) => new("surah", id);
    public static Route Reciter(string id) => new("reciter", id);
    public static Route Reader(int surah, int verse = 1) => new("reader", (surah, verse));
    public static Route Playlist(long id) => new("playlist", id);
    public static Route Collection(string key) => new("collection", key);
    public static Route Search(string q) => new("search", q);
    public static Route Credits => new("credits");
}

public static class Nav
{
    public static Frame Frame { get; set; } = null!;
    public static XamlRoot XamlRoot => Frame.XamlRoot;
    public static ElementTheme Theme => (Frame.XamlRoot?.Content as FrameworkElement)?.ActualTheme ?? ElementTheme.Default;
    public static event Action<Route>? Navigated;
    public static Route? Current { get; private set; }

    public static void To(Route r)
    {
        if (Current == r) return;
        Frame.Navigate(typeof(HostPage), r, new DrillInNavigationTransitionInfo());
    }

    public static void Top(Route r)
    {
        if (Current == r) return;
        Frame.Navigate(typeof(HostPage), r, new EntranceNavigationTransitionInfo());
    }

    public static void Back() { if (Frame.CanGoBack) Frame.GoBack(); }

    /// <summary>Rebuilds the current page, e.g. after the theme or catalogue changes.</summary>
    public static void Refresh() { if (Frame.Content is HostPage p) p.Rebuild(); }

    internal static void OnNavigated(Route r) { Current = r; Navigated?.Invoke(r); }
}
