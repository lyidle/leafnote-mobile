import SwiftUI
import LeafCore

struct MarkdownPreview: View {
    @Binding var text: String
    @State private var lines = [Block]()
    @State private var ready = false

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 12) {
                if !ready { ProgressView() }
                else if lines.isEmpty { EmptyState(symbol: "doc", title: "空白页", detail: "切到编辑模式开始写作。") }
                ForEach(lines, id: \.offset) { block in render(block) }
            }.appFont(.body).padding(20)
        }
        .task(id: text) {
            let raw = text
            ready = false
            let result = await Task.detached(priority: .userInitiated) {
                Markdown.shared.blocks(body: raw)
            }.value
            guard !Task.isCancelled, raw == text else { return }
            lines = result
            ready = true
        }
    }

    private func inline(_ value: String) -> Text {
        if let formatted = try? AttributedString(markdown: value,
                options: .init(interpretedSyntax: .inlineOnlyPreservingWhitespace)) {
            return Text(formatted)
        }
        return Text(verbatim: value)
    }

    @ViewBuilder private func render(_ block: Block) -> some View {
        switch block.type {
        case "task":
            Button {
                if ready { text = Markdown.shared.toggle(body: text, offset: block.offset) }
            } label: {
                HStack(alignment: .top) {
                    Image(systemName: block.checked ? "checkmark.square.fill" : "square")
                        .accessibilityLabel(block.checked ? "已完成" : "未完成")
                    inline(block.text).strikethrough(block.checked).foregroundStyle(.primary)
                }.frame(maxWidth: .infinity, minHeight: 33, alignment: .leading).contentShape(Rectangle())
            }
        case "heading":
            inline(block.text).appFont(block.level == 1 ? .title : block.level == 2 ? .title2 : .headline)
                .bold().padding(.top, 4).accessibilityAddTraits(.isHeader)
        case "quote":
            inline(block.text).foregroundStyle(.secondary).padding(.leading, 12)
                .overlay(alignment: .leading) { Capsule().fill(Color.accentInk).frame(width: 3) }
        case "rule": Divider()
        case "list": inline("•  " + block.text)
        case "code":
            VStack(alignment: .leading, spacing: 8) {
                if !block.language.isEmpty { Text(verbatim: block.language).appFont(.caption).foregroundStyle(.secondary) }
                ScrollView(.horizontal) {
                    Text(verbatim: block.text).appFont(.callout, monospaced: true).textSelection(.enabled)
                }
            }.padding(12).background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 10))
        default:
            inline(block.text).textSelection(.enabled)
        }
    }
}
