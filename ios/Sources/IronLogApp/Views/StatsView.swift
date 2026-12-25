import SwiftUI
import Charts
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct StatsView: View {
    @EnvironmentObject var state: AppState

    public init() {}

    private var weeklyData: [WeeklyVolume] {
        WorkoutAnalytics.weeklyVolume(workouts: state.workouts)
    }

    private var muscleDistribution: [MuscleVolumeShare] {
        WorkoutAnalytics.muscleDistribution(workouts: state.workouts, exercises: state.exercises)
    }

    private var totalWorkouts: Int {
        state.workouts.filter { $0.finishedAt != nil }.count
    }

    private var totalAllTimeVolume: Double {
        state.workouts.reduce(0.0) { $0 + $1.totalVolumeKg }
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    // Summary Cards
                    HStack(spacing: 12) {
                        StatCard(title: "Workouts", value: "\(totalWorkouts)", icon: "flame.fill", color: .orange)
                        StatCard(title: "Total Volume", value: "\(state.displayWeight(fromKg: totalAllTimeVolume)) \(state.weightUnit.label)", icon: "scalemass.fill", color: .blue)
                    }

                    // Weekly Volume Chart
                    if !weeklyData.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Weekly Volume (\(state.weightUnit.label))")
                                .font(.headline)

                            Chart {
                                ForEach(weeklyData) { w in
                                    let displayVal = state.weightUnit.fromKg(w.volumeKg)
                                    BarMark(
                                        x: .value("Week", w.weekLabel),
                                        y: .value("Volume", displayVal)
                                    )
                                    .foregroundStyle(Color.blue.gradient)
                                }
                            }
                            .frame(height: 180)
                            .chartYAxis {
                                AxisMarks(position: .leading)
                            }
                        }
                        .padding()
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(14)
                    }

                    // Muscle Group Breakdown
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Muscle Group Focus")
                            .font(.headline)

                        let activeMuscles = muscleDistribution.filter { $0.setsCount > 0 }
                        if activeMuscles.isEmpty {
                            Text("Log sets to view your muscle group balance.")
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                        } else {
                            Chart {
                                ForEach(activeMuscles) { m in
                                    BarMark(
                                        x: .value("Sets", m.setsCount),
                                        y: .value("Group", m.group.label)
                                    )
                                    .foregroundStyle(Color.green.gradient)
                                }
                            }
                            .frame(height: CGFloat(max(140, activeMuscles.count * 32)))
                            .chartXAxis {
                                AxisMarks(position: .bottom)
                            }
                        }
                    }
                    .padding()
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)
                }
                .padding()
            }
            .navigationTitle("Stats")
        }
    }
}

private struct StatCard: View {
    let title: String
    let value: String
    let icon: String
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: icon)
                .foregroundColor(color)
                .font(.title2)
            Text(title)
                .font(.caption)
                .foregroundColor(.secondary)
            Text(value)
                .font(.headline)
                .fontWeight(.bold)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
        .background(Color(UIColor.secondarySystemBackground))
        .cornerRadius(14)
    }
}
