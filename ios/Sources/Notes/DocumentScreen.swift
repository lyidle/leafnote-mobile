import SwiftUI
import LeafCore

struct DocumentScreen: View {
    @EnvironmentObject private var library: Notebook
    @Environment(\.accessibilityReduceMotion) private var reduce
    @Environment(\.scenePhase) private var scenePhase
    @ObservedObject var draft: Draft
    @State private var preview = false
    @State private var composing = false
    @State private var finding = false
    @State private var exporting = false
    @State private var file: MarkdownFile?
    @State private var error: String?

    var body: some View {
        VStack(spacing: 0) {
            Segments("笔记模式", [(false, "编辑"), (true, "预览")], selection: $preview)
                .padding(.horizontal).padding(.vertical, 6).disabled(composing)
            Group {
                if preview {
                    MarkdownPreview(text: Binding(get: { draft.text }, set: {
                        draft.edit(EditSnapshot(text: $0, selection: draft.selection))
                    }))
                } else {
                    NoteEditor(draft: draft, composing: $composing, finding: $finding)
                        .overlay(alignment: .topLeading) {
                            if draft.text.isEmpty && !composing {
                                Text("写点什么…").appFont(.body).foregroundStyle(.tertiary)
                                    .padding(.leading, 19).padding(.top, 14).allowsHitTesting(false)
                            }
                        }
                }
            }
            .animation(reduce ? nil : .easeInOut(duration: 0.16), value: preview)
            Divider()
            if !preview {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 4) {
                        ForEach(Markup.allCases, id: \.self) { tool in
                            Button { draft.apply(tool) } label: {
                                Image(systemName: tool.symbol).frame(width: 44, height: 44)
                            }.accessibilityLabel(tool.rawValue)
                        }
                    }.padding(.horizontal, 12)
                }.fixedSize(horizontal: false, vertical: true).disabled(composing)
            }
            Button { Task { await draft.flush(to: library.db) } } label: {
                Text(draft.status).appFont(.caption).foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .trailing).padding(.horizontal).padding(.vertical, 6)
            }.accessibilityHint("立即保存")
        }
        .appNavigationTitle(NoteFiles.shared.title(body: String(draft.text.prefix(128))))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .navigationBarTrailing) {
                Button { draft.step(forward: false) } label: {
                    Label("撤销", systemImage: "arrow.uturn.backward")
                }.disabled(!draft.history.canUndo || composing)
                Button { draft.step(forward: true) } label: {
                    Label("重做", systemImage: "arrow.uturn.forward")
                }.disabled(!draft.history.canRedo || composing)
                Button {
                    preview = false
                    finding = true
                } label: {
                    Label("笔记内查找", systemImage: "magnifyingglass")
                }.disabled(draft.text.isEmpty || composing)
                Button { file = MarkdownFile(draft.body); exporting = true } label: {
                    Label("导出 Markdown", systemImage: "square.and.arrow.up")
                }.disabled(composing)
            }
        }
        .fileExporter(isPresented: $exporting, document: file, contentType: MarkdownFile.markdown,
                      defaultFilename: NoteFiles.shared.fileName(name: NoteFiles.shared.title(body: String(draft.text.prefix(128))))) { result in
            if case .failure = result { error = "未能导出笔记。" }
            file = nil
        }
        .onChange(of: draft.revision) { _ in draft.schedule(to: library.db) }
        .onChange(of: scenePhase) { phase in
            if phase != .active { Task { await draft.flush(to: library.db) } }
        }
        .onDisappear { library.finish(draft) }
        .report($error)
    }
}
