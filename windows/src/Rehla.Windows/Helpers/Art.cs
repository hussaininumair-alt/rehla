using Microsoft.UI.Xaml.Media.Imaging;

namespace Rehla.Windows.Helpers;

/// <summary>Original geometric artwork bundled with the app; there are only a few files, so the decoded bitmaps are shared.</summary>
public static class Art
{
    private const string Base = "ms-appx:///Assets/Art/";
    private static readonly Dictionary<string, BitmapImage> Cache = new();

    public static string SurahFile(int id, bool makki, bool wide) => $"surah_{(makki ? "makki" : "madani")}_{id % 5}{(wide ? "_wide" : "")}.jpg";
    public static BitmapImage Surah(Core.Surah s, bool wide = false) => Get(SurahFile(s.Id, s.IsMakki, wide), wide);
    public static BitmapImage Reciter(string id, bool wide = false) => Get($"reciter_{Stable(id) % 5}{(wide ? "_wide" : "")}.jpg", wide);
    public static BitmapImage Collection(string name, bool wide = false) => Get($"collection_{name}{(wide ? "_wide" : "")}.jpg", wide);

    private static BitmapImage Get(string file, bool wide)
    {
        if (Cache.TryGetValue(file, out var b)) return b;
        b = new BitmapImage(new Uri(Base + file)) { DecodePixelWidth = wide ? 1200 : 320 };
        Cache[file] = b;
        return b;
    }

    /// <summary>string.GetHashCode differs per process; artwork must not.</summary>
    public static int Stable(string s)
    {
        unchecked { var h = 17; foreach (var c in s) h = h * 31 + c; return (h & 0x7fffffff); }
    }
}
