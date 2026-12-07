using Rehla.Core;

namespace Rehla.Windows.Services;

/// <summary>App-wide singletons. Rehla.Core does the work; the Windows app only presents it.</summary>
public static class AppServices
{
    public static AppPaths Paths { get; private set; } = null!;
    public static HttpClient Http { get; private set; } = null!;
    public static SettingsStore Settings { get; private set; } = null!;
    public static LibraryStore Library { get; private set; } = null!;
    public static SurahRepository Surahs { get; private set; } = null!;
    public static CatalogService Catalog { get; private set; } = null!;
    public static QuranService Quran { get; private set; } = null!;
    public static VerseTimingService Timings { get; private set; } = null!;
    public static DownloadService Downloads { get; private set; } = null!;
    public static PlaybackService Player { get; private set; } = null!;

    public static void Init(Microsoft.UI.Dispatching.DispatcherQueue ui)
    {
        Paths = AppPaths.ForUser();
        Http = new HttpClient { Timeout = TimeSpan.FromSeconds(30) };
        Http.DefaultRequestHeaders.UserAgent.ParseAdd("Rehla/0.1 (Windows)");
        Settings = new SettingsStore(Paths);
        Library = new LibraryStore(Paths);
        Surahs = new SurahRepository(Paths);
        Catalog = new CatalogService(Paths, [new Mp3QuranProvider(Http), new QuranComProvider(Http)]);
        Catalog.LoadCache();
        Quran = new QuranService(Paths, Surahs, Http);
        Timings = new VerseTimingService(Paths, Http, Catalog);
        Downloads = new DownloadService(Paths, Http, Catalog);
        Player = new PlaybackService(ui);
        _ = Catalog.RefreshIfStaleAsync(TimeSpan.FromDays(3));
    }

    public static Recording? Preferred(int surah) =>
        Catalog.Preferred(surah, Settings.Value.DefaultRecordingId, Library.FavouriteReciters);
}
