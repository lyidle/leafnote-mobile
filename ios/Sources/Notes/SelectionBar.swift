import SwiftUI

/// Keep the exact targets displayed in the confirmation, even when the list refreshes.
struct Removal {
    let ids: Set<Int64>
    let title: String?

    var question: String {
        let subject = title.map { "「\($0)」" } ?? "\(ids.count) 篇笔记"
        return "永久删除\(subject)？"
    }
}

struct SelectionBar: View {
    @EnvironmentObject private var library: Notebook
    @Binding var removal: Removal?

    var body: some View {
        VStack(spacing: 4) {
            HStack {
                Button("取消") { library.endSelection() }.frame(minHeight: 44)
                Spacer()
                Text("已选 \(library.selected.count) / \(library.rows.count)").appFont(.headline)
                    .lineLimit(1).minimumScaleFactor(0.7)
                Spacer()
                Button(library.selected.count == library.rows.count ? "取消全选" : "全选") {
                    library.toggleAll()
                }.frame(minHeight: 44).accessibilityHint("仅限当前筛选结果")
            }
            HStack(spacing: 12) {
                Menu {
                    Button("未分类") { library.change(library.selected, .move("")) }
                    ForEach(library.summary.groups) { group in
                        Button(group.name) { library.change(library.selected, .move(group.id)) }
                    }
                } label: { Label("移到分组", systemImage: "folder") }
                Spacer(minLength: 0)
                Button(role: .destructive) {
                    let ids = library.selected
                    let title = ids.count == 1 ? library.rows.first(where: { ids.contains($0.id) })?.title : nil
                    removal = Removal(ids: ids, title: title)
                } label: {
                    Label("永久删除", systemImage: "trash")
                }
            }
            .buttonStyle(.bordered).appFont(.subheadline).frame(minHeight: 44)
            .disabled(library.selected.isEmpty)
        }
        .disabled(!library.canOrganize)
    }
}
