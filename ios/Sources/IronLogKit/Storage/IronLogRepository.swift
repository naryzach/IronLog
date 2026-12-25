import Foundation

public struct IronLogPayload: Codable, Sendable {
    public var exercises: [Exercise]
    public var workouts: [Workout]
    public var routines: [Routine]
    public var weightUnit: WeightUnit
    public var defaultFormula: OneRmFormula
    public var barbellWeight: Double
    public var plateInventory: [Double: Int]

    public init(
        exercises: [Exercise] = [],
        workouts: [Workout] = [],
        routines: [Routine] = [],
        weightUnit: WeightUnit = .lb,
        defaultFormula: OneRmFormula = .epley,
        barbellWeight: Double = 45.0,
        plateInventory: [Double: Int] = PlateCalculator.standardLbPlates
    ) {
        self.exercises = exercises
        self.workouts = workouts
        self.routines = routines
        self.weightUnit = weightUnit
        self.defaultFormula = defaultFormula
        self.barbellWeight = barbellWeight
        self.plateInventory = plateInventory
    }
}

public final class IronLogRepository: @unchecked Sendable {
    public let baseDirectory: URL
    private let dbFile: URL
    private let lock = NSLock()

    public private(set) var exercises: [Exercise] = []
    public private(set) var workouts: [Workout] = []
    public private(set) var routines: [Routine] = []
    public private(set) var weightUnit: WeightUnit = .lb
    public private(set) var defaultFormula: OneRmFormula = .epley
    public private(set) var barbellWeight: Double = 45.0
    public private(set) var plateInventory: [Double: Int] = PlateCalculator.standardLbPlates

    public init(baseDirectory: URL) {
        self.baseDirectory = baseDirectory
        self.dbFile = baseDirectory.appendingPathComponent("iron_log.json")
        try? FileManager.default.createDirectory(at: baseDirectory, withIntermediateDirectories: true)
        load()
    }

    public static func defaultLocation() -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first!
        return docs.appendingPathComponent("IronLog", isDirectory: true)
    }

    public func load() {
        lock.lock()
        defer { lock.unlock() }

        guard let data = try? Data(contentsOf: dbFile) else {
            // Seed defaults
            self.exercises = ExerciseSeed.defaultExercises()
            self.routines = ExerciseSeed.defaultRoutines()
            self.workouts = Self.defaultWorkouts()
            saveLocked()
            return
        }

        let decoder = JSONDecoder()
        if let payload = try? decoder.decode(IronLogPayload.self, from: data) {
            self.exercises = payload.exercises.isEmpty ? ExerciseSeed.defaultExercises() : payload.exercises
            self.workouts = payload.workouts.isEmpty ? Self.defaultWorkouts() : payload.workouts
            self.routines = payload.routines.isEmpty ? ExerciseSeed.defaultRoutines() : payload.routines
            self.weightUnit = payload.weightUnit
            self.defaultFormula = payload.defaultFormula
            self.barbellWeight = payload.barbellWeight
            self.plateInventory = payload.plateInventory
        }
    }

    public static func defaultWorkouts() -> [Workout] {
        let now = Date()
        let t1 = Int64(now.addingTimeInterval(-2 * 86400).timeIntervalSince1970 * 1000)
        let t2 = Int64(now.addingTimeInterval(-4 * 86400).timeIntervalSince1970 * 1000)

        let w1 = Workout(
            id: UUID().uuidString,
            name: "Push Day",
            startedAt: t1,
            finishedAt: t1 + 3600 * 1000,
            notes: "Felt strong on bench press today.",
            exercises: [
                WorkoutExercise(
                    exerciseId: "bench_press",
                    position: 1,
                    sets: [
                        WorkoutSet(position: 1, weightKg: 80.0, reps: 8, type: .normal, completed: true),
                        WorkoutSet(position: 2, weightKg: 85.0, reps: 6, type: .normal, completed: true),
                        WorkoutSet(position: 3, weightKg: 90.0, reps: 5, type: .normal, completed: true)
                    ]
                ),
                WorkoutExercise(
                    exerciseId: "overhead_press",
                    position: 2,
                    sets: [
                        WorkoutSet(position: 1, weightKg: 50.0, reps: 8, type: .normal, completed: true),
                        WorkoutSet(position: 2, weightKg: 55.0, reps: 6, type: .normal, completed: true)
                    ]
                )
            ]
        )

        let w2 = Workout(
            id: UUID().uuidString,
            name: "Leg Day",
            startedAt: t2,
            finishedAt: t2 + 4200 * 1000,
            notes: "Deep squats, new rep PR.",
            exercises: [
                WorkoutExercise(
                    exerciseId: "squat",
                    position: 1,
                    sets: [
                        WorkoutSet(position: 1, weightKg: 100.0, reps: 8, type: .normal, completed: true),
                        WorkoutSet(position: 2, weightKg: 110.0, reps: 6, type: .normal, completed: true),
                        WorkoutSet(position: 3, weightKg: 120.0, reps: 5, type: .normal, completed: true)
                    ]
                )
            ]
        )
        return [w1, w2]
    }

    public func save() {
        lock.lock()
        defer { lock.unlock() }
        saveLocked()
    }

    private func saveLocked() {
        let payload = IronLogPayload(
            exercises: self.exercises,
            workouts: self.workouts,
            routines: self.routines,
            weightUnit: self.weightUnit,
            defaultFormula: self.defaultFormula,
            barbellWeight: self.barbellWeight,
            plateInventory: self.plateInventory
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        if let data = try? encoder.encode(payload) {
            try? data.write(to: dbFile, options: .atomic)
        }
    }

    // MARK: - Exercises

    public func addExercise(_ exercise: Exercise) {
        lock.lock()
        defer { lock.unlock() }
        exercises.append(exercise)
        saveLocked()
    }

    public func updateExercise(_ exercise: Exercise) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = exercises.firstIndex(where: { $0.id == exercise.id }) {
            exercises[idx] = exercise
            saveLocked()
        }
    }

    public func toggleFavorite(exerciseId: String) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = exercises.firstIndex(where: { $0.id == exerciseId }) {
            exercises[idx].isFavorite.toggle()
            saveLocked()
        }
    }

    // MARK: - Workouts

    public func saveWorkout(_ workout: Workout) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = workouts.firstIndex(where: { $0.id == workout.id }) {
            workouts[idx] = workout
        } else {
            workouts.append(workout)
        }
        saveLocked()
    }

    public func deleteWorkout(id: String) {
        lock.lock()
        defer { lock.unlock() }
        workouts.removeAll { $0.id == id }
        saveLocked()
    }

    // MARK: - Routines

    public func saveRoutine(_ routine: Routine) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = routines.firstIndex(where: { $0.id == routine.id }) {
            routines[idx] = routine
        } else {
            routines.append(routine)
        }
        saveLocked()
    }

    public func deleteRoutine(id: String) {
        lock.lock()
        defer { lock.unlock() }
        routines.removeAll { $0.id == id }
        saveLocked()
    }

    // MARK: - Settings

    public func setWeightUnit(_ unit: WeightUnit) {
        lock.lock()
        defer { lock.unlock() }
        self.weightUnit = unit
        if unit == .kg && barbellWeight == 45.0 {
            barbellWeight = 20.0
            plateInventory = PlateCalculator.standardKgPlates
        } else if unit == .lb && barbellWeight == 20.0 {
            barbellWeight = 45.0
            plateInventory = PlateCalculator.standardLbPlates
        }
        saveLocked()
    }

    public func setDefaultFormula(_ formula: OneRmFormula) {
        lock.lock()
        defer { lock.unlock() }
        self.defaultFormula = formula
        saveLocked()
    }

    public func updateBarbellWeight(_ weight: Double) {
        lock.lock()
        defer { lock.unlock() }
        self.barbellWeight = weight
        saveLocked()
    }

    public func updatePlateInventory(_ inventory: [Double: Int]) {
        lock.lock()
        defer { lock.unlock() }
        self.plateInventory = inventory
        saveLocked()
    }

    // MARK: - CSV Export

    public func exportCsv() -> String {
        lock.lock()
        defer { lock.unlock() }

        var lines: [String] = ["date,workout,exercise,set_number,weight_kg,reps,rpe,completed"]
        let exMap = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0.name) })
        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd HH:mm"

        for w in workouts.sorted(by: { $0.startedAt < $1.startedAt }) {
            let dateStr = dateFormatter.string(from: Date(timeIntervalSince1970: Double(w.startedAt) / 1000.0))
            for we in w.exercises {
                let exName = exMap[we.exerciseId] ?? we.exerciseId
                for s in we.sets {
                    let line = [
                        dateStr,
                        "\"\(w.name)\"",
                        "\"\(exName)\"",
                        "\(s.position + 1)",
                        String(format: "%.2f", s.weightKg),
                        "\(s.reps)",
                        s.rpe.map { String(format: "%.1f", $0) } ?? "",
                        s.completed ? "1" : "0"
                    ].joined(separator: ",")
                    lines.append(line)
                }
            }
        }
        return lines.joined(separator: "\n") + "\n"
    }
}
