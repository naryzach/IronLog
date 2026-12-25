import XCTest
@testable import IronLogKit

final class RepositoryTests: XCTestCase {
    private var folder: URL!

    override func setUp() { folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString) }
    override func tearDown() { try? FileManager.default.removeItem(at: folder) }

    private func open() -> IronLogRepository { IronLogRepository(baseDirectory: folder) }
    private var file: URL { folder.appendingPathComponent("iron_log.json") }

    private func workout(_ id: String, start: Int64 = 1_000_000, finished: Bool = true, sets: [WorkoutSet]) -> Workout {
        Workout(
            id: id, name: "Test", startedAt: start, finishedAt: finished ? start + 60_000 : nil,
            exercises: [WorkoutExercise(exerciseId: "barbell_bench_press", position: 0, sets: sets.enumerated().map {
                var set = $0.element
                set.position = $0.offset
                return set
            })]
        )
    }

    private func set(_ kg: Double, _ reps: Int, done: Bool = true) -> WorkoutSet {
        WorkoutSet(position: 0, weightKg: kg, reps: reps, completed: done, completedAt: done ? 1_030_000 : nil)
    }

    func testDataSurvivesARestart() {
        let first = open()
        XCTAssertTrue(first.workouts.isEmpty)
        XCTAssertFalse(first.routines.isEmpty)
        first.saveWorkout(workout("w1", sets: [set(100, 5)]))
        first.updateSettings { $0.unit = .kg; $0.programOneRmKg = ["back_squat": 140] }
        let second = open()
        XCTAssertEqual(second.workouts, first.workouts)
        XCTAssertEqual(second.settings, first.settings)
        XCTAssertEqual(second.exercises.count, first.exercises.count)
        XCTAssertNil(second.file.problem)
    }

    func testDamagedDataIsNotReplacedByAFreshStart() throws {
        let first = open()
        first.saveWorkout(workout("w1", sets: [set(100, 5)]))
        _ = open()
        let good = try Data(contentsOf: file)
        try good.prefix(good.count / 2).write(to: file)
        let second = open()
        XCTAssertEqual(second.workouts.map(\.id), ["w1"])
        guard case .restoredFromCopy(let damaged)? = second.file.problem else { return XCTFail("Not reported") }
        XCTAssertTrue(FileManager.default.fileExists(atPath: folder.appendingPathComponent(damaged).path))
    }

    func testOneUnknownSettingDoesNotCostTheData() throws {
        let first = open()
        first.saveWorkout(workout("w1", sets: [set(100, 5)]))
        first.updateSettings { $0.defaultRestSeconds = 200 }
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: file)) as? [String: Any])
        var settings = try XCTUnwrap(json["settings"] as? [String: Any])
        settings["theme"] = "A theme from the future"
        settings.removeValue(forKey: "focusMode")
        json["settings"] = settings
        try JSONSerialization.data(withJSONObject: json).write(to: file)
        let second = open()
        XCTAssertNil(second.file.problem)
        XCTAssertEqual(second.workouts.count, 1)
        XCTAssertEqual(second.settings.defaultRestSeconds, 200)
        XCTAssertEqual(second.settings.theme, AppSettings().theme)
    }

    func testOnlyChangedBuiltInExercisesAreStored() throws {
        let repository = open()
        repository.saveWorkout(workout("w1", sets: [set(100, 5)]))
        XCTAssertLessThan(try Data(contentsOf: file).count, 60_000)
        var bench = try XCTUnwrap(repository.exercises.first { $0.id == "barbell_bench_press" })
        bench.tips = "My own tip"
        repository.updateExercise(bench)
        let again = open()
        XCTAssertEqual(again.exercises.first { $0.id == bench.id }?.tips, "My own tip")
        XCTAssertEqual(again.exercises.filter { $0.id == bench.id }.count, 1)
        // And the change is in an export too.
        let other = IronLogRepository(baseDirectory: folder.appendingPathComponent("other"))
        _ = try other.importFullJson(repository.exportFullJson(), mode: .replace)
        XCTAssertEqual(other.exercises.first { $0.id == bench.id }?.tips, "My own tip")
        XCTAssertEqual(other.workouts, repository.workouts)
    }

    func testDoubleIdsDoNotCrash() throws {
        let first = open()
        first.addExercise(Exercise(id: "mine", name: "Mine", equipment: .other, trackType: .weightReps, isBuiltIn: false))
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: file)) as? [String: Any])
        let exercises = try XCTUnwrap(json["exercises"] as? [[String: Any]])
        json["exercises"] = exercises + exercises
        try JSONSerialization.data(withJSONObject: json).write(to: file)
        let second = open()
        XCTAssertEqual(second.exercises.filter { $0.id == "mine" }.count, 1)
        XCTAssertFalse(second.exportCsv().isEmpty)
    }

    func testOnlyTheNewestOpenWorkoutStaysOpen() throws {
        let first = open()
        first.saveWorkout(workout("old", start: 1_000_000, finished: false, sets: [set(100, 5), set(0, 0, done: false)]))
        first.saveWorkout(workout("empty", start: 2_000_000, finished: false, sets: [set(0, 0, done: false)]))
        first.saveWorkout(workout("new", start: 3_000_000, finished: false, sets: [set(0, 0, done: false)]))
        let second = open()
        XCTAssertEqual(second.unfinishedWorkout?.id, "new")
        XCTAssertEqual(Set(second.workouts.map(\.id)), ["old", "new"])
        let old = try XCTUnwrap(second.workouts.first { $0.id == "old" })
        XCTAssertEqual(old.finishedAt, 1_030_000)
        XCTAssertEqual(old.exercises.first?.sets.count, 1)
    }

    func testNumbersStayWithinLimits() {
        let repository = open()
        repository.saveWorkout(workout("w1", sets: [set(.infinity, 5), set(1e300, .max), set(-5, -3)]))
        let sets = repository.workouts[0].exercises[0].sets
        XCTAssertEqual(sets.map(\.weightKg), [0, Limits.maxWeightKg, 0])
        XCTAssertEqual(sets.map(\.reps), [5, Limits.maxReps, 0])
        XCTAssertEqual(open().workouts, repository.workouts) // Infinity could not even be saved.
        XCTAssertEqual(Limits.number("82,5"), 82.5)
        XCTAssertNil(Limits.number("1e999"))
        XCTAssertEqual(Limits.whole(1e30, max: 50), 50)
        XCTAssertEqual(Limits.whole(.nan, max: 50), 0)
        let load = PlateCalculator.compute(target: 1e30, bar: 45, inventory: [45: 1_000_000])
        XCTAssertFalse(load.exact)
    }

    func testImportThatBringsNothingSaysSo() throws {
        let repository = open()
        XCTAssertThrowsError(try repository.importFullJson("{\"routines\": []}", mode: .merge))
        XCTAssertThrowsError(try repository.importFullJson("not json", mode: .merge))
        XCTAssertThrowsError(try repository.importRoutinesText("{\"routines\": [{\"name\": \"Empty\", \"exercises\": []}]}", assumedUnit: .lb))
        let before = repository.routines
        XCTAssertThrowsError(try repository.importFullJson("{\"schemaVersion\": 3}", mode: .replace))
        XCTAssertEqual(repository.routines, before)
        // Everything in this file is here already.
        XCTAssertThrowsError(try repository.importFullJson(repository.exportFullJson(), mode: .merge))
    }

    func testBackupOfTheAndroidApp() throws {
        let backup = """
        {"format": "ironlog", "schemaVersion": 1, "exportedAt": 1,
         "settings": {"weight_unit": "KG"},
         "favoriteBuiltIns": ["barbell_bench_press"],
         "exercises": [{"id": "own", "name": "Sled drag", "equipment": "OTHER", "trackType": "DURATION", "primaryMuscles": ["QUADS"], "secondaryMuscles": [], "isBuiltIn": false}],
         "workouts": [{"id": "a1", "name": "Push", "startedAt": 1000000, "finishedAt": 4600000, "exercises": [
            {"id": "e1", "exerciseId": "barbell_bench_press", "position": 0, "sets": [
              {"id": "s1", "position": 0, "weightKg": 60, "reps": 8, "type": "WARMUP", "completed": true},
              {"id": "s2", "position": 1, "weightKg": 100, "reps": 5, "type": "NORMAL", "completed": true}]}]}],
         "routines": [{"id": "r1", "name": "Push", "items": [{"id": "i1", "exerciseId": "barbell_bench_press", "position": 0, "targetSets": 4, "repsMin": 5, "repsMax": 8}]}]}
        """
        let repository = open()
        let unit = repository.settings.unit
        let report = try repository.importFullJson(backup, mode: .replace)
        XCTAssertEqual(report.workouts, 1)
        XCTAssertEqual(repository.workouts.first?.exercises.first?.sets.map(\.type), [.warmup, .normal])
        XCTAssertEqual(repository.routines.first?.exercises.first?.targetSetsCount, 4)
        XCTAssertEqual(repository.exercises.first { $0.id == "own" }?.trackType, .duration)
        XCTAssertEqual(repository.exercises.first { $0.id == "barbell_bench_press" }?.isFavorite, true)
        XCTAssertEqual(repository.settings.unit, unit)
    }

    func testRoutineOrderIsKept() {
        let repository = open()
        var routine = repository.routines[0]
        routine.exercises.swapAt(0, 1)
        let ids = routine.exercises.map(\.exerciseId)
        XCTAssertNotEqual(routine.orderedExercises.map(\.exerciseId), ids) // The old positions still win here.
        repository.saveRoutine(routine.renumbered)
        XCTAssertEqual(open().routines.first { $0.id == routine.id }?.orderedExercises.map(\.exerciseId), ids)
    }

    // MARK: - Finishing

    func testFinishingRemovesOrCompletesOpenSets() throws {
        var open = workout("w", finished: false, sets: [set(100, 5), set(0, 0, done: false), set(0, 8, done: false)])
        open.exercises.append(WorkoutExercise(exerciseId: "other", position: 1, supersetId: "x", sets: [set(0, 0, done: false)]))
        open.exercises[0].supersetId = "x"

        let discarded = try XCTUnwrap(open.finished(at: 2_000_000, completeAll: false, previous: { _ in [] }, track: { _ in .weightReps }))
        XCTAssertEqual(discarded.exercises.count, 1)
        XCTAssertEqual(discarded.completedSetsCount, 1)
        XCTAssertNil(discarded.exercises[0].supersetId)
        XCTAssertEqual(discarded.finishedAt, 2_000_000)

        let last = [set(90, 6), set(95, 6), set(97, 6)]
        let completed = try XCTUnwrap(open.finished(
            at: 2_000_000, completeAll: true,
            previous: { $0 == "other" ? [] : last }, track: { _ in .weightReps }
        ))
        XCTAssertEqual(completed.exercises.count, 1) // Nothing is known about the other one.
        XCTAssertEqual(completed.exercises[0].sets.map(\.weightKg), [100, 95, 97])
        XCTAssertEqual(completed.exercises[0].sets.map(\.reps), [5, 6, 8])
        XCTAssertTrue(completed.exercises[0].sets.allSatisfy(\.completed))

        let nothing = workout("w", finished: false, sets: [set(0, 0, done: false)])
        XCTAssertNil(nothing.finished(at: 1, completeAll: false, previous: { _ in [] }, track: { _ in nil }))
    }

    // MARK: - Search

    func testSearchFindsWordsInAnyOrder() {
        let all = ExerciseSeed.defaultExercises()
        var search = ExerciseSearch()
        search.text = " barbell  BENCH"
        let found = search.results(in: all)
        XCTAssertTrue(found.contains { $0.id == "barbell_bench_press" })
        XCTAssertLessThan(found.count, all.count / 4)
        XCTAssertEqual(search.results(in: all, usage: ["incline_barbell_bench_press": 3]).first?.id, "incline_barbell_bench_press")
        search.text = "no such thing"
        XCTAssertTrue(search.results(in: all).isEmpty)
        search.text = ""
        search.archived = true
        XCTAssertTrue(search.results(in: all).isEmpty)
    }
}
