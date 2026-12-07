using Rehla.Core;

namespace Rehla.Core.Tests;

public static class Fx
{
    public static string Read(string name) => File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "Fixtures", name));
    public static AppPaths Paths() => new(Path.Combine(Path.GetTempPath(), "rehla-test-" + Guid.NewGuid().ToString("N")), Path.Combine(AppContext.BaseDirectory, "Data"));

    private static IReadOnlyList<Reciter>? _catalog;
    public static IReadOnlyList<Reciter> Mp3Catalog => _catalog ??= new Mp3QuranProvider(new HttpClient())
        .Map(Read("mp3quran_reciters_eng.json"), Read("mp3quran_reciters_ar.json"), Read("mp3quran_moshaf_eng.json"));
}
