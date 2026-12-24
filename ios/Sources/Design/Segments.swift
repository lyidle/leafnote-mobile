import SwiftUI

struct Segments<Value: Hashable>: View {
    @Environment(\.accessibilityReduceMotion) private var reduce
    @Environment(\.isEnabled) private var enabled
    @Namespace private var slider
    @State private var hovered: Int?
    private let title: String
    private let options: [(Value, String)]
    @Binding private var selection: Value

    init(_ title: String, _ options: [(Value, String)], selection: Binding<Value>) {
        self.title = title
        self.options = options
        _selection = selection
    }

    var body: some View {
        HStack(spacing: 0) {
            ForEach(options.indices, id: \.self) { index in
                let option = options[index]
                let active = selection == option.0
                Button {
                    if !active { selection = option.0 }
                } label: {
                    Text(option.1)
                        .appFont(.subheadline)
                        .fontWeight(.medium)
                        .multilineTextAlignment(.center)
                        .lineLimit(nil)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 7).padding(.vertical, 9)
                        .frame(maxWidth: .infinity, minHeight: 44, maxHeight: .infinity)
                        .contentShape(Rectangle())
                }
                .buttonStyle(SegmentStyle(active: active, hovered: enabled && !active && hovered == index))
                .background {
                    if active {
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .fill(Color.accentInk)
                            .matchedGeometryEffect(id: "selection", in: slider)
                    }
                }
                .onHover { inside in
                    if inside { hovered = index }
                    else if hovered == index { hovered = nil }
                }
                .accessibilityAddTraits(active ? .isSelected : [])
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .padding(5)
        .overlay {
            RoundedRectangle(cornerRadius: 15, style: .continuous)
                .strokeBorder(Color(uiColor: .separator), lineWidth: 1)
                .allowsHitTesting(false)
        }
        .opacity(enabled ? 1 : 0.64)
        .animation(reduce ? nil : .easeInOut(duration: 0.22), value: selection)
        .accessibilityElement(children: .contain)
        .accessibilityLabel(title)
    }
}

private struct SegmentStyle: ButtonStyle {
    let active: Bool
    let hovered: Bool

    func makeBody(configuration: Configuration) -> some View {
        let ink = active ? Color(uiColor: .systemBackground) : Color.accentInk
        configuration.label
            .foregroundStyle(active || hovered ? ink : Color.primary)
            .background {
                RoundedRectangle(cornerRadius: 10, style: .continuous)
                    .fill(ink.opacity(configuration.isPressed ? 0.25 : hovered ? 0.16 : 0))
            }
    }
}
