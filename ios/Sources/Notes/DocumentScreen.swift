import SwiftUI
import LeafCore

struct DocumentScreen: View {
    @EnvironmentObject private var library: Notebook
    @Environment(\.accessibilityReduceMotion) private var reduce
    @Environment(\.scenePhase) private var scenePhase
    @ObservedObject var draft: Draft
    @State private var preview = false
    @State private var exporting = false
    @State private var file: MarkdownFile?
    @State private var error: String?

    var body: some View {
        VStack(spacing: 0) {
            Picker("笔记模式", selection: $preview) {
                Text("编辑").tag(false)
                Text("预览").tag(true)
            }.pickerStyle(.segmented).padding(.horizontal).padding(.vertical, 8)
            Group {
                if preview {
                    MarkdownPreview(text: $draft.text)
                } else {
                    TextEditor(text: $draft.text)
                        .font(.body.monospaced())
                        .autocorrectionDisabled().textInputAutocapitalization(.never)
                        .padding(.horizontal, 14).accessibilityLabel("Markdown 正文")
                }
            }
            .animation(reduce ? nil : .easeInOut(duration: 0.16), value: preview)
            Divider()
            Text(draft.status).font(.caption).foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .trailing).padding(.horizontal).padding(.vertical, 6)
        }
        .navigationTitle(NoteFiles.shared.title(body: String(draft.text.prefix(128))))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button { file = MarkdownFile(draft.body); exporting = true } label: {
                    Label("导出 Markdown", systemImage: "square.and.arrow.up")
                }
            }
        }
        .fileExporter(isPresented: $exporting, document: file, contentType: MarkdownFile.markdown,
                      defaultFilename: NoteFiles.shared.fileName(name: NoteFiles.shared.title(body: String(draft.text.prefix(128))))) { result in
            if case .failure = result { error = "未能导出笔记。" }
            file = nil
        }
        .onChange(of: draft.text) { _ in draft.schedule(to: library.db) }
        .onChange(of: scenePhase) { phase in
            if phase != .active { Task { await draft.flush(to: library.db) } }
        }
        .onDisappear { library.finish(draft) }
        .report($error)
    }
}
