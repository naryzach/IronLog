import XCTest
@testable import IronLogKit

final class IronLogParityTests: XCTestCase {

    func testRoutineSupersetsJoinLeaveAndNormalize() {
        var ids: [String?] = [nil, nil, nil, nil]
        ids = RoutineSupersets.joinWithNext(ids, index: 0)
        XCTAssertNotNil(ids[0])
        XCTAssertEqual(ids[0], ids[1])
        XCTAssertNil(ids[2])

        // Extending the superset to index 2
        ids = RoutineSupersets.joinWithNext(ids, index: 1)
        XCTAssertEqual(ids[0], ids[2])
        XCTAssertEqual(RoutineSupersets.runs(ids), [0..<3])

        // Leaving index 1 leaves singletons at 0 and 2 which normalize to nil
        let afterLeave = RoutineSupersets.leave(ids, index: 1)
        XCTAssertEqual(afterLeave, [nil, nil, nil, nil])
    }

    func testSupersetMarksCycleSixSlots() {
        let ids: [String?] = ["a", "a", "b", "b", nil, "c", "c", "c"]
        let marks = SupersetMarks.of(ids)
        XCTAssertEqual(marks[0]?.slot, 0)
        XCTAssertEqual(marks[0]?.position, 1)
        XCTAssertEqual(marks[0]?.size, 2)
        XCTAssertEqual(marks[1]?.slot, 0)
        XCTAssertEqual(marks[1]?.position, 2)
        XCTAssertEqual(marks[2]?.slot, 1)
        XCTAssertNil(marks[4])
        XCTAssertEqual(marks[5]?.slot, 2)
        XCTAssertEqual(marks[7]?.position, 3)
        XCTAssertEqual(marks[7]?.size, 3)
    }

    func testStepSizesDefaultsCleaningAndCodec() {
        XCTAssertEqual(StepSizes.defaultWeight(.lb), [5.0, 2.5, 1.0])
        XCTAssertEqual(StepSizes.defaultWeight(.kg), [2.5, 1.25, 0.5])
        XCTAssertEqual(StepSizes.defaultSeconds, [5, 1])

        let cleaned = StepSizes.cleanWeight([5.0, -1.0, 5.0, 2.5, 1.0, 0.5], unit: .lb)
        XCTAssertEqual(cleaned, [5.0, 2.5, 1.0])

        let encoded = StepSizes.encodeWeight(cleaned)
        XCTAssertEqual(StepSizes.decodeWeight(encoded), [5.0, 2.5, 1.0])
        XCTAssertEqual(StepSizes.decodeSeconds(StepSizes.encodeSeconds([10, 5, 1])), [10, 5, 1])
        XCTAssertEqual(StepSizes.next(index: 2, size: 3), 0)
    }

    func testStopwatchMathAndRestTimerAdjustment() {
        XCTAssertEqual(StopwatchMath.elapsedSeconds(startedAtMs: 1_000, nowMs: 16_500), 15)
        XCTAssertEqual(StopwatchMath.targetAfterMs(targetSec: 45), 45_000)
        XCTAssertNil(StopwatchMath.targetAfterMs(targetSec: 0))

        let now = Date(timeIntervalSince1970: 1_000)
        let rest = RestTimerState(endDate: now.addingTimeInterval(60), totalSeconds: 60)
        XCTAssertEqual(rest.remainingSeconds(at: now), 60)
        XCTAssertFalse(rest.isExpired(at: now))
        let extended = rest.adjusted(by: 15, now: now)
        XCTAssertEqual(extended?.remainingSeconds(at: now), 75)
        XCTAssertNil(rest.adjusted(by: -90, now: now))
    }

    func testVolumeLandmarksZones() {
        let chest = VolumeLandmarks.of(.chest)
        XCTAssertLessThan(chest.mev, chest.mavLow)
        XCTAssertLessThanOrEqual(chest.mavLow, chest.mavHigh)
        XCTAssertLessThan(chest.mavHigh, chest.mrv)

        XCTAssertEqual(VolumeLandmarks.zoneFor(weeklySets: Double(chest.mev - 1), landmark: chest), .belowMev)
        XCTAssertEqual(VolumeLandmarks.zoneFor(weeklySets: Double(chest.mavLow), landmark: chest), .mavOptimal)
        XCTAssertEqual(VolumeLandmarks.zoneFor(weeklySets: Double(chest.mrv + 2), landmark: chest), .overMrv)
    }

    func testPlateCalculatorStepUpAndDown() {
        let up = PlateCalculator.step(current: 135, bar: 45, inventory: PlateCalculator.standardLbPlates, direction: 1)
        XCTAssertEqual(up, 137.5)
        let down = PlateCalculator.step(current: 135, bar: 45, inventory: PlateCalculator.standardLbPlates, direction: -1)
        XCTAssertEqual(down, 132.5)
    }

    func testChartSpacingProportionalByDate() {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        let d0 = cal.date(from: DateComponents(year: 2026, month: 1, day: 1))!
        let d1 = cal.date(from: DateComponents(year: 2026, month: 1, day: 11))!
        let d2 = cal.date(from: DateComponents(year: 2026, month: 1, day: 21))!
        let d3 = cal.date(from: DateComponents(year: 2026, month: 1, day: 31))!

        let fractions = ChartSpacing.xFractions(dates: [d0, d1, d3], calendar: cal)
        XCTAssertEqual(fractions[0], 0.0, accuracy: 0.001)
        XCTAssertEqual(fractions[1], 1.0 / 3.0, accuracy: 0.01)
        XCTAssertEqual(fractions[2], 1.0, accuracy: 0.001)

        let even = ChartSpacing.xFractions(dates: [d0, d1, d2], calendar: cal)
        XCTAssertEqual(even[1], 0.5, accuracy: 0.01)
    }

    func testRoutineImporterMarkdownFenceAndSupersetParsing() throws {
        let fenced = """
        ```json
        {
          "name": "Upper A",
          "exercises": [
            { "name": "Barbell Bench Press", "sets": 3, "reps": "6-8", "superset": "A" },
            { "name": "Barbell Row", "sets": 3, "reps": "8-10", "superset": "A" }
          ]
        }
        ```
        """
        let stripped = RoutineImporter.stripMarkdownFences(fenced)
        XCTAssertTrue(stripped.hasPrefix("{"))

        let parsed = try RoutineImporter.parse(fenced, assumedUnit: .lb)
        XCTAssertEqual(parsed.count, 1)
        XCTAssertEqual(parsed[0].name, "Upper A")
        XCTAssertEqual(parsed[0].exercises.count, 2)
        XCTAssertNotNil(parsed[0].exercises[0].supersetLabel)
        XCTAssertEqual(parsed[0].exercises[0].supersetLabel, parsed[0].exercises[1].supersetLabel)
    }

    func testPresetProgramsCatalogPresent() {
        XCTAssertGreaterThanOrEqual(PresetProgram.allCases.count, 10)
        XCTAssertTrue(PresetProgram.allCases.contains(where: { $0.usesTrainingMax }))
        XCTAssertTrue(PresetProgram.allCases.contains(where: { $0.usesFiveThreeOneCycle }))
    }

    func testWeakSpotsSuggestsExercisesForUnworkedMuscles() {
        let exercises = ExerciseSeed.curatedExercises
        XCTAssertGreaterThan(exercises.count, 50)
        let suggestion = WeakSpots.suggest(
            muscleSets: [:],
            exercises: exercises,
            loggedCounts: [:],
            target: 10.0
        )
        XCTAssertFalse(suggestion.targetMuscles.isEmpty)
        XCTAssertFalse(suggestion.exercises.isEmpty)
    }
}
