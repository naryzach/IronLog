import Foundation

public struct WeeklyVolume: Identifiable, Sendable {
    public var id: String { weekLabel }
    public let weekLabel: String
    public let volumeKg: Double
    public let workoutCount: Int

    public init(weekLabel: String, volumeKg: Double, workoutCount: Int) {
        self.weekLabel = weekLabel
        self.volumeKg = volumeKg
        self.workoutCount = workoutCount
    }
}

public struct ExercisePR: Identifiable, Sendable {
    public var id: String { exerciseId }
    public let exerciseId: String
    public let maxWeightKg: Double
    public let max1RmKg: Double
    public let maxVolumeInSetKg: Double
    public let date: String

    public init(exerciseId: String, maxWeightKg: Double, max1RmKg: Double, maxVolumeInSetKg: Double, date: String) {
        self.exerciseId = exerciseId
        self.maxWeightKg = maxWeightKg
        self.max1RmKg = max1RmKg
        self.maxVolumeInSetKg = maxVolumeInSetKg
        self.date = date
    }
}

public struct MuscleVolumeShare: Identifiable, Sendable {
    public var id: String { group.rawValue }
    public let group: MuscleGroup
    public let setsCount: Int
    public let volumeKg: Double

    public init(group: MuscleGroup, setsCount: Int, volumeKg: Double) {
        self.group = group
        self.setsCount = setsCount
        self.volumeKg = volumeKg
    }
}

public enum WorkoutAnalytics {
    public static func weeklyVolume(workouts: [Workout]) -> [WeeklyVolume] {
        let calendar = Calendar.current
        var weekMap: [String: (volume: Double, count: Int)] = [:]

        for w in workouts where w.finishedAt != nil {
            let date = Date(timeIntervalSince1970: Double(w.startedAt) / 1000.0)
            let week = calendar.component(.weekOfYear, from: date)
            let year = calendar.component(.yearForWeekOfYear, from: date)
            let key = String(format: "%04d-W%02d", year, week)

            let prev = weekMap[key] ?? (0.0, 0)
            weekMap[key] = (prev.volume + w.totalVolumeKg, prev.count + 1)
        }

        return weekMap.keys.sorted().suffix(8).map { k in
            let d = weekMap[k]!
            return WeeklyVolume(weekLabel: k, volumeKg: d.volume, workoutCount: d.count)
        }
    }

    public static func personalRecords(for exerciseId: String, workouts: [Workout], formula: OneRmFormula = .epley) -> ExercisePR? {
        var maxWeight = 0.0
        var max1Rm = 0.0
        var maxSetVol = 0.0
        var prDate = ""

        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd"

        for w in workouts {
            let dateStr = dateFormatter.string(from: Date(timeIntervalSince1970: Double(w.startedAt) / 1000.0))
            for we in w.exercises where we.exerciseId == exerciseId {
                for s in we.sets where s.completed {
                    if s.weightKg > maxWeight {
                        maxWeight = s.weightKg
                        prDate = dateStr
                    }
                    if let est = OneRepMax.estimate(weight: s.weightKg, reps: s.reps, formula: formula), est > max1Rm {
                        max1Rm = est
                        prDate = dateStr
                    }
                    let vol = s.weightKg * Double(max(1, s.reps))
                    if vol > maxSetVol {
                        maxSetVol = vol
                    }
                }
            }
        }

        guard maxWeight > 0 || max1Rm > 0 else { return nil }
        return ExercisePR(exerciseId: exerciseId, maxWeightKg: maxWeight, max1RmKg: max1Rm, maxVolumeInSetKg: maxSetVol, date: prDate)
    }

    public static func muscleDistribution(workouts: [Workout], exercises: [Exercise]) -> [MuscleVolumeShare] {
        let exMap = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0) })
        var setCounts: [MuscleGroup: Int] = [:]
        var volumeMap: [MuscleGroup: Double] = [:]

        for w in workouts {
            for we in w.exercises {
                guard let ex = exMap[we.exerciseId] else { continue }
                let groups = Set(ex.primaryMuscles.map { $0.group })
                for s in we.sets where s.completed {
                    let vol = s.weightKg * Double(max(1, s.reps))
                    for g in groups {
                        setCounts[g, default: 0] += 1
                        volumeMap[g, default: 0.0] += vol / Double(groups.count)
                    }
                }
            }
        }

        return MuscleGroup.allCases.map { g in
            MuscleVolumeShare(group: g, setsCount: setCounts[g] ?? 0, volumeKg: volumeMap[g] ?? 0.0)
        }
    }
}
