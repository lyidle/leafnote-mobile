import Foundation

/// Tiny reader for synthetic STORE fixtures. Pass an empty directory to keep the ZIP for interop checks.
private struct Snapshot {
    let files: [String: Data]
    let json: [String: Any]
    var id: String { json["libraryId"] as! String }
    var revision: Int64 { json["revision"] as! Int64 }

    init(_ archive: LibraryArchive, keep: Bool = false) throws {
        defer { withExtendedLifetime(archive) {} }
        let data = try Data(contentsOf: archive.url)
        func number(_ start: Int, _ count: Int) -> Int {
            data[start..<(start + count)].reversed().reduce(0) { $0 * 256 + Int($1) }
        }
        var entries = [String: Data]()
        var offset = 0
        while number(offset, 4) == 0x04034b50 {
            precondition(number(offset + 6, 2) == 0x800 && number(offset + 8, 2) == 0)
            let end = offset + 30 + number(offset + 26, 2)
            let path = String(decoding: data[(offset + 30)..<end], as: UTF8.self)
            let start = end + number(offset + 28, 2)
            offset = start + number(offset + 18, 4)
            precondition(entries[path] == nil && !path.hasPrefix("/") && !path.split(separator: "/").contains(".."))
            entries[path] = data.subdata(in: start..<offset)
        }
        precondition(number(offset, 4) == 0x02014b50 && number(data.count - 22, 4) == 0x06054b50)
        precondition(number(data.count - 12, 2) == entries.count && number(data.count - 6, 4) == offset)
        files = entries
        json = try JSONSerialization.jsonObject(with: entries["library.json"]!) as! [String: Any]
        precondition(json["version"] as? Int == 1 && UUID(uuidString: id) != nil)
        if keep, let path = CommandLine.arguments.dropFirst().first {
            let target = URL(fileURLWithPath: path).appendingPathComponent(archive.url.lastPathComponent)
            try FileManager.default.copyItem(at: archive.url, to: target)
        }
    }
}

@main
struct LibraryExportCheck {
    static func main() async throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: root) }
        let url = root.appendingPathComponent("fixture.sqlite")
        let db = NoteTable(at: url)
        let empty = try await Snapshot(db.exportLibrary())
        precondition(empty.files.count == 1 && empty.revision == 0)
        let group = try await db.saveGroup(name: "旅行")
        _ = try await db.saveGroup(name: "Work.md")
        let raw = "\u{feff}# 湖岸\r\n" + String(repeating: "🌊", count: 66_000) + "\r\n"
        let first = try await db.insert(title: "湖:岸", body: raw, groupID: group)
        try await db.change(first, .pin)
        _ = try await db.insert(title: "湖?岸", body: "第二篇", groupID: group)
        _ = try await db.insert(title: "work", body: "")
        _ = try await db.insert(title: "CON", body: "设备名")
        _ = try await db.insert(title: "../路\\径", body: "路径")
        let removed = try await db.insert(title: "已删除", body: "不得导出")
        try await db.change(removed, .delete)
        let saved = try await Snapshot(db.exportLibrary(), keep: true)
        let reopened = try await Snapshot(NoteTable(at: url).exportLibrary())
        precondition(saved.json["format"] as? String == "leafnote.library")
        precondition(saved.id == empty.id && saved.id == reopened.id)
        precondition(saved.revision > empty.revision && saved.revision == reopened.revision)
        let notes = saved.json["notes"] as! [[String: Any]]
        let groups = saved.json["folders"] as! [[String: Any]]
        precondition(notes.count == 5 && groups.count == 2 && saved.files.count == 6)
        precondition(notes[0]["pinned"] as? Bool == true && notes[0]["folderId"] as? String == group)
        precondition(notes.filter { $0["folderId"] is NSNull }.count == 3)
        precondition(saved.files["笔记/旅行/湖_岸.md"] == Data(raw.utf8))
        precondition(saved.files["笔记/旅行/湖_岸 (2).md"] == Data("第二篇".utf8))
        precondition(saved.files["笔记/work (2).md"] == Data() && saved.files["笔记/_CON.md"] != nil)
        try await db.execute("UPDATE groups SET name='../越界' WHERE id=?", [group])
        let bad = try? await db.exportLibrary()
        precondition(bad == nil)
        print("LeafNote ZIP, Markdown, grouping and identity checks passed")
    }
}
