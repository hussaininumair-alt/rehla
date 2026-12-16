import SwiftUI
import CoreText

extension Color {
    init(hex: UInt32, opacity: Double = 1) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xFF) / 255,
                  green: Double((hex >> 8) & 0xFF) / 255,
                  blue: Double(hex & 0xFF) / 255,
                  opacity: opacity)
    }
}

/// Rehla's brand colours, the same values as the Android and Windows apps.
enum Brand {
    static let plum = Color(hex: 0x4A1D3F)
    static let blush = Color(hex: 0xFCE7EE)
    static let pink = Color(hex: 0xF48FB1)
    static let ink = Color(hex: 0x2A0F24)
}

/// Semantic colours for the current light or dark appearance.
struct Palette {
    let page, card, elevated, hairline, text, text2, text3, accent, highlight: Color
    let pill, onPill: Color

    init(_ scheme: ColorScheme) {
        if scheme == .dark {
            page = Color(hex: 0x170A14); card = Color(hex: 0x221020); elevated = Color(hex: 0x2A1327)
            hairline = Color(hex: 0x3A2235); text = Color(hex: 0xFCE7EE); text2 = Color(hex: 0xCDB3C2)
            text3 = Color(hex: 0x9C8293); accent = Brand.pink; highlight = Brand.plum
            pill = Brand.blush; onPill = Brand.ink
        } else {
            page = .white; card = Color(hex: 0xFBF3F6); elevated = Color(hex: 0xF5E4EC)
            hairline = Color(hex: 0xEEDDE5); text = Brand.ink; text2 = Color(hex: 0x6F4F65)
            text3 = Color(hex: 0x826576); accent = Color(hex: 0xB23C6E); highlight = Color(hex: 0xF5E4EC)
            pill = Brand.plum; onPill = .white
        }
    }
}

/// Fonts bundled with the app (SIL Open Font Licence; see Licenses/).
enum RehlaFonts {
    static let quran = "AmiriQuran-Regular"
    static func manrope(_ weight: Int) -> String {
        switch weight {
        case ..<450: "ManropeExtraLight-Regular"
        case ..<550: "ManropeExtraLight-Medium"
        case ..<650: "ManropeExtraLight-SemiBold"
        case ..<750: "ManropeExtraLight-Bold"
        default: "ManropeExtraLight-ExtraBold"
        }
    }

    static func register() {
        guard let dir = Bundle.module.url(forResource: "Fonts", withExtension: nil),
              let files = try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)
        else { return }
        for file in files where file.pathExtension == "ttf" {
            CTFontManagerRegisterFontsForURL(file as CFURL, .process, nil)
        }
    }

    /// True when the font resolves to itself rather than a system fallback.
    static func isAvailable(_ postScriptName: String) -> Bool {
        let font = CTFontCreateWithName(postScriptName as CFString, 12, nil)
        return (CTFontCopyPostScriptName(font) as String) == postScriptName
    }
}

extension Font {
    static func manrope(_ size: CGFloat, _ weight: Int = 500) -> Font { .custom(RehlaFonts.manrope(weight), size: size) }
    static func quran(_ size: CGFloat) -> Font { .custom(RehlaFonts.quran, size: size) }
}
