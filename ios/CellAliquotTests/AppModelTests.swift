import XCTest
import AliquotCalc
@testable import CellAliquot

/// Tests the Swift glue around the shared Kotlin math: parsing, unit
/// conversion, error mapping, settings and presets.
@MainActor
final class AppModelTests: XCTestCase {
    private var defaults: UserDefaults!

    override func setUp() async throws {
        defaults = UserDefaults(suiteName: "AppModelTests-\(UUID().uuidString)")
    }

    private func makeModel() -> AppModel { AppModel(defaults: defaults) }

    /// Acceptance case 1 typed into the form.
    private func enterCase1(_ m: AppModel) {
        m.form.stockMantissa = "2.4"; m.form.stockExponent = "6"; m.form.stockVolume = "10"
        m.form.targetMantissa = "1"; m.form.targetExponent = "6"; m.form.aliquotVolume = "1"
        m.form.overagePct = "0"
    }

    func testCalculateMapsToDilutePlan() throws {
        let m = makeModel()
        enterCase1(m)
        m.calculate()
        XCTAssertEqual(m.screen, .results)
        let r = try XCTUnwrap(m.result)
        let plan = try XCTUnwrap(r.plan as? AliquotPlan.Dilute)
        XCTAssertEqual(plan.n, 24)
        XCTAssertEqual(plan.bulkStockMl, 10.0, accuracy: 0.01)
        XCTAssertEqual(r.input.stockConc, 2.4e6, accuracy: 1e-6)
        XCTAssertEqual(ProtocolKt.headline(plan: r.plan, input: r.input, opts: r.options), "24 aliquots of 1.00 mL")
    }

    func testEachCaseMapsToItsKotlinType() {
        let m = makeModel()
        enterCase1(m)
        m.form.stockMantissa = "1"; m.form.stockVolume = "5"
        m.calculate()
        XCTAssertTrue(m.result?.plan is AliquotPlan.SplitOnly)

        m.form.stockMantissa = "5"; m.form.stockExponent = "5"; m.form.stockVolume = "20"
        m.form.targetMantissa = "2"; m.form.aliquotVolume = "0.5"
        m.calculate()
        XCTAssertTrue(m.result?.plan is AliquotPlan.Concentrate)

        enterCase1(m)
        m.form.specificN = true; m.form.nText = "30"
        m.calculate()
        XCTAssertTrue(m.result?.plan is AliquotPlan.Insufficient)
    }

    func testBlankFieldsGetTheirOwnErrors() {
        let m = makeModel()
        m.calculate()
        XCTAssertEqual(Set(m.errors.keys), [FieldKey.stockConc, FieldKey.stockVol, FieldKey.targetConc, FieldKey.aliquotVol])
        XCTAssertEqual(m.screen, .input)
    }

    func testKotlinValidationMessageReachesTheField() {
        let m = makeModel()
        enterCase1(m)
        m.form.stockMantissa = "0"
        m.calculate()
        XCTAssertEqual(m.errors[FieldKey.stockConc], "Stock concentration must be greater than 0.")
    }

    func testAdvancedErrorOpensAdvancedSection() {
        let m = makeModel()
        enterCase1(m)
        m.form.viabilityPct = "150"
        m.calculate()
        XCTAssertNotNil(m.errors[FieldKey.viability])
        XCTAssertTrue(m.form.advancedOpen)
    }

    func testEditingClearsErrors() {
        let m = makeModel()
        m.calculate()
        XCTAssertFalse(m.errors.isEmpty)
        m.form.stockMantissa = "1"
        XCTAssertTrue(m.errors.isEmpty)
    }

    func testUnitToggleConvertsAndStoresMl() throws {
        let m = makeModel()
        enterCase1(m)
        m.setAliquotUnit(.ul)
        XCTAssertEqual(m.form.aliquotVolume, "1000")
        m.calculate()
        XCTAssertEqual(try XCTUnwrap(m.result).input.aliquotVolMl, 1.0, accuracy: 1e-12)
    }

    func testPercentagesBecomeFractionsAndBlanksUseDefaults() throws {
        let m = makeModel()
        enterCase1(m)
        m.form.overagePct = ""; m.form.viabilityPct = "90"; m.form.spinLossPct = ""
        m.calculate()
        let input = try XCTUnwrap(m.result).input
        XCTAssertEqual(input.overage, 0.05, accuracy: 1e-12)
        XCTAssertEqual(input.viability?.doubleValue ?? -1, 0.9, accuracy: 1e-12)
        XCTAssertEqual(input.spinLoss, 0.15, accuracy: 1e-12)
    }

    func testSettingsPersistAndSeedANewModel() {
        let m = makeModel()
        m.saveSettings(AppSettings(minPipetteUl: 5, precisionUl: 0.01, defaultOverage: 0.1, defaultSpinLoss: 0.2, forcedUnit: .ul))
        XCTAssertEqual(m.screen, .input)
        let again = makeModel()
        XCTAssertEqual(again.settings.minPipetteUl, 5)
        XCTAssertEqual(again.form.overagePct, "10")
        XCTAssertEqual(again.form.spinLossPct, "20")
        enterCase1(again)
        again.calculate()
        XCTAssertEqual(again.result?.options.ulDecimals, 2)
        XCTAssertEqual(again.result?.input.minPipetteUl, 5)
    }

    func testPresetsSaveApplyReplaceDeleteAndPersist() {
        let m = makeModel()
        m.form.targetMantissa = "2"; m.form.targetExponent = "5"; m.form.aliquotVolume = "250"; m.form.aliquotUnit = .ul
        m.savePreset(named: "  HEK293 ")
        XCTAssertEqual(m.presets.map(\.name), ["HEK293"])

        m.form.targetMantissa = ""; m.form.aliquotUnit = .ml
        m.applyPreset(m.presets[0])
        XCTAssertEqual(m.form.targetMantissa, "2")
        XCTAssertEqual(m.form.aliquotUnit, .ul)

        m.form.targetMantissa = "3"
        m.savePreset(named: "HEK293")
        XCTAssertEqual(m.presets.count, 1)
        XCTAssertEqual(makeModel().presets.first?.targetMantissa, "3")

        m.deletePreset("HEK293")
        XCTAssertTrue(makeModel().presets.isEmpty)
    }

    func testBlankPresetNameIsIgnored() {
        let m = makeModel()
        m.savePreset(named: "   ")
        XCTAssertTrue(m.presets.isEmpty)
    }

    /// The shared formatting must read the same on iOS as on Android.
    func testSharedFormattingMatchesAndroid() {
        XCTAssertEqual(FormatKt.formatCells(value: 2.4e6), "2.40 × 10⁶")
        XCTAssertEqual(FormatKt.formatVolume(ml: 0.41666666, forced: nil, ulDecimals: 1), "416.7 µL")
        XCTAssertEqual(FormatKt.plainNumber(x: 1000), "1000")
    }
}
