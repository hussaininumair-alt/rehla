import SwiftUI

/// Surah artwork, matching the Android app: Makki Surahs on a field of eight-point stars,
/// Madani Surahs under an arcade of pointed arches; tone and scale vary by Surah number.
struct SurahArt: View {
    let surah: Surah
    var nameSize: CGFloat = 22
    var cornerRadius: CGFloat = 14

    private struct Tone { let deep, mid, line: Color }
    private static let tones: [Tone] = [
        Tone(deep: Color(hex: 0x2A0F24), mid: Color(hex: 0x4A1D3F), line: Color(hex: 0xF48FB1)),
        Tone(deep: Color(hex: 0x1F0B1A), mid: Color(hex: 0x5C2A4C), line: Color(hex: 0xE7A6C2)),
        Tone(deep: Color(hex: 0x331529), mid: Color(hex: 0x6A2F55), line: Color(hex: 0xF7B9CF)),
        Tone(deep: Color(hex: 0x241021), mid: Color(hex: 0x3E1A36), line: Color(hex: 0xD98AAE)),
        Tone(deep: Color(hex: 0x2E1426), mid: Color(hex: 0x7A3A63), line: Color(hex: 0xFBC8DA)),
    ]

    var body: some View {
        let tone = Self.tones[surah.id % Self.tones.count]
        let id = surah.id
        let makki = surah.isMakki
        ZStack {
            LinearGradient(colors: [tone.mid, tone.deep], startPoint: .topLeading, endPoint: .bottomTrailing)
            Canvas { ctx, size in
                if makki {
                    Self.starField(ctx: ctx, size: size, id: id, color: tone.line.opacity(0.22))
                } else {
                    let n = 2 + id % 3
                    Self.arcade(ctx: ctx, size: size, count: n, height: size.height * 0.78, color: tone.line.opacity(0.24))
                    Self.arcade(ctx: ctx, size: size, count: n + 2, height: size.height * 0.46, color: tone.line.opacity(0.14))
                }
            }
            RadialGradient(colors: [.clear, .black.opacity(0.28)], center: UnitPoint(x: 0.5, y: 0.45), startRadius: 0, endRadius: 260)
            Text(surah.nameArabic)
                .font(.quran(nameSize))
                .foregroundStyle(Brand.blush)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .padding(.horizontal, 8)
        }
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }

    private static func starField(ctx: GraphicsContext, size: CGSize, id: Int, color: Color) {
        let cell = min(size.width, size.height) * (0.42 + CGFloat(id % 5) * 0.05)
        let ox = CGFloat(id * 13 % 29) / 29 * cell, oy = CGFloat(id * 7 % 17) / 17 * cell
        var y = -cell + oy, row = 0
        while y < size.height + cell {
            var x = -cell + ox + (row % 2 == 0 ? 0 : cell / 2)
            while x < size.width + cell {
                khatam(ctx: ctx, center: CGPoint(x: x, y: y), r: cell * 0.30, color: color)
                diamond(ctx: ctx, center: CGPoint(x: x + cell / 2, y: y), half: cell * 0.07, color: color)
                x += cell
            }
            y += cell * 0.5; row += 1
        }
    }

    /// Eight-point star: two overlapping squares.
    private static func khatam(ctx: GraphicsContext, center c: CGPoint, r: CGFloat, color: Color) {
        let s = r * 1.414
        let rect = CGRect(x: c.x - s / 2, y: c.y - s / 2, width: s, height: s)
        ctx.stroke(Path(rect), with: .color(color), lineWidth: 0.8)
        let rotated = Path(rect).applying(CGAffineTransform(translationX: -c.x, y: -c.y)
            .concatenating(CGAffineTransform(rotationAngle: .pi / 4))
            .concatenating(CGAffineTransform(translationX: c.x, y: c.y)))
        ctx.stroke(rotated, with: .color(color), lineWidth: 0.8)
    }

    private static func diamond(ctx: GraphicsContext, center c: CGPoint, half h: CGFloat, color: Color) {
        var p = Path()
        p.move(to: CGPoint(x: c.x, y: c.y - h * 1.414)); p.addLine(to: CGPoint(x: c.x + h * 1.414, y: c.y))
        p.addLine(to: CGPoint(x: c.x, y: c.y + h * 1.414)); p.addLine(to: CGPoint(x: c.x - h * 1.414, y: c.y)); p.closeSubpath()
        ctx.stroke(p, with: .color(color), lineWidth: 0.8)
    }

    /// A row of pointed arches, like a mosque's arcade.
    private static func arcade(ctx: GraphicsContext, size: CGSize, count: Int, height: CGFloat, color: Color) {
        let base = size.height * 1.02, w = size.width / CGFloat(count)
        for i in 0..<count {
            let l = CGFloat(i) * w + w * 0.12, r = CGFloat(i + 1) * w - w * 0.12, mid = (l + r) / 2
            let spring = base - height * 0.55, apex = base - height
            var p = Path()
            p.move(to: CGPoint(x: l, y: base)); p.addLine(to: CGPoint(x: l, y: spring))
            p.addCurve(to: CGPoint(x: mid, y: apex),
                       control1: CGPoint(x: l, y: spring - (spring - apex) * 0.55),
                       control2: CGPoint(x: mid - (r - l) * 0.12, y: apex + (spring - apex) * 0.15))
            p.addCurve(to: CGPoint(x: r, y: spring),
                       control1: CGPoint(x: mid + (r - l) * 0.12, y: apex + (spring - apex) * 0.15),
                       control2: CGPoint(x: r, y: spring - (spring - apex) * 0.55))
            p.addLine(to: CGPoint(x: r, y: base))
            ctx.stroke(p, with: .color(color), lineWidth: 0.8)
        }
    }
}
