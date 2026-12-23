import SwiftUI
import LeafCore
import UniformTypeIdentifiers

@MainActor
final class Draft: ObservableObject {
    let id: Int64
    @Published var text: String
    @Published private(set) var status = "已保存"
    private var original: String
    private var saving: Task<Void, Never>?
    private var delay: Task<Void, Never>?

    init(id: Int64, raw: String) {
        self.id = id
        original = raw
        text = NoteFiles.shared.editable(raw: raw)
    }

    var body: String { NoteFiles.shared.merge(raw: original, edited: text) }
    var clean: Bool { body == original }

    func schedule(to db: NoteTable) {
        status = "编辑中"
        delay?.cancel()
        delay = Task {
            do { try await Task.sleep(nanoseconds: 450_000_000) } catch { return }
            await save(to: db)
        }
    }

    func flush(to db: NoteTable) async {
        delay?.cancel()
        await save(to: db)
    }

    private func save(to db: NoteTable) async {
        // Wait for a previous write even when an edit reverts to its original text.
        while let pending = saving { await pending.value }
        let raw = body
        guard raw != original else { status = "已保存"; return }
        guard NoteFiles.shared.valid(raw: raw) else { status = "超过 2 MiB，请精简或导出"; return }
        status = "保存中"
        let job = Task { @MainActor in
            defer { self.saving = nil }
            do {
                try await db.save(id: self.id, title: NoteFiles.shared.title(body: raw), body: raw)
                self.original = raw
                self.status = self.clean ? "已保存" : "编辑中"
            } catch { self.status = "保存失败，请导出备份" }
        }
        saving = job
        await job.value
    }
}

struct MarkdownFile: FileDocument {
    static let markdown = UTType(filenameExtension: "md", conformingTo: .plainText) ?? .plainText
    static var readableContentTypes: [UTType] { [markdown, .plainText] }
    let data: Data
    init(_ text: String) { data = Data(text.utf8) }
    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents else { throw CocoaError(.fileReadCorruptFile) }
        self.data = data
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}
