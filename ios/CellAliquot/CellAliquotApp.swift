import SwiftUI

@main
struct CellAliquotApp: App {
    @StateObject private var model = AppModel()
    var body: some Scene {
        WindowGroup { RootView(model: model) }
    }
}

/// Picks the screen from the model; follows the phone's dark or light setting.
struct RootView: View {
    @Environment(\.colorScheme) private var scheme
    @ObservedObject var model: AppModel
    @State private var keyboardUp = false

    var body: some View {
        let c = scheme == .dark ? SheetColors.dark : SheetColors.light
        ZStack(alignment: .bottom) {
            c.ground.ignoresSafeArea()
            Group {
                switch model.screen {
                case .input:
                    InputView(model: model, showLabel: !keyboardUp)
                case .results:
                    if let r = model.result {
                        ResultsView(model: model, result: r, showLabel: !keyboardUp)
                    } else {
                        InputView(model: model, showLabel: !keyboardUp)
                    }
                case .settings:
                    SettingsView(model: model, showLabel: !keyboardUp)
                }
            }
            // Screens stop above the home indicator, so it never covers the bottom label;
            // only the foot of the label's letters runs past the edge (see BleedLabel).

            if let message = model.message {
                Text(message).font(.system(size: 15)).foregroundColor(c.ground)
                    .padding(.horizontal, 16).padding(.vertical, 12).background(c.ink)
                    .padding(.bottom, 40)
                    .task {
                        try? await Task.sleep(nanoseconds: 2_000_000_000)
                        model.message = nil
                    }
            }
        }
        .environment(\.sheet, c)
        .tint(c.ink)
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in keyboardUp = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in keyboardUp = false }
    }
}
