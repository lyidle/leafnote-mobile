import SwiftUI

struct LicenseView: View {
    @State private var selection = 0
    @State private var sections: [String] = []

    var body: some View {
        VStack(spacing: 12) {
            Link("在 GitHub 查看源代码", destination: URL(string: "https://github.com/lyidle/leafnote-mobile")!)
            Picker("文件", selection: $selection) {
                Text("GNU GPL v3").tag(0)
                Text("第三方声明").tag(1)
            }.pickerStyle(.segmented).padding(.horizontal)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    ForEach(sections.indices, id: \.self) { index in
                        Text(sections[index]).textSelection(.enabled).font(.callout)
                    }
                }.padding(.horizontal)
            }
            .id(selection)
        }
        .navigationTitle("源代码与许可")
        .navigationBarTitleDisplayMode(.inline)
        .task(id: selection) {
            let name = selection == 0 ? "LICENSE" : "THIRD-PARTY.txt"
            if let url = Bundle.main.url(forResource: name, withExtension: nil),
               let text = try? String(contentsOf: url, encoding: .utf8) {
                sections = text.replacingOccurrences(of: "\r\n", with: "\n").components(separatedBy: "\n\n")
            } else {
                sections = ["无法读取许可文件，请在源码仓库查看。"]
            }
        }
    }
}
