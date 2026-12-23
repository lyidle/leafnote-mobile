import Foundation

@main
struct StorageCheck {
    static func main() async throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let text = "\u{FEFF}# 周末\r\n- [ ] 下午三点 ☕️\r\n"
        let url = folder.appendingPathComponent("导入.md")
        try LocalFiles.write(Data(text.utf8), to: url)
        let read = try LocalFiles.text(at: url, maxBytes: text.utf8.count)
        precondition(text.utf8.elementsEqual(read.utf8))
        precondition((try? LocalFiles.text(at: url, maxBytes: 1)) == nil)
        let db = NoteTable(at: folder.appendingPathComponent("notes.sqlite"))
        let key = try await db.insert(title: "周末", body: text)
        let copy = try await db.read(key)
        precondition(copy == text)
        let results = try await db.list(trash: false, query: "下午")
        precondition(results.count == 1 && results.first?.id == key)
        try await db.change(key, .pin)
        try await db.save(id: key, title: "清单", body: "修改")
        try await db.save(id: key, title: "周末", body: text)
        let saved = try await db.read(key)
        precondition(saved == text)
        try await db.change(key, .trash)
        let trashed = try await db.list(trash: true, query: "")
        precondition(trashed.first?.pinned == true)
        try await db.change(key, .restore)
        let restored = try await db.read(key)
        precondition(restored == text)
        try await db.change(key, .trash)
        try await db.change(key, .purge)
        let after = try await db.list(trash: true, query: "")
        precondition(after.isEmpty)
        print("Swift file and SQLite checks passed")
    }
}
