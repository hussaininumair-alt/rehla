import Foundation
import AVFoundation
import Observation

/// Phase 0: proves the catalogue can be reached from the phone.
@MainActor @Observable
final class CatalogCheck {
    enum State { case loading, loaded(reciters: Int), failed(String) }

    private(set) var state: State = .loading
    /// Mishary Alafasi's Hafs recording, used for the audio check.
    private(set) var alafasyServer: URL?

    private struct Response: Decodable { let reciters: [Reciter] }
    private struct Reciter: Decodable { let id: Int; let moshaf: [Moshaf] }
    private struct Moshaf: Decodable { let server: String; let rewaya_id: Int? }

    func load() async {
        state = .loading
        do {
            let url = URL(string: "https://www.mp3quran.net/api/v3/reciters?language=eng")!
            let (data, _) = try await URLSession.shared.data(from: url)
            let list = try JSONDecoder().decode(Response.self, from: data).reciters
            if let alafasy = list.first(where: { $0.id == 123 }),
               let moshaf = alafasy.moshaf.first(where: { $0.rewaya_id == 1 }) ?? alafasy.moshaf.first {
                alafasyServer = URL(string: moshaf.server)
            }
            state = .loaded(reciters: list.count)
        } catch {
            state = .failed(error.localizedDescription)
        }
    }
}

/// Phase 0: proves streaming and background audio work.
@MainActor @Observable
final class TestPlayer {
    private var player: AVPlayer?
    private(set) var isPlaying = false
    private(set) var played = false

    func toggle(url: URL) {
        #if os(iOS)
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio)
        try? AVAudioSession.sharedInstance().setActive(true)
        #endif
        if player == nil { player = AVPlayer(url: url) }
        if isPlaying { player?.pause() } else { player?.play(); played = true }
        isPlaying.toggle()
    }
}
