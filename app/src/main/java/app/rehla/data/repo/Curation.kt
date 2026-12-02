package app.rehla.data.repo

import app.rehla.data.model.RecitationStyle
import app.rehla.data.model.Reciter

/**
 * Editorial curation. Every collection is a real filter over the live catalogue:
 * reciters are matched by their Arabic name as published by the provider, so a
 * reciter appears only when the provider actually has their recordings.
 */
object Curation {

    /** The brief's priority list. Mahmoud Al-Khalidi is not in any connected provider today, so he is simply not shown. */
    val contemporary = listOf(
        "مشاري العفاسي", "عبدالرحمن السديس", "سعود الشريم", "ماهر المعيقلي", "ياسر الدوسري",
        "بندر بليلة", "عبدالله عواد الجهني", "صلاح بو خاطر", "ناصر القطامي", "إدريس أبكر",
        "سعد الغامدي", "خالد الجليل", "علي جابر", "أحمد بن علي العجمي", "عبدالولي الأركاني", "بدر التركي",
    )

    val classical = listOf(
        "عبدالباسط عبدالصمد", "محمود خليل الحصري", "محمد صديق المنشاوي", "مصطفى إسماعيل",
        "محمود علي البنا", "محمد الطبلاوي", "محمد أيوب", "هاني الرفاعي", "شيخ أبو بكر الشاطري",
        "إبراهيم الأخضر", "محمود الخالدي", "عبدالرشيد صوفي",
    )

    /** Reciters who have served as imams of Al-Masjid al-Haram or Al-Masjid an-Nabawi. */
    val haramainImams = listOf(
        "عبدالرحمن السديس", "سعود الشريم", "ماهر المعيقلي", "ياسر الدوسري", "عبدالله عواد الجهني",
        "بندر بليلة", "خالد الغامدي", "علي جابر", "محمد أيوب", "صلاح البدير", "علي الحذيفي",
        "إبراهيم الأخضر",
    )

    val featured = contemporary + classical

    /** Juz' Amma (An-Naba' to An-Nas). */
    val shortSurahs = (78..114).toList()

    fun match(catalog: List<Reciter>, arabicNames: List<String>): List<Reciter> {
        val index = catalog.groupBy { it.nameAr.normalizedForSearch() }
        return arabicNames.mapNotNull { index[it.normalizedForSearch()]?.firstOrNull() }.distinctBy { it.id }
    }
}

enum class Collection { Featured, Classical, Haramain, Mujawwad, Muallim, Complete, OtherRiwayat, ShortSurahs }

fun Collection.reciters(catalog: List<Reciter>): List<Reciter> = when (this) {
    Collection.Featured -> Curation.match(catalog, Curation.featured)
    Collection.Classical -> Curation.match(catalog, Curation.classical)
    Collection.Haramain -> Curation.match(catalog, Curation.haramainImams)
    Collection.Mujawwad -> catalog.filter { RecitationStyle.Mujawwad in it.styles }
    Collection.Muallim -> catalog.filter { RecitationStyle.Muallim in it.styles }
    Collection.Complete -> catalog.filter { r -> r.recordings.any { it.isComplete } }
    Collection.OtherRiwayat -> catalog.filter { r -> r.recordings.any { it.riwayahKey != HAFS } }
    Collection.ShortSurahs -> emptyList()
}

const val HAFS = "mp3quran-rw-1"
