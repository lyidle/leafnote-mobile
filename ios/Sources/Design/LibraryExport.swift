import SwiftUI
import UIKit

@MainActor
struct LibraryExport: ViewModifier {
    @Binding var confirming: Bool
    @Binding var notice: String?
    @Binding var error: String?
    let title: LocalizedStringKey
    let detail: LocalizedStringKey
    let prepare: @MainActor () async throws -> LibraryArchive
    let success: (Int) -> String
    @State private var job: Task<Void, Never>?
    @State private var archive: LibraryArchive?
    @State private var result = SaveResult.cancelled

    func body(content: Content) -> some View {
        content
            .disabled(job != nil)
            .accessibilityHidden(job != nil)
            .overlay {
                if let job {
                    ZStack {
                        Color.black.opacity(0.25).ignoresSafeArea()
                        VStack(spacing: 16) {
                            ProgressView("正在准备导出文件")
                            Button("取消", role: .cancel) { job.cancel() }.buttonStyle(.bordered)
                        }
                        .padding(24)
                        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
                        .accessibilityAction(.escape) { job.cancel() }
                    }
                }
            }
            .alert(title, isPresented: $confirming) {
                Button("选择位置") { start() }
                Button("取消", role: .cancel) {}
            } message: { Text(detail) }
            .sheet(item: $archive, onDismiss: finish) { file in
                ArchivePicker(file: file) { outcome in
                    result = outcome
                    archive = nil
                }
            }
            .onDisappear { job?.cancel() }
    }

    private func start() {
        guard job == nil, archive == nil else { return }
        job = Task {
            defer { job = nil }
            do {
                let file = try await prepare()
                try Task.checkCancellation()
                result = .cancelled
                archive = file
            } catch is CancellationError {
                notice = "已取消导出"
            } catch CocoaError.fileReadTooLarge {
                self.error = "资料清单超过 32 MiB，无法导出。"
            } catch {
                self.error = "无法导出，请检查资料是否完整以及设备剩余空间。"
            }
        }
    }

    private func finish() {
        switch result {
        case .saved(let count): notice = success(count)
        case .cancelled: notice = "已取消导出"
        case .failed: error = "无法保存，请检查空间和文件权限。"
        }
    }
}

private enum SaveResult { case saved(Int), cancelled, failed }

/// Hand Files the completed URL rather than loading the ZIP into a FileDocument.
private struct ArchivePicker: UIViewControllerRepresentable {
    let file: LibraryArchive
    let finish: (SaveResult) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(file, finish) }

    func makeUIViewController(context: Context) -> UIDocumentPickerViewController {
        let picker = UIDocumentPickerViewController(forExporting: [file.url], asCopy: true)
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIDocumentPickerViewController, context: Context) {}

    static func dismantleUIViewController(_ picker: UIDocumentPickerViewController, coordinator: Coordinator) {
        picker.delegate = nil
        coordinator.file.discard()
    }

    final class Coordinator: NSObject, UIDocumentPickerDelegate {
        let file: LibraryArchive
        let finish: (SaveResult) -> Void
        init(_ file: LibraryArchive, _ finish: @escaping (SaveResult) -> Void) {
            self.file = file
            self.finish = finish
        }

        func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) { finish(.cancelled) }
        func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
            finish(urls.isEmpty ? .failed : .saved(file.count))
        }
    }
}
