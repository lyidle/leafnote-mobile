import SwiftUI
import LeafCore

struct PluginCard: View {
    @EnvironmentObject private var store: PluginStore
    @EnvironmentObject private var library: Notebook
    @Environment(\.accessibilityReduceMotion) private var reduce
    let item: Plugin
    let installed: Bool
    let showInstalled: () -> Void
    let remove: () -> Void
    @State private var preview = false

    var body: some View {
        let status = store.status(item)
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(item.name).appFont(.headline)
                    Text("\(item.author) · v\(item.version) · \(item.local ? "本地" : "官方目录")")
                        .appFont(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                if installed {
                    Toggle("启用" + item.name, isOn: Binding(get: { store.enabled(item) },
                           set: { enabled in if enabled != store.enabled(item) { store.toggle(item) } }))
                        .labelsHidden()
                }
            }
            Text(item.summary).appFont(.subheadline)
            DisclosureGroup("预览", isExpanded: $preview.animation(reduce ? nil : .easeInOut(duration: 0.18))) {
                Text(verbatim: Notebook.render(item)).appFont(.callout, monospaced: true)
                    .frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 6)
            }
            if status.conflict {
                Text("来源或作者不同，请先到「已安装」移除旧版。")
                    .appFont(.footnote).foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                Button("查看旧版", action: showInstalled).buttonStyle(.bordered).controlSize(.small)
            } else {
                ViewThatFits(in: .horizontal) {
                    HStack { actions(status) }
                    VStack(alignment: .leading) { actions(status) }
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
            }
        }.padding(.vertical, 6)
    }

    @ViewBuilder private func actions(_ status: PluginStatus) -> some View {
        if !status.installed {
            Button("订阅") { store.subscribe(item) }.buttonStyle(.borderedProminent)
        } else if status.update {
            Button("更新") { store.subscribe(item) }
        } else if !installed { Label("已订阅", systemImage: "checkmark").foregroundStyle(.secondary) }
        if installed {
            if status.enabled {
                Button("用模板新建") {
                    if let chosen = store.active(item.id) { library.apply(chosen) }
                }.buttonStyle(.borderedProminent)
            }
            Button("移除", role: .destructive, action: remove)
        }
    }
}
