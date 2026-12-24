import Foundation
import SQLite3

private extension NoteTable {
    func deletionIDs() throws -> [(String, String)] {
        try query("SELECT id,targetID FROM deletions ORDER BY rowid") { (string($0, 0), string($0, 1)) }
    }
}

@main
struct StorageCheck {
    static func checkID(_ id: String) {
        precondition(id.range(of: "^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$",
                              options: .regularExpression) != nil)
    }

    static func migrate(_ url: URL) async throws {
        var connection: OpaquePointer?
        precondition(sqlite3_open(url.path, &connection) == SQLITE_OK)
        let sql = """
        CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,body TEXT NOT NULL,
                           modified REAL NOT NULL,pinned INTEGER NOT NULL,trash INTEGER NOT NULL);
        CREATE INDEX listing ON notes(trash,pinned DESC,modified DESC);
        INSERT INTO notes VALUES(7,'旧笔记','正文',123.5,1,1);
        """
        precondition(sqlite3_exec(connection, sql, nil, nil, nil) == SQLITE_OK)
        sqlite3_close(connection)
        let db = NoteTable(at: url)
        let rows = try await db.list(scope: .trash, query: "")
        precondition(rows.count == 1 && rows[0].modifiedAt == 123500 && rows[0].pinned)
        checkID(rows[0].uuid)
        checkID(rows[0].deletionID!)
        try await db.change(7, .restore)
        let body = try await db.read(7)
        precondition(body == "正文")
        let reopened = try await NoteTable(at: url).list(scope: .unfiled, query: "")
        precondition(reopened.first?.uuid == rows[0].uuid)
    }

    static func organize(_ url: URL) async throws {
        let db = NoteTable(at: url)
        let source = try await db.saveGroup(name: "收件箱")
        let destination = try await db.saveGroup(name: "已整理")
        let raw = "\u{FEFF}# 收据\r\n" + String(repeating: "正文", count: 120) + "筛选词 e\u{301} 🧾\r\n"
        let first = try await db.insert(title: "收据", body: raw, groupID: source)
        let hidden = try await db.insert(title: "其他", body: "保留", groupID: source)
        let outside = try await db.insert(title: "其他分组", body: "筛选词")
        try await db.change(first, .pin)
        try await db.change(first, .duplicate)
        let hits = try await db.list(scope: .group(source), query: "筛选词")
        precondition(hits.count == 2 && hits[0].id == first && hits[0].pinned)
        let copy = hits[1]
        checkID(copy.uuid)
        precondition(copy.uuid != hits[0].uuid && !copy.pinned && copy.deletionID == nil)
        let exact = try await db.read(copy.id)
        precondition(exact.utf8.elementsEqual(raw.utf8))
        let ids = hits.map(\.id)
        try await db.change(ids, .move(source))
        do {
            try await db.change([first, -1], .move(destination))
            preconditionFailure("partial move")
        } catch NoteTable.Failure.storage {}
        let rolledBack = try await db.list(scope: .group(source), query: "筛选词")
        precondition(rolledBack.map(\.modifiedAt) == hits.map(\.modifiedAt))
        try await db.change(ids, .move(destination))
        try await db.change(ids, .trash)
        let trashed = try await db.list(scope: .trash, query: "")
        precondition(trashed.count == 2 && Set(trashed.compactMap(\.deletionID)).count == 2)
        for row in trashed { checkID(row.deletionID!) }
        do {
            try await db.change(first, .duplicate)
            preconditionFailure("copied from trash")
        } catch NoteTable.Failure.storage {}
        do {
            try await db.change([first, hidden], .purge)
            preconditionFailure("purged active note")
        } catch NoteTable.Failure.storage {}
        let records = try await db.deletionIDs()
        precondition(records.isEmpty)
        try await db.change(ids, .restore)
        let restored = try await db.list(scope: .group(destination), query: "")
        precondition(restored.map(\.uuid) == hits.map(\.uuid) && restored.allSatisfy { $0.deletionID == nil })
        try await db.save(id: copy.id, title: "新内容", body: "副本改动")
        let original = try await db.read(first)
        precondition(original.utf8.elementsEqual(raw.utf8))
        try await db.change(ids, .trash)
        try await db.change(ids, .purge)
        let reopened = NoteTable(at: url)
        let survivors = try await reopened.list(scope: .all, query: "")
        precondition(Set(survivors.map(\.id)) == Set([hidden, outside]))
        let markers = try await reopened.deletionIDs()
        precondition(markers.count == 2 && Set(markers.map { $0.0 }).count == 2)
        let trash = try await reopened.list(scope: .trash, query: "")
        precondition(trash.isEmpty)
        precondition(Set(markers.map { $0.1 }) == Set(hits.map(\.uuid)))
    }

    static func main() async throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let text = "\u{FEFF}# 周末\r\n- [ ] 下午三点 ☕️\r\n"
        let url = folder.appendingPathComponent("导入.md")
        try LocalFiles.write(Data(text.utf8), to: url)
        let read = try LocalFiles.text(at: url, maxBytes: text.utf8.count)
        precondition(text.utf8.elementsEqual(read.utf8))
        precondition((try? LocalFiles.text(at: url, maxBytes: 1)) == nil)
        try await organize(folder.appendingPathComponent("organize.sqlite"))
        try await migrate(folder.appendingPathComponent("previous.sqlite"))
        let db = NoteTable(at: folder.appendingPathComponent("notes.sqlite"))
        for invalid in ["", "a/b", "a:b", "LPT9.txt", "归档.", "全部笔记", String(repeating: "文", count: 65)] {
            let rejected = try? await db.saveGroup(name: invalid)
            precondition(rejected == nil)
        }
        let group = try await db.saveGroup(name: "  计划 ")
        checkID(group)
        let duplicate = try? await db.saveGroup(name: "计划")
        precondition(duplicate == nil)
        let key = try await db.insert(title: "周末", body: text, groupID: group)
        let copy = try await db.read(key)
        precondition(copy == text)
        let results = try await db.list(scope: .group(group), query: "下午")
        precondition(results.count == 1 && results.first?.id == key)
        checkID(results[0].uuid)
        let other = try await db.insert(title: "A", body: "e\u{301} 👩‍💻")
        let exact = try await db.read(other)
        precondition(exact.utf8.elementsEqual("e\u{301} 👩‍💻".utf8))
        let titleMatch = try await db.list(scope: .all, query: "a")
        precondition(titleMatch.count == 1 && titleMatch.first?.id == other)
        let sorted = try await db.list(scope: .all, query: "", byTitle: true)
        precondition(sorted.first?.id == other)
        try await db.change(other, .move(group))
        try await db.saveGroup(id: group, name: "旅行")
        let counts = try await db.summary()
        precondition(counts.total == 2 && counts.groups.first?.count == 2 && counts.groups.first?.name == "旅行")
        try await db.change(key, .pin)
        let pinned = try await db.list(scope: .all, query: "", byTitle: true)
        precondition(pinned[0].id == key && pinned[0].modifiedAt > results[0].modifiedAt)
        do {
            try await db.change(key, .purge)
            preconditionFailure("active note purged")
        } catch NoteTable.Failure.storage {}
        try await db.save(id: key, title: "清单", body: "修改")
        try await db.save(id: key, title: "周末", body: text)
        let saved = try await db.read(key)
        precondition(saved == text)
        try await db.change(key, .trash)
        let trashed = try await db.list(scope: .trash, query: "")
        precondition(trashed.first?.pinned == true)
        checkID(trashed[0].deletionID!)
        try await db.removeGroup(group)
        let stale = try? await db.insert(title: "失效分组", body: "", groupID: group)
        precondition(stale == nil)
        let remaining = try await db.summary()
        precondition(remaining.trash == 1 && remaining.unfiled == 1 && remaining.groups.isEmpty)
        try await db.change(key, .restore)
        let unfiled = try await db.list(scope: .unfiled, query: "周末")
        precondition(unfiled[0].uuid == results[0].uuid && unfiled[0].deletionID == nil)
        let restored = try await db.read(key)
        precondition(restored == text)
        try await db.change(key, .trash)
        try await db.change(key, .purge)
        let after = try await db.list(scope: .trash, query: "")
        precondition(after.isEmpty)
        let records = try await db.deletionIDs()
        precondition(records.count == 2 && records[0].1 == group && records[1].1 == results[0].uuid)
        checkID(records[1].0)
        precondition(records[1].0 != trashed[0].deletionID)
        print("Swift file and SQLite checks passed")
    }
}
