using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml;
using Rehla.Windows.Services;

namespace Rehla.Windows;

public partial class App : Application
{
    public static MainWindow Window { get; private set; } = null!;

    public App()
    {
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
        var ui = DispatcherQueue.GetForCurrentThread();
        AppServices.Init(ui);
        Window = new MainWindow();
        Window.Activate();
        PrayerNotifier.Start(ui);
    }

    public static void Log(Exception e)
    {
        try { File.AppendAllText(AppServices.Paths.File("crash.log"), $"{DateTimeOffset.Now:u} {e}\n\n"); } catch (IOException) { }
    }
}
