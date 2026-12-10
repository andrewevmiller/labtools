import SwiftUI
import AliquotCalc

private enum UnitChoice: String, CaseIterable, Hashable {
    case auto = "Auto", ul = "µL", ml = "mL"
    var unit: VolUnit? { self == .auto ? nil : (self == .ul ? .ul : .ml) }
    init(_ u: VolUnit?) { self = u == nil ? .auto : (u == .ul ? .ul : .ml) }
}

struct SettingsView: View {
    @Environment(\.sheet) var c
    @ObservedObject var model: AppModel
    var showLabel: Bool

    @State private var minPipette = ""
    @State private var precision = ""
    @State private var overage = ""
    @State private var spinLoss = ""
    @State private var unitChoice = UnitChoice.auto
    @State private var errors: [String: String] = [:]

    var body: some View {
        VStack(spacing: 0) {
            KickerRow(text: "Preferences") { TextAction(title: "Back") { model.screen = .input } }
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Defaults for every plan").font(SheetFont.heading).foregroundColor(c.ink)
                    row(1, "Min pipetting volume", "Warn when a volume to pipette falls below this.", $minPipette, "µL", "min")
                    row(2, "Display precision", "Rounding for display only. The math is never rounded.", $precision, "µL", "precision")
                    row(3, "Default overage", "Extra volume for pipetting loss in the bulk mix.", $overage, "%", "overage")
                    row(4, "Default spin loss", "Cells lost to centrifugation when concentrating.", $spinLoss, "%", "spin")

                    VStack(alignment: .leading, spacing: 8) {
                        HairlineRule()
                        FieldLabel(text: "Volume units")
                        Segmented(options: UnitChoice.allCases, selected: unitChoice, label: { $0.rawValue },
                                  onSelect: { unitChoice = $0 }, width: 72)
                    }

                    if !model.presets.isEmpty {
                        VStack(alignment: .leading, spacing: 4) {
                            HairlineRule()
                            FieldLabel(text: "Presets").padding(.top, 8)
                            ForEach(model.presets) { p in
                                HStack {
                                    VStack(alignment: .leading) {
                                        Text(p.name).font(SheetFont.body).foregroundColor(c.ink)
                                        Text("\(p.targetMantissa) × 10^\(p.targetExponent) cells/mL · \(p.aliquotVolume) \(p.aliquotUnit.label)")
                                            .font(SheetFont.caption).foregroundColor(c.inkMuted)
                                    }
                                    Spacer()
                                    TextAction(title: "Delete") { model.deletePreset(p.name) }
                                }
                            }
                        }
                    }

                    PrimaryButton(title: "Save") { save() }
                    Placemat(seed: 11).frame(height: 64)
                }
                .padding(.vertical, 16)
            }
            .scrollDismissesKeyboard(.interactively)
            if showLabel { BleedLabel(text: "Settings") }
        }
        .padding(.horizontal, 20)
        .onAppear {
            let s = model.settings
            minPipette = FormatKt.plainNumber(x: s.minPipetteUl)
            precision = FormatKt.plainNumber(x: s.precisionUl)
            overage = FormatKt.plainNumber(x: s.defaultOverage * 100)
            spinLoss = FormatKt.plainNumber(x: s.defaultSpinLoss * 100)
            unitChoice = UnitChoice(s.forcedUnit)
        }
    }

    private func save() {
        var e: [String: String] = [:]
        func value(_ t: String, _ key: String, _ ok: (Double) -> Bool, _ msg: String) -> Double? {
            guard let v = FormatKt.parseDecimal(text: t)?.doubleValue, ok(v) else { e[key] = msg; return nil }
            return v
        }
        let mp = value(minPipette, "min", { $0 > 0 }, "Enter a volume above 0.")
        let pr = value(precision, "precision", { $0 > 0 }, "Enter a volume above 0.")
        let ov = value(overage, "overage", { $0 >= 0 && $0 < 100 }, "Enter 0 to below 100.")
        let sl = value(spinLoss, "spin", { $0 >= 0 && $0 < 100 }, "Enter 0 to below 100.")
        errors = e
        guard let mp, let pr, let ov, let sl else { return }
        model.saveSettings(AppSettings(minPipetteUl: mp, precisionUl: pr, defaultOverage: ov / 100,
                                       defaultSpinLoss: sl / 100, forcedUnit: unitChoice.unit))
    }

    private func row(_ n: Int, _ label: String, _ hint: String, _ value: Binding<String>, _ unit: String, _ key: String) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HairlineRule()
            HStack(alignment: .top, spacing: 12) {
                IndexChip(number: n)
                VStack(alignment: .leading, spacing: 6) {
                    Text(label).font(SheetFont.body).foregroundColor(c.ink)
                    HStack(spacing: 10) {
                        SheetField(description: "\(label) in \(unit)", text: value, isError: errors[key] != nil, height: 44)
                            .frame(width: 104)
                        Text(unit).font(SheetFont.caption).foregroundColor(c.inkMuted)
                    }
                    FieldError(text: errors[key])
                    Text(hint).font(.system(size: 13)).foregroundColor(c.inkMuted)
                }
            }
        }
    }
}
