import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct TodayView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @State private var selectedWorkoutForSummary: Workout? = nil

    public init() {}

    private var greeting: String {
        let h = Calendar.current.component(.hour, from: Date())
        if h < 12 { return "Good morning" }
        if h < 18 { return "Good afternoon" }
        return "Good evening"
    }

    private struct NextUpInfo {
        let routine: Routine
        let exerciseNames: [String]
        let lastDone: Date?
    }

    private var nextUp: NextUpInfo? {
        let exMap = appState.exercisesById
        let finished = appState.finishedWorkouts
        let candidates = appState.routines.filter { !$0.exercises.isEmpty }
        guard !candidates.isEmpty else { return nil }

        let scored: [(Routine, Int64?)] = candidates.map { r in
            let last = finished
                .filter { $0.routineId == r.id || $0.name.caseInsensitiveCompare(r.name) == .orderedSame }
                .map(\.startedAt)
                .max()
            return (r, last)
        }

        let best = scored.min { a, b in
            let ta = a.1 ?? Int64.min
            let tb = b.1 ?? Int64.min
            if ta != tb { return ta < tb }
            return a.0.name.lowercased() < b.0.name.lowercased()
        }

        guard let (routine, lastMs) = best else { return nil }
        let names = routine.orderedExercises.map { exMap[$0.exerciseId]?.displayName ?? "Unknown exercise" }
        let lastDate = lastMs.map { Date(timeIntervalSince1970: Double($0) / 1000.0) }
        return NextUpInfo(routine: routine, exerciseNames: names, lastDone: lastDate)
    }

    private func agoText(_ date: Date?) -> String {
        guard let date = date else { return "Not done yet" }
        let cal = Calendar.current
        let days = cal.dateComponents([.day], from: cal.startOfDay(for: date), to: cal.startOfDay(for: Date())).day ?? 0
        if days <= 0 { return "Done today" }
        if days == 1 { return "Last done yesterday" }
        return "Last done \(days) days ago"
    }

    private struct DayDot: Identifiable {
        let id: Int
        let date: Date
        let trained: Bool
        let isToday: Bool
    }

    private var weekDots: [DayDot] {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let start = Analytics.weekStart(for: today, firstWeekday: appState.settings.weekStart.firstWeekday, calendar: cal)
        let trainedDays = Set(appState.finishedWorkouts.map {
            cal.startOfDay(for: Date(timeIntervalSince1970: Double($0.startedAt) / 1000.0))
        })
        return (0..<7).compactMap { i in
            guard let d = cal.date(byAdding: .day, value: i, to: start) else { return nil }
            return DayDot(id: i, date: d, trained: trainedDays.contains(d), isToday: cal.isDate(d, inSameDayAs: today))
        }
    }

    public var body: some View {
        let overview = Analytics.overview(
            records: appState.allSetRecords,
            firstWeekday: appState.settings.weekStart.firstWeekday,
            formula: appState.settings.oneRmFormula
        )
        let thisWeek = overview.weeks.last
        let recent = Array(appState.finishedWorkouts.prefix(3))

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    // Greeting + date
                    VStack(alignment: .leading, spacing: 2) {
                        Text(greeting)
                            .font(.title2.weight(.bold))
                            .foregroundColor(palette.onSurface)
                        Text(Fmt.todayHeader())
                            .font(.subheadline)
                            .foregroundColor(palette.onSurfaceVariant)
                    }
                    .padding(.top, 8)

                    // Hero card: In Progress / Next Up / Ready
                    if let active = appState.activeWorkout {
                        inProgressCard(active)
                    } else if let n = nextUp {
                        nextUpCard(n)
                    } else {
                        readyCard
                    }

                    // 7-day strip + weekly streak
                    AppCard {
                        VStack(alignment: .leading, spacing: 12) {
                            HStack {
                                ForEach(weekDots) { dot in
                                    dayCircle(dot)
                                    if dot.id < 6 { Spacer() }
                                }
                            }
                            HStack(spacing: 6) {
                                Image(systemName: "flame.fill")
                                    .font(.subheadline)
                                    .foregroundColor(palette.primary)
                                let streakText = overview.currentStreakWeeks > 1 ? " · \(overview.currentStreakWeeks) week streak" : ""
                                Text("\(WeightFormatter.count(thisWeek?.workouts ?? 0, "workout")) this week\(streakText)")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundColor(palette.onSurface)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 14)
                    }

                    // 2-up Weekly Volume & Sets
                    HStack(spacing: 8) {
                        StatTile("Volume this week", value: WeightFormatter.formatVolume(thisWeek?.volumeKg ?? 0, unit: appState.weightUnit))
                        StatTile("Sets this week", value: "\(thisWeek?.sets ?? 0)")
                    }

                    // Recent 3 workouts
                    if !recent.isEmpty {
                        SectionTitle("Recent")
                        ForEach(recent) { w in
                            Button {
                                selectedWorkoutForSummary = w
                            } label: {
                                recentWorkoutRow(w)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 120)
            }
            .background(palette.background.ignoresSafeArea())
            .navigationBarHidden(true)
            .compatNavigationDestination(item: $selectedWorkoutForSummary) { w in
                WorkoutSummaryView(workoutId: w.id)
            }
        }
    }

    private func inProgressCard(_ active: Workout) -> some View {
        Button {
            appState.resumeActiveWorkout()
        } label: {
            AppCard(containerColor: palette.primaryContainer) {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("In progress")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.onPrimaryContainer)
                        Text(active.name)
                            .font(.title3.weight(.bold))
                            .foregroundColor(palette.onPrimaryContainer)
                            .lineLimit(1)
                        EverySecond(countingFrom: active.startedAt) { now in
                            Text(active.runningTime(at: now))
                                .font(.subheadline.monospacedDigit())
                                .foregroundColor(palette.onPrimaryContainer)
                        }
                    }
                    Spacer()
                    Text("Resume")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(palette.onPrimary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(palette.primary)
                        .clipShape(Capsule())
                }
                .padding(16)
            }
        }
        .buttonStyle(.plain)
    }

    private func nextUpCard(_ n: NextUpInfo) -> some View {
        let preview = n.exerciseNames.prefix(4).joined(separator: ", ") + (n.exerciseNames.count > 4 ? " +\(n.exerciseNames.count - 4)" : "")
        return AppCard {
            VStack(alignment: .leading, spacing: 4) {
                Text("Next up")
                    .font(.caption.weight(.semibold))
                    .foregroundColor(palette.primary)
                Text(n.routine.name)
                    .font(.title2.weight(.bold))
                    .foregroundColor(palette.onSurface)
                Text(preview)
                    .font(.subheadline)
                    .foregroundColor(palette.onSurfaceVariant)
                    .lineLimit(2)
                Text("\(agoText(n.lastDone)) · \(WeightFormatter.count(n.routine.totalSets, "set"))")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
                    .padding(.top, 2)

                Button {
                    appState.startWorkout(from: n.routine)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "play.fill")
                        Text("Start workout")
                            .fontWeight(.semibold)
                    }
                    .foregroundColor(palette.onPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(palette.primary)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .padding(.top, 10)

                Button("Choose something else") {
                    appState.showingStartSheet = true
                }
                .font(.subheadline.weight(.medium))
                .foregroundColor(palette.primary)
                .frame(maxWidth: .infinity)
                .padding(.top, 4)
            }
            .padding(16)
        }
    }

    private var readyCard: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 8) {
                Text("Ready when you are")
                    .font(.title3.weight(.bold))
                    .foregroundColor(palette.onSurface)
                Text("Start a blank workout, or build a routine (like Push day) and it will show up here as your next workout.")
                    .font(.subheadline)
                    .foregroundColor(palette.onSurfaceVariant)
                Button {
                    appState.startEmptyWorkout()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "plus")
                        Text("Empty workout").fontWeight(.semibold)
                    }
                    .foregroundColor(palette.onPrimary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(palette.primary)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                Button {
                    appState.openRoutineEditor(nil)
                } label: {
                    Text("Create a routine")
                        .fontWeight(.medium)
                        .foregroundColor(palette.primary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 42)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .stroke(palette.outlineVariant, lineWidth: 1)
                        )
                }
            }
            .padding(16)
        }
    }

    private func dayCircle(_ dot: DayDot) -> some View {
        let cal = Calendar.current
        let dayNum = cal.component(.day, from: dot.date)
        let weekdayStr: String = {
            let f = DateFormatter()
            f.dateFormat = "EE"
            return String(f.string(from: dot.date).prefix(2))
        }()

        return VStack(spacing: 4) {
            ZStack {
                if dot.trained {
                    Circle().fill(palette.primary)
                    Image(systemName: "checkmark")
                        .font(.caption.weight(.bold))
                        .foregroundColor(palette.onPrimary)
                } else {
                    Circle()
                        .stroke(dot.isToday ? palette.primary : palette.outlineVariant, lineWidth: dot.isToday ? 2 : 1)
                    Text("\(dayNum)")
                        .font(.caption.monospacedDigit())
                        .foregroundColor(dot.isToday ? palette.primary : palette.onSurfaceVariant)
                }
            }
            .frame(width: 34, height: 34)

            Text(weekdayStr)
                .font(.caption2.weight(dot.isToday ? .bold : .regular))
                .foregroundColor(dot.isToday ? palette.primary : palette.onSurfaceVariant)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Fmt.shortDay(dot.date) + (dot.trained ? ", trained" : ""))
    }

    private func recentWorkoutRow(_ w: Workout) -> some View {
        AppCard {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(w.name)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(palette.onSurface)
                        .lineLimit(1)
                    Text("\(WeightFormatter.count(w.completedSetsCount, "set")) · \(WeightFormatter.formatVolume(w.totalVolumeKg, unit: appState.weightUnit))")
                        .font(.caption.monospacedDigit())
                        .foregroundColor(palette.onSurfaceVariant)
                }
                Spacer()
                Text(Fmt.relativeDay(w.startedAt))
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
    }
}
