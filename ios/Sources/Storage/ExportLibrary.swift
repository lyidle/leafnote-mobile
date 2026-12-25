import Foundation
import SQLite3

extension NoteTable {
    /// Bootstrap existing rows once. Subsequent revisions commit or roll back with the edit.
    func prepareLibraryIdentity() throws {
        try execute("""
            CREATE TABLE IF NOT EXISTS library_identity(
                singleton INTEGER PRIMARY KEY CHECK(singleton=1), id TEXT NOT NULL, revision INTEGER NOT NULL
            )
            """)
        try execute("""
            INSERT INTO library_identity
            SELECT 1,?,(SELECT count(*) FROM notes)+(SELECT count(*) FROM groups)+(SELECT count(*) FROM deletions)
            WHERE NOT EXISTS(SELECT 1 FROM library_identity)
            """, [Self.uuid()])
        for table in ["notes", "groups"] {
            for operation in ["INSERT", "UPDATE", "DELETE"] {
                try execute("""
                    CREATE TRIGGER IF NOT EXISTS revision_\(table)_\(operation) AFTER \(operation) ON \(table)
                    BEGIN UPDATE library_identity SET revision=revision+1; END
                    """)
            }
        }
    }

    func exportLibrary() throws -> LibraryArchive {
        try transaction {
            guard let (id, revision) = try query("SELECT id,revision FROM library_identity", map: {
                (string($0, 0), sqlite3_column_int64($0, 1))
            }).first else { throw Failure.storage }
            var manifest = try LibraryManifest(product: "leafnote", libraryID: id, revision: revision)
            let groups = try query("SELECT id,name FROM groups ORDER BY name COLLATE NOCASE") {
                (id: string($0, 0), name: string($0, 1))
            }
            let root = LibraryNames()
            var folders = [String: (name: String, files: LibraryNames)]()
            try manifest.array("folders", groups) { group in
                try root.reserveFolder(group.name)
                folders[group.id] = (group.name, LibraryNames())
                return ["id": group.id, "name": group.name]
            }
            // Keep the sort and the index free of bodies, even for many tied timestamps.
            let rows = try query("""
                SELECT id,uuid,title,groupID,modifiedAt,pinned FROM notes
                ORDER BY pinned DESC,modifiedAt DESC,id DESC
                """) {
                (key: sqlite3_column_int64($0, 0), id: string($0, 1), title: string($0, 2),
                 group: string($0, 3), modified: sqlite3_column_int64($0, 4), pinned: sqlite3_column_int($0, 5) != 0)
            }
            return try LibraryArchive(filename: "墨页笔记.zip") { zip in
                try manifest.array("notes", rows) { row in
                    let folder = folders[row.group]
                    guard row.group.isEmpty || folder != nil, LibraryManifest.validNumber(row.modified),
                          !row.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { throw Failure.storage }
                    let name = (folder?.files ?? root).take(row.title, extension: "md")
                    let path = "笔记/" + (folder.map { $0.name + "/" } ?? "") + name
                    let body = try read(row.key)
                    guard body.utf8.count <= 2 * 1024 * 1024 else { throw Failure.storage }
                    try zip.add(path, Data(body.utf8))
                    let folderID: Any = row.group.isEmpty ? NSNull() : row.group
                    return ["id": row.id, "title": row.title, "folderId": folderID,
                            "modifiedAt": row.modified, "pinned": row.pinned, "file": path]
                }
                try manifest.finish(in: zip)
                return rows.count
            }
        }
    }
}
