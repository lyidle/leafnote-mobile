import SwiftUI
import LeafCore

@MainActor
final class Notebook: ObservableObject {
    enum Screen: Hashable { case document(Int64), settings, plugins }
    let db = NoteTable()
    @Published var path: [Screen] = []
    @Published var error: String?
    @Published private(set) var rows = [NoteRow]()
    @Published private(set) var loading = true
    @Published private(set) var refreshing = false
    @Published private(set) var changing = false
    @Published var notice: String?
    @Published private(set) var selecting = false
    @Published private(set) var selected = Set<Int64>()
    @Published private(set) var opening = false
    @Published var query = "" { didSet { refresh(debounce: true) } }
    @Published private(set) var summary = GroupSummary()
    @Published private(set) var scope = ShelfScope.all
    @Published var order = NoteOrder(rawValue: UserDefaults.standard.string(forKey: "order") ?? "") ?? .latest {
        didSet { UserDefaults.standard.set(order.rawValue, forKey: "order"); refresh() }
    }
    private var filter: Task<Void, Never>?
    private(set) var drafts: [Int64: Draft] = [:]

    init() { refresh() }

    func select(_ next: ShelfScope) {
        scope = next
        query = ""
        rows = []
        loading = true
        refresh()
    }

    func refresh(debounce: Bool = false) {
        endSelection()
        refreshing = true
        filter?.cancel()
        filter = Task {
            if debounce { try? await Task.sleep(nanoseconds: 150_000_000) }
            guard !Task.isCancelled else { return }
            do {
                let counts = try await db.summary()
                guard !Task.isCancelled else { return }
                summary = counts
                let key = query.trimmingCharacters(in: .whitespacesAndNewlines)
                let result = try await db.list(scope: scope, query: key, order: order)
                guard !Task.isCancelled else { return }
                rows = result
            } catch {
                guard !Task.isCancelled else { return }
                rows = []
                self.error = "读取笔记失败。"
            }
            loading = false
            refreshing = false
        }
    }

    func open(_ id: Int64? = nil, initial: String = "") {
        guard !opening, !changing, !selecting else { return }
        opening = true
        let groupID = scope.groupID
        Task {
            defer { opening = false }
            do {
                let key: Int64
                if let id {
                    key = id
                    if drafts[id] == nil {
                        drafts[id] = Draft(id: id, raw: try await db.read(id))
                    }
                } else {
                    let raw = initial
                    guard NoteFiles.shared.valid(raw: raw) else { throw CocoaError(.fileReadCorruptFile) }
                    key = try await db.insert(title: NoteFiles.shared.title(body: raw), body: raw, groupID: groupID)
                    drafts[key] = Draft(id: key, raw: raw)
                    query = ""
                }
                path = [.document(key)]
            } catch {
                self.error = "无法打开笔记。"
            }
        }
    }

    func importFiles(_ urls: [URL]) {
        guard !urls.isEmpty, !opening, !changing, !selecting else { return }
        opening = true
        let groupID = scope.groupID
        Task {
            defer { opening = false }
            var added = 0
            var skipped = 0
            var seen = Set<URL>()
            for url in urls where seen.insert(url).inserted {
                let read = Task.detached { try LocalFiles.text(at: url, maxBytes: 2 * 1024 * 1024) }
                guard let raw = try? await read.value, NoteFiles.shared.valid(raw: raw) else {
                    skipped += 1
                    continue
                }
                do {
                    let id = try await db.insert(title: NoteFiles.shared.title(body: raw), body: raw, groupID: groupID)
                    added += 1
                    if urls.count == 1 {
                        drafts[id] = Draft(id: id, raw: raw)
                        query = ""
                        path = [.document(id)]
                        return
                    }
                } catch {
                    self.error = "已导入 \(added) 篇。写入失败，已停止导入，请检查存储空间。"
                    if added > 0 { query = "" }
                    return
                }
            }
            if urls.count == 1 && added == 0 {
                error = "请使用不超过 2 MiB 的 UTF-8 文本。"
                return
            }
            if added > 0 { query = "" }
            notice = "已导入 \(added) 篇笔记" + (skipped > 0 ? "，跳过 \(skipped) 个不可用文件" : "")
        }
    }

    func finish(_ draft: Draft) {
        Task {
            await draft.flush(to: db)
            if path.contains(.document(draft.id)) { return }
            if draft.clean {
                drafts[draft.id] = nil
            } else {
                error = "刚才的编辑没有写入。请重新打开该笔记保存或导出，关闭应用会丢失修改。"
            }
            refresh()
        }
    }

    var canOrganize: Bool { !opening && !refreshing && !changing && !rows.isEmpty }

    func beginSelection(_ id: Int64? = nil) {
        guard canOrganize else { return }
        selected = id.map { Set([$0]) } ?? []
        selecting = true
    }

    func endSelection() {
        guard selecting else { return }
        selected.removeAll()
        selecting = false
    }

    func toggle(_ id: Int64) {
        guard selecting, canOrganize else { return }
        if !selected.insert(id).inserted { selected.remove(id) }
    }

    func toggleAll() {
        guard selecting, canOrganize else { return }
        selected = selected.count == rows.count ? [] : Set(rows.map(\.id))
    }

    func change(_ ids: Set<Int64>, _ action: NoteTable.Change) {
        guard canOrganize, !ids.isEmpty, ids.isSubset(of: rows.map(\.id)) else { return }
        guard ids.allSatisfy({ drafts[$0] == nil }) else {
            error = "所选笔记中有未保存的内容，请先保存。"
            return
        }
        changing = true
        Task {
            defer { changing = false }
            do {
                try await db.change(Array(ids), action)
                if case .duplicate = action { notice = "已创建副本" }
                refresh()
            } catch { self.error = "操作未完成，所选笔记均未更改。" }
        }
    }

    static func render(_ item: Plugin) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd HH:mm"
        let date = formatter.string(from: Date())
        return ActionsKt.renderTemplate(content: item.content, date: String(date.prefix(10)), time: String(date.suffix(5)))
    }

    func apply(_ item: Plugin) { open(initial: Self.render(item)) }
}
