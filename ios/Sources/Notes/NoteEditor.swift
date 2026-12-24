import SwiftUI
import UIKit

/// UITextView exposes UTF-16 selections on iOS 16. Leave composing input with UIKit.
@MainActor
struct NoteEditor: UIViewRepresentable {
    @EnvironmentObject private var fonts: FontSettings
    @ObservedObject var draft: Draft
    @Binding var composing: Bool
    @Binding var finding: Bool

    func makeCoordinator() -> Coordinator { Coordinator(draft, $composing) }

    func makeUIView(context: Context) -> UITextView {
        let view = UITextView()
        view.delegate = context.coordinator
        view.accessibilityLabel = "Markdown 正文"
        view.autocorrectionType = .no
        view.autocapitalizationType = .none
        view.smartQuotesType = .no
        view.smartDashesType = .no
        view.keyboardDismissMode = .interactive
        view.isFindInteractionEnabled = true
        view.adjustsFontForContentSizeCategory = true
        view.textContainerInset = UIEdgeInsets(top: 14, left: 14, bottom: 24, right: 14)
        view.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        return view
    }

    func updateUIView(_ view: UITextView, context: Context) {
        guard view.markedTextRange == nil else { return }
        let coordinator = context.coordinator
        coordinator.updating = true
        defer { coordinator.updating = false }
        if finding {
            DispatchQueue.main.async { [weak view] in
                guard finding else { return }
                finding = false
                view?.becomeFirstResponder()
                view?.findInteraction?.presentFindNavigator(showingReplace: false)
            }
        }
        let base = UIFont.preferredFont(forTextStyle: .body)
        let face = fonts.selected[.app].flatMap { UIFont(name: $0.name, size: base.pointSize) } ?? base
        if view.font != face { view.font = face }
        if coordinator.revision != draft.revision {
            view.text = draft.text
            view.selectedRange = draft.selection
            view.scrollRangeToVisible(draft.selection)
            coordinator.revision = draft.revision
        }
    }

    @MainActor final class Coordinator: NSObject, UITextViewDelegate {
        private let draft: Draft
        private let composing: Binding<Bool>
        var updating = false
        var revision = -1

        init(_ draft: Draft, _ composing: Binding<Bool>) {
            self.draft = draft
            self.composing = composing
        }

        func textViewDidChangeSelection(_ view: UITextView) {
            guard !updating, view.markedTextRange == nil, view.selectedRange.location != NSNotFound,
                  NSMaxRange(view.selectedRange) <= draft.text.utf16.count else { return }
            if composing.wrappedValue { textViewDidChange(view) }
            draft.selection = view.selectedRange
        }

        func textViewDidChange(_ view: UITextView) {
            guard !updating else { return }
            composing.wrappedValue = view.markedTextRange != nil
            guard view.markedTextRange == nil else { return }
            draft.edit(EditSnapshot(text: view.text, selection: view.selectedRange), typing: true)
            revision = draft.revision
        }

        func textViewDidEndEditing(_ view: UITextView) {
            if composing.wrappedValue { textViewDidChange(view) }
        }
    }
}
