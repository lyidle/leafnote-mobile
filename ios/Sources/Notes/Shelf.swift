import SwiftUI

struct Shelf: View {
    @EnvironmentObject private var library: Notebook
    @State private var importing = false
    @State private var purge: NoteRow?
    @AppStorage("cards") private var cards = false
    @Environment(\.accessibilityReduceMotion) private var reduce

    var body: some View {
        NavigationStack(path: $library.path) {
            Group {
                if library.loading { ProgressView() }
                else if library.rows.isEmpty { empty }
                else if cards {
                    ScrollView {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 160), spacing: 12)], spacing: 12) {
                            ForEach(library.rows) { row in
                                note(row)
                                    .padding(14)
                                    .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14))
                            }
                        }.padding(16)
                    }.background(Color(uiColor: .systemGroupedBackground))
                } else {
                    List(library.rows) { row in
                        note(row).swipeActions { actions(row) }
                    }.listStyle(.plain)
                }
            }
            .animation(reduce ? nil : .easeInOut(duration: 0.18), value: cards)
            .appNavigationTitle(library.trash ? "回收站" : "我的笔记")
            .searchable(text: $library.query, prompt: "搜索笔记")
            .navigationDestination(for: Notebook.Screen.self) { screen in
                switch screen {
                case .document(let id):
                    if let draft = library.drafts[id] { DocumentScreen(draft: draft) }
                }
            }
            .toolbar { tools }
            .fileImporter(isPresented: $importing, allowedContentTypes: MarkdownFile.readableContentTypes) { result in
                switch result {
                case .success(let url): library.open(file: url)
                case .failure: library.error = "无法访问所选文件。"
                }
            }
            .confirmationDialog("确定永久删除？", isPresented: Binding(get: { purge != nil },
                                set: { if !$0 { purge = nil } }), titleVisibility: .visible, presenting: purge) { row in
                Button("删除「\(row.title)」", role: .destructive) { library.change(row, .purge) }
                Button("取消", role: .cancel) {}
            }
        }.report($library.error)
    }

    private var empty: some View {
        VStack {
            if !library.query.isEmpty {
                EmptyState(symbol: "magnifyingglass", title: "没有匹配的笔记", detail: "换个关键词试试。")
            } else if library.trash {
                EmptyState(symbol: "trash", title: "回收站为空", detail: "删除的笔记会保留在这里。")
            } else {
                EmptyState(symbol: "doc.text", title: "写下第一篇笔记", detail: "从空白页开始，或导入已有的 Markdown 文件。")
                Button("新建笔记") { library.open() }.buttonStyle(.borderedProminent)
                Button("导入文件") { importing = true }.padding(.top, 4)
            }
        }
    }

    private func note(_ row: NoteRow) -> some View {
        Button {
            if library.trash { library.change(row, .restore) }
            else { library.open(row.id) }
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    if row.pinned { Image(systemName: "pin.fill").foregroundStyle(Color.accentInk) }
                    Text(verbatim: row.title).appFont(.headline).lineLimit(1)
                }
                if !row.excerpt.isEmpty {
                    Text(verbatim: row.excerpt).foregroundStyle(.secondary).lineLimit(cards ? 3 : 2)
                }
                HStack {
                    Text(row.modified, style: .date)
                    if library.trash { Text("点按恢复") }
                }.appFont(.caption).foregroundStyle(.secondary)
            }.frame(maxWidth: .infinity, minHeight: cards ? 122 : 58, alignment: .topLeading)
                .padding(.vertical, 5).contentShape(Rectangle())
        }.buttonStyle(.plain).contextMenu { actions(row) }
    }

    @ViewBuilder private func actions(_ row: NoteRow) -> some View {
        if library.trash {
            Button("恢复") { library.change(row, .restore) }
            Button("永久删除", role: .destructive) { purge = row }
        } else {
            Button("移到回收站", role: .destructive) { library.change(row, .trash) }
            Button(row.pinned ? "取消置顶" : "置顶") { library.change(row, .pin) }.tint(.indigo)
        }
    }

    @ToolbarContentBuilder private var tools: some ToolbarContent {
        ToolbarItem(placement: .navigationBarLeading) {
            Menu {
                Button(library.trash ? "我的笔记" : "回收站") { library.query = ""; library.trash.toggle() }
                Button(cards ? "列表视图" : "卡片视图") { cards.toggle() }
                Button("导入文件") { importing = true }
            } label: { Label("笔记操作", systemImage: "ellipsis.circle") }
        }
        ToolbarItemGroup(placement: .navigationBarTrailing) {
            NavigationLink { SettingsScreen() } label: { Label("设置", systemImage: "gearshape") }
            Button { library.open() } label: { Label("新建笔记", systemImage: "square.and.pencil") }
                .disabled(library.opening)
        }
    }
}
