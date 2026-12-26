import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Android-parity 4-tab bar (`Today`, `History`, `Stats`, `More`) + raised 60pt circular center FAB
/// (`Start` `+` / `Resume` dumbbell with ring & shadow) + non-blocking active workout sheet.
public struct MainTabView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var summary: Workout? = nil

    public init() {}

    public var body: some View {
        ZStack(alignment: .bottom) {
            // Active tab content
            Group {
                switch appState.selectedTab {
                case .today:
                    TodayView()
                case .history:
                    HistoryView()
                case .stats:
                    StatsView()
                case .more:
                    SettingsView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(palette.background.ignoresSafeArea())

            // Custom 4-tab bar + raised center FAB
            VStack(spacing: 0) {
                if let active = appState.activeWorkout, !appState.presentingActiveWorkout, appState.selectedTab != .today {
                    resumeBanner(active)
                }
                tabBarWithFab
            }
        }
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .sheet(isPresented: $appState.showingStartSheet, onDismiss: { appState.sheetClosed() }) {
            StartSheet()
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .sheet(isPresented: $appState.showingRoutineEditor) {
            RoutineEditView(routineId: appState.editingRoutineId)
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .fullScreenCover(isPresented: $appState.presentingActiveWorkout, onDismiss: {
            appState.workoutScreenClosed()
            appState.syncIdleTimer()
            summary = appState.justFinished
            appState.justFinished = nil
        }) {
            ActiveWorkoutView()
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
        }
        .sheet(item: $summary, onDismiss: { appState.sheetClosed() }) { workout in
            NavigationStack {
                WorkoutSummaryView(workoutId: workout.id, isJustFinished: true)
            }
            .environmentObject(appState)
            .environment(\.ironLogPalette, palette)
        }
        .alert("You have a workout in progress", isPresented: $appState.showingAlreadyRunning) {
            Button("Open it") { appState.resumeActiveWorkout() }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Finish or discard \"\(appState.activeWorkout?.name ?? "Workout")\" before you start another one.")
        }
        .alert(
            appState.dataProblem?.title ?? "",
            isPresented: Binding(get: { appState.dataProblem != nil }, set: { if !$0 { appState.dataProblem = nil } }),
            presenting: appState.dataProblem
        ) { _ in
            Button("OK", role: .cancel) {}
        } message: { problem in
            Text(problem.message)
        }
    }

    private func resumeBanner(_ workout: Workout) -> some View {
        Button {
            appState.resumeActiveWorkout()
        } label: {
            HStack {
                EverySecond(countingFrom: workout.startedAt) { now in
                    Text("\(workout.name) · \(workout.runningTime(at: now))")
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .foregroundColor(palette.onPrimaryContainer)
                        .lineLimit(1)
                }
                Spacer()
                Text("Resume")
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(palette.primary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(palette.primaryContainer)
        }
        .buttonStyle(.plain)
    }

    private var tabBarWithFab: some View {
        ZStack(alignment: .bottom) {
            HStack(spacing: 0) {
                tabButton(.today, label: "Today", icon: "calendar")
                tabButton(.history, label: "History", icon: "clock.arrow.circlepath")
                Spacer().frame(width: 76)
                tabButton(.stats, label: "Stats", icon: "chart.xyaxis.line")
                tabButton(.more, label: "More", icon: "ellipsis")
            }
            .padding(.top, 8)
            .padding(.bottom, 6)
            .frame(maxWidth: .infinity)
            .background(
                palette.surfaceContainer
                    .overlay(alignment: .top) {
                        Rectangle()
                            .fill(palette.outlineVariant.opacity(0.6))
                            .frame(height: 0.5)
                    }
                    .ignoresSafeArea(edges: [.bottom, .horizontal])
            )

            // Raised 60pt center FAB
            centerFab
                .offset(y: -14)
        }
    }

    private func tabButton(_ tab: AppTab, label: String, icon: String) -> some View {
        let selected = appState.selectedTab == tab
        return Button {
            appState.selectedTab = tab
        } label: {
            VStack(spacing: 3) {
                ZStack {
                    if selected {
                        Capsule()
                            .fill(palette.secondaryContainer)
                            .frame(width: 52, height: 28)
                    }
                    Image(systemName: icon)
                        .font(.system(size: 18, weight: selected ? .semibold : .regular))
                        .foregroundColor(selected ? palette.onSecondaryContainer : palette.onSurfaceVariant)
                }
                .frame(height: 28)
                Text(label)
                    .font(.caption2.weight(selected ? .semibold : .regular))
                    .foregroundColor(selected ? palette.onSurface : palette.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var centerFab: some View {
        let inProgress = appState.activeWorkout != nil
        return Button {
            if inProgress {
                appState.resumeActiveWorkout()
            } else {
                appState.showingStartSheet = true
            }
        } label: {
            VStack(spacing: 2) {
                ZStack {
                    Circle()
                        .fill(palette.surfaceContainer)
                        .frame(width: 60, height: 60)
                        .overlay(Circle().stroke(palette.outlineVariant.opacity(0.5), lineWidth: 1))
                        .shadow(color: Color.black.opacity(0.24), radius: 7, x: 0, y: 4)
                    Circle()
                        .fill(palette.primary)
                        .frame(width: 52, height: 52)
                    Image(systemName: inProgress ? "dumbbell.fill" : "plus")
                        .font(.system(size: inProgress ? 20 : 26, weight: .bold))
                        .foregroundColor(palette.onPrimary)
                }
                Text(inProgress ? "Resume" : "Start")
                    .font(.caption2.weight(.bold))
                    .foregroundColor(inProgress ? palette.primary : palette.onSurface)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(inProgress ? "Resume workout" : "Choose a workout")
    }
}
