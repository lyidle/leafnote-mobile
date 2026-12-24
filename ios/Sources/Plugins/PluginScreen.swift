import SwiftUI
import UniformTypeIdentifiers
import LeafCore

struct PluginScreen: View {
    @EnvironmentObject private var store: PluginStore
    @Environment(\.accessibilityReduceMotion) private var reduce
    @State private var installed = false
    @State private var query = ""
    @State private var importing = false
    @State private var pending: Plugin?

    var body: some View {
        let items = store.list(installed, query)
        List {
            Section {
                Picker("插件列表", selection: $installed) {
                    Text("发现").tag(false)
                    Text("已安装").tag(true)
                }.pickerStyle(.segmented)
            } footer: {
                Text(installed ? "订阅后需手动启用。移除插件会保留已应用的内容。" : "\(store.source) · 只在手动刷新时联网")
            }
            if items.isEmpty {
                EmptyState(symbol: "puzzlepiece.extension", title: query.isEmpty ? "还没有安装插件" : "未找到插件",
                           detail: query.isEmpty ? "在「发现」中查看并订阅。" : "试试其他名称或作者。")
            }
            ForEach(items, id: \.id) { item in
                Section {
                    PluginCard(item: item, installed: installed, showInstalled: {
                        query = item.id
                        installed = true
                    }, remove: { pending = item })
                }
            }
        }
        .disabled(store.busy)
        .navigationTitle("插件中心")
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $query, prompt: "搜索名称、作者或描述")
        .animation(reduce ? nil : .easeInOut(duration: 0.18), value: installed)
        .refreshable { await store.load() }
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                if store.busy { ProgressView() }
                else {
                    Menu {
                        Button("刷新社区目录", systemIcon: "arrow.clockwise") { Task { await store.load() } }
                        Button("导入本地目录", systemIcon: "folder") { importing = true }
                        Button("恢复内置目录", systemIcon: "shippingbox") { store.bundled() }
                    } label: { Label("目录", systemImage: "ellipsis.circle") }
                }
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [UTType(filenameExtension: "tsv") ?? .plainText]) { result in
            switch result {
            case .success(let url): Task { await store.load(local: url) }
            case .failure: store.error = "无法打开该文件。"
            }
        }
        .confirmationDialog("移除插件？", isPresented: Binding(get: { pending != nil },
                            set: { if !$0 { pending = nil } }), titleVisibility: .visible, presenting: pending) { item in
            Button("移除「\(item.name)」", role: .destructive) { store.uninstall(item) }
            Button("取消", role: .cancel) {}
        }
        .report($store.error)
    }
}

private extension Button where Label == SwiftUI.Label<Text, Image> {
    init(_ text: String, systemIcon: String, perform: @escaping () -> Void) {
        self.init(action: perform) { SwiftUI.Label(text, systemImage: systemIcon) }
    }
}
