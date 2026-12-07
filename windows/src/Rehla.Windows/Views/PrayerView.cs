using System.Globalization;
using Microsoft.UI.Dispatching;
using Microsoft.UI.Text;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Controls.Primitives;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using global::Windows.Devices.Geolocation;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

/// <summary>Prayer times calculated on this PC. Location comes from Windows location services or is typed in.</summary>
public sealed class PrayerView : View
{
    private DispatcherQueueTimer? _timer;

    private static PrayerSettings P => Settings.Value.SafePrayer;
    private static void Save(Func<PrayerSettings, PrayerSettings> f) { Settings.Update(s => s with { Prayer = f(s.SafePrayer) }); Nav.Refresh(); }

    public override UIElement Build()
    {
        var title = Ui.T("Prayer times", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 4);
        var p = P;
        if (p.Location == null)
            return Page(title, Ui.Empty(Glyphs.Location, "Where are you?",
                "Prayer times are calculated on this PC from your location. Nothing is sent anywhere.",
                Ui.Row(8, Ui.Button("Use my location", Glyphs.Location, () => _ = Locate(), accent: true), Ui.Button("Enter coordinates", Glyphs.Edit, () => _ = Manual()))));

        var zone = TimeZoneInfo.Local;
        var today = DateOnly.FromDateTime(DateTime.Now);
        var day = PrayerCalculator.Day(p, today, zone);
        var next = PrayerCalculator.Next(p, DateTimeOffset.Now, zone);
        var hijri = Fmt.Hijri(PrayerCalculator.Hijri(today, p.HijriOffsetDays));

        var countdown = Ui.T("", "SubtitleTextBlockStyle");
        void Tick()
        {
            if (next is { } n) countdown.Text = $"{n.Prayer} {Fmt.Until(n.At - DateTimeOffset.Now)}";
        }
        Tick();
        _timer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _timer.Interval = TimeSpan.FromSeconds(1);
        _timer.Tick += (_, _) =>
        {
            Tick();
            if (next is { } n && DateTimeOffset.Now >= n.At) Nav.Refresh();
        };
        _timer.Start();

        var summary = Ui.Columns(
            (Ui.Star, Ui.Col(2, countdown, Ui.T($"{DateTime.Now:dddd d MMMM} · {hijri}", "SecondaryText"), Ui.T($"{p.Location.Name} · {Fmt.Method(p.Method)}", "MetaText"))),
            (Ui.Auto, Ui.Row(8, Ui.Button("Change location", Glyphs.Location, () => _ = ChooseLocation()))));
        summary.Margin = new Thickness(0, 8, 0, 16);

        var times = Ui.Col(4);
        if (day == null) times.Children.Add(Ui.Wrap("Prayer times can't be calculated for this location and date. Try another high-latitude rule below.", "SecondaryText"));
        else foreach (var (prayer, at) in day.Times)
        {
            var isNext = next is { } n && n.Prayer == prayer && n.At == at;
            var name = Ui.T(prayer.ToString(), isNext ? "AccentText" : "BodyStrongTextBlockStyle");
            var time = new TextBlock { Text = Fmt.Time(at, p.Use24h), Style = Ui.S(isNext ? "AccentText" : "BodyTextBlockStyle"), FontSize = 18, VerticalAlignment = VerticalAlignment.Center };
            UIElement? bell = null;
            if (prayer != PrayerName.Sunrise)
            {
                var on = p.SafeNotify.Contains(prayer);
                var t = new ToggleButton { IsChecked = on, Content = Ui.Icon(on ? Glyphs.Ringer : Glyphs.Bell), Padding = new Thickness(10, 6, 10, 6) };
                var tip = on ? $"Notifications on for {prayer}" : $"Notify me at {prayer}";
                ToolTipService.SetToolTip(t, tip); Ui.AutomationProperties(t, tip);
                t.Click += (_, _) => Save(x => x with { Notify = t.IsChecked == true ? [.. x.SafeNotify.Append(prayer).Distinct()] : [.. x.SafeNotify.Where(y => y != prayer)] });
                bell = t;
            }
            var row = Ui.Columns((Ui.Star, name), (Ui.Auto, time), (new GridLength(56), bell));
            row.Padding = new Thickness(4, 6, 4, 6);
            name.VerticalAlignment = VerticalAlignment.Center;
            times.Children.Add(Ui.Card(row, isNext ? "HighlightBorder" : "PlainBorder"));
        }
        var timesCard = Ui.Card(times);
        timesCard.MaxWidth = 640;
        timesCard.HorizontalAlignment = HorizontalAlignment.Left;

        var note = Ui.Wrap("Notifications appear while Rehla is open, including when it's minimised.", "MetaText");
        note.Margin = new Thickness(0, 8, 0, 0);

        return Page(title, summary, timesCard, note, Ui.Header("Calculation"), Options(p));
    }

    private static UIElement Options(PrayerSettings p)
    {
        var methods = Enum.GetValues<PrayerMethod>();
        var method = new ComboBox { Header = "Method", MinWidth = 300, ItemsSource = methods.Select(Fmt.Method).ToList(), SelectedIndex = Array.IndexOf(methods, p.Method) };
        method.SelectionChanged += (_, _) => Save(x => x with { Method = methods[method.SelectedIndex] });

        var asr = new ComboBox { Header = "Asr", MinWidth = 300, ItemsSource = new[] { "Standard (Shafi'i, Maliki, Hanbali)", "Hanafi" }, SelectedIndex = (int)p.Asr };
        asr.SelectionChanged += (_, _) => Save(x => x with { Asr = (AsrMethod)asr.SelectedIndex });

        var high = new ComboBox { Header = "High-latitude rule", MinWidth = 300, ItemsSource = new[] { "Automatic", "Middle of the night", "Seventh of the night", "Twilight angle" }, SelectedIndex = (int)p.HighLatitude };
        high.SelectionChanged += (_, _) => Save(x => x with { HighLatitude = (HighLatitude)high.SelectedIndex });

        var h24 = new ToggleSwitch { Header = "24-hour clock", IsOn = p.Use24h };
        h24.Toggled += (_, _) => Save(x => x with { Use24h = h24.IsOn });

        var hijri = new NumberBox { Header = "Hijri date adjustment (days)", Value = p.HijriOffsetDays, Minimum = -2, Maximum = 2, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Inline, Width = 300 };
        hijri.ValueChanged += (_, e) => { if (!double.IsNaN(e.NewValue)) Save(x => x with { HijriOffsetDays = (int)e.NewValue }); };

        var adjust = new Expander { Header = "Adjust individual times (minutes)", HorizontalAlignment = HorizontalAlignment.Stretch, HorizontalContentAlignment = HorizontalAlignment.Left };
        var grid = Ui.Col(8);
        var names = Enum.GetValues<PrayerName>();
        for (var i = 0; i < 6; i++)
        {
            var index = i;
            var n = new NumberBox { Header = names[i].ToString(), Value = p.SafeAdjustments[i], Minimum = -30, Maximum = 30, SpinButtonPlacementMode = NumberBoxSpinButtonPlacementMode.Inline, Width = 200 };
            n.ValueChanged += (_, e) =>
            {
                if (double.IsNaN(e.NewValue)) return;
                Save(x => { var a = x.SafeAdjustments.ToArray(); a[index] = (int)e.NewValue; return x with { Adjustments = a }; });
            };
            grid.Children.Add(n);
        }
        adjust.Content = grid;

        var col = Ui.Col(16, method, asr, high, h24, hijri, adjust);
        col.MaxWidth = 640;
        col.HorizontalAlignment = HorizontalAlignment.Left;
        return col;
    }

    private static async Task ChooseLocation()
    {
        var r = await Ui.Dialog("Change location", Ui.Wrap("Use Windows location services, or type coordinates for any city.", null), "Use my location", "Cancel", secondary: "Enter coordinates");
        if (r == ContentDialogResult.Primary) await Locate();
        else if (r == ContentDialogResult.Secondary) await Manual();
    }

    private static async Task Locate()
    {
        try
        {
            if (await Geolocator.RequestAccessAsync() != GeolocationAccessStatus.Allowed)
            {
                Messages.Show("Location is off for Rehla. Turn it on in Windows Settings › Privacy & security › Location, or enter coordinates.", true);
                return;
            }
            Messages.Show("Finding your location…");
            var pos = await new Geolocator { DesiredAccuracy = PositionAccuracy.Default }.GetGeopositionAsync(TimeSpan.FromMinutes(10), TimeSpan.FromSeconds(20));
            var c = pos.Coordinate.Point.Position;
            SetLocation(c.Latitude, c.Longitude, $"{c.Latitude:0.00}°, {c.Longitude:0.00}°");
        }
        catch (Exception e) when (e is UnauthorizedAccessException or TimeoutException or System.Runtime.InteropServices.COMException or TaskCanceledException)
        {
            Messages.Show("Couldn't get your location. Enter coordinates instead.", true);
        }
    }

    private static async Task Manual()
    {
        var lat = new NumberBox { Header = "Latitude", PlaceholderText = "e.g. 21.4225", Minimum = -90, Maximum = 90, Width = 300 };
        var lon = new NumberBox { Header = "Longitude", PlaceholderText = "e.g. 39.8262", Minimum = -180, Maximum = 180, Width = 300 };
        var name = new TextBox { Header = "Place name (optional)", PlaceholderText = "e.g. Makkah", Width = 300 };
        var help = Ui.Wrap("You can copy coordinates from any map: right-click a place and copy its latitude and longitude.", "MetaText");
        if (await Ui.Dialog("Enter coordinates", Ui.Col(12, lat, lon, name, help), "Save") != ContentDialogResult.Primary) return;
        if (double.IsNaN(lat.Value) || double.IsNaN(lon.Value)) { Messages.Show("Enter both latitude and longitude.", true); return; }
        SetLocation(lat.Value, lon.Value, string.IsNullOrWhiteSpace(name.Text) ? $"{lat.Value:0.00}°, {lon.Value:0.00}°" : name.Text.Trim());
    }

    private static void SetLocation(double lat, double lon, string name)
    {
        var first = P.Location == null;
        Save(x =>
        {
            var y = x with { Location = new SavedLocation(lat, lon, name) };
            if (!first) return y;
            // First time: start from the convention usual in this PC's region.
            try
            {
                var (m, a) = PrayerCalculator.Suggested(RegionInfo.CurrentRegion.TwoLetterISORegionName);
                y = y with { Method = m, Asr = a };
            }
            catch (ArgumentException) { }
            return y;
        });
    }

    public override void Detach() => _timer?.Stop();
}
