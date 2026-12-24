import Compression
import CoreText
import CryptoKit
import SwiftUI

enum FontTarget: String, CaseIterable {
    case app = "appFont"

    var title: String { "应用字体" }
}

enum BundledFont: Int, CaseIterable {
    case wenKai = 0
    case mochi = 1

    var title: String { self == .wenKai ? "霞鹜文楷" : "Mochi Mono" }
    var name: String { self == .wenKai ? "LXGWWenKai-Regular" : "MochiMono-Regular" }
    var license: String { self == .wenKai ? "OFL-LXGW.txt" : "OFL.txt" }
    var source: URL {
        URL(string: self == .wenKai ? "https://github.com/lxgw/LxgwWenKai" : "https://github.com/Euphrosina/mochi-mono")!
    }

    // Decompress a complete face into bounded process memory and verify it
    // before making it visible to Core Text. No on-disk font cache is needed.
    func load() throws {
        guard let url = Bundle.main.url(forResource: name, withExtension: "br") else {
            throw CocoaError(.fileNoSuchFile)
        }
        let packed = try Data(contentsOf: url, options: .mappedIfSafe)
        let size = self == .wenKai ? 25_928_940 : 8_811_632
        var bytes = Data(count: size + 1)
        let count = bytes.withUnsafeMutableBytes { destination in
            packed.withUnsafeBytes { source -> Int in
                guard let dst = destination.bindMemory(to: UInt8.self).baseAddress,
                      let src = source.bindMemory(to: UInt8.self).baseAddress else { return 0 }
                return compression_decode_buffer(dst, destination.count, src, source.count, nil, COMPRESSION_BROTLI)
            }
        }
        guard count == size else { throw CocoaError(.fileReadCorruptFile) }
        bytes.count = count
        let sha256 = self == .wenKai
            ? "2D73EEA94AD808999D90C0000C239A84A33B09D4BC6AB6C5B8BBF1EDA8A7FC8B"
            : "C6D63A03F8B69516EE43544354E96CD364FB19223FF102C73C37225152351826"
        guard SHA256.hash(data: bytes).map({ String(format: "%02X", $0) }).joined() == sha256,
              let provider = CGDataProvider(data: bytes as CFData),
              let font = CGFont(provider),
              CTFontManagerRegisterGraphicsFont(font, nil) else {
            throw CocoaError(.fileReadCorruptFile)
        }
    }

    func font(_ style: Font.TextStyle) -> Font {
        let size: CGFloat
        switch style {
        case .largeTitle: size = 34
        case .title: size = 28
        case .title2: size = 22
        case .title3: size = 20
        case .callout: size = 16
        case .subheadline: size = 15
        case .footnote: size = 13
        case .caption: size = 12
        case .caption2: size = 11
        default: size = 17
        }
        let font = Font.custom(name, size: size, relativeTo: style)
        return style == .headline ? font.weight(.semibold) : font
    }
}

@MainActor
final class FontSettings: ObservableObject {
    @Published private(set) var selected: [FontTarget: BundledFont] = [:]
    @Published private(set) var loading: [FontTarget: BundledFont] = [:]
    @Published private(set) var failed: [FontTarget: BundledFont] = [:]
    private var ready = Set<BundledFont>()

    init() { restore(.app) }

    func restore(_ target: FontTarget) {
        guard selected[target] == nil, loading[target] == nil, failed[target] == nil else { return }
        let saved = UserDefaults.standard.object(forKey: target.rawValue) as? Int
        choose(target, face: saved.flatMap(BundledFont.init(rawValue:)) ?? .wenKai)
    }

    func choose(_ target: FontTarget, face: BundledFont) {
        guard loading[target] == nil else { return }
        failed[target] = nil
        if ready.contains(face) {
            select(target, face: face)
            return
        }
        let inFlight = loading.values.contains(face)
        loading[target] = face
        if inFlight { return }
        Task {
            do {
                try await Task.detached(priority: .userInitiated) { try face.load() }.value
                guard UIFont(name: face.name, size: 17)?.fontName == face.name else {
                    throw CocoaError(.fileReadCorruptFile)
                }
                ready.insert(face)
            } catch {
                for key in FontTarget.allCases where loading[key] == face { failed[key] = face }
            }
            for key in FontTarget.allCases where loading[key] == face {
                if ready.contains(face) { select(key, face: face) }
                loading[key] = nil
            }
        }
    }

    private func select(_ target: FontTarget, face: BundledFont) {
        selected[target] = face
        UserDefaults.standard.set(face.rawValue, forKey: target.rawValue)
    }
}

struct FontChoice: View {
    @EnvironmentObject private var fonts: FontSettings
    let target: FontTarget

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(target.title).appFont(.headline)
            Segments(target.title, BundledFont.allCases.map { ($0.rawValue, $0.title) },
                     selection: Binding(get: { fonts.selected[target]?.rawValue ?? -1 },
                                        set: { if let face = BundledFont(rawValue: $0) { fonts.choose(target, face: face) } }))
                .disabled(fonts.loading[target] != nil)
            if fonts.loading[target] != nil { ProgressView("正在加载内置字体…") }
            if let face = fonts.failed[target] {
                Text(face.title + " 加载失败，请重试。").appFont(.footnote).foregroundStyle(.red)
            }
        }
        .onAppear { fonts.restore(target) }
    }
}

private struct AppTextStyle: ViewModifier {
    @EnvironmentObject private var fonts: FontSettings
    let style: Font.TextStyle
    let target: FontTarget
    let monospaced: Bool

    func body(content: Content) -> some View {
        let standard = Font.system(style, design: monospaced ? .monospaced : .default)
        content.font(fonts.selected[target]?.font(style) ?? standard)
    }
}

extension View {
    func appFont(_ style: Font.TextStyle, target: FontTarget = .app, monospaced: Bool = false) -> some View {
        modifier(AppTextStyle(style: style, target: target, monospaced: monospaced))
    }
}
