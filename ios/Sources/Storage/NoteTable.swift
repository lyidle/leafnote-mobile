import Foundation
import SQLite3

struct NoteRow: Identifiable, Sendable {
    let id: Int64
    let uuid: String
    let title: String
    let excerpt: String
    let pinned: Bool
    let modifiedAt: Int64
    let groupID: String
    let deletionID: String?
    var modified: Date { Date(timeIntervalSince1970: Double(modifiedAt) / 1000) }
}

enum ShelfScope: Equatable, Sendable {
    case all, unfiled, group(String), trash

    var groupID: String {
        if case .group(let id) = self { return id }
        return ""
    }
}

/// Local row IDs are navigation handles only. Cross-device references use UUIDs.
actor NoteTable {
    enum Failure: Error { case storage, missing, invalidName }
    enum Change: Sendable { case pin, duplicate, trash, restore, purge, move(String) }
    private var db: OpaquePointer?
    private let file: URL
    private let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    init(at file: URL = LocalFiles.support.appendingPathComponent("notes.sqlite")) { self.file = file }
    deinit { sqlite3_close_v2(db) }

    static func uuid() -> String { UUID().uuidString.lowercased() }
    static var now: String { String(Int64(Date().timeIntervalSince1970 * 1000)) }

    private func open() throws -> OpaquePointer {
        if let db { return db }
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        var raw: OpaquePointer?
        guard sqlite3_open(file.path, &raw) == SQLITE_OK, let handle = raw else {
            sqlite3_close_v2(raw)
            throw Failure.storage
        }
        db = handle
        do {
            try transaction { try prepareSchema() }
        } catch {
            db = nil
            sqlite3_close_v2(handle)
            throw error
        }
        return handle
    }

    func transaction<T>(_ work: () throws -> T) throws -> T {
        try execute("BEGIN IMMEDIATE")
        do {
            let value = try work()
            try execute("COMMIT")
            return value
        } catch {
            try? execute("ROLLBACK")
            throw error
        }
    }

    private func run<T>(_ sql: String, _ args: [String], _ read: (OpaquePointer) throws -> T) throws -> T {
        var pointer: OpaquePointer?
        guard sqlite3_prepare_v2(try open(), sql, -1, &pointer, nil) == SQLITE_OK, let stmt = pointer else {
            throw Failure.storage
        }
        defer { sqlite3_finalize(stmt) }
        for (index, arg) in args.enumerated() {
            guard sqlite3_bind_text(stmt, Int32(index + 1), arg, Int32(arg.utf8.count), transient) == SQLITE_OK else {
                throw Failure.storage
            }
        }
        return try read(stmt)
    }

    func execute(_ sql: String, _ args: [String] = [], one: Bool = false) throws {
        try run(sql, args) { stmt in
            guard sqlite3_step(stmt) == SQLITE_DONE, !one || sqlite3_changes(db) == 1 else { throw Failure.storage }
        }
    }

    func query<T>(_ sql: String, _ args: [String] = [], map: (OpaquePointer) -> T) throws -> [T] {
        try run(sql, args) { stmt in
            var rows: [T] = []
            while true {
                try Task.checkCancellation()
                switch sqlite3_step(stmt) {
                case SQLITE_DONE: return rows
                case SQLITE_ROW: rows.append(map(stmt))
                default: throw Failure.storage
                }
            }
        }
    }

    func string(_ stmt: OpaquePointer, _ column: Int32) -> String {
        guard let data = sqlite3_column_text(stmt, column) else { return "" }
        let count = Int(sqlite3_column_bytes(stmt, column))
        return String(decoding: UnsafeBufferPointer(start: data, count: count), as: UTF8.self)
    }

    func list(scope: ShelfScope, query key: String, byTitle: Bool = false) throws -> [NoteRow] {
        var sql = """
        SELECT id, uuid, title, substr(body, 1, 180), pinned, modifiedAt, groupID, deletionID FROM notes
        WHERE trash=? AND (?='' OR instr(lower(title),lower(?))>0 OR instr(lower(body),lower(?))>0)
        """
        var args = [scope == .trash ? "1" : "0", key, key, key]
        if scope != .all && scope != .trash {
            sql += " AND groupID=?"
            args.append(scope.groupID)
        }
        sql += " ORDER BY pinned DESC, modifiedAt DESC, id DESC"
        let rows = try query(sql, args) { stmt in
            let excerpt = string(stmt, 3).split(whereSeparator: \.isNewline)
                .drop(while: { $0.trimmingCharacters(in: .whitespaces).isEmpty })
                .dropFirst().joined(separator: " ")
            return NoteRow(id: sqlite3_column_int64(stmt, 0), uuid: string(stmt, 1),
                           title: string(stmt, 2), excerpt: excerpt, pinned: sqlite3_column_int(stmt, 4) != 0,
                           modifiedAt: sqlite3_column_int64(stmt, 5), groupID: string(stmt, 6),
                           deletionID: scope == .trash ? string(stmt, 7) : nil)
        }
        guard byTitle else { return rows }
        return rows.sorted { left, right in
            if left.pinned != right.pinned { return left.pinned }
            return left.title.localizedStandardCompare(right.title) == .orderedAscending
        }
    }

    func read(_ id: Int64) throws -> String {
        let bodies = try query("SELECT body FROM notes WHERE id=? AND trash=0", [String(id)]) { string($0, 0) }
        guard let body = bodies.first else { throw Failure.missing }
        return body
    }

    func insert(title: String, body: String, groupID: String = "") throws -> Int64 {
        try execute("""
            INSERT INTO notes(uuid,title,body,modifiedAt,groupID)
            SELECT ?,?,?,?,? WHERE ?='' OR EXISTS(SELECT 1 FROM groups WHERE id=?)
            """, [Self.uuid(), title, body, Self.now, groupID, groupID, groupID], one: true)
        return sqlite3_last_insert_rowid(db)
    }

    func save(id: Int64, title: String, body: String) throws {
        try execute("UPDATE notes SET title=?,body=?,modifiedAt=max(modifiedAt+1,CAST(? AS INTEGER)) WHERE id=? AND trash=0",
                    [title, body, Self.now, String(id)], one: true)
    }

    func change(_ id: Int64, _ action: Change) throws {
        try change([id], action)
    }

    // Keep each batch in one transaction, including the purge markers.
    func change(_ ids: [Int64], _ action: Change) throws {
        guard !ids.isEmpty, Set(ids).count == ids.count else { throw Failure.missing }
        if case .duplicate = action, ids.count != 1 { throw Failure.storage }
        try transaction {
            let now = Self.now
            for id in ids {
                try Task.checkCancellation()
                try apply(String(id), action, now)
            }
        }
    }

    private func apply(_ key: String, _ action: Change, _ now: String) throws {
        let sql = "UPDATE notes SET modifiedAt=max(modifiedAt+1,CAST(? AS INTEGER)), "
        switch action {
        case .duplicate:
            try execute("""
                INSERT INTO notes(uuid,title,body,modifiedAt,groupID)
                SELECT ?,title,body,?,groupID FROM notes WHERE id=? AND trash=0
                """, [Self.uuid(), now, key], one: true)
        case .pin:
            try execute(sql + "pinned=1-pinned WHERE id=? AND trash=0", [now, key], one: true)
        case .trash:
            try execute(sql + "trash=1,deletionID=? WHERE id=? AND trash=0", [now, Self.uuid(), key], one: true)
        case .restore:
            try execute(sql + "trash=0,deletionID=NULL WHERE id=? AND trash=1", [now, key], one: true)
        case .move(let group):
            try execute("""
                UPDATE notes SET modifiedAt=CASE WHEN groupID=? THEN modifiedAt
                    ELSE max(modifiedAt+1,CAST(? AS INTEGER)) END, groupID=?
                WHERE id=? AND trash=0 AND (?='' OR EXISTS(SELECT 1 FROM groups WHERE id=?))
                """, [group, now, group, key, group, group], one: true)
        case .purge:
            try execute("""
                INSERT INTO deletions SELECT ?, 'note', uuid, max(modifiedAt+1,CAST(? AS INTEGER))
                FROM notes WHERE id=? AND trash=1
                """, [Self.uuid(), now, key], one: true)
            try execute("DELETE FROM notes WHERE id=? AND trash=1", [key], one: true)
        }
    }
}
