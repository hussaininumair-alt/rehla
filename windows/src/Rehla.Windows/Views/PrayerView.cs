using System.Globalization;
using Microsoft.UI.Dispatching;
using Microsoft.UI.Xaml.Media;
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
        var p = P;
        var settingsButton = Ui.Ghost(Glyphs.Sliders, "Prayer settings", () => Nav.To(new Route("prayersettings")), 20);
        var title = Ui.Columns((Ui.Star, Ui.T("Prayer", "DisplayText")), (Ui.Auto, settingsButton));
        title.Margin = new Thickness(0, 4, 0, 14);
        if (p.Location == null)
            return Narrow(760, title, Ui.Empty(Glyphs.Location, "Where are you?",
                "Prayer times are calculated on this PC from your location. Nothing is sent anywhere.",
                Ui.Row(10, Ui.Primary("Use my location", Glyphs.Location, () => _ = Locate()), Ui.Outline("Enter coordinates", Glyphs.Edit, () => _ = Manual()))));

        var zone = TimeZoneInfo.Local;
        var today = DateOnly.FromDateTime(DateTime.Now);
        var day = PrayerCalculator.Day(p, today, zone);
        var next = PrayerCalculator.Next(p, DateTimeOffset.Now, zone);
        var hijri = Fmt.Hijri(PrayerCalculator.Hijri(today, p.HijriOffsetDays));

        var change = Ui.Link("Change", () => { });
        ((TextBlock)change.Content).Foreground = Ui.Res<Brush>("RehlaAccentTextBrush");
        var changeMenu = new MenuFlyout();
        var gps = new MenuFlyoutItem { Text = "Use my location", Icon = new FontIcon { Glyph = Glyphs.Location } };
        gps.Click += (_, _) => _ = Locate();
        var manual = new MenuFlyoutItem { Text = "Enter coordinates", Icon = new FontIcon { Glyph = Glyphs.Edit } };
        manual.Click += (_, _) => _ = Manual();
        changeMenu.Items.Add(gps); changeMenu.Items.Add(manual);
        change.Click += (_, _) => changeMenu.ShowAt(change);
        var place = Ui.Row(6, Ui.Icon(Glyphs.Location, 14), Ui.T(p.Location.Name, "TitleMedium"), change);
        foreach (var c in place.Children.OfType<FrameworkElement>()) c.VerticalAlignment = VerticalAlignment.Center;
        var date = Ui.Col(2, Ui.T(DateTime.Now.ToString("dddd, MMMM d, yyyy"), "SecondaryText"), Ui.T(hijri, "SecondaryText"));
        date.Margin = new Thickness(0, 6, 0, 20);

        // Next prayer card with a live countdown.
        var countdown = Ui.T("", "TitleMedium");
        void Tick() { if (next is { } n) { var left = n.At - DateTimeOffset.Now; countdown.Text = $"in {(int)left.TotalHours}:{left.Minutes:00}:{left.Seconds:00}"; } }
        Tick();
        _timer = DispatcherQueue.GetForCurrentThread().CreateTimer();
        _timer.Interval = TimeSpan.FromSeconds(1);
        _timer.Tick += (_, _) => { Tick(); if (next is { } n && DateTimeOffset.Now >= n.At) Nav.Refresh(); };
        _timer.Start();
        UIElement? card = null;
        if (next is { } nx)
        {
            var left = Ui.Col(4, Ui.T("Next prayer", "Eyebrow"), Ui.T(nx.Prayer.ToString(), "DisplayText"), countdown);
            var time = Ui.T(Fmt.Time(nx.At, p.Use24h), "HeadlineText");
            time.VerticalAlignment = VerticalAlignment.Center;
            card = Ui.Card(Ui.Columns((Ui.Star, left), (Ui.Auto, time)), "PlayerCard");
            ((Border)card).Padding = new Thickness(28, 24, 32, 24);
            ((Border)card).Margin = new Thickness(0, 0, 0, 16);
        }

        var times = Ui.Col(4);
        if (day == null) times.Children.Add(Ui.Wrap("Prayer times can't be calculated for this location and date. Try another high-latitude rule in prayer settings.", "SecondaryText"));
        else foreach (var (prayer, at) in day.Times)
        {
            var isNext = next is { } n && n.Prayer == prayer && n.At == at;
            var name = Ui.T(prayer.ToString(), isNext ? "TitleLarge" : "BodyLarge");
            if (!isNext) name.Foreground = Ui.Res<Brush>("RehlaText2Brush");
            var nameRow = Ui.Row(10, isNext ? new Microsoft.UI.Xaml.Shapes.Ellipse { Width = 7, Height = 7, Fill = Ui.Res<Brush>("RehlaAccentTextBrush"), VerticalAlignment = VerticalAlignment.Center } : null, name);
            var time = Ui.T(Fmt.Time(at, p.Use24h), isNext ? "TitleLarge" : "BodyLarge");
            if (!isNext) time.Foreground = Ui.Res<Brush>("RehlaText2Brush");
            time.VerticalAlignment = VerticalAlignment.Center;
            UIElement bell = new Border { Width = 44 };
            if (prayer != PrayerName.Sunrise)
            {
                var on = p.SafeNotify.Contains(prayer);
                var b = Ui.Ghost(on ? Glyphs.Ringer : Glyphs.Bell, on ? $"Notifications on for {prayer}" : $"Notify me at {prayer}",
                    () => Save(x => x with { Notify = on ? [.. x.SafeNotify.Where(y => y != prayer)] : [.. x.SafeNotify.Append(prayer).Distinct()] }), 17);
                if (on && b.Content is FontIcon fi) fi.Foreground = Ui.Res<Brush>("RehlaAccentTextBrush");
                bell = b;
            }
            var row = Ui.Columns((Ui.Star, nameRow), (Ui.Auto, time), (Ui.Auto, bell));
            nameRow.VerticalAlignment = VerticalAlignment.Center;
            var border = Ui.Card(row, isNext ? "HighlightBorder" : "PlainBorder");
            border.Padding = new Thickness(20, 8, 8, 8);
            times.Children.Add(border);
        }

        var foot = Ui.T($"{Fmt.Method(p.Method)} · Asr: {(p.Asr == AsrMethod.Hanafi ? "Hanafi" : "Standard")}", "MetaText");
        foot.Margin = new Thickness(0, 14, 0, 0);
        var note = Ui.Wrap("Notifications appear while Rehla is open, including when it's minimised.", "MetaText");
        return Narrow(760, title, place, date, card, times, foot, note);
    }

    public static UIElement OptionsFor(PrayerSettings p)
    {
        var methods = Enum.GetValues<PrayerMethod>();
        var method = new ComboBox { Header = "Method", MinWidth = 300, ItemsSource = methods.Select(Fmt.Method).ToList(), CornerRadius = new CornerRadius(12), SelectedIndex = Array.IndexOf(methods, p.Method) };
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

/// <summary>Calculation settings, on their own page as on mobile.</summary>
public sealed class PrayerSettingsView : View
{
    public override UIElement Build()
    {
        var title = Ui.T("Prayer settings", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 18);
        return Narrow(760, title, PrayerView.OptionsFor(Settings.Value.SafePrayer));
    }
}
