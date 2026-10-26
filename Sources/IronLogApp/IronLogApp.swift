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
            MainTabView()
                .environmentObject(appState)
        }
    }
}
