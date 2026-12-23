import Foundation
import SQLite3

struct NoteRow: Identifiable, Sendable {
    let id: Int64
    let title: String
    let excerpt: String
    let pinned: Bool
    let modified: Date
}

/// SQLite owns the only durable copy. List queries never materialize entire documents.
actor NoteTable {
    enum Failure: Error { case storage, missing }
    enum Change { case pin, trash, restore, purge }
    private var db: OpaquePointer?
    private let file: URL
    private let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    init(at file: URL = LocalFiles.support.appendingPathComponent("notes.sqlite")) { self.file = file }
    deinit { sqlite3_close_v2(db) }

    private func open() throws -> OpaquePointer {
        if let db { return db }
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        var raw: OpaquePointer?
        let sql = """
        CREATE TABLE IF NOT EXISTS notes(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL, body TEXT NOT NULL, modified REAL NOT NULL,
            pinned INTEGER NOT NULL DEFAULT 0, trash INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS listing ON notes(trash, pinned DESC, modified DESC);
        """
        guard sqlite3_open(file.path, &raw) == SQLITE_OK, let handle = raw,
              sqlite3_exec(handle, sql, nil, nil, nil) == SQLITE_OK else {
            sqlite3_close_v2(raw)
            throw Failure.storage
        }
        db = handle
        return handle
    }

    private func run<T>(_ sql: String, _ args: [String], _ read: (OpaquePointer) throws -> T) throws -> T {
        var pointer: OpaquePointer?
        guard sqlite3_prepare_v2(try open(), sql, -1, &pointer, nil) == SQLITE_OK, let stmt = pointer else {
            throw Failure.storage
        }
        defer { sqlite3_finalize(stmt) }
        for (index, arg) in args.enumerated() {
            guard sqlite3_bind_text(stmt, Int32(index + 1), arg, -1, transient) == SQLITE_OK else {
                throw Failure.storage
            }
        }
        return try read(stmt)
    }

    private func update(_ sql: String, _ args: [String]) throws {
        try run(sql, args) { stmt in
            guard sqlite3_step(stmt) == SQLITE_DONE, sqlite3_changes(db) == 1 else { throw Failure.storage }
        }
    }

    func list(trash: Bool, query: String) throws -> [NoteRow] {
        let sql = """
        SELECT id, title, substr(body, 1, 130), pinned, modified FROM notes
        WHERE trash=? AND (?='' OR instr(lower(body),lower(?))>0)
        ORDER BY pinned DESC, modified DESC, id DESC
        """
        return try run(sql, [trash ? "1" : "0", query, query]) { stmt in
            var rows: [NoteRow] = []
            while true {
                try Task.checkCancellation()
                switch sqlite3_step(stmt) {
                case SQLITE_DONE: return rows
                case SQLITE_ROW:
                    let excerpt = String(cString: sqlite3_column_text(stmt, 2))
                        .split(whereSeparator: \.isNewline).dropFirst().joined(separator: " ")
                    rows.append(NoteRow(
                        id: sqlite3_column_int64(stmt, 0),
                        title: String(cString: sqlite3_column_text(stmt, 1)),
                        excerpt: excerpt, pinned: sqlite3_column_int(stmt, 3) != 0,
                        modified: Date(timeIntervalSince1970: sqlite3_column_double(stmt, 4))))
                default: throw Failure.storage
                }
            }
        }
    }

    func read(_ id: Int64) throws -> String {
        try run("SELECT body FROM notes WHERE id=? AND trash=0", [String(id)]) { stmt in
            guard sqlite3_step(stmt) == SQLITE_ROW else { throw Failure.missing }
            return String(cString: sqlite3_column_text(stmt, 0))
        }
    }

    func insert(title: String, body: String) throws -> Int64 {
        try update("INSERT INTO notes(title,body,modified) VALUES (?,?,?)",
                   [title, body, String(Date().timeIntervalSince1970)])
        return sqlite3_last_insert_rowid(db)
    }

    func save(id: Int64, title: String, body: String) throws {
        try update("UPDATE notes SET title=?,body=?,modified=? WHERE id=? AND trash=0",
                   [title, body, String(Date().timeIntervalSince1970), String(id)])
    }

    func change(_ id: Int64, _ action: Change) throws {
        let sql: String
        switch action {
        case .pin: sql = "UPDATE notes SET pinned=1-pinned WHERE id=? AND trash=0"
        case .trash: sql = "UPDATE notes SET trash=1 WHERE id=? AND trash=0"
        case .restore: sql = "UPDATE notes SET trash=0 WHERE id=? AND trash=1"
        case .purge: sql = "DELETE FROM notes WHERE id=? AND trash=1"
        }
        try update(sql, [String(id)])
    }
}
