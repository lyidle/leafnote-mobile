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

    func name(_ scope: ShelfScope) -> String {
        switch scope {
        case .all: return "全部笔记"
        case .unfiled: return "未分类"
        case .group(let id): return groups.first { $0.id == id }?.name ?? "全部笔记"
        }
    }
}

extension NoteTable {
    func prepareSchema() throws {
        try execute("""
            CREATE TABLE IF NOT EXISTS notes(
                id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL, body TEXT NOT NULL, modifiedAt INTEGER NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0, groupID TEXT NOT NULL DEFAULT ''
            )
            """)
        try execute("CREATE TABLE IF NOT EXISTS groups(id TEXT PRIMARY KEY, name TEXT NOT NULL, modifiedAt INTEGER NOT NULL)")
        try execute("""
            CREATE TABLE IF NOT EXISTS deletions(
                id TEXT PRIMARY KEY, kind TEXT NOT NULL, targetID TEXT NOT NULL, modifiedAt INTEGER NOT NULL
            )
            """)
        let columns = try query("PRAGMA table_info(notes)") { string($0, 1) }
        if columns.contains("trash") {
            // The open transaction preserves row IDs, the autoincrement high-water mark and
            // the original deletion event IDs. A failed schema change rolls back all steps.
            let invalid = try query("""
                SELECT 1 FROM notes WHERE trash NOT IN (0,1) OR trash IS NULL
                    OR (trash=1 AND (deletionID IS NULL OR deletionID='')) LIMIT 1
                """) { _ in true }
            guard invalid.isEmpty else { throw Failure.storage }
            try execute("""
                INSERT INTO deletions(id,kind,targetID,modifiedAt)
                SELECT deletionID,'note',uuid,max(modifiedAt+1,CAST(? AS INTEGER)) FROM notes WHERE trash=1
                """, [Self.now])
            try execute("DELETE FROM notes WHERE trash=1")
            try execute("DROP INDEX IF EXISTS listing")
            try execute("DROP INDEX IF EXISTS membership")
            try execute("ALTER TABLE notes DROP COLUMN trash")
            try execute("ALTER TABLE notes DROP COLUMN deletionID")
        }
        try execute("CREATE INDEX IF NOT EXISTS listing ON notes(pinned DESC, modifiedAt DESC)")
        try execute("CREATE INDEX IF NOT EXISTS membership ON notes(groupID)")
        try prepareLibraryIdentity()
    }

    func summary() throws -> GroupSummary {
        let groups = try query("""
            SELECT g.id,g.name,g.modifiedAt,count(n.id) FROM groups g
            LEFT JOIN notes n ON g.id=n.groupID GROUP BY g.id ORDER BY g.rowid
            """) { stmt in
            NoteGroup(id: string(stmt, 0), name: string(stmt, 1), modifiedAt: sqlite3_column_int64(stmt, 2),
                      count: Int(sqlite3_column_int64(stmt, 3)))
        }
        let counts = try query("""
            SELECT count(*),count(CASE WHEN groupID='' THEN 1 END) FROM notes
            """) { stmt in
            GroupSummary(groups: groups, total: Int(sqlite3_column_int64(stmt, 0)),
                         unfiled: Int(sqlite3_column_int64(stmt, 1)))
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
              stem.range(of: "^(CON|PRN|AUX|NUL|CONIN\\$|CONOUT\\$|COM[1-9¹²³]|LPT[1-9¹²³])$", options: .regularExpression) == nil,
              !["全部笔记", "未分类"].contains(value),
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
