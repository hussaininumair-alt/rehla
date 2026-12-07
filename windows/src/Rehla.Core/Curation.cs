namespace Rehla.Core;

public enum Collection { Featured, Classical, Haramain, Mujawwad, Muallim, Complete, OtherRiwayat, ShortSurahs }

/// <summary>Editorial curation. Every collection is a real filter over the live catalogue, matched by Arabic name.</summary>
public static class Curation
{
    public static readonly string[] Contemporary =
    [
        "مشاري العفاسي", "عبدالرحمن السديس", "سعود الشريم", "ماهر المعيقلي", "ياسر الدوسري", "بندر بليلة", "عبدالله عواد الجهني",
        "صلاح بو خاطر", "ناصر القطامي", "إدريس أبكر", "سعد الغامدي", "خالد الجليل", "علي جابر", "أحمد بن علي العجمي", "عبدالولي الأركاني", "بدر التركي",
    ];
    public static readonly string[] Classical =
    [
        "عبدالباسط عبدالصمد", "محمود خليل الحصري", "محمد صديق المنشاوي", "مصطفى إسماعيل", "محمود علي البنا", "محمد الطبلاوي",
        "محمد أيوب", "هاني الرفاعي", "شيخ أبو بكر الشاطري", "إبراهيم الأخضر", "محمود الخالدي", "عبدالرشيد صوفي",
    ];
    public static readonly string[] HaramainImams =
    [
        "عبدالرحمن السديس", "سعود الشريم", "ماهر المعيقلي", "ياسر الدوسري", "عبدالله عواد الجهني", "بندر بليلة",
        "خالد الغامدي", "علي جابر", "محمد أيوب", "صلاح البدير", "علي الحذيفي", "إبراهيم الأخضر",
    ];
    public static readonly string[] Featured = [.. Contemporary, .. Classical];
    public static readonly int[] ShortSurahs = Enumerable.Range(78, 37).ToArray();
    /// <summary>Surahs many people return to; editorial, not a popularity ranking.</summary>
    public static readonly int[] WellLoved = [18, 36, 55, 67, 56, 1, 19, 12, 2, 112];
    public const string Hafs = "mp3quran-rw-1";

    public static IReadOnlyList<Reciter> Match(IEnumerable<Reciter> catalog, IEnumerable<string> arabicNames)
    {
        var index = catalog.GroupBy(r => Search.Normalize(r.NameAr)).ToDictionary(g => g.Key, g => g.First());
        return arabicNames.Select(n => index.GetValueOrDefault(Search.Normalize(n))).OfType<Reciter>().DistinctBy(r => r.Id).ToList();
    }

    public static IReadOnlyList<Reciter> Reciters(this Collection c, IReadOnlyList<Reciter> catalog) => c switch
    {
        Collection.Featured => Match(catalog, Featured),
        Collection.Classical => Match(catalog, Classical),
        Collection.Haramain => Match(catalog, HaramainImams),
        Collection.Mujawwad => catalog.Where(r => r.Styles.Contains(RecitationStyle.Mujawwad)).ToList(),
        Collection.Muallim => catalog.Where(r => r.Styles.Contains(RecitationStyle.Muallim)).ToList(),
        Collection.Complete => catalog.Where(r => r.Recordings.Any(x => x.IsComplete)).ToList(),
        Collection.OtherRiwayat => catalog.Where(r => r.Recordings.Any(x => x.RiwayahKey != Hafs)).ToList(),
        _ => [],
    };
}
