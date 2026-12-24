import SwiftUI

struct LicenseView: View {
    @State private var selection = 0
    @State private var face = BundledFont.wenKai
    @State private var sections: [String] = []

    var body: some View {
        let name = ["LICENSE", "THIRD-PARTY.txt", face.license][selection]
        VStack(spacing: 12) {
            Link("在 GitHub 查看源代码", destination: URL(string: "https://github.com/lyidle/leafnote-mobile")!)
            Segments("文件", [(0, "GNU GPL v3"), (1, "第三方声明"), (2, "字体许可")], selection: $selection)
                .padding(.horizontal)
            if selection == 2 {
                Segments("字体许可", BundledFont.allCases.map { ($0, $0.title) }, selection: $face)
                    .padding(.horizontal)
            }
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if selection == 2 {
                        Link(face.title + " Regular · SIL OFL 1.1", destination: face.source)
                    }
                    ForEach(sections.indices, id: \.self) { index in
                        Text(sections[index]).textSelection(.enabled).appFont(.callout)
                    }
                }.padding(.horizontal)
            }
            .id(name)
        }
        .appNavigationTitle("源代码与许可")
        .navigationBarTitleDisplayMode(.inline)
        .task(id: name) {
            if let url = Bundle.main.url(forResource: name, withExtension: nil),
               let text = try? String(contentsOf: url, encoding: .utf8) {
                sections = text.replacingOccurrences(of: "\r\n", with: "\n").components(separatedBy: "\n\n")
            } else {
                sections = ["无法读取许可文件，请在源码仓库查看。"]
            }
        }
    }
}
