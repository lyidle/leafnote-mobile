import Foundation
import LeafCore

struct EditSnapshot {
    let text: String
    let selection: NSRange

    func applying(_ tool: Markup) -> EditSnapshot {
        let source = text as NSString
        let end = NSMaxRange(selection)
        guard end <= source.length else { return self }
        var range = selection
        var before = ""
        var after = ""
        switch tool {
        case .bold:
            before = "**"
            after = "**"
        case .code:
            let value = source.substring(with: range)
            let fence = String(Markdown.shared.fence(selection: value).prefix(while: { $0 == "`" }))
            before = (range.location > 0 && source.character(at: range.location - 1) != 10 ? "\n" : "") + fence + "\n"
            after = "\n" + fence + (end < source.length && source.character(at: end) != 10 ? "\n" : "")
        default:
            let start = source.lineRange(for: NSRange(location: selection.location, length: 0)).location
            range = NSRange(location: start, length: 0)
            before = tool.prefix
        }
        let next = source.replacingCharacters(in: range, with: before + source.substring(with: range) + after)
        return EditSnapshot(text: next, selection: NSRange(location: selection.location + before.utf16.count,
                                                          length: selection.length))
    }
}

enum Markup: String, CaseIterable {
    case heading = "标题", bold = "加粗", task = "待办", bullet = "列表", quote = "引用", code = "代码块"

    var symbol: String {
        switch self {
        case .heading: return "textformat.size"
        case .bold: return "bold"
        case .task: return "checklist"
        case .bullet: return "list.bullet"
        case .quote: return "text.quote"
        case .code: return "chevron.left.forwardslash.chevron.right"
        }
    }

    var prefix: String {
        switch self {
        case .heading: return "# "
        case .task: return "- [ ] "
        case .bullet: return "- "
        case .quote: return "> "
        default: return ""
        }
    }
}

struct EditHistory {
    private var undo = [EditSnapshot]()
    private var redo = [EditSnapshot]()
    private var typingUntil = Date.distantPast
    var canUndo: Bool { !undo.isEmpty }
    var canRedo: Bool { !redo.isEmpty }

    mutating func record(_ previous: EditSnapshot, typing: Bool) {
        let now = Date()
        if !typing || now >= typingUntil {
            undo.append(previous)
            var bytes = undo.reduce(0) { $0 + $1.text.utf8.count }
            while undo.count > 1 && (undo.count > 60 || bytes > 6 * 1024 * 1024) {
                bytes -= undo.removeFirst().text.utf8.count
            }
            typingUntil = typing ? now.addingTimeInterval(0.65) : .distantPast
        }
        redo.removeAll()
    }

    mutating func step(_ current: EditSnapshot, forward: Bool) -> EditSnapshot? {
        typingUntil = .distantPast
        if forward {
            guard let next = redo.popLast() else { return nil }
            undo.append(current)
            return next
        }
        guard let next = undo.popLast() else { return nil }
        redo.append(current)
        return next
    }
}
