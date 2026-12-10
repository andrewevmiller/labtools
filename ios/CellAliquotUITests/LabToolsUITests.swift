import XCTest

/// Smoke tests that mirror the Android UI tests.
final class LabToolsUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launch()
    }

    private func type(_ id: String, _ text: String) {
        let field = app.textFields[id]
        XCTAssertTrue(field.waitForExistence(timeout: 5), "missing field \(id)")
        focus(field, id)
        if let current = field.value as? String, !current.isEmpty {
            field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: current.count))
        }
        field.typeText(text)
    }

    /// Tap until the field really has keyboard focus. On a slow simulator a
    /// single tap can return before focus moves, and typeText then fails.
    private func focus(_ field: XCUIElement, _ id: String) {
        let focused = NSPredicate(format: "hasKeyboardFocus == true")
        for _ in 0..<3 {
            field.tap()
            let waiter = XCTNSPredicateExpectation(predicate: focused, object: field)
            if XCTWaiter().wait(for: [waiter], timeout: 3) == .completed { return }
        }
        XCTFail("field \(id) never took keyboard focus")
    }

    private func enterCase1() {
        type("Stock concentration, number", "2.4")
        type("Stock concentration, power of ten", "6")
        type("Stock volume in mL", "10")
        type("Target concentration, number", "1")
        type("Target concentration, power of ten", "6")
        type("Aliquot volume in mL", "1")
    }

    private func tapCalculate() {
        let button = app.buttons["calculate"]
        if !button.isHittable { app.swipeUp() }
        button.tap()
    }

    func testCase1ShowsTwentyFourAliquots() {
        enterCase1()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "ADVANCED")).firstMatch.tap()
        type("Overage %", "0")
        tapCalculate()
        XCTAssertTrue(app.staticTexts["24 aliquots of 1.00 mL"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["DILUTE"].exists)
    }

    func testShowTheMathRevealsAndHidesTheWorking() {
        enterCase1()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "ADVANCED")).firstMatch.tap()
        type("Overage %", "0")
        tapCalculate()
        XCTAssertTrue(app.staticTexts["24 aliquots of 1.00 mL"].waitForExistence(timeout: 5))

        let toggle = app.buttons["showMath"]
        XCTAssertFalse(app.staticTexts["Stock to add (C₁V₁ = C₂V₂)"].exists)
        if !toggle.isHittable { app.swipeUp() }
        toggle.tap()

        // Opening scrolls the working into view, and it matches the protocol:
        // case 1 with no overage is 24 aliquots, so 10.00 mL of stock in 24.00 mL total.
        XCTAssertTrue(app.staticTexts["Cells in the stock"].waitForExistence(timeout: 5))
        XCTAssertTrue(toggle.isHittable)
        XCTAssertEqual(toggle.value as? String, "Expanded")
        XCTAssertTrue(app.staticTexts["Stock to add (C₁V₁ = C₂V₂)"].exists)
        XCTAssertTrue(app.staticTexts["= 24 aliquots"].exists)
        XCTAssertTrue(app.staticTexts["= 10.00 mL"].exists)
        XCTAssertTrue(app.staticTexts["= 14.00 mL"].exists)

        toggle.tap()
        XCTAssertFalse(app.staticTexts["Stock to add (C₁V₁ = C₂V₂)"].exists)
        XCTAssertEqual(toggle.value as? String, "Collapsed")
    }

    func testZeroConcentrationShowsAnInlineError() {
        enterCase1()
        type("Stock concentration, number", "0")
        tapCalculate()
        XCTAssertTrue(app.staticTexts["Stock concentration must be greater than 0."].waitForExistence(timeout: 5))
    }

    func testUnitToggleConvertsTheTypedValue() {
        type("Aliquot volume in mL", "1")
        app.buttons["Aliquot volume unit µL"].tap()
        XCTAssertEqual(app.textFields["Aliquot volume in µL"].value as? String, "1000")
    }
}
