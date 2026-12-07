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
        var title = Ui.T("Settings", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 4);

        var name = new TextBox { Header = "Your name (optional)", PlaceholderText = "Used only for the greeting on Home", Text = s.UserName, Width = 360, HorizontalAlignment = HorizontalAlignment.Left };
        name.LostFocus += (_, _) => { if (name.Text.Trim() != Settings.Value.UserName) Settings.Update(x => x with { UserName = name.Text.Trim() }); };

        var theme = new RadioButtons { Header = "Theme", ItemsSource = new[] { "Use Windows setting", "Dark", "Light" }, SelectedIndex = (int)s.Theme };
        theme.SelectionChanged += (_, _) =>
        {
            var mode = (ThemeMode)theme.SelectedIndex;
            Settings.Update(x => x with { Theme = mode });
            App.Window.ApplyTheme(mode);
        };

        // Default reciter: favourites first, then the featured list.
        var candidates = Library.FavouriteReciters.Select(Catalog.Reciter).OfType<Reciter>()
            .Concat(Collection.Featured.Reciters(Catalog.Reciters)).DistinctBy(r => r.Id)
            .SelectMany(r => r.Recordings.Where(x => x.IsComplete).Take(2).Select(x => (r, x))).ToList();
        var current = s.DefaultRecordingId is { } id ? Catalog.Recording(id) : null;
        if (current != null && candidates.All(c => c.x.Id != current.Id) && Catalog.Reciter(current.ReciterId) is { } cr) candidates.Insert(0, (cr, current));
        var labels = new List<string> { "Automatic (your favourites first)" };
        labels.AddRange(candidates.Select(c => $"{c.r.NameEn} · {c.x.Label(false)}"));
        var reciter = new ComboBox { Header = "Default reciter", ItemsSource = labels, MinWidth = 360, SelectedIndex = current == null ? 0 : candidates.FindIndex(c => c.x.Id == current.Id) + 1 };
        reciter.SelectionChanged += (_, _) =>
        {
            var i = reciter.SelectedIndex;
            Settings.Update(x => x with { DefaultRecordingId = i <= 0 ? null : candidates[i - 1].x.Id });
        };
        var reciterHint = Ui.Wrap("Add more choices by adding reciters to your favourites.", "MetaText");

        var speeds = new[] { 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0 };
        var speed = new ComboBox { Header = "Playback speed", ItemsSource = speeds.Select(x => x == 1 ? "Normal" : $"{x:0.##}×").ToList(), SelectedIndex = Math.Max(0, Array.FindIndex(speeds, x => Math.Abs(x - s.PlaybackSpeed) < 0.01)), MinWidth = 200 };
        speed.SelectionChanged += (_, _) => Player.SetSpeed(speeds[speed.SelectedIndex]);

        var autoplay = new ToggleSwitch { Header = "Play the next Surah automatically", IsOn = s.AutoplayNext };
        autoplay.Toggled += (_, _) => Settings.Update(x => x with { AutoplayNext = autoplay.IsOn });

        var storage = Ui.T($"Downloads use {Fmt.Bytes(Downloads.UsedBytes())} in {Paths.Audio}", "SecondaryText");
        var refreshed = Catalog.RefreshedAt == default ? "never" : Catalog.RefreshedAt.ToLocalTime().ToString("d MMM yyyy, HH:mm");
        var catalogue = Ui.Row(12, Ui.T($"{Catalog.Reciters.Count} reciters · updated {refreshed}", "SecondaryText"),
            Ui.Button("Refresh now", Glyphs.Refresh, async () =>
            {
                Messages.Show("Refreshing reciters…");
                await Catalog.RefreshAsync();
                Messages.Show(Catalog.LastError == null ? "Reciters are up to date" : "Couldn't refresh. Check your connection.", Catalog.LastError != null);
                Nav.Refresh();
            }));
        catalogue.Children[0].SetValue(FrameworkElement.VerticalAlignmentProperty, VerticalAlignment.Center);

        var version = typeof(App).Assembly.GetName().Version?.ToString(3) ?? "";
        var about = Ui.Col(8,
            Ui.T($"Rehla {version} for Windows", "BodyStrongTextBlockStyle"),
            Ui.Wrap("A calm place to listen to and read the Quran. Rehla streams recitations from their publishers and does not host audio.", "SecondaryText"),
            Ui.Button("Credits and attribution", Glyphs.Info, () => Nav.To(Route.Credits)));

        Border Section(string heading, params UIElement?[] items)
        {
            var c = Ui.Col(16, items);
            var card = Ui.Card(Ui.Col(12, Ui.T(heading, "SubtitleTextBlockStyle"), c));
            card.Margin = new Thickness(0, 16, 0, 0);
            card.MaxWidth = 760; card.HorizontalAlignment = HorizontalAlignment.Left;
            return card;
        }

        return Page(title,
            Section("Profile", name),
            Section("Appearance", theme),
            Section("Listening", reciter, reciterHint, speed, autoplay),
            Section("Storage", storage, catalogue),
            Section("About", about));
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
        var title = Ui.T("Credits and attribution", "TitleTextBlockStyle");
        title.Margin = new Thickness(0, 16, 0, 8);
        var col = Ui.Col(20, title);
        foreach (var (h, b) in Items) col.Children.Add(Ui.Col(4, Ui.T(h, "SubtitleTextBlockStyle"), Ui.Wrap(b, "SecondaryText")));
        col.MaxWidth = 760; col.HorizontalAlignment = HorizontalAlignment.Left;
        return Page(col);
    }
}
