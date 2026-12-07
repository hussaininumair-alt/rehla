using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Rehla.Core;
using Rehla.Windows.Helpers;
using Rehla.Windows.Services;
using static Rehla.Windows.Services.AppServices;

namespace Rehla.Windows.Views;

public sealed class SettingsView : View
{
    public override UIElement Build()
    {
        var s = Settings.Value;
        var title = Ui.T("Settings", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 4);

        var name = Row("Your name", string.IsNullOrWhiteSpace(s.UserName) ? "Optional · used only for the greeting on Home" : s.UserName, null, async () =>
        {
            var v = await Ui.Prompt("Your name", "Name (optional)", Settings.Value.UserName, "Save");
            if (v != null) { Settings.Update(x => x with { UserName = v }); Nav.Refresh(); }
        });

        var theme = Ui.Chips(new[] { ("System", ThemeMode.System), ("Dark", ThemeMode.Dark), ("Light", ThemeMode.Light) }
            .Select(c => (c.Item1, s.Theme == c.Item2, (Action)(() => { Settings.Update(x => x with { Theme = c.Item2 }); App.Window.ApplyTheme(c.Item2); }))));

        // Default reciter: favourites first, then the featured list.
        var candidates = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>()
            .Concat(Collection.Featured.Reciters(Catalog.Reciters)).DistinctBy(r => r.Id)
            .SelectMany(r => r.Recordings.Where(x => x.IsComplete).Take(2).Select(x => (r, x))).ToList();
        var current = s.DefaultRecordingId is { } id ? Catalog.Recording(id) : null;
        var currentName = current == null ? "Automatic: your favourites first" : $"{Catalog.Reciter(current.ReciterId)?.NameEn} · {current.Label(false)}";
        var reciterMenu = new MenuFlyout();
        var auto = new RadioMenuFlyoutItem { Text = "Automatic: your favourites first", GroupName = "rec", IsChecked = current == null };
        auto.Click += (_, _) => { Settings.Update(x => x with { DefaultRecordingId = null }); Nav.Refresh(); };
        reciterMenu.Items.Add(auto);
        reciterMenu.Items.Add(new MenuFlyoutSeparator());
        foreach (var (r, x) in candidates)
        {
            var i = new RadioMenuFlyoutItem { Text = $"{r.NameEn} · {x.Label(false)}", GroupName = "rec", IsChecked = current?.Id == x.Id };
            i.Click += (_, _) => { Settings.Update(y => y with { DefaultRecordingId = x.Id }); Nav.Refresh(); };
            reciterMenu.Items.Add(i);
        }
        var reciter = Row("Default reciter", currentName, reciterMenu, null);

        var speedMenu = new MenuFlyout();
        foreach (var v in Controls.PlayerFlyouts.Speeds)
        {
            var i = new RadioMenuFlyoutItem { Text = v == 1 ? "Normal" : $"{v:0.0#}×", GroupName = "speed", IsChecked = Math.Abs(s.PlaybackSpeed - v) < 0.01 };
            i.Click += (_, _) => { Player.SetSpeed(v); Nav.Refresh(); };
            speedMenu.Items.Add(i);
        }
        var speed = Row("Playback speed", $"{s.PlaybackSpeed:0.0#}×", speedMenu, null);

        var autoplay = new ToggleSwitch { IsOn = s.AutoplayNext, OnContent = "", OffContent = "", MinWidth = 0 };
        autoplay.Toggled += (_, _) => Settings.Update(x => x with { AutoplayNext = autoplay.IsOn });
        var autoRow = Row("Play next Surah automatically", "Continue through the queue", null, null, autoplay);

        var repeatMenu = new MenuFlyout();
        foreach (var (label, v) in new[] { ("Off", RepeatSetting.Off), ("Repeat all", RepeatSetting.All), ("Repeat this Surah", RepeatSetting.One) })
        {
            var i = new RadioMenuFlyoutItem { Text = label, GroupName = "repeat", IsChecked = s.Repeat == v };
            i.Click += (_, _) => { Player.SetRepeat(v); Nav.Refresh(); };
            repeatMenu.Items.Add(i);
        }
        var repeat = Row("Repeat", s.Repeat switch { RepeatSetting.All => "Repeat all", RepeatSetting.One => "Repeat this Surah", _ => "Off" }, repeatMenu, null);

        var storage = Row("Downloads", $"{Fmt.Bytes(Downloads.UsedBytes())} · {Paths.Audio}", null, () => Nav.To(Route.Library("downloads")));
        var refreshed = Catalog.RefreshedAt == default ? "never" : Catalog.RefreshedAt.ToLocalTime().ToString("d MMM yyyy, HH:mm");
        var catalogue = Row("Reciters", $"{Catalog.Reciters.Count} reciters · updated {refreshed}", null, async () =>
        {
            Messages.Show("Refreshing reciters…");
            await Catalog.RefreshAsync();
            Messages.Show(Catalog.LastError == null ? "Reciters are up to date" : "Couldn't refresh. Check your connection.", Catalog.LastError != null);
            Nav.Refresh();
        }, Ui.Icon(Glyphs.Refresh, 14));

        var version = typeof(App).Assembly.GetName().Version?.ToString(3) ?? "";
        var about = Row($"Rehla {version} for Windows", "A calm place to listen to and read the Quran", null, null);
        var credits = Row("Credits and attribution", "Audio sources, data and typefaces", null, () => Nav.To(Route.Credits), Ui.Icon(Glyphs.Chevron, 12));

        return Narrow(760, title,
            Section("Profile"), name,
            Section("Appearance"), theme,
            Section("Audio"), reciter, speed, autoRow, repeat,
            Section("Storage"), storage, catalogue,
            Section("About"), about, credits);
    }

    private static TextBlock Section(string text)
    {
        var t = Ui.T(text, "TitleLarge");
        t.Margin = new Thickness(0, 30, 0, 8);
        return t;
    }

    /// <summary>A settings row: title and value, with a switch, a menu or an action, like the mobile list items.</summary>
    private static UIElement Row(string title, string sub, MenuFlyout? menu, Action? click, UIElement? trail = null)
    {
        var text = Ui.Col(3, Ui.T(title, "BodyLarge"), Ui.T(sub, "MetaText"));
        text.VerticalAlignment = VerticalAlignment.Center;
        if (trail is FrameworkElement t) t.VerticalAlignment = VerticalAlignment.Center;
        var g = Ui.Columns((Ui.Star, text), (Ui.Auto, trail ?? (menu != null ? Ui.Icon(Glyphs.ChevronDown, 12) : null)));
        g.Padding = new Thickness(14, 12, 14, 12);
        if (menu == null && click == null) { g.Margin = new Thickness(-14, 0, -14, 0); return g; }
        var b = new Button { Style = Ui.S("TileButton"), Content = g, HorizontalAlignment = HorizontalAlignment.Stretch, Margin = new Thickness(-14, 0, -14, 0) };
        Ui.AutomationProperties(b, $"{title}, {sub}");
        if (menu != null) b.Flyout = menu;
        if (click != null) b.Click += (_, _) => click();
        return b;
    }
}

public sealed class CreditsView : View
{
    private static readonly (string, string)[] Items =
    [
        ("Quran audio", "Recitations stream from MP3Quran.net and from Quran.com by the Quran Foundation. Every recording remains the work of its reciter and the property of its publisher. Rehla does not host or redistribute audio."),
        ("Surah information", "Surah names, verse counts and revelation details come from the Quran.com API."),
        ("Quran text and translations", "Uthmani text and translations from the Quran.com API: Saheeh International (Dar Abul-Qasim), Fatah Muhammad Jalandhari, and others you choose. Verse timings for read-along from MP3Quran.net and Quran.com."),
        ("Prayer times", "Calculated on your PC with the Adhan library by Batoul Apps (MIT License). Hijri dates use the Umm al-Qura calendar."),
        ("Typefaces", "Amiri Quran by Khaled Hosny and the Amiri Project, and Noto Nastaliq Urdu by Google, both under the SIL Open Font License 1.1. Interface text uses Segoe UI Variable from Windows."),
        ("Open-source software", "Built with .NET, WinUI 3 and the Windows App SDK (MIT License)."),
    ];

    public override UIElement Build()
    {
        var title = Ui.T("Credits and attribution", "DisplayText");
        title.Margin = new Thickness(0, 4, 0, 8);
        var col = Ui.Col(20, title);
        foreach (var (h, b) in Items) col.Children.Add(Ui.Col(4, Ui.T(h, "TitleLarge"), Ui.Wrap(b, "SecondaryText")));
        return Narrow(760, col);
    }
}
