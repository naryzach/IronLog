import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

@main
public struct IronLogApp: App {
    @StateObject private var appState = AppState()

    public init() {}

    public var body: some Scene {
        WindowGroup {
            IronLogRootView()
                .environmentObject(appState)
        }
    }
}

private struct IronLogRootView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.colorScheme) private var systemScheme

    private var preferredScheme: ColorScheme? {
        switch appState.settings.theme {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }

    var body: some View {
        let palette = IronLogPalette.build(settings: appState.settings, systemColorScheme: systemScheme)
        MainTabView()
            .environment(\.ironLogPalette, palette)
            .tint(palette.primary)
            .preferredColorScheme(preferredScheme)
    }
}
