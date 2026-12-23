import SwiftUI
import LeafCore

@MainActor
final class PluginStore: ObservableObject {
    private let center = PluginCenter()
    private var writable = true
    private let file = LocalFiles.support.appendingPathComponent("subscriptions.tsv")
    @Published private(set) var busy = false
    @Published private(set) var source = "随应用提供"
    @Published var error: String?
    var count: Int { list(true, "").count }

    init() {
        bundled()
        guard FileManager.default.fileExists(atPath: file.path) else { return }
        guard let text = try? LocalFiles.text(at: file, maxBytes: 640 * 1024),
              center.restore(text: text) else {
            writable = false
            error = "已安装插件的记录损坏，已保留原文件。"
            return
        }
    }

    func list(_ installed: Bool, _ query: String) -> [Plugin] { center.browse(installed: installed, query: query) }
    func installed(_ p: Plugin) -> Bool { center.installed(id: p.id) }
    func enabled(_ p: Plugin) -> Bool { center.enabled(id: p.id) }
    func update(_ p: Plugin) -> Bool { center.hasUpdate(id: p.id) }
    func active(_ id: String) -> Plugin? { center.active(id: id) }
    func subscribe(_ p: Plugin) { change { center.subscribe(id: p.id) } }
    func toggle(_ p: Plugin) { change { center.toggle(id: p.id) } }
    func uninstall(_ p: Plugin) { change { center.remove(id: p.id) } }

    private func change(_ action: () -> Bool) {
        guard writable else { error = "订阅记录无法读取，请先恢复原文件。"; return }
        let before = center.snapshot()
        guard action() else { error = "无法执行操作，请检查插件来源、版本或订阅数量。"; return }
        do {
            try LocalFiles.write(Data(center.snapshot().utf8), to: file)
            objectWillChange.send()
        } catch {
            _ = center.restore(text: before)
            self.error = "未能保存，已恢复上一次设置。"
        }
    }

    func bundled() {
        guard let url = Bundle.main.url(forResource: "catalog", withExtension: "tsv"),
              let text = try? LocalFiles.text(at: url, maxBytes: CatalogNetwork.maximum),
              center.refresh(text: text, local: false) else { error = "无法读取内置目录"; return }
        source = "随应用提供"
    }

    func load(local: URL? = nil) async {
        guard !busy else { return }
        busy = true
        defer { busy = false }
        do {
            let text: String
            if let url = local {
                text = try await Task.detached { try LocalFiles.text(at: url, maxBytes: CatalogNetwork.maximum) }.value
            } else {
                text = try await CatalogNetwork.download()
            }
            guard center.refresh(text: text, local: local != nil) else {
                error = "目录格式无效，仍使用原目录。"; return
            }
            source = local == nil ? "社区目录" : "本地目录"
        } catch {
            self.error = "目录读取失败，已安装插件仍可使用。"
        }
    }
}
