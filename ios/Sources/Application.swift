import SwiftUI

@main
struct LeafNoteApp: App {
    @AppStorage("appearance") private var appearance = 0
    @StateObject private var plugins = PluginStore()
    @StateObject private var library = Notebook()

    var body: some Scene {
        WindowGroup {
            Shelf()
                .environmentObject(library)
                .environmentObject(plugins)
                .tint(Color.accentInk)
                .preferredColorScheme(appearance == 0 ? nil : appearance == 1 ? .light : .dark)
        }
    }
}
