using Microsoft.UI.Dispatching;
using Microsoft.Windows.AppNotifications;
using Microsoft.Windows.AppNotifications.Builder;
using Rehla.Core;
using Rehla.Windows.Helpers;

namespace Rehla.Windows.Services;

/// <summary>Prayer-time notifications while Rehla is open. Windows' notification system shows them in Notification Centre.</summary>
public static class PrayerNotifier
{
    private static readonly HashSet<string> Sent = [];
    private static bool _registered;

    public static void Start(DispatcherQueue ui)
    {
        try { AppNotificationManager.Default.Register(); _registered = true; }
        catch (Exception e) { App.Log(e); }
        var t = ui.CreateTimer();
        t.Interval = TimeSpan.FromSeconds(20);
        t.Tick += (_, _) => Check();
        t.Start();
    }

    public static void Stop() { if (_registered) try { AppNotificationManager.Default.Unregister(); } catch (Exception) { } }

    private static void Check()
    {
        var p = AppServices.Settings.Value.SafePrayer;
        if (!_registered || p.Location == null || p.SafeNotify.Count == 0) return;
        var now = DateTimeOffset.Now;
        var day = PrayerCalculator.Day(p, DateOnly.FromDateTime(now.Date), TimeZoneInfo.Local);
        if (day == null) return;
        foreach (var (prayer, at) in day.Times)
        {
            if (!p.SafeNotify.Contains(prayer) || now < at || now - at > TimeSpan.FromMinutes(3)) continue;
            if (!Sent.Add($"{day.Date}|{prayer}")) continue;
            var n = new AppNotificationBuilder()
                .AddText($"{prayer}")
                .AddText($"It's time for {prayer} · {Fmt.Time(at, p.Use24h)}")
                .AddText(p.Location.Name)
                .BuildNotification();
            try { AppNotificationManager.Default.Show(n); } catch (Exception e) { App.Log(e); }
        }
    }
}
