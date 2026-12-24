import Foundation
import SQLite3

struct NoteGroup: Identifiable, Sendable {
    let id: String
    let name: String
    let modifiedAt: Int64
    let count: Int
}

struct GroupSummary: Sendable {
    var groups = [NoteGroup]()
    var total = 0
    var unfiled = 0
    var trash = 0

    func name(_ scope: ShelfScope) -> String {
        switch scope {
        case .all: return "全部笔记"
        case .unfiled: return "未分类"
        case .trash: return "回收站"
        case .group(let id): return groups.first { $0.id == id }?.name ?? "全部笔记"
        }
    }
}

extension NoteTable {
    func prepareSchema() throws {
        let columns = try query("PRAGMA table_info(notes)") { string($0, 1) }
        let migrating = columns.contains("modified") && !columns.contains("uuid")
        if migrating { try execute("ALTER TABLE notes RENAME TO previous_notes") }
        try execute("""
            CREATE TABLE IF NOT EXISTS notes(
                id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL, body TEXT NOT NULL, modifiedAt INTEGER NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0, trash INTEGER NOT NULL DEFAULT 0,
                groupID TEXT NOT NULL DEFAULT '', deletionID TEXT
            )
            """)
        if migrating {
            let keys = try query("SELECT id FROM previous_notes") { string($0, 0) }
            for key in keys {
                try execute("""
                    INSERT INTO notes(id,uuid,title,body,modifiedAt,pinned,trash,deletionID)
                    SELECT id,?,title,body,CAST(modified*1000 AS INTEGER),pinned,trash,
                        CASE WHEN trash=1 THEN ? END FROM previous_notes WHERE id=?
                    """, [Self.uuid(), Self.uuid(), key], one: true)
            }
            try execute("DROP TABLE previous_notes")
        }
        try execute("CREATE INDEX IF NOT EXISTS listing ON notes(trash, pinned DESC, modifiedAt DESC)")
        try execute("CREATE INDEX IF NOT EXISTS membership ON notes(groupID, trash)")
        try execute("CREATE TABLE IF NOT EXISTS groups(id TEXT PRIMARY KEY, name TEXT NOT NULL, modifiedAt INTEGER NOT NULL)")
        try execute("""
            CREATE TABLE IF NOT EXISTS deletions(
                id TEXT PRIMARY KEY, kind TEXT NOT NULL, targetID TEXT NOT NULL, modifiedAt INTEGER NOT NULL
            )
            """)
    }

    func summary() throws -> GroupSummary {
        let groups = try query("""
            SELECT g.id,g.name,g.modifiedAt,count(n.id) FROM groups g
            LEFT JOIN notes n ON g.id=n.groupID AND n.trash=0 GROUP BY g.id ORDER BY g.rowid
            """) { stmt in
            NoteGroup(id: string(stmt, 0), name: string(stmt, 1), modifiedAt: sqlite3_column_int64(stmt, 2),
                      count: Int(sqlite3_column_int64(stmt, 3)))
        }
        let counts = try query("""
            SELECT count(CASE WHEN trash=0 THEN 1 END),
                   count(CASE WHEN trash=0 AND groupID='' THEN 1 END),sum(trash) FROM notes
            """) { stmt in
            GroupSummary(groups: groups, total: Int(sqlite3_column_int64(stmt, 0)),
                         unfiled: Int(sqlite3_column_int64(stmt, 1)), trash: Int(sqlite3_column_int64(stmt, 2)))
        }
        guard let result = counts.first else { throw Failure.storage }
        return result
    }

    @discardableResult
    func saveGroup(id: String? = nil, name: String) throws -> String {
        let value = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let names = try query("SELECT name FROM groups WHERE id<>?", [id ?? ""]) { string($0, 0) }
        let forbidden = CharacterSet(charactersIn: "\\/:*?\"<>|").union(.controlCharacters)
        let stem = String(value.prefix(while: { $0 != "." })).trimmingCharacters(in: .whitespaces).uppercased()
        guard !value.isEmpty, value.utf16.count <= 64, !value.hasSuffix("."),
              value.rangeOfCharacter(from: forbidden) == nil,
              stem.range(of: "^(CON|PRN|AUX|NUL|CONIN\\$|CONOUT\\$|COM[1-9]|LPT[1-9])$", options: .regularExpression) == nil,
              !["全部笔记", "未分类", "回收站"].contains(value),
              !names.contains(where: { $0.caseInsensitiveCompare(value) == .orderedSame }) else {
            throw Failure.invalidName
        }
        if let id {
            try execute("UPDATE groups SET name=?,modifiedAt=max(modifiedAt+1,CAST(? AS INTEGER)) WHERE id=?",
                        [value, Self.now, id], one: true)
            return id
        }
        let key = Self.uuid()
        try execute("INSERT INTO groups VALUES (?,?,?)", [key, value, Self.now], one: true)
        return key
    }

    func removeGroup(_ id: String) throws {
        let now = Self.now
        try transaction {
            try execute("""
                INSERT INTO deletions SELECT ?, 'group', id, max(modifiedAt+1,CAST(? AS INTEGER))
                FROM groups WHERE id=?
                """, [Self.uuid(), now, id], one: true)
            try execute("UPDATE notes SET groupID='',modifiedAt=max(modifiedAt+1,CAST(? AS INTEGER)) WHERE groupID=?",
                        [now, id])
            try execute("DELETE FROM groups WHERE id=?", [id], one: true)
        }
    }
}
