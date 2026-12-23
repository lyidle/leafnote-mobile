import Foundation

private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

enum CatalogNetwork {
    static let maximum = 128 * 1024
    static func download() async throws -> String {
        let url = URL(string: "https://raw.githubusercontent.com/lyidle/leafnote-desktop/main/plugins/catalog.tsv")!
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForResource = 16
        config.timeoutIntervalForRequest = 12
        let session = URLSession(configuration: config)
        defer { session.invalidateAndCancel() }
        let (stream, response) = try await session.bytes(for: URLRequest(url: url), delegate: NoRedirect())
        guard (response as? HTTPURLResponse)?.statusCode == 200, response.url == url,
              response.expectedContentLength <= Int64(maximum) else { throw URLError(.badServerResponse) }
        var bytes = Data()
        for try await byte in stream {
            guard bytes.count < maximum else { throw URLError(.dataLengthExceedsMaximum) }
            bytes.append(byte)
        }
        guard let text = String(data: bytes, encoding: .utf8) else { throw URLError(.cannotDecodeContentData) }
        return text
    }
}
