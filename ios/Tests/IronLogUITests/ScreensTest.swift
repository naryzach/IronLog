import XCTest

/// Goes through the app like a person would, and saves a picture of every screen.
/// The tests run in the order of their names on a new simulator, and each one goes on with the data of the one before.
final class ScreensTest: XCTestCase {
    private let app = XCUIApplication()
    private var isReporting = false

    override func setUp() {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
        app.launch()
    }

    override func tearDown() { XCUIDevice.shared.orientation = .portrait }

    /// Leaves the reason and what was on the screen next to the pictures. The build prints it.
    override func record(_ issue: XCTIssue) {
        // SwiftUI says this about its own bar above the keyboard, which has no size yet when it comes up.
        // It is left out before the app is asked for anything, because asking can bring up the next message.
        if issue.compactDescription.contains("Invalid frame dimension") { return }
        let folder = ProcessInfo.processInfo.environment["SCREENS"]
        if let folder, isReporting {
            // Something went wrong while the reason was being written down. Without this, nobody would know what.
            let file = URL(fileURLWithPath: folder).appendingPathComponent("problem-\(name.suffix(14).filter(\.isLetter))-\(ProcessInfo.processInfo.processIdentifier).txt")
            try? FileManager.default.createDirectory(atPath: folder, withIntermediateDirectories: true)
            try? Data("\(name), while reporting: \(issue.compactDescription)\n".utf8).write(to: file)
        }
        if let folder, !isReporting {
            isReporting = true
            defer { isReporting = false }
            let width = Int(min(app.frame.width, app.frame.height))
            let line = issue.sourceCodeContext.location?.lineNumber ?? 0
            let report = "\(name) on \(width), line \(line): \(issue.compactDescription)\n\(app.debugDescription)\n"
            try? FileManager.default.createDirectory(atPath: folder, withIntermediateDirectories: true)
            try? Data(report.utf8).write(to: URL(fileURLWithPath: folder).appendingPathComponent("problem-\(width)-\(line).txt"))
        }
        super.record(issue)
    }

    // MARK: - Helpers

    private func picture(_ name: String, after seconds: Double = 0.7) {
        Thread.sleep(forTimeInterval: seconds)
        guard let folder = ProcessInfo.processInfo.environment["SCREENS"] else { return }
        let size = app.frame.size
        let file = "\(Int(min(size.width, size.height)))-\(name).jpg"
        try? FileManager.default.createDirectory(atPath: folder, withIntermediateDirectories: true)
        try? XCUIScreen.main.screenshot().image.jpegData(compressionQuality: 0.7)?
            .write(to: URL(fileURLWithPath: folder).appendingPathComponent(file))
    }

    private func button(_ name: String) -> XCUIElement { app.buttons[name].firstMatch }

    private func tap(_ name: String, scroll: Bool = false, line: UInt = #line) {
        tap(button(name), name, scroll: scroll, line: line)
    }

    /// Scrolls down to the element first, when asked to.
    private func tap(_ element: XCUIElement, _ name: String, scroll: Bool = false, line: UInt = #line) {
        if scroll {
            for _ in 0..<12 where !(element.exists && element.isHittable) { app.swipeUp(velocity: .slow) }
            // Half under the tab bar it counts as reachable, but the tap would go to the bar.
            if element.exists, element.frame.maxY > app.frame.height - 110 { app.swipeUp(velocity: .slow) }
        }
        guard element.waitForExistence(timeout: 5) else {
            picture("99-missing-\(line)")
            return XCTFail("There is no \(name)", line: line)
        }
        element.tap()
    }

    /// Types into a field, in place of what is there.
    private func type(_ text: String, into label: String, line: UInt = #line) {
        let field = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@ AND (elementType == %d OR elementType == %d OR elementType == %d)", label,
            XCUIElement.ElementType.textField.rawValue, XCUIElement.ElementType.textView.rawValue, XCUIElement.ElementType.searchField.rawValue)).firstMatch
        tap(field, "field \(label)", line: line)
        if let old = field.value as? String, !old.isEmpty, old != field.placeholderValue {
            field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: old.count))
        }
        field.typeText(text)
    }

    private func text(_ part: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", part)).firstMatch
    }

    private func see(_ part: String, line: UInt = #line) {
        guard !text(part).waitForExistence(timeout: 5) else { return }
        picture("99-missing-\(line)")
        XCTFail("\(part) is not on the screen", line: line)
    }

    /// Taps a button of a question. A tap while the question is still coming up can get lost, so it is asked for again.
    private func answer(_ name: String, line: UInt = #line) {
        let choice = app.alerts.buttons[name].firstMatch
        guard choice.waitForExistence(timeout: 5) else { return XCTFail("There is no question with \(name)", line: line) }
        Thread.sleep(forTimeInterval: 0.5)
        choice.tap()
        if !app.alerts.firstMatch.waitForNonExistence(timeout: 2), choice.exists { choice.tap() }
    }

    private func back() { app.navigationBars.buttons.element(boundBy: 0).tap() }

    private func allowNotifications() {
        let allow = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow"]
        if allow.waitForExistence(timeout: 5) { allow.tap() }
    }

    // MARK: - Tests

    func testA_Workout() {
        picture("01-today", after: 1.5)
        tap("Choose a workout")
        picture("02-start")
        tap("Empty workout, Add exercises as you go")
        see("Add exercise")
        tap("Focus")
        see("Add your first exercise")
        picture("03-empty-focus")
        tap("Table")
        tap("Finish")
        picture("04-finish-empty")
        answer("Finish")
        see("Next up")

        tap("Start workout")
        type("100", into: "Weight, set 1")
        picture("05-typing")
        type("8", into: "Reps, set 1")
        tap("Set 1 done")
        allowNotifications()
        picture("06-rest-bar")
        XCTAssertTrue(button("Skip").exists)
        // The row under it takes the numbers of the first one.
        tap("Set 2 done")
        XCTAssertEqual(app.textFields["Weight, set 2"].firstMatch.value as? String, "100")
        tap("Focus")
        picture("07-rest")
        tap("Skip rest")
        picture("08-focus")
        tap(button("Less, reps"), "Less, reps")
        tap("Done")
        tap("Skip rest")
        tap("Table")
        app.swipeUp()
        picture("09-table-end")
        tap("Minimize workout")
        picture("10-in-progress")
        tap("History")
        see("Resume")
        // A second workout must not take the place of the one that is running.
        app.terminate()
        app.launch()
        see("In progress")
        tap("Resume workout")
        XCTAssertEqual(app.textFields["Weight, set 1"].firstMatch.value as? String, "100")
        tap("Finish")
        picture("11-finish")
        answer("Discard unfinished")
        see("Exercises")
        picture("12-summary", after: 1.5)
        app.navigationBars.buttons["Done"].tap()
        picture("13-today-after")
    }

    func testB_PastWorkout() {
        tap("History")
        picture("20-history")
        tap("Log a past workout")
        XCTAssertFalse(app.navigationBars.buttons["Save"].isEnabled)
        tap("Add exercise")
        app.searchFields.firstMatch.tap()
        app.searchFields.firstMatch.typeText("squat barbell")
        picture("21-picker")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Back Squat,'")).firstMatch, "Back Squat")
        tap("Add (1)")
        type("82.5", into: "Weight, set 1")
        XCTAssertEqual(app.textFields["Weight, set 1"].firstMatch.value as? String, "82.5")
        type("5", into: "Reps, set 1")
        app.toolbars.buttons["Done"].firstMatch.tap()
        tap("Add set")
        picture("22-past-workout")
        app.navigationBars.buttons["Save"].tap()
        see("Past workout")
        picture("23-history-two")
        text("Past workout").tap()
        see("82.5")
        picture("24-past-summary")
        tap("Workout options")
        tap("Edit workout")
        type("90", into: "Weight, set 1")
        app.navigationBars.buttons["Save"].tap()
        see("90")
        tap("Workout options")
        tap("Repeat workout")
        see("Add exercise")
        tap("Workout options")
        tap("Discard workout")
        answer("Discard")
        // The app is shut down right after the test. Until then the workout has to be gone.
        XCTAssertTrue(button("Choose a workout").waitForExistence(timeout: 5))
        Thread.sleep(forTimeInterval: 1)
    }

    func testC_Routine() {
        tap("Choose a workout")
        tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'New routine'")).firstMatch, "New routine", scroll: true)
        let name = app.textFields["Routine name (e.g. Push Day)"]
        tap(name, "name of the routine")
        name.typeText("Test day")
        tap("Add exercise")
        app.cells.element(boundBy: 0).tap()
        app.cells.element(boundBy: 1).tap()
        picture("30-picker-superset")
        tap("Add as superset")
        picture("31-routine")
        tap("More, Sets")
        tap("Detailed (per-set / %)")
        type("62.5", into: "Weight, set 1")
        XCTAssertEqual(app.textFields["Weight, set 1"].firstMatch.value as? String, "62.5")
        picture("32-routine-detailed")
        app.navigationBars.buttons["Save"].tap()
        tap("Choose a workout")
        see("Test day")
        picture("33-start-routines")
        tap("Close")
    }

    func testD_Stats() {
        tap("Stats")
        picture("40-stats", after: 1.5)
        app.swipeUp()
        picture("41-stats-2")
        app.swipeUp()
        picture("42-stats-3")
        app.swipeUp()
        picture("43-stats-4")
    }

    func testE_More() {
        tap("More")
        picture("50-more")
        func open(_ title: String, line: UInt = #line) {
            tap(app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", title)).firstMatch, title, scroll: true, line: line)
        }
        open("Exercises")
        picture("51-exercises", after: 1.5)
        app.cells.firstMatch.tap()
        picture("52-exercise")
        app.segmentedControls.buttons["Muscles"].tap()
        picture("53-muscles")
        app.segmentedControls.buttons["History"].tap()
        picture("54-exercise-history")
        back()
        back()

        open("Preset programs")
        picture("55-programs")
        tap("Activate", scroll: true)
        picture("56-activate")
        app.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'equivalent'")).firstMatch.tap()
        app.swipeDown(velocity: .fast)
        app.swipeDown(velocity: .fast)
        picture("57-program-active")
        tap("Edit program")
        picture("58-program-edit")
        tap("Cancel")
        back()

        open("Workout & logging")
        picture("59-workout-settings")
        back()
        open("Stats & volume tracking")
        picture("60-stats-settings")
        back()
        open("Bars & plates")
        type("42.5", into: "Barbell")
        XCTAssertEqual(app.textFields["Barbell"].firstMatch.value as? String, "42.5")
        picture("61-plates")
        back()
        open("Import & export")
        picture("62-import-export")
        tap("Import from a file or text", scroll: true)
        type("{}", into: "Text to import")
        app.navigationBars.buttons["Import"].tap()
        picture("63-import-problem")
        tap("Cancel")
        tap("Share Full backup (.json)")
        picture("64-share", after: 3)
        app.terminate()
        app.launch()
        tap("More")
        open("Appearance & colors")
        picture("65-appearance")
        app.segmentedControls.buttons["Dark"].firstMatch.tap()
        picture("66-dark")
        back()
        tap("Today")
        picture("67-dark-today")
        tap("Stats")
        picture("68-dark-stats")
    }

    func testF_Landscape() {
        XCUIDevice.shared.orientation = .landscapeLeft
        picture("70-landscape", after: 2)
        tap("Start workout", scroll: true)
        picture("71-landscape-workout", after: 1.5)
        tap("Focus")
        picture("72-landscape-focus")
        tap("Workout options")
        tap("Discard workout")
        answer("Discard")
        // The app is shut down right after the test. Until then the workout has to be gone.
        XCTAssertTrue(button("Choose a workout").waitForExistence(timeout: 5))
        Thread.sleep(forTimeInterval: 1)
    }
}
