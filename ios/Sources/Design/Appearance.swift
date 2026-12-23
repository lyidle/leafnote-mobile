import SwiftUI
import LeafCore

extension Color {
    static let accentInk = Color(uiColor: UIColor { traits in
        if traits.userInterfaceStyle == .dark {
            return UIColor(red: 0.71, green: 0.75, blue: 1, alpha: 1)
        }
        return UIColor(red: 0.26, green: 0.33, blue: 0.79, alpha: 1)
    })
}

struct SettingsScreen: View {
    @AppStorage("appearance") private var appearance = 0
    @Environment(\.accessibilityReduceMotion) private var reduce
    @EnvironmentObject private var plugins: PluginStore

    var body: some View {
        Form {
            Section("外观") {
                Picker("主题", selection: $appearance.animation(reduce ? nil : .easeInOut(duration: 0.18))) {
                    Text("跟随系统").tag(0)
                    Text("浅色").tag(1)
                    Text("深色").tag(2)
                }.pickerStyle(.segmented)
            }
            Section {
                NavigationLink {
                    PluginScreen()
                } label: {
                    Label("插件中心", systemImage: "puzzlepiece.extension")
                        .badge(plugins.count)
                }
            }
            Section("关于") {
                LabeledContent("墨页", value: Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "")
                NavigationLink("源代码与许可") { LicenseView() }
            }
        }
        .navigationTitle("设置").navigationBarTitleDisplayMode(.inline)
    }
}

struct EmptyState: View {
    let symbol: String
    let title: String
    let detail: String

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: symbol).font(.system(size: 36)).foregroundStyle(Color.accentInk)
            Text(title).font(.headline)
            Text(detail).font(.subheadline).multilineTextAlignment(.center).foregroundStyle(.secondary)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }
}

extension View {
    func report(_ error: Binding<String?>) -> some View {
        alert("墨页", isPresented: Binding(get: { error.wrappedValue != nil },
                                          set: { if !$0 { error.wrappedValue = nil } })) {
            Button("好", role: .cancel) { error.wrappedValue = nil }
        } message: { Text(error.wrappedValue ?? "") }
    }
}
