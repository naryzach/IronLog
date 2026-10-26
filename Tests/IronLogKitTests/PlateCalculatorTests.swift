import XCTest
@testable import IronLogKit

final class PlateCalculatorTests: XCTestCase {
    func testStandardBarbellLoad() {
        // Target 225 lb on 45 lb bar: 180 lb on plates = 90 lb per side -> 2x45
        let load = PlateCalculator.compute(target: 225.0, bar: 45.0, inventory: PlateCalculator.standardLbPlates)
        XCTAssertTrue(load.exact)
        XCTAssertEqual(load.total, 225.0, accuracy: 0.001)
        XCTAssertEqual(load.perSide, [45.0, 45.0])
    }

    func testUnevenPlateBreakdown() {
        // Target 185 lb on 45 lb bar: 140 lb on plates = 70 lb per side -> 45 + 25
        let load = PlateCalculator.compute(target: 185.0, bar: 45.0, inventory: PlateCalculator.standardLbPlates)
        XCTAssertTrue(load.exact)
        XCTAssertEqual(load.total, 185.0, accuracy: 0.001)
        XCTAssertEqual(load.perSide, [45.0, 25.0])
    }

    func testEmptyBar() {
        let load = PlateCalculator.compute(target: 45.0, bar: 45.0, inventory: PlateCalculator.standardLbPlates)
        XCTAssertTrue(load.exact)
        XCTAssertEqual(load.perSide.count, 0)
    }
}
