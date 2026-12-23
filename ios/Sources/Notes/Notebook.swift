import SwiftUI
import LeafCore

@MainActor
final class Notebook: ObservableObject {
    enum Screen: Hashable { case document(Int64) }
    let db = NoteTable()
    @Published var path: [Screen] = []
    @Published var error: String?
    @Published private(set) var rows = [NoteRow]()
    @Published private(set) var loading = true
    @Published private(set) var opening = false
    @Published var query = "" { didSet { refresh(debounce: true) } }
    @Published var trash = false { didSet { rows = []; loading = true; refresh() } }
    private var filter: Task<Void, Never>?
    private(set) var drafts: [Int64: Draft] = [:]

    init() { refresh() }

    func refresh(debounce: Bool = false) {
        filter?.cancel()
        filter = Task {
            if debounce { try? await Task.sleep(nanoseconds: 150_000_000) }
            guard !Task.isCancelled else { return }
            do {
                let result = try await db.list(trash: trash, query: query.trimmingCharacters(in: .whitespacesAndNewlines))
                guard !Task.isCancelled else { return }
                rows = result
            } catch {
                guard !Task.isCancelled else { return }
                self.error = "读取笔记失败。"
            }
            loading = false
        }
    }

    func open(_ id: Int64? = nil, initial: String = "", file: URL? = nil) {
        guard !opening else { return }
        opening = true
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
                    key = try await db.insert(title: NoteFiles.shared.title(body: raw), body: raw)
                    drafts[key] = Draft(id: key, raw: raw)
                    if trash { trash = false }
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

    func change(_ row: NoteRow, _ action: NoteTable.Change) {
        guard drafts[row.id] == nil else { error = "请先保存笔记。"; return }
        Task {
            do { try await db.change(row.id, action); refresh() }
            catch { self.error = "无法完成操作。" }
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
