import Foundation
import AliquotCalc

// The iOS counterpart of the Android AliquotViewModel. All math, parsing and
// formatting come from the shared Kotlin module (AliquotCalc); this file only
// holds form state, persistence and navigation.

enum Screen { case input, results, settings }

enum VolUnit: String, Codable, CaseIterable, Hashable {
    case ul, ml
    var kotlin: VolumeUnit { self == .ul ? VolumeUnit.ul : VolumeUnit.ml }
    var label: String { kotlin.label }
}

struct Form {
    var stockMantissa = ""
    var stockExponent = "6"
    var stockVolume = ""
    var stockUnit = VolUnit.ml
    var targetMantissa = ""
    var targetExponent = "6"
    var aliquotVolume = ""
    var aliquotUnit = VolUnit.ml
    var specificN = false
    var nText = ""
    var overagePct = "5"
    var viabilityPct = ""
    var spinLossPct = "15"
    var advancedOpen = false
}

struct AppSettings: Codable, Equatable {
    var minPipetteUl = 2.0
    var precisionUl = 0.1
    var defaultOverage = 0.05
    var defaultSpinLoss = 0.15
    /// nil = automatic mL/µL choice.
    var forcedUnit: VolUnit? = nil
}

struct Preset: Codable, Hashable, Identifiable {
    var id: String { name }
    let name: String
    let targetMantissa: String
    let targetExponent: String
    let aliquotVolume: String
    let aliquotUnit: VolUnit
}

struct ResultState {
    let input: AliquotInput
    let plan: AliquotPlan
    let options: DisplayOptions
}

/// Field keys match the Kotlin ValidationError.Field names.
enum FieldKey {
    static let stockConc = "STOCK_CONC", stockVol = "STOCK_VOL", targetConc = "TARGET_CONC", aliquotVol = "ALIQUOT_VOL"
    static let n = "N", viability = "VIABILITY", overage = "OVERAGE", spinLoss = "SPIN_LOSS"
}

@MainActor
final class AppModel: ObservableObject {
    @Published var screen = Screen.input
    @Published var form = Form() { didSet { if !errors.isEmpty { errors = [:] } } }
    @Published var errors: [String: String] = [:]
    @Published var result: ResultState?
    @Published var settings: AppSettings
    @Published var presets: [Preset]
    @Published var message: String?

    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let s = (defaults.data(forKey: "settings")).flatMap { try? JSONDecoder().decode(AppSettings.self, from: $0) } ?? AppSettings()
        settings = s
        presets = (defaults.data(forKey: "presets")).flatMap { try? JSONDecoder().decode([Preset].self, from: $0) } ?? []
        form.overagePct = FormatKt.plainNumber(x: s.defaultOverage * 100)
        form.spinLossPct = FormatKt.plainNumber(x: s.defaultSpinLoss * 100)
    }

    // MARK: Form

    /// Flips a unit and converts the typed value so the physical volume is unchanged.
    func setStockUnit(_ u: VolUnit) {
        form.stockVolume = FormatKt.convertVolumeText(text: form.stockVolume, from: form.stockUnit.kotlin, to: u.kotlin)
        form.stockUnit = u
    }

    func setAliquotUnit(_ u: VolUnit) {
        form.aliquotVolume = FormatKt.convertVolumeText(text: form.aliquotVolume, from: form.aliquotUnit.kotlin, to: u.kotlin)
        form.aliquotUnit = u
    }

    func calculate() {
        let f = form
        var e: [String: String] = [:]
        let need = "Enter a number."

        let cs = FormatKt.parseSci(mantissa: f.stockMantissa, exponent: f.stockExponent)?.doubleValue
        if cs == nil { e[FieldKey.stockConc] = need }
        let vs = FormatKt.parseDecimal(text: f.stockVolume).map { f.stockUnit.kotlin.toMl(value: $0.doubleValue) }
        if vs == nil { e[FieldKey.stockVol] = need }
        let ct = FormatKt.parseSci(mantissa: f.targetMantissa, exponent: f.targetExponent)?.doubleValue
        if ct == nil { e[FieldKey.targetConc] = need }
        let va = FormatKt.parseDecimal(text: f.aliquotVolume).map { f.aliquotUnit.kotlin.toMl(value: $0.doubleValue) }
        if va == nil { e[FieldKey.aliquotVol] = need }

        var n: KotlinInt? = nil
        if f.specificN {
            if let v = Int32(f.nText.trimmingCharacters(in: .whitespaces)) { n = KotlinInt(int: v) }
            else { e[FieldKey.n] = "Enter a whole number, or choose Max aliquots." }
        }
        // Blank optional fields fall back to the defaults (overage, spin loss) or off (viability).
        func pct(_ text: String, _ key: String, blank: Double?) -> Double? {
            if text.trimmingCharacters(in: .whitespaces).isEmpty { return blank }
            guard let v = FormatKt.parseDecimal(text: text)?.doubleValue else { e[key] = need; return nil }
            return v / 100
        }
        let overage = pct(f.overagePct, FieldKey.overage, blank: settings.defaultOverage)
        let viability = pct(f.viabilityPct, FieldKey.viability, blank: nil)
        let spinLoss = pct(f.spinLossPct, FieldKey.spinLoss, blank: settings.defaultSpinLoss)

        guard e.isEmpty, let cs, let vs, let ct, let va, let overage, let spinLoss else { return fail(e) }

        let input = AliquotInput(
            stockConc: cs, stockVolMl: vs, targetConc: ct, aliquotVolMl: va,
            nRequested: n, overage: overage,
            viability: viability.map { KotlinDouble(double: $0) },
            spinLoss: spinLoss, minPipetteUl: settings.minPipetteUl)

        let invalid = AliquotCalculatorKt.validate(input: input)
        if !invalid.isEmpty {
            for err in invalid where e[err.field.name] == nil { e[err.field.name] = err.message }
            return fail(e)
        }
        let options = DisplayOptions(
            forcedUnit: settings.forcedUnit?.kotlin,
            ulDecimals: FormatKt.decimalsFor(precisionUl: settings.precisionUl),
            diluentName: "medium")
        result = ResultState(input: input, plan: AliquotCalculatorKt.planAliquots(input: input), options: options)
        screen = .results
    }

    private func fail(_ e: [String: String]) {
        let advanced = [FieldKey.overage, FieldKey.viability, FieldKey.spinLoss].contains { e[$0] != nil }
        if advanced { form.advancedOpen = true }
        errors = e
    }

    // MARK: Settings and presets

    func saveSettings(_ s: AppSettings) {
        settings = s
        defaults.set(try? JSONEncoder().encode(s), forKey: "settings")
        screen = .input
        message = "Settings saved"
    }

    func savePreset(named raw: String) {
        let name = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty else { return }
        let p = Preset(name: name, targetMantissa: form.targetMantissa, targetExponent: form.targetExponent,
                       aliquotVolume: form.aliquotVolume, aliquotUnit: form.aliquotUnit)
        presets = presets.filter { $0.name != name } + [p]
        storePresets()
        message = "Preset \"\(name)\" saved"
    }

    func applyPreset(_ p: Preset) {
        form.targetMantissa = p.targetMantissa
        form.targetExponent = p.targetExponent
        form.aliquotVolume = p.aliquotVolume
        form.aliquotUnit = p.aliquotUnit
    }

    func deletePreset(_ name: String) {
        presets.removeAll { $0.name == name }
        storePresets()
    }

    private func storePresets() {
        defaults.set(try? JSONEncoder().encode(presets), forKey: "presets")
    }
}
