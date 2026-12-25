import Foundation

public struct WeekBucket: Identifiable, Equatable, Sendable {
    public var id: Date { weekStart }
    public let weekStart: Date
    public let workouts: Int
    public let sets: Int
    public let volumeKg: Double

    public init(weekStart: Date, workouts: Int, sets: Int, volumeKg: Double) {
        self.weekStart = weekStart
        self.workouts = workouts
        self.sets = sets
        self.volumeKg = volumeKg
    }
}

public struct PrEvent: Identifiable, Equatable, Sendable {
    public var id: String { "\(workoutId)-\(exerciseId)-\(reps)-\(weightKg)" }
    public let exerciseId: String
    public let date: Date
    public let weightKg: Double
    public let reps: Int
    public let e1rmKg: Double?
    public let weightPr: Bool
    public let e1rmPr: Bool
    public let workoutId: String

    public init(
        exerciseId: String,
        date: Date,
        weightKg: Double,
        reps: Int,
        e1rmKg: Double?,
        weightPr: Bool,
        e1rmPr: Bool,
        workoutId: String = ""
    ) {
        self.exerciseId = exerciseId
        self.date = date
        self.weightKg = weightKg
        self.reps = reps
        self.e1rmKg = e1rmKg
        self.weightPr = weightPr
        self.e1rmPr = e1rmPr
        self.workoutId = workoutId
    }
}

public struct Overview: Equatable, Sendable {
    public let totalWorkouts: Int
    public let totalSets: Int
    public let totalVolumeKg: Double
    public let workoutsLast7Days: Int
    public let workoutsLast30Days: Int
    public let currentStreakWeeks: Int
    public let longestStreakWeeks: Int
    public let weeks: [WeekBucket]
    public let recentPrs: [PrEvent]
}

public struct SessionPoint: Identifiable, Equatable, Sendable {
    public var id: String { workoutId }
    public let workoutId: String
    public let date: Date
    public let topWeightKg: Double
    public let topWeightReps: Int
    public let bestE1rmKg: Double?
    public let bestE1rmWeightKg: Double
    public let bestE1rmReps: Int
    public let volumeKg: Double
    public let totalReps: Int
    public let sets: Int
    public let totalSeconds: Int
}

public struct RepRecord: Identifiable, Equatable, Sendable {
    public var id: Int { reps }
    public let reps: Int
    public let weightKg: Double
    public let date: Date
    public let workoutId: String
    public let e1rmKg: Double?
    public let volumeKg: Double
}

public struct WeightRepRecord: Identifiable, Equatable, Sendable {
    public var id: String { "\(weightKg)-\(reps)" }
    public let weightKg: Double
    public let reps: Int
    public let date: Date
    public let workoutId: String
}

public struct ExerciseStats: Equatable, Sendable {
    public let sessions: [SessionPoint]
    public let heaviestKg: Double
    public let heaviestReps: Int
    public let heaviestDate: Date?
    public let heaviestWorkoutId: String?
    public let bestE1rmKg: Double?
    public let bestE1rmWeightKg: Double
    public let bestE1rmReps: Int
    public let bestE1rmDate: Date?
    public let bestE1rmWorkoutId: String?
    public let bestSessionVolumeKg: Double
    public let bestVolumeDate: Date?
    public let bestVolumeWorkoutId: String?
    public let repRecords: [RepRecord]
    public let weightRepRecords: [WeightRepRecord]
    public let totalSets: Int
    public let longestHoldSeconds: Int
    public let longestHoldDate: Date?
    public let longestHoldWorkoutId: String?
}

public struct ExerciseBest: Equatable, Sendable {
    public let weightKg: Double
    public let e1rmKg: Double

    public init(weightKg: Double, e1rmKg: Double) {
        self.weightKg = weightKg
        self.e1rmKg = e1rmKg
    }
}

public struct ExerciseSummary: Identifiable, Equatable, Sendable {
    public var id: String { entry.id }
    public let entry: WorkoutExercise
    public let exercise: Exercise?
    public let sets: [WorkoutSet]
    public let best: WorkoutSet?
    public let record: PrEvent?
    public let recordSetId: String?
}

public struct WorkoutSummary: Equatable, Sendable {
    public let durationMs: Int64
    public let volumeKg: Double
    public let sets: Int
    public let warmupSets: Int
    public let reps: Int
    public let records: Int
    public let exercises: [ExerciseSummary]
    public let muscleLoad: [Muscle: Double]

    public static func of(
        workout: Workout,
        exercises: [String: Exercise],
        records: [String: PrEvent],
        formula: OneRmFormula = .epley
    ) -> WorkoutSummary {
        let perExercise: [ExerciseSummary] = workout.orderedExercises.map { entry in
            let done = entry.orderedSets.filter(\.completed)
            let working = done.filter { $0.type != .warmup }
            let record = records[entry.exerciseId]
            let best = working.max { a, b in
                let ea = OneRepMax.estimate(weight: a.weightKg, reps: a.reps, formula: formula) ?? 0
                let eb = OneRepMax.estimate(weight: b.weightKg, reps: b.reps, formula: formula) ?? 0
                if abs(ea - eb) > 1e-9 { return ea < eb }
                if abs(a.weightKg - b.weightKg) > 1e-9 { return a.weightKg < b.weightKg }
                if a.reps != b.reps { return a.reps < b.reps }
                return a.durationSec < b.durationSec
            }
            let recordSetId = record.flatMap { r in
                working.first { abs($0.weightKg - r.weightKg) < 1e-6 && $0.reps == r.reps }?.id
            }
            return ExerciseSummary(
                entry: entry,
                exercise: exercises[entry.exerciseId],
                sets: done,
                best: best,
                record: record,
                recordSetId: recordSetId
            )
        }

        var load: [Muscle: Double] = [:]
        for e in perExercise {
            guard let ex = e.exercise else { continue }
            let hard = e.sets.filter { $0.type != .warmup }.count
            guard hard > 0 else { continue }
            for m in ex.primaryMuscles { load[m, default: 0] += Double(hard) }
            for m in ex.secondaryMuscles { load[m, default: 0] += Double(hard) * 0.5 }
        }

        let done = perExercise.flatMap(\.sets)
        let working = done.filter { $0.type != .warmup }
        return WorkoutSummary(
            durationMs: max(0, (workout.finishedAt ?? workout.startedAt) - workout.startedAt),
            volumeKg: working.reduce(0.0) { $0 + $1.weightKg * Double($1.reps) },
            sets: done.count,
            warmupSets: done.count - working.count,
            reps: working.reduce(0) { $0 + $1.reps },
            records: perExercise.filter { $0.record != nil }.count,
            exercises: perExercise,
            muscleLoad: load
        )
    }
}

public enum Analytics {
    private static func counts(_ type: SetType) -> Bool { type != .warmup }

    public static func toDate(_ millis: Int64, calendar: Calendar = .current) -> Date {
        calendar.startOfDay(for: Date(timeIntervalSince1970: Double(millis) / 1000.0))
    }

    public static func weekStart(for date: Date, firstWeekday: Int, calendar: Calendar = .current) -> Date {
        let day = calendar.startOfDay(for: date)
        let wd = calendar.component(.weekday, from: day)
        let delta = (wd - firstWeekday + 7) % 7
        return calendar.date(byAdding: .day, value: -delta, to: day) ?? day
    }

    public static func overview(
        records: [SetRecord],
        nowMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        firstWeekday: Int = Calendar.current.firstWeekday,
        weeksShown: Int = 12,
        prWindowDays: Int = 30,
        formula: OneRmFormula = .epley,
        calendar: Calendar = .current
    ) -> Overview {
        let today = toDate(nowMs, calendar: calendar)
        var workoutDates: [String: Date] = [:]
        for r in records {
            if workoutDates[r.workoutId] == nil {
                workoutDates[r.workoutId] = toDate(r.date, calendar: calendar)
            }
        }

        let countable = records.filter { counts($0.type) }
        let thisWeek = weekStart(for: today, firstWeekday: firstWeekday, calendar: calendar)

        let weekStarts: [Date] = (0..<weeksShown).reversed().compactMap { offset in
            calendar.date(byAdding: .day, value: -7 * offset, to: thisWeek)
        }

        var workoutsPerWeek: [Date: Int] = [:]
        for d in workoutDates.values {
            let ws = weekStart(for: d, firstWeekday: firstWeekday, calendar: calendar)
            workoutsPerWeek[ws, default: 0] += 1
        }
        var setsPerWeek: [Date: Int] = [:]
        var volPerWeek: [Date: Double] = [:]
        for r in countable {
            let ws = weekStart(for: toDate(r.date, calendar: calendar), firstWeekday: firstWeekday, calendar: calendar)
            setsPerWeek[ws, default: 0] += 1
            volPerWeek[ws, default: 0.0] += r.weightKg * Double(r.reps)
        }

        let weeks = weekStarts.map { ws in
            WeekBucket(
                weekStart: ws,
                workouts: workoutsPerWeek[ws] ?? 0,
                sets: setsPerWeek[ws] ?? 0,
                volumeKg: volPerWeek[ws] ?? 0.0
            )
        }

        // Consecutive week streaks
        let activeWeeks = workoutsPerWeek.keys.sorted()
        let activeSet = Set(activeWeeks)
        var longest = 0
        var run = 0
        var prev: Date? = nil
        for w in activeWeeks {
            if let p = prev, let nextW = calendar.date(byAdding: .day, value: 7, to: p), calendar.isDate(nextW, inSameDayAs: w) {
                run += 1
            } else {
                run = 1
            }
            if run > longest { longest = run }
            prev = w
        }
        var current = 0
        var cursor = activeSet.contains(thisWeek) ? thisWeek : (calendar.date(byAdding: .day, value: -7, to: thisWeek) ?? thisWeek)
        while activeSet.contains(cursor) {
            current += 1
            guard let prevWeek = calendar.date(byAdding: .day, value: -7, to: cursor) else { break }
            cursor = prevWeek
        }

        let cutoff7 = calendar.date(byAdding: .day, value: -6, to: today) ?? today
        let cutoff30 = calendar.date(byAdding: .day, value: -29, to: today) ?? today
        let prCutoff = calendar.date(byAdding: .day, value: -prWindowDays, to: today) ?? today

        return Overview(
            totalWorkouts: workoutDates.count,
            totalSets: countable.count,
            totalVolumeKg: countable.reduce(0.0) { $0 + $1.weightKg * Double($1.reps) },
            workoutsLast7Days: workoutDates.values.filter { $0 >= cutoff7 }.count,
            workoutsLast30Days: workoutDates.values.filter { $0 >= cutoff30 }.count,
            currentStreakWeeks: current,
            longestStreakWeeks: longest,
            weeks: weeks,
            recentPrs: personalRecordEvents(records: records, formula: formula, calendar: calendar)
                .filter { $0.date >= prCutoff }
                .sorted { $0.date > $1.date }
        )
    }

    public static func personalRecordEvents(
        records: [SetRecord],
        formula: OneRmFormula = .epley,
        calendar: Calendar = .current
    ) -> [PrEvent] {
        var events: [PrEvent] = []
        let filtered = records.filter { counts($0.type) && $0.weightKg > 0 && $0.reps > 0 }
        let byExercise = Dictionary(grouping: filtered, by: \.exerciseId)

        for (exerciseId, sets) in byExercise {
            var bestWeight = 0.0
            var bestE1rm = 0.0
            var seenAny = false
            let sessions = Dictionary(grouping: sets, by: \.workoutId)
                .values
                .sorted { ($0.first?.date ?? 0, $0.first?.workoutId ?? "") < ($1.first?.date ?? 0, $1.first?.workoutId ?? "") }
            for session in sessions {
                guard let topWeightSet = session.max(by: { ($0.weightKg * 1000 + Double($0.reps)) < ($1.weightKg * 1000 + Double($1.reps)) }),
                      let topE1rmSet = session.max(by: { (OneRepMax.estimate(weight: $0.weightKg, reps: $0.reps, formula: formula) ?? 0) < (OneRepMax.estimate(weight: $1.weightKg, reps: $1.reps, formula: formula) ?? 0) })
                else { continue }
                let sessionE1rm = OneRepMax.estimate(weight: topE1rmSet.weightKg, reps: topE1rmSet.reps, formula: formula)
                let weightPr = seenAny && topWeightSet.weightKg > bestWeight + 1e-9
                let e1rmPr = seenAny && sessionE1rm != nil && sessionE1rm! > bestE1rm + 1e-9
                if weightPr || e1rmPr {
                    let shown = weightPr ? topWeightSet : topE1rmSet
                    events.append(PrEvent(
                        exerciseId: exerciseId,
                        date: toDate(shown.date, calendar: calendar),
                        weightKg: shown.weightKg,
                        reps: shown.reps,
                        e1rmKg: OneRepMax.estimate(weight: shown.weightKg, reps: shown.reps, formula: formula),
                        weightPr: weightPr,
                        e1rmPr: e1rmPr,
                        workoutId: shown.workoutId
                    ))
                }
                seenAny = true
                bestWeight = max(bestWeight, topWeightSet.weightKg)
                if let e = sessionE1rm { bestE1rm = max(bestE1rm, e) }
            }
        }
        // The groups come in no fixed order, and records of the same workout would swap places on the screen.
        return events.sorted { ($0.date, $0.exerciseId) < ($1.date, $1.exerciseId) }
    }

    public static func exerciseBests(
        excludingWorkoutId: String?,
        records: [SetRecord],
        formula: OneRmFormula = .epley
    ) -> [String: ExerciseBest] {
        var bests: [String: ExerciseBest] = [:]
        for r in records {
            if let exclude = excludingWorkoutId, r.workoutId == exclude { continue }
            guard counts(r.type) && r.weightKg > 0 && r.reps > 0 else { continue }
            let e1rm = OneRepMax.estimate(weight: r.weightKg, reps: r.reps, formula: formula) ?? 0.0
            if let cur = bests[r.exerciseId] {
                bests[r.exerciseId] = ExerciseBest(weightKg: max(cur.weightKg, r.weightKg), e1rmKg: max(cur.e1rmKg, e1rm))
            } else {
                bests[r.exerciseId] = ExerciseBest(weightKg: r.weightKg, e1rmKg: e1rm)
            }
        }
        return bests
    }

    public static func isPersonalRecord(_ set: WorkoutSet, best: ExerciseBest?, formula: OneRmFormula = .epley) -> Bool {
        guard let best = best, set.completed, set.type != .warmup, set.weightKg > 0, set.reps > 0 else { return false }
        let e1rm = OneRepMax.estimate(weight: set.weightKg, reps: set.reps, formula: formula) ?? 0.0
        return set.weightKg > best.weightKg + 1e-6 || e1rm > best.e1rmKg + 1e-6
    }

    public static func muscleSets(
        records: [SetRecord],
        exercises: [String: Exercise],
        nowMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        days: Int,
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = [],
        calendar: Calendar = .current
    ) -> [Muscle: Double] {
        let today = toDate(nowMs, calendar: calendar)
        let cutoff = calendar.date(byAdding: .day, value: -(days - 1), to: today) ?? today
        return muscleSetsSince(records: records, exercises: exercises, cutoffDate: cutoff, secondaryWeight: secondaryWeight, excludedSecondary: excludedSecondary, calendar: calendar)
    }

    public static func currentWeekMuscleSets(
        records: [SetRecord],
        exercises: [String: Exercise],
        nowMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        firstWeekday: Int = Calendar.current.firstWeekday,
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = [],
        calendar: Calendar = .current
    ) -> [Muscle: Double] {
        let cutoff = weekStart(for: toDate(nowMs, calendar: calendar), firstWeekday: firstWeekday, calendar: calendar)
        return muscleSetsSince(records: records, exercises: exercises, cutoffDate: cutoff, secondaryWeight: secondaryWeight, excludedSecondary: excludedSecondary, calendar: calendar)
    }

    public static func muscleSetsSince(
        records: [SetRecord],
        exercises: [String: Exercise],
        cutoffDate: Date,
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = [],
        calendar: Calendar = .current
    ) -> [Muscle: Double] {
        var out: [Muscle: Double] = [:]
        for r in records {
            guard counts(r.type), toDate(r.date, calendar: calendar) >= cutoffDate else { continue }
            guard let ex = exercises[r.exerciseId] else { continue }
            for m in ex.primaryMuscles { out[m, default: 0] += 1.0 }
            if secondaryWeight > 0.0 {
                for m in ex.secondaryMuscles where !excludedSecondary.contains(m) {
                    out[m, default: 0] += secondaryWeight
                }
            }
        }
        return out
    }

    public static func exerciseStats(
        records: [SetRecord],
        exerciseId: String,
        formula: OneRmFormula = .epley,
        calendar: Calendar = .current
    ) -> ExerciseStats {
        let mine = records.filter { $0.exerciseId == exerciseId && counts($0.type) }
        let grouped = Dictionary(grouping: mine, by: \.workoutId)
            .values
            .sorted { ($0.first?.date ?? 0) < ($1.first?.date ?? 0) }

        let sessions: [SessionPoint] = grouped.compactMap { s in
            guard let first = s.first else { return nil }
            let topSet = s.max { a, b in
                if abs(a.weightKg - b.weightKg) > 1e-9 { return a.weightKg < b.weightKg }
                return a.reps < b.reps
            }
            let bestE1rmPair = s.compactMap { r -> (SetRecord, Double)? in
                guard let est = OneRepMax.estimate(weight: r.weightKg, reps: r.reps, formula: formula) else { return nil }
                return (r, est)
            }.max { $0.1 < $1.1 }

            return SessionPoint(
                workoutId: first.workoutId,
                date: toDate(first.date, calendar: calendar),
                topWeightKg: topSet?.weightKg ?? 0.0,
                topWeightReps: topSet?.reps ?? 0,
                bestE1rmKg: bestE1rmPair?.1,
                bestE1rmWeightKg: bestE1rmPair?.0.weightKg ?? 0.0,
                bestE1rmReps: bestE1rmPair?.0.reps ?? 0,
                volumeKg: s.reduce(0.0) { $0 + $1.weightKg * Double($1.reps) },
                totalReps: s.reduce(0) { $0 + $1.reps },
                sets: s.count,
                totalSeconds: s.reduce(0) { $0 + $1.durationSec }
            )
        }

        let repRecords: [RepRecord] = Dictionary(grouping: mine.filter { $0.weightKg > 0 && $0.reps > 0 }, by: \.reps)
            .compactMap { reps, sets -> RepRecord? in
                guard let best = sets.max(by: { $0.weightKg < $1.weightKg }) else { return nil }
                return RepRecord(
                    reps: reps,
                    weightKg: best.weightKg,
                    date: toDate(best.date, calendar: calendar),
                    workoutId: best.workoutId,
                    e1rmKg: OneRepMax.estimate(weight: best.weightKg, reps: reps, formula: formula),
                    volumeKg: best.weightKg * Double(reps)
                )
            }
            .sorted { $0.reps < $1.reps }

        let weightRepRecords: [WeightRepRecord] = Dictionary(
            grouping: mine.filter { $0.reps > 0 },
            by: { ($0.weightKg * 100.0).rounded() / 100.0 }
        ).compactMap { _, sets -> WeightRepRecord? in
            guard let best = sets.max(by: { $0.reps < $1.reps }) else { return nil }
            return WeightRepRecord(
                weightKg: best.weightKg,
                reps: best.reps,
                date: toDate(best.date, calendar: calendar),
                workoutId: best.workoutId
            )
        }.sorted { a, b in
            if abs(a.weightKg - b.weightKg) > 1e-9 { return a.weightKg > b.weightKg }
            return a.reps > b.reps
        }

        let heaviestSet = mine.filter { $0.weightKg > 0 }.max { a, b in
            if abs(a.weightKg - b.weightKg) > 1e-9 { return a.weightKg < b.weightKg }
            return a.reps < b.reps
        }
        let bestE1rmSession = sessions.filter { $0.bestE1rmKg != nil }.max { ($0.bestE1rmKg ?? 0) < ($1.bestE1rmKg ?? 0) }
        let bestVolumeSession = sessions.filter { $0.volumeKg > 0 }.max { $0.volumeKg < $1.volumeKg }
        let longestHoldSet = mine.filter { $0.durationSec > 0 }.max { $0.durationSec < $1.durationSec }

        return ExerciseStats(
            sessions: sessions,
            heaviestKg: heaviestSet?.weightKg ?? 0.0,
            heaviestReps: heaviestSet?.reps ?? 0,
            heaviestDate: heaviestSet.map { toDate($0.date, calendar: calendar) },
            heaviestWorkoutId: heaviestSet?.workoutId,
            bestE1rmKg: bestE1rmSession?.bestE1rmKg,
            bestE1rmWeightKg: bestE1rmSession?.bestE1rmWeightKg ?? 0.0,
            bestE1rmReps: bestE1rmSession?.bestE1rmReps ?? 0,
            bestE1rmDate: bestE1rmSession?.date,
            bestE1rmWorkoutId: bestE1rmSession?.workoutId,
            bestSessionVolumeKg: bestVolumeSession?.volumeKg ?? 0.0,
            bestVolumeDate: bestVolumeSession?.date,
            bestVolumeWorkoutId: bestVolumeSession?.workoutId,
            repRecords: repRecords,
            weightRepRecords: weightRepRecords,
            totalSets: mine.count,
            longestHoldSeconds: longestHoldSet?.durationSec ?? 0,
            longestHoldDate: longestHoldSet.map { toDate($0.date, calendar: calendar) },
            longestHoldWorkoutId: longestHoldSet?.workoutId
        )
    }
}
