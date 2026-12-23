import SwiftUI
import LeafCore

struct PluginCard: View {
    @EnvironmentObject private var store: PluginStore
    @EnvironmentObject private var library: Notebook
    @Environment(\.accessibilityReduceMotion) private var reduce
    let item: Plugin
    let installed: Bool
    let remove: () -> Void
    @State private var preview = false

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(item.name).font(.headline)
                    Text("\(item.author) · v\(item.version) · \(item.local ? "本地" : "官方目录")")
                        .font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                if installed {
                    Toggle("启用" + item.name, isOn: Binding(get: { store.enabled(item) },
                           set: { enabled in if enabled != store.enabled(item) { store.toggle(item) } }))
                        .labelsHidden()
                }
            }
            Text(item.summary).font(.subheadline)
            DisclosureGroup("预览", isExpanded: $preview.animation(reduce ? nil : .easeInOut(duration: 0.18))) {
                Text(verbatim: Notebook.render(item)).font(.callout.monospaced())
                    .frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 6)
            }
            ViewThatFits(in: .horizontal) {
                HStack { actions }
                VStack(alignment: .leading) { actions }
            }
            .buttonStyle(.bordered)
            .controlSize(.small)
        }.padding(.vertical, 6)
    }

    @ViewBuilder private var actions: some View {
        if !store.installed(item) {
            Button("订阅") { store.subscribe(item) }.buttonStyle(.borderedProminent)
        } else if store.update(item) {
            Button("更新") { store.subscribe(item) }
        } else if !installed { Label("已订阅", systemImage: "checkmark").foregroundStyle(.secondary) }
        if installed {
            if store.enabled(item) {
                Button("用模板新建") {
                    if let chosen = store.active(item.id) { library.apply(chosen) }
                }.buttonStyle(.borderedProminent)
            }
            Button("移除", role: .destructive, action: remove)
        }
    }
}
