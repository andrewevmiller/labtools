import SwiftUI

struct InputView: View {
    @Environment(\.sheet) var c
    @ObservedObject var model: AppModel
    var showLabel: Bool

    var body: some View {
        VStack(spacing: 0) {
            KickerRow(text: "Cell aliquot") { TextAction(title: "Settings") { model.screen = .settings } }

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if !model.presets.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            FieldLabel(text: "Presets")
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(model.presets) { p in
                                        Button { model.applyPreset(p) } label: {
                                            Text(p.name).font(.system(size: 15)).foregroundColor(c.ink)
                                                .padding(.horizontal, 14).frame(minHeight: 44)
                                                .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
                                        }
                                        .buttonStyle(.plain)
                                        .accessibilityLabel("Load preset \(p.name)")
                                    }
                                }
                            }
                        }
                    }

                    sciInput("Stock concentration", $model.form.stockMantissa, $model.form.stockExponent, FieldKey.stockConc)
                    volumeInput("Stock volume", $model.form.stockVolume, model.form.stockUnit, model.setStockUnit, FieldKey.stockVol)
                    sciInput("Target concentration", $model.form.targetMantissa, $model.form.targetExponent, FieldKey.targetConc)
                    volumeInput("Aliquot volume", $model.form.aliquotVolume, model.form.aliquotUnit, model.setAliquotUnit, FieldKey.aliquotVol)

                    VStack(alignment: .leading, spacing: 0) {
                        HairlineRule()
                        RadioRow(title: "Max aliquots", selected: !model.form.specificN) { model.form.specificN = false }
                        RadioRow(title: "Specific number", selected: model.form.specificN) { model.form.specificN = true }
                        if model.form.specificN {
                            HStack(spacing: 10) {
                                SheetField(description: "Number of aliquots", text: $model.form.nText, keyboard: .numberPad,
                                           isError: model.errors[FieldKey.n] != nil, height: 44)
                                    .frame(width: 96)
                                Text("aliquots").font(SheetFont.caption).foregroundColor(c.inkMuted)
                            }
                            .padding(.leading, 30)
                            FieldError(text: model.errors[FieldKey.n]).padding(.leading, 30)
                        }
                    }

                    advanced

                    PrimaryButton(title: "Calculate") { model.calculate() }
                        .accessibilityIdentifier("calculate")
                    Placemat(seed: 7).frame(height: 88)
                }
                .padding(.vertical, 16)
            }
            .scrollDismissesKeyboard(.interactively)

            if showLabel { BleedLabel(text: "Input") }
        }
        .padding(.horizontal, 20)
    }

    private var advanced: some View {
        VStack(alignment: .leading, spacing: 0) {
            HairlineRule()
            Button { model.form.advancedOpen.toggle() } label: {
                HStack {
                    Text("ADVANCED").font(SheetFont.kicker).tracking(2).foregroundColor(c.ink)
                    Spacer()
                    let via = model.form.viabilityPct.isEmpty ? "viability off" : "\(model.form.viabilityPct)% viable"
                    Text(model.form.advancedOpen ? "Hide" : "\(model.form.overagePct.isEmpty ? "0" : model.form.overagePct)% over · \(via)")
                        .font(SheetFont.caption).foregroundColor(c.inkMuted)
                }
                .frame(minHeight: 48).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(model.form.advancedOpen ? "Expanded" : "Collapsed")

            if model.form.advancedOpen {
                HStack(alignment: .top, spacing: 8) {
                    percent("Overage %", $model.form.overagePct, FieldKey.overage)
                    percent("Viability %", $model.form.viabilityPct, FieldKey.viability, placeholder: "off")
                    percent("Spin loss %", $model.form.spinLossPct, FieldKey.spinLoss)
                }
                FieldError(text: model.errors[FieldKey.overage] ?? model.errors[FieldKey.viability] ?? model.errors[FieldKey.spinLoss])
                Spacer().frame(height: 8)
            }
            HairlineRule()
        }
    }

    private func sciInput(_ label: String, _ mantissa: Binding<String>, _ exponent: Binding<String>, _ key: String) -> some View {
        let error = model.errors[key]
        return VStack(alignment: .leading, spacing: 6) {
            FieldLabel(text: label)
            HStack(alignment: .center, spacing: 0) {
                SheetField(description: "\(label), number", text: mantissa, isError: error != nil).frame(width: 104)
                Text("  × 10").font(SheetFont.field).foregroundColor(c.ink)
                // The exponent box sits high, like a superscript.
                SheetField(description: "\(label), power of ten", text: exponent, keyboard: .numbersAndPunctuation,
                           isError: error != nil, height: 40, font: .system(size: 17))
                    .frame(width: 56).padding(.bottom, 10)
                Text("cells/mL").font(SheetFont.caption).foregroundColor(c.inkMuted).padding(.leading, 10)
            }
            FieldError(text: error)
        }
    }

    private func volumeInput(_ label: String, _ value: Binding<String>, _ unit: VolUnit, _ onUnit: @escaping (VolUnit) -> Void, _ key: String) -> some View {
        let error = model.errors[key]
        return VStack(alignment: .leading, spacing: 6) {
            FieldLabel(text: label)
            HStack(spacing: 8) {
                SheetField(description: "\(label) in \(unit.label)", text: value, isError: error != nil)
                Segmented(options: VolUnit.allCases, selected: unit, label: { $0.label }, onSelect: onUnit, idPrefix: "\(label) unit ")
            }
            FieldError(text: error)
        }
    }

    private func percent(_ label: String, _ value: Binding<String>, _ key: String, placeholder: String = "") -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(.system(size: 12)).foregroundColor(c.inkMuted)
            SheetField(description: "\(label)", text: value, isError: model.errors[key] != nil,
                       placeholder: placeholder, height: 44, font: .system(size: 17))
        }
    }
}
