using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Rehla.Windows.Services;

namespace Rehla.Windows;

public partial class App : Application
{
    public static MainWindow Window { get; private set; } = null!;

    public App()
    {
        AppDomain.CurrentDomain.UnhandledException += (_, e) => { if (e.ExceptionObject is Exception x) Fatal(x); };
        InitializeComponent();
        UnhandledException += (_, e) =>
        {
            Log(e.Exception);
            Messages.Show("Something went wrong. Rehla kept going; details are in crash.log.", true);
            e.Handled = true;
        };
    }

    protected override void OnLaunched(LaunchActivatedEventArgs args)
    {
        try
        {
            var ui = DispatcherQueue.GetForCurrentThread();
            AppServices.Init(ui);
            if (ScreenshotTour.Folder != null) ScreenshotTour.SeedSampleLibrary();
            Window = new MainWindow();
            Window.Activate();
            if (ScreenshotTour.Folder != null)
            {
                Window.AppWindow.Resize(new global::Windows.Graphics.SizeInt32(1440, 900));
                _ = ScreenshotTour.RunAsync(Window);
            }
            PrayerNotifier.Start(ui);
        }
        catch (Exception e) { Fatal(e); }
    }

    private static string LogFile
    {
        get
        {
            var dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Rehla");
            Directory.CreateDirectory(dir);
            return Path.Combine(dir, "crash.log");
        }
    }

    /// <summary>A startup failure must never be silent: log it and say so.</summary>
    private static void Fatal(Exception e)
    {
        Log(e);
        if (Environment.GetEnvironmentVariable("REHLA_SMOKE_TEST") == null)
            MessageBoxW(IntPtr.Zero, $"Rehla couldn't start.\n\n{e.GetType().Name}: {e.Message}\n\nDetails: {LogFile}", "Rehla", 0x10);
        Environment.Exit(1);
    }

    [System.Runtime.InteropServices.DllImport("user32.dll", CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
    private static extern int MessageBoxW(IntPtr hWnd, string text, string caption, uint type);

    public static void Log(Exception e)
    {
        try { File.AppendAllText(LogFile, $"{DateTimeOffset.Now:u} {e}\n\n"); } catch (Exception) { }
    }
}
