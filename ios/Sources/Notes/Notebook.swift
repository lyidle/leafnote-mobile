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
    @Published var copyNotice: UUID?
    @Published private(set) var selecting = false
    @Published private(set) var selected = Set<Int64>()
    @Published private(set) var opening = false
    @Published var query = "" { didSet { refresh(debounce: true) } }
    @Published private(set) var summary = GroupSummary()
    @Published private(set) var scope = ShelfScope.all
    @Published var byTitle = UserDefaults.standard.bool(forKey: "byTitle") {
        didSet { UserDefaults.standard.set(byTitle, forKey: "byTitle"); refresh() }
    }
    var trash: Bool { scope == .trash }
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
                let result = try await db.list(scope: scope, query: key, byTitle: byTitle)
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

    func open(_ id: Int64? = nil, initial: String = "", file: URL? = nil) {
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
                    var raw = initial
                    if let file {
                        raw = try await Task.detached { try LocalFiles.text(at: file, maxBytes: 2 * 1024 * 1024) }.value
                    }
                    guard NoteFiles.shared.valid(raw: raw) else { throw CocoaError(.fileReadCorruptFile) }
                    key = try await db.insert(title: NoteFiles.shared.title(body: raw), body: raw, groupID: groupID)
                    drafts[key] = Draft(id: key, raw: raw)
                    if trash { select(.all) }
                    query = ""
                }
                path = [.document(key)]
            } catch {
                self.error = file == nil ? "无法打开笔记。" : "请使用不超过 2 MiB 的 UTF-8 文本。"
            }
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
                if case .duplicate = action { copyNotice = UUID() }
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
