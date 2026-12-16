import SwiftUI

@main
struct RehlaApp: App {
    init() { RehlaFonts.register() }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
