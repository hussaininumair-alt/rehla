import Foundation

struct Surah: Decodable, Identifiable, Sendable {
    let id: Int
    let nameArabic: String
    let nameSimple: String
    let nameTranslated: String
    let revelationPlace: String
    let versesCount: Int

    var isMakki: Bool { revelationPlace == "makkah" }
}

enum Surahs {
    /// The 114 Surahs, from the same bundled list as the Android app.
    static let all: [Surah] = {
        guard let url = Bundle.module.url(forResource: "surahs", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let list = try? JSONDecoder().decode([Surah].self, from: data)
        else { return [] }
        return list
    }()
}
