using System.Text;
using System.Text.RegularExpressions;

namespace Rehla.Core;

public static class Search
{
    /// <summary>Arabic-insensitive normalisation: strips harakat and tatweel, unifies letter forms.</summary>
    public static string Normalize(string s)
    {
        var sb = new StringBuilder(s.Length);
        foreach (var c in s.ToLowerInvariant())
        {
            if ((c >= 'ً' && c <= 'ٟ') || c == 'ٰ' || c == 'ـ') continue;
            sb.Append(c switch
            {
                'أ' or 'إ' or 'آ' or 'ٱ' => "ا", 'ة' => "ه", 'ى' => "ي", 'ؤ' => "و", 'ئ' => "ي",
                '\'' or '`' or '’' or '-' or 'ʿ' or 'ʾ' => "",
                'ā' => "a", 'ī' => "i", 'ū' => "u",
                _ => c.ToString(),
            });
        }
        return Regex.Replace(sb.ToString(), @"\s+", " ").Trim();
    }

    /// <summary>Loose Latin transliteration matching: "al ikhlas" ~ "Al-Ikhlas", "alafasy" ~ "Alafasi".</summary>
    public static string Loose(string s)
    {
        var t = Normalize(s).Replace(" ", "")
            .Replace("ee", "i").Replace("oo", "u").Replace("ou", "u")
            .Replace('y', 'i').Replace('e', 'i').Replace('o', 'u')
            .Replace("aa", "a").Replace("ii", "i").Replace("uu", "u")
            .Replace("dh", "d").Replace("th", "t").Replace("kh", "k").Replace("sh", "s").Replace("gh", "g")
            .Replace("q", "k").Replace("ss", "s");
        return t;
    }

    public static bool Matches(this Surah s, string q)
    {
        if (string.IsNullOrWhiteSpace(q)) return true;
        var n = Normalize(q);
        if (int.TryParse(n, out var num)) return num == s.Id;
        var loose = Loose(q);
        return Normalize(s.NameArabic).Contains(n) || Loose(s.NameSimple).Contains(loose)
            || Loose(s.NameSimple).TrimStartAl().Contains(loose.TrimStartAl())
            || s.NameTranslated.Contains(q.Trim(), StringComparison.OrdinalIgnoreCase);
    }

    public static bool Matches(this Reciter r, string q) =>
        string.IsNullOrWhiteSpace(q) || Normalize(r.NameAr).Contains(Normalize(q)) || Loose(r.NameEn).Contains(Loose(q));

    private static string TrimStartAl(this string s) => s.StartsWith("al") ? s[2..] : s;
}
