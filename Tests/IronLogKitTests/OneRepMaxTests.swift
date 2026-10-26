import XCTest
@testable import IronLogKit

final class OneRepMaxTests: XCTestCase {
    func testEpleyFormula() {
        // 200 lb for 10 reps -> 200 * (1 + 10/30) = 266.67 lb
        let est = OneRepMax.epley(weight: 200.0, reps: 10)
        XCTAssertEqual(est, 266.666, accuracy: 0.01)
    }

    func testBrzyckiFormula() {
        // 200 lb for 10 reps -> 200 * 36 / 27 = 266.67 lb
        let est = OneRepMax.brzycki(weight: 200.0, reps: 10)
        XCTAssertEqual(est, 266.666, accuracy: 0.01)
    }

    func testSingleRepIsOwnMax() {
        let est = OneRepMax.estimate(weight: 315.0, reps: 1)
        XCTAssertEqual(est!, 315.0, accuracy: 0.001)
    }

    func testWeightForRepsInversion() {
        let max1Rm = 300.0
        let weightFor10 = OneRepMax.weightForReps(oneRepMax: max1Rm, reps: 10, formula: .epley)
        let calcBack = OneRepMax.epley(weight: weightFor10, reps: 10)
        XCTAssertEqual(calcBack, max1Rm, accuracy: 0.01)
    }
}
