import SwiftUI
import UIKit

extension View {
    func appNavigationTitle(_ title: String) -> some View {
        appFont(.body)
            .navigationTitle(title)
            .background(NavigationFonts().frame(width: 0, height: 0))
    }
}

// SwiftUI's font environment does not style native navigation titles or the search field.
// Limit UIKit changes to the visible screen's text, leaving bar buttons and symbols alone.
private struct NavigationFonts: UIViewControllerRepresentable {
    @EnvironmentObject private var fonts: FontSettings

    func makeUIViewController(context: Context) -> Controller { Controller() }

    func updateUIViewController(_ controller: Controller, context: Context) {
        controller.name = fonts.selected[.app]?.name
        controller.apply()
    }

    final class Controller: UIViewController {
        var name: String?

        override func viewDidAppear(_ animated: Bool) {
            super.viewDidAppear(animated)
            apply()
        }

        func apply() {
            guard let name, let bar = navigationController?.navigationBar,
                  let visible = navigationController?.topViewController?.viewIfLoaded,
                  let view = viewIfLoaded, view.isDescendant(of: visible) else { return }

            func font(_ style: UIFont.TextStyle) -> UIFont? {
                UIFont(name: name, size: UIFont.preferredFont(forTextStyle: style, compatibleWith: traitCollection).pointSize)
            }

            if let title = font(.headline), (bar.titleTextAttributes?[.font] as? UIFont) != title {
                var attributes = bar.titleTextAttributes ?? [:]
                attributes[.font] = title
                bar.titleTextAttributes = attributes
            }
            if let large = font(.largeTitle), (bar.largeTitleTextAttributes?[.font] as? UIFont) != large {
                var attributes = bar.largeTitleTextAttributes ?? [:]
                attributes[.font] = large
                bar.largeTitleTextAttributes = attributes
            }
            if let field = bar.topItem?.searchController?.searchBar.searchTextField,
               let body = font(.body), field.font != body {
                field.font = body
            }
        }
    }
}
