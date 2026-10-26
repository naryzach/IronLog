import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct MainTabView: View {
    @EnvironmentObject var state: AppState
    @State private var selectedTab: Int = 0

    public init() {}

    public var body: some View {
        TabView(selection: $selectedTab) {
            HomeWorkoutsView()
                .tabItem {
                    Label("Workout", systemImage: "figure.strengthtraining.traditional")
                }
                .tag(0)

            HistoryView()
                .tabItem {
                    Label("History", systemImage: "calendar")
                }
                .tag(1)

            ExercisesView()
                .tabItem {
                    Label("Exercises", systemImage: "dumbbell.fill")
                }
                .tag(2)

            StatsView()
                .tabItem {
                    Label("Stats", systemImage: "chart.bar.fill")
                }
                .tag(3)

            SettingsView()
                .tabItem {
                    Label("Settings", systemImage: "gearshape.fill")
                }
                .tag(4)
        }
        .fullScreenCover(isPresented: Binding(
            get: { state.activeWorkout != nil },
            set: { if !$0 { state.activeWorkout = nil } }
        )) {
            ActiveWorkoutView()
        }
        .sheet(isPresented: $state.showingPlateCalculator) {
            PlateCalculatorSheet(targetWeight: state.plateCalculatorTarget)
        }
    }
}
