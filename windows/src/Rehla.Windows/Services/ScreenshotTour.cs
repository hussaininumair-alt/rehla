using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Media.Imaging;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Windows.Graphics.Imaging;
using Windows.Storage.Streams;

namespace Rehla.Windows.Services;

/// <summary>
/// Build-machine only: when REHLA_SCREENSHOTS names a folder, Rehla fills a sample library,
/// visits each page, saves a PNG of the window and exits. Never runs for users.
/// </summary>
public static class ScreenshotTour
{
    public static string? Folder => Environment.GetEnvironmentVariable("REHLA_SCREENSHOTS");

    private const string Alafasy = "mp3quran:123:123";

    public static void SeedSampleLibrary()
    {
        var lib = AppServices.Library;
        foreach (var id in new[] { "mp3quran:123", "mp3quran:54", "mp3quran:112", "mp3quran:118", "mp3quran:102" })
            lib.SetFavouriteReciter(id, true);
        lib.SetFavouriteSurah(18, true); lib.SetFavouriteSurah(36, true); lib.SetFavouriteSurah(67, true);
        foreach (var t in new[] { new Track(Alafasy, 36), new Track("mp3quran:54:54", 55), new Track("mp3quran:112:112", 19), new Track(Alafasy, 67), new Track(Alafasy, 18) })
            lib.RecordPlay(t);
        lib.SaveProgress(new Track(Alafasy, 18), 14 * 60_000L, 46 * 60_000L + 12_000);
        if (lib.Playlists.Count == 0)
            lib.CreatePlaylist("Before sleep", [new Track(Alafasy, 67), new Track("mp3quran:54:54", 32), new Track(Alafasy, 112)]);
        AppServices.Settings.Update(s => s with
        {
            UserName = "Yusuf", OnboardingDone = true, Theme = ThemeMode.Dark,
            Prayer = s.SafePrayer with { Location = new SavedLocation(51.5074, -0.1278, "London") },
        });
    }

    public static async Task RunAsync(MainWindow window)
    {
        var dir = Folder!;
        Directory.CreateDirectory(dir);
        try
        {
            // The catalogue comes from the network on a fresh machine.
            for (var i = 0; i < 60 && AppServices.Catalog.Reciters.Count == 0; i++) await Task.Delay(1000);
            try { await AppServices.Player.PlayAsync([new Track(Alafasy, 18), new Track(Alafasy, 19), new Track(Alafasy, 36)]); } catch (Exception e) { App.Log(e); }
            await Task.Delay(2500);
            if (AppServices.Player.IsPlaying) AppServices.Player.TogglePlay();

            var pages = new (string Name, Route Route)[]
            {
                ("01_home", Route.Home),
                ("02_explore", Route.Explore("browse")),
                ("03_explore_surahs", Route.Explore("surahs")),
                ("04_surah_kahf", Route.Surah(18)),
                ("05_reciter_alafasy", Route.Reciter("mp3quran:123")),
                ("06_now_playing", new Route("player")),
                ("07_reader_kahf", Route.Reader(18)),
                ("08_library", Route.Library()),
                ("09_downloads", Route.Library("downloads")),
                ("10_prayer", Route.Prayer),
                ("11_settings", Route.Settings),
                ("12_collection", Route.Collection("haramain")),
            };
            foreach (var (name, route) in pages) await Capture(window, dir, name, route);

            window.ApplyTheme(ThemeMode.Light);
            await Capture(window, dir, "20_home_light", Route.Home);
            await Capture(window, dir, "21_surah_light", Route.Surah(36));
            await Capture(window, dir, "22_now_playing_light", new Route("player"));
        }
        catch (Exception e) { App.Log(e); }
        Environment.Exit(0);
    }

    private static async Task Capture(MainWindow window, string dir, string name, Route route)
    {
        try
        {
            Nav.Top(route);
            await Task.Delay(5000);
            var root = (UIElement)window.Content;
            var rtb = new RenderTargetBitmap();
            await rtb.RenderAsync(root);
            var pixels = await rtb.GetPixelsAsync();
            using var mem = new InMemoryRandomAccessStream();
            var enc = await BitmapEncoder.CreateAsync(BitmapEncoder.PngEncoderId, mem);
            var scale = root.XamlRoot.RasterizationScale;
            enc.SetPixelData(BitmapPixelFormat.Bgra8, BitmapAlphaMode.Premultiplied, (uint)rtb.PixelWidth, (uint)rtb.PixelHeight, 96 * scale, 96 * scale,
                System.Runtime.InteropServices.WindowsRuntime.WindowsRuntimeBufferExtensions.ToArray(pixels));
            await enc.FlushAsync();
            mem.Seek(0);
            using var file = File.Create(Path.Combine(dir, $"windows_{name}.png"));
            await System.IO.WindowsRuntimeStreamExtensions.AsStreamForRead(mem).CopyToAsync(file);
        }
        catch (Exception e) { App.Log(e); }
    }
}
