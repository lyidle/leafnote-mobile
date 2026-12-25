import Foundation

/// Encode one projected record at a time. Only fixed schema keys and a checked UUID
/// are interpolated. All user text goes through the JSON encoder.
struct LibraryManifest {
    private var data: Data
    private(set) var ids = Set<String>()

    init(product: String, libraryID: String, revision: Int64) throws {
        guard Self.validID(libraryID), Self.validNumber(revision) else { throw CocoaError(.fileReadCorruptFile) }
        data = Data(#"{"format":"\#(product).library","version":1,"libraryId":"\#(libraryID)","revision":\#(revision)"#.utf8)
    }

    private static func validID(_ value: String) -> Bool {
        guard let id = UUID(uuidString: value) else { return false }
        return id.uuid.6 >> 4 == 4 && id.uuid.8 >> 6 == 2 && id.uuidString.lowercased() == value
    }

    static func validNumber(_ value: Int64) -> Bool { (0...9_007_199_254_740_991).contains(value) }

    mutating func array<Rows: Sequence>(_ key: String, _ rows: Rows,
                                        project: (Rows.Element) throws -> [String: Any]) throws {
        data.append(contentsOf: ",\"\(key)\":[".utf8)
        var first = true
        for row in rows {
            try Task.checkCancellation()
            if !first { data.append(0x2c) }
            first = false
            #if canImport(ObjectiveC)
            try autoreleasepool { try append(project(row)) }
            #else
            try append(project(row))
            #endif
        }
        data.append(0x5d)
    }

    private mutating func append(_ item: [String: Any]) throws {
        guard let id = item["id"] as? String, Self.validID(id), ids.insert(id).inserted else {
            throw CocoaError(.fileReadCorruptFile)
        }
        data.append(try JSONSerialization.data(withJSONObject: item, options: [.withoutEscapingSlashes, .sortedKeys]))
        guard data.count <= 32 * 1024 * 1024 else { throw CocoaError(.fileReadTooLarge) }
    }

    mutating func finish(in zip: LibraryZIP) throws {
        data.append(0x7d)
        guard data.count <= 32 * 1024 * 1024 else { throw CocoaError(.fileReadTooLarge) }
        try zip.add("library.json", data)
    }
}

/// One allocator per directory, matching the shared ExportNames UTF-16 limit.
final class LibraryNames {
    private var used = Set<String>()
    private var next = [String: Int]()
    private static let forbidden = CharacterSet(charactersIn: "\\/:*?\"<>|")
        .union(CharacterSet(charactersIn: "\u{0}"..."\u{1f}"))
        .union(CharacterSet(charactersIn: "\u{7f}"..."\u{9f}"))

    private static func reserved(_ name: String) -> Bool {
        let stem = String(name.unicodeScalars.prefix { $0 != "." }).trimmingCharacters(in: .whitespaces).uppercased()
        return stem.range(of: #"^(CON|PRN|AUX|NUL|CONIN\$|CONOUT\$|COM[1-9¹²³]|LPT[1-9¹²³])$"#,
                          options: .regularExpression) != nil
    }

    func reserveFolder(_ name: String) throws {
        guard (1...64).contains(name.utf16.count), !name.hasSuffix("."),
              name == name.trimmingCharacters(in: .whitespacesAndNewlines),
              name.rangeOfCharacter(from: Self.forbidden) == nil, !Self.reserved(name),
              used.insert(name.lowercased()).inserted else { throw CocoaError(.fileWriteInvalidFileName) }
    }

    func take(_ input: String, extension ext: String) -> String {
        var title = ""
        var length = 0
        for scalar in input.precomposedStringWithCanonicalMapping.unicodeScalars {
            length += scalar.utf16.count
            if length > 64 { break }
            title.unicodeScalars.append(Self.forbidden.contains(scalar) ? "_" : scalar)
        }
        title = title.trimmingCharacters(in: CharacterSet(charactersIn: " ."))
        if title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { title = "未命名" }
        if Self.reserved(title) { title = "_" + title }
        let key = "\(title).\(ext)".lowercased()
        var n = next[key] ?? 1
        while true {
            let file = title + (n == 1 ? "" : " (\(n))") + "." + ext
            n += 1
            if used.insert(file.lowercased()).inserted {
                next[key] = n
                return file
            }
        }
    }
}
