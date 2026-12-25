import SwiftUI

struct Shelf: View {
    @EnvironmentObject private var library: Notebook
    @Environment(\.accessibilityReduceMotion) private var reduce
    @Environment(\.dynamicTypeSize) private var size
    @State private var importing = false
    @State private var exporting = false
    @State private var groups = false
    @State private var removal: Removal?
    @AppStorage("cards") private var cards = true

    var body: some View {
        NavigationStack(path: $library.path) {
            VStack(spacing: 12) {
                if library.selecting {
                    SelectionBar(removal: $removal).padding(.horizontal)
                } else {
                    header.padding(.horizontal)
                    search.padding(.horizontal)
                }
                content.frame(maxWidth: .infinity, maxHeight: .infinity)
                    .disabled(library.refreshing)
            }
            .animation(reduce ? nil : .easeInOut(duration: 0.16), value: library.selecting)
            .disabled(library.changing || library.opening)
            .overlay(alignment: .top) {
                if library.changing || library.opening { ProgressView().accessibilityLabel("正在处理笔记") }
            }
            .padding(.top, 8)
            .background(Color(uiColor: .systemGroupedBackground))
            .overlay(alignment: .bottomTrailing) {
                if !library.selecting {
                    Button { library.open() } label: {
                        Image(systemName: "plus").font(.system(size: 25, weight: .medium))
                            .foregroundStyle(Color(uiColor: .systemBackground))
                            .frame(width: 58, height: 58).background(Color.accentInk, in: Circle())
                            .shadow(color: .black.opacity(0.15), radius: 6, y: 4)
                    }.accessibilityLabel("新建笔记").disabled(library.opening || library.changing).padding(20)
                }
            }
            .overlay(alignment: .bottom) {
                if let notice = library.notice {
                    Text(verbatim: notice).appFont(.subheadline).padding(.horizontal, 16).padding(.vertical, 10)
                        .background(.regularMaterial, in: Capsule()).padding(.bottom, 28)
                        .allowsHitTesting(false)
                        .task(id: notice) {
                            do { try await Task.sleep(nanoseconds: 1_600_000_000) } catch { return }
                            if library.notice == notice { library.notice = nil }
                        }
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: Notebook.Screen.self) { screen in
                switch screen {
                case .settings: SettingsScreen()
                case .plugins: PluginScreen()
                case .document(let id):
                    if let draft = library.drafts[id] { DocumentScreen(draft: draft) }
                }
            }
            .sheet(isPresented: $groups) { GroupPanel().presentationDetents([.medium, .large]) }
            .fileImporter(isPresented: $importing, allowedContentTypes: MarkdownFile.readableContentTypes,
                          allowsMultipleSelection: true) { result in
                switch result {
                case .success(let urls): library.importFiles(urls)
                case .failure: library.error = "无法访问所选文件。"
                }
            }
            .confirmationDialog(removal?.question ?? "", isPresented: Binding(get: { removal != nil },
                                set: { if !$0 { removal = nil } }), titleVisibility: .visible, presenting: removal) { item in
                Button("永久删除", role: .destructive) { library.change(item.ids, .delete) }
                Button("取消", role: .cancel) {}
            } message: { _ in
                Text("此操作无法撤销。")
            }
        }
        .modifier(LibraryExport(
            confirming: $exporting, notice: $library.notice, error: $library.error, title: "导出笔记库",
            detail: "所有分组的笔记将保存为 ZIP 内的 Markdown 文件，附带分组和置顶信息。解压后可以在电脑上打开笔记文件夹。",
            prepare: { try await library.db.exportLibrary() },
            success: { "已导出 \($0) 篇 Markdown 笔记" }
        ))
        .report($library.error)
    }

    private var header: some View {
        HStack(spacing: 4) {
            Button { groups = true } label: {
                HStack(spacing: 6) {
                    Text(verbatim: library.summary.name(library.scope)).appFont(.largeTitle).bold()
                        .lineLimit(1).minimumScaleFactor(0.65).accessibilityAddTraits(.isHeader)
                    Image(systemName: "chevron.down").font(.subheadline.bold()).foregroundStyle(.secondary)
                }
            }.accessibilityHint("打开笔记分组")
            Spacer(minLength: 0)
            Button { cards.toggle() } label: {
                Image(systemName: cards ? "list.bullet" : "square.grid.2x2").frame(width: 44, height: 44)
            }.accessibilityLabel(cards ? "列表视图" : "卡片视图")
            Menu {
                Button { library.beginSelection() } label: { Label("多选", systemImage: "checkmark.circle") }
                    .disabled(!library.canOrganize)
                Picker("排序", selection: $library.order) {
                    ForEach(NoteOrder.allCases, id: \.self) { order in
                        Text(order.rawValue).tag(order)
                    }
                }.pickerStyle(.inline)
                Button { importing = true } label: { Label("导入文件", systemImage: "square.and.arrow.down") }
                Button {
                    if library.drafts.isEmpty { exporting = true }
                    else { library.error = "还有未保存的笔记，请先保存后再导出。" }
                } label: { Label("导出笔记库", systemImage: "square.and.arrow.up") }
                    .disabled(library.loading)
                Button { library.path.append(.plugins) } label: { Label("插件模板", systemImage: "puzzlepiece.extension") }
                Button { library.path.append(.settings) } label: { Label("设置", systemImage: "gearshape") }
            } label: {
                Image(systemName: "ellipsis.circle").frame(width: 44, height: 44)
            }.accessibilityLabel("更多操作")
        }.buttonStyle(.plain)
    }

    private var search: some View {
        HStack {
            Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
            TextField("搜索标题或正文", text: $library.query).submitLabel(.search).autocorrectionDisabled()
            if !library.query.isEmpty {
                Button { library.query = "" } label: {
                    Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                }.accessibilityLabel("清空搜索")
            }
        }
        .padding(.horizontal, 14).frame(minHeight: 44)
        .background(Color(uiColor: .secondarySystemGroupedBackground), in: Capsule())
    }

    @ViewBuilder private var content: some View {
        if library.loading { ProgressView() }
        else if library.rows.isEmpty {
            ScrollView {
                if !library.query.isEmpty {
                    EmptyState(symbol: "magnifyingglass", title: "没有匹配的笔记", detail: "换个关键词试试。")
                } else {
                    EmptyState(symbol: "doc.text", title: "写下第一篇笔记", detail: "点右下角加号，或导入 Markdown 文件。")
                    Button("导入文件") { importing = true }.buttonStyle(.bordered)
                }
            }.scrollDismissesKeyboard(.immediately)
        } else {
            GeometryReader { proxy in
                let count = cards && !size.isAccessibilitySize ? min(2, max(1, Int(proxy.size.width / 158))) : 1
                ScrollView {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12, alignment: .top), count: count),
                              spacing: 12) {
                        ForEach(library.rows) { row in
                            note(row).padding(14)
                                .background(library.selected.contains(row.id) ? Color.accentInk.opacity(0.12) :
                                                Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16))
                                .contextMenu { if !library.selecting { actions(row) } }
                        }
                    }.padding(.horizontal).padding(.bottom, library.selecting ? 20 : 96)
                }
                .scrollDismissesKeyboard(.immediately)
                .animation(reduce ? nil : .easeInOut(duration: 0.18), value: cards)
            }
        }
    }

    private func note(_ row: NoteRow) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Button {
                if library.selecting { library.toggle(row.id) }
                else { library.open(row.id) }
            } label: {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 5) {
                        if row.pinned {
                            Image(systemName: "pin.fill").font(.caption).foregroundStyle(Color.accentInk)
                                .accessibilityLabel("已置顶")
                        }
                        Text(verbatim: row.title).appFont(.headline).lineLimit(cards ? 2 : 1)
                    }
                    if !row.excerpt.isEmpty {
                        Text(verbatim: row.excerpt).appFont(.subheadline).foregroundStyle(.secondary).lineLimit(cards ? 3 : 2)
                    }
                }.frame(maxWidth: .infinity, minHeight: cards ? 92 : 36, alignment: .topLeading).contentShape(Rectangle())
            }.buttonStyle(.plain)
            HStack(spacing: 0) {
                Text(row.modified.formatted(date: .numeric, time: .omitted)).appFont(.caption).lineLimit(1)
                    .minimumScaleFactor(0.8).foregroundStyle(.secondary)
                Spacer(minLength: 0)
                if library.selecting {
                    let selected = library.selected.contains(row.id)
                    Button { library.toggle(row.id) } label: {
                        Image(systemName: selected ? "checkmark.circle.fill" : "circle").frame(width: 44, height: 44)
                    }.accessibilityLabel(selected ? "取消选择" : "选择").padding(.trailing, -10)
                } else {
                    Menu { actions(row) } label: {
                        Image(systemName: "ellipsis").frame(width: 44, height: 44).contentShape(Rectangle())
                    }.accessibilityLabel("笔记操作").padding(.trailing, -10)
                }
            }.padding(.bottom, -10)
        }
    }

    @ViewBuilder private func actions(_ row: NoteRow) -> some View {
        Button("多选") { library.beginSelection(row.id) }
        Button(row.pinned ? "取消置顶" : "置顶") { library.change([row.id], .pin) }
        Button("创建副本") { library.change([row.id], .duplicate) }
        Menu("移到分组") {
            Button("未分类") { library.change([row.id], .move("")) }.disabled(row.groupID.isEmpty)
            ForEach(library.summary.groups) { group in
                Button(group.name) { library.change([row.id], .move(group.id)) }.disabled(group.id == row.groupID)
            }
            Button("管理分组") { groups = true }
        }
        Button("永久删除", role: .destructive) { removal = Removal(ids: [row.id], title: row.title) }
    }
}
