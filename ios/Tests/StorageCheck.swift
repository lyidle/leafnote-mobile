import Foundation
import SQLite3

private extension NoteTable {
    func columns() throws -> [String] {
        try query("PRAGMA table_info(notes)") { string($0, 1) }
    }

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
        let (live, removed, event) = (NoteTable.uuid(), NoteTable.uuid(), NoteTable.uuid())
        let sql = """
        CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,uuid TEXT NOT NULL UNIQUE,title TEXT NOT NULL,
                           body TEXT NOT NULL,modifiedAt INTEGER NOT NULL,pinned INTEGER NOT NULL DEFAULT 0,
                           trash INTEGER NOT NULL DEFAULT 0,groupID TEXT NOT NULL DEFAULT '',deletionID TEXT);
        CREATE INDEX listing ON notes(trash,pinned DESC,modifiedAt DESC);
        CREATE INDEX membership ON notes(groupID,trash);
        INSERT INTO notes VALUES(7,'\(live)','原笔记','正文',123500,1,0,'',NULL);
        INSERT INTO notes VALUES(8,'\(removed)','移除','不要显示',123600,0,2,'','\(event)');
        """
        precondition(sqlite3_exec(connection, sql, nil, nil, nil) == SQLITE_OK)
        sqlite3_close(connection)
        let rejected = try? await NoteTable(at: url).list(scope: .all, query: "")
        precondition(rejected == nil)
        precondition(sqlite3_open(url.path, &connection) == SQLITE_OK)
        precondition(sqlite3_exec(connection, "UPDATE notes SET trash=1 WHERE id=8 AND trash=2", nil, nil, nil) == SQLITE_OK)
        precondition(sqlite3_changes(connection) == 1)
        sqlite3_close(connection)
        for _ in 0..<2 {
            let db = NoteTable(at: url)
            let rows = try await db.list(scope: .all, query: "")
            precondition(rows.count == 1 && rows[0].id == 7 && rows[0].modifiedAt == 123500 && rows[0].pinned)
            precondition(rows[0].uuid == live)
            let body = try await db.read(7)
            precondition(body == "正文")
            let markers = try await db.deletionIDs()
            precondition(markers.count == 1 && markers[0] == (event, removed))
            let columns = try await db.columns()
            precondition(!columns.contains("trash") && !columns.contains("deletionID"))
        }
        let next = try await NoteTable(at: url).insert(title: "新笔记", body: "")
        precondition(next > 8)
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
        precondition(copy.uuid != hits[0].uuid && !copy.pinned)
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
        do {
            try await db.change([first, -1], .delete)
            preconditionFailure("partial deletion")
        } catch NoteTable.Failure.storage {}
        let records = try await db.deletionIDs()
        precondition(records.isEmpty)
        let moved = try await db.list(scope: .group(destination), query: "")
        precondition(moved.map(\.uuid) == hits.map(\.uuid))
        try await db.save(id: copy.id, title: "新内容", body: "副本改动")
        let original = try await db.read(first)
        precondition(original.utf8.elementsEqual(raw.utf8))
        try await db.change(ids, .delete)
        let reopened = NoteTable(at: url)
        let survivors = try await reopened.list(scope: .all, query: "")
        precondition(Set(survivors.map(\.id)) == Set([hidden, outside]))
        let markers = try await reopened.deletionIDs()
        precondition(markers.count == 2 && Set(markers.map { $0.0 }).count == 2)
        do {
            try await reopened.change(first, .duplicate)
            preconditionFailure("copied removed note")
        } catch NoteTable.Failure.storage {}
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
        let sorted = try await db.list(scope: .all, query: "", order: .title)
        precondition(sorted.first?.id == other)
        try await db.change(other, .move(group))
        try await db.saveGroup(id: group, name: "旅行")
        let counts = try await db.summary()
        precondition(counts.total == 2 && counts.groups.first?.count == 2 && counts.groups.first?.name == "旅行")
        try await db.change(key, .pin)
        let pinned = try await db.list(scope: .all, query: "", order: .title)
        precondition(pinned[0].id == key && pinned[0].modifiedAt > results[0].modifiedAt)
        try await db.save(id: key, title: "清单", body: "修改")
        try await db.save(id: key, title: "周末", body: text)
        let saved = try await db.read(key)
        precondition(saved == text)
        try await db.removeGroup(group)
        let stale = try? await db.insert(title: "失效分组", body: "", groupID: group)
        precondition(stale == nil)
        let remaining = try await db.summary()
        precondition(remaining.unfiled == 2 && remaining.groups.isEmpty)
        let unfiled = try await db.list(scope: .unfiled, query: "周末")
        precondition(unfiled[0].uuid == results[0].uuid)
        try await db.change(key, .delete)
        let after = try await db.list(scope: .all, query: "")
        precondition(after.count == 1 && after[0].id == other)
        let records = try await db.deletionIDs()
        precondition(records.count == 2 && records[0].1 == group && records[1].1 == results[0].uuid)
        checkID(records[1].0)
        print("Swift file and SQLite checks passed")
    }
}
