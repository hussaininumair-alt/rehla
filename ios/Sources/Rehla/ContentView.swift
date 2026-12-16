import SwiftUI

/// Phase 0 test screen: Rehla's look plus live checks that fonts, data, network and audio work on the device.
struct ContentView: View {
    @Environment(\.colorScheme) private var scheme
    @State private var catalog = CatalogCheck()
    @State private var player = TestPlayer()

    private var p: Palette { Palette(scheme) }
    private let fatiha = Surahs.all.first

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                header
                if let fatiha { featured(fatiha) }
                checks
                surahList
                Text("Rehla for iPhone · test build")
                    .font(.manrope(12))
                    .foregroundStyle(p.text3)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 28)
            }
            .padding(.horizontal, 20)
        }
        .background(p.page.ignoresSafeArea())
        .task { await catalog.load() }
    }

    private var header: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Assalamu Alaikum")
                    .font(.manrope(26, 800))
                    .foregroundStyle(p.text)
                Text("Welcome to Rehla")
                    .font(.manrope(14))
                    .foregroundStyle(p.text2)
            }
            Spacer()
            Text("رحلة")
                .font(.quran(30))
                .foregroundStyle(p.accent)
        }
        .padding(.top, 12)
        .padding(.bottom, 20)
    }

    private func featured(_ s: Surah) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            SurahArt(surah: s, nameSize: 44, cornerRadius: 0)
                .frame(height: 190)
            VStack(alignment: .leading, spacing: 6) {
                Text("SURAH OF THE DAY")
                    .font(.manrope(11.5, 600))
                    .tracking(1.4)
                    .foregroundStyle(p.accent)
                Text(s.nameSimple)
                    .font(.manrope(24, 800))
                    .foregroundStyle(p.text)
                Text("\(s.nameTranslated) · \(s.isMakki ? "Makki" : "Madani") · \(s.versesCount) verses · Mishary Alafasi")
                    .font(.manrope(13))
                    .foregroundStyle(p.text2)
                Button {
                    if let server = catalog.alafasyServer {
                        player.toggle(url: server.appendingPathComponent("001.mp3"))
                    }
                } label: {
                    Label(player.isPlaying ? "Pause" : "Play", systemImage: player.isPlaying ? "pause.fill" : "play.fill")
                        .font(.manrope(15, 700))
                        .padding(.horizontal, 22).padding(.vertical, 11)
                        .foregroundStyle(p.onPill)
                        .background(p.pill, in: Capsule())
                }
                .buttonStyle(.plain)
                .disabled(catalog.alafasyServer == nil)
                .opacity(catalog.alafasyServer == nil ? 0.5 : 1)
                .padding(.top, 8)
            }
            .padding(18)
        }
        .background(p.card)
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private var checks: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("Setup checks")
            check("Rehla fonts", ok: RehlaFonts.isAvailable(RehlaFonts.quran) && RehlaFonts.isAvailable(RehlaFonts.manrope(800)))
            check("Surah list (\(Surahs.all.count) Surahs)", ok: Surahs.all.count == 114)
            switch catalog.state {
            case .loading: row("Reciters online", detail: "Checking…", icon: "clock", color: p.text3)
            case .loaded(let n): check("Reciters online (\(n))", ok: n > 0)
            case .failed(let msg): row("Reciters online", detail: msg, icon: "xmark.circle.fill", color: .red)
            }
            if player.played {
                check("Audio playback", ok: true)
            } else {
                row("Audio playback", detail: "Tap Play above", icon: "circle", color: p.text3)
            }
        }
    }

    private var surahList: some View {
        VStack(alignment: .leading, spacing: 0) {
            sectionTitle("Surahs")
            ForEach(Surahs.all.prefix(12)) { s in
                HStack(spacing: 14) {
                    SurahArt(surah: s, nameSize: 13, cornerRadius: 10)
                        .frame(width: 52, height: 52)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(s.nameSimple).font(.manrope(15, 600)).foregroundStyle(p.text)
                        Text("\(s.nameTranslated) · \(s.isMakki ? "Makki" : "Madani") · \(s.versesCount) verses")
                            .font(.manrope(12.5)).foregroundStyle(p.text2)
                    }
                    Spacer()
                    Text(s.nameArabic).font(.quran(19)).foregroundStyle(p.text2)
                }
                .padding(.vertical, 8)
            }
        }
    }

    private func sectionTitle(_ t: String) -> some View {
        Text(t)
            .font(.manrope(20, 700))
            .foregroundStyle(p.text)
            .padding(.top, 30)
            .padding(.bottom, 12)
    }

    private func check(_ title: String, ok: Bool) -> some View {
        row(title, detail: ok ? "Working" : "Not working",
            icon: ok ? "checkmark.circle.fill" : "xmark.circle.fill",
            color: ok ? p.accent : .red)
    }

    private func row(_ title: String, detail: String, icon: String, color: Color) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon).foregroundStyle(color).font(.system(size: 18))
            Text(title).font(.manrope(15, 600)).foregroundStyle(p.text)
            Spacer()
            Text(detail).font(.manrope(13)).foregroundStyle(p.text2).lineLimit(1)
        }
        .padding(14)
        .background(p.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}
