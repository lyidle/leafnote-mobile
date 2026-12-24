import SwiftUI

struct GroupPanel: View {
    @EnvironmentObject private var library: Notebook
    @Environment(\.dismiss) private var dismiss
    @State private var editing = false
    @State private var target: NoteGroup?
    @State private var deleting = false
    @State private var name = ""
    @State private var error: String?

    var body: some View {
        NavigationStack {
            List {
                choice(.all, "tray.full", library.summary.total)
                choice(.unfiled, "tray", library.summary.unfiled)
                Section("我的分组") {
                    ForEach(library.summary.groups) { group in
                        HStack {
                            choice(.group(group.id), "folder", group.count)
                            Menu {
                                Button("重命名") { edit(group) }
                                Button("删除分组", role: .destructive) { target = group; deleting = true }
                            } label: {
                                Image(systemName: "ellipsis").frame(width: 44, height: 44)
                            }.accessibilityLabel("管理" + group.name)
                        }
                    }
                    Button { edit(nil) } label: { Label("新建分组", systemImage: "folder.badge.plus") }
                }
                Section { choice(.trash, "trash", library.summary.trash) }
            }
            .appNavigationTitle("笔记分组").navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("完成") { dismiss() } }
            }
            .alert(target == nil ? "新建分组" : "重命名", isPresented: $editing) {
                TextField("分组名称", text: $name)
                Button("取消", role: .cancel) {}
                Button("保存") { save(target?.id, name) }
            }
            .confirmationDialog("删除「\(target?.name ?? "")」？", isPresented: $deleting, titleVisibility: .visible) {
                Button("删除分组", role: .destructive) { if let target { remove(target.id) } }
                Button("取消", role: .cancel) {}
            } message: { Text("保留所有笔记，移至未分类。回收站里的笔记仍可恢复。") }
            .report($error)
        }
    }

    private func choice(_ scope: ShelfScope, _ icon: String, _ count: Int) -> some View {
        Button {
            library.select(scope)
            dismiss()
        } label: {
            HStack {
                Image(systemName: icon).frame(width: 26)
                Text(verbatim: library.summary.name(scope)).lineLimit(2).foregroundStyle(.primary)
                Spacer()
                if scope == library.scope { Image(systemName: "checkmark") }
                Text("\(count)").foregroundStyle(.secondary)
            }.frame(minHeight: 40).contentShape(Rectangle())
        }.buttonStyle(.borderless)
    }

    private func edit(_ group: NoteGroup?) {
        target = group
        name = group?.name ?? ""
        editing = true
    }

    private func save(_ id: String?, _ value: String) {
        Task {
            do {
                let key = try await library.db.saveGroup(id: id, name: value)
                if id == nil { library.select(.group(key)); dismiss() }
                else { library.refresh() }
            } catch NoteTable.Failure.invalidName {
                self.error = "请输入 1 到 64 个字符，避免重名、保留名称和文件名禁用符号。"
            } catch { self.error = "分组保存失败。" }
        }
    }

    private func remove(_ id: String) {
        Task {
            do {
                try await library.db.removeGroup(id)
                if library.scope == .group(id) { library.select(.unfiled) }
                else { library.refresh() }
            } catch { self.error = "分组删除失败。" }
        }
    }
}
