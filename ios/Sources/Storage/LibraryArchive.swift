import Foundation

/// The picker copies this file. No destination chosen by the user is ever removed here.
final class LibraryArchive: Identifiable, Sendable {
    private let directory: URL
    let url: URL
    let count: Int
    var id: URL { url }

    init(filename: String, write: (LibraryZIP) throws -> Int) throws {
        try Task.checkCancellation()
        guard filename.hasSuffix(".zip"), !filename.contains("/"), !filename.contains("\\") else {
            throw CocoaError(.fileWriteInvalidFileName)
        }
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: false)
        url = directory.appendingPathComponent(filename)
        do {
            try Data().write(to: url, options: .withoutOverwriting)
            let output = try FileHandle(forWritingTo: url)
            let zip = LibraryZIP(output)
            count = try write(zip)
            try Task.checkCancellation()
            try zip.finish()
            try output.close()
        } catch {
            try? FileManager.default.removeItem(at: directory)
            throw error
        }
    }

    func discard() { try? FileManager.default.removeItem(at: directory) }
    deinit { discard() }
}

/// ZIP STORE with UTF-8 names. Only the central directory spans entries in memory.
/// Each text file fits in ZIP32. A large library can still need ZIP64 offsets or counts.
final class LibraryZIP {
    private let file: FileHandle
    private var directory = Data()
    private var entries: UInt64 = 0
    private var offset: UInt64 = 0

    fileprivate init(_ file: FileHandle) { self.file = file }

    func add(_ path: String, _ data: Data) throws {
        try Task.checkCancellation()
        let name = Data(path.utf8)
        guard let length = UInt16(exactly: name.count), let size = UInt32(exactly: data.count),
              path.split(separator: "/", omittingEmptySubsequences: false).allSatisfy({
                  !$0.isEmpty && $0 != "." && $0 != ".." && !$0.contains("\\") && !$0.contains(":")
              }) else { throw CocoaError(.fileWriteInvalidFileName) }

        let wide = offset >= UInt32.max
        var fields = Data()
        fields.little(UInt16(wide ? 45 : 20))
        fields.little(UInt16(0x0800)) // UTF-8
        fields.little(UInt16(0))      // stored
        fields.little(UInt16(0))
        fields.little(UInt16(0x21))   // 1980-01-01, no device timestamps
        fields.little(try Self.crc32(data))
        fields.little(size)
        fields.little(size)
        fields.little(length)

        var local = Data()
        local.little(UInt32(0x04034b50))
        local.append(fields)
        local.little(UInt16(0))
        local.append(name)
        try file.write(contentsOf: local)
        try file.write(contentsOf: data)

        directory.little(UInt32(0x02014b50))
        directory.little(UInt16(45))
        directory.append(fields)
        directory.little(UInt16(wide ? 12 : 0))
        directory.append(Data(repeating: 0, count: 10))
        directory.little(UInt32(clamping: offset))
        directory.append(name)
        if wide {
            directory.little(UInt16(1))
            directory.little(UInt16(8))
            directory.little(offset)
        }
        offset += UInt64(local.count + data.count)
        entries += 1
    }

    fileprivate func finish() throws {
        let size = UInt64(directory.count)
        if entries >= UInt16.max || offset >= UInt32.max || size >= UInt32.max {
            directory.little(UInt32(0x06064b50))
            directory.little(UInt64(44))
            directory.little(UInt16(45))
            directory.little(UInt16(45))
            directory.little(UInt64(0))
            directory.little(entries)
            directory.little(entries)
            directory.little(size)
            directory.little(offset)
            directory.little(UInt32(0x07064b50))
            directory.little(UInt32(0))
            directory.little(offset + size)
            directory.little(UInt32(1))
        }
        directory.little(UInt32(0x06054b50))
        directory.little(UInt32(0))
        directory.little(UInt16(clamping: entries))
        directory.little(UInt16(clamping: entries))
        directory.little(UInt32(clamping: size))
        directory.little(UInt32(clamping: offset))
        directory.little(UInt16(0))
        try file.write(contentsOf: directory)
    }

    private static let table: [UInt32] = (0..<256).map { value in
        var crc = UInt32(value)
        for _ in 0..<8 { crc = crc & 1 == 0 ? crc >> 1 : (crc >> 1) ^ 0xedb88320 }
        return crc
    }

    private static func crc32(_ data: Data) throws -> UInt32 {
        try data.withUnsafeBytes { (bytes: UnsafeRawBufferPointer) in
            var crc = UInt32.max
            for start in stride(from: 0, to: bytes.count, by: 65536) {
                try Task.checkCancellation()
                for byte in bytes[start..<min(start + 65536, bytes.count)] {
                    crc = (crc >> 8) ^ table[Int(UInt8(truncatingIfNeeded: crc) ^ byte)]
                }
            }
            return ~crc
        }
    }
}

private extension Data {
    mutating func little<T: FixedWidthInteger>(_ value: T) {
        Swift.withUnsafeBytes(of: value.littleEndian) { append(contentsOf: $0) }
    }
}
