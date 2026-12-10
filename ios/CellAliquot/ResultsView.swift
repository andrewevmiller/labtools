import SwiftUI
import UIKit
import AliquotCalc

struct ResultsView: View {
    @Environment(\.sheet) var c
    @ObservedObject var model: AppModel
    let result: ResultState
    var showLabel: Bool
    @State private var askPresetName = false
    @State private var presetName = ""

    var body: some View {
        let input = result.input, plan = result.plan, opts = result.options
        let summary = ProtocolKt.summarize(input: input)
        let text = ProtocolKt.protocolText(plan: plan, input: input, opts: opts)

        VStack(spacing: 0) {
            KickerRow(text: "Result") { TextAction(title: "Edit inputs") { model.screen = .input } }

            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(ProtocolKt.headline(plan: plan, input: input, opts: opts))
                            .font(SheetFont.heading).foregroundColor(c.ink)
                            .accessibilityAddTraits(.isHeader)
                            .accessibilityIdentifier("headline")
                        Text(subline(plan, summary)).font(SheetFont.caption).foregroundColor(c.inkMuted)
                            .accessibilityIdentifier("caseLine")
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        FieldLabel(text: "Protocol")
                        let steps = ProtocolKt.protocolSteps(plan: plan, input: input, opts: opts)
                        ForEach(Array(steps.enumerated()), id: \.offset) { i, step in
                            HStack(alignment: .top, spacing: 12) {
                                IndexChip(number: i + 1)
                                stepText(step).font(SheetFont.body).foregroundColor(c.ink)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                        }
                    }

                    if let d = plan as? AliquotPlan.Dilute, d.n > 0 {
                        VStack(alignment: .leading, spacing: 8) {
                            FieldLabel(text: "Per tube")
                            HStack(alignment: .top, spacing: 12) {
                                figure(opts.ul(ul: d.perTubeStockUl), "cell stock")
                                figure(opts.ul(ul: d.perTubeDiluentUl), opts.diluentName)
                            }
                        }
                        .padding(14)
                        .overlay(Rectangle().stroke(c.hairline, lineWidth: hairline))
                    }

                    WarningCard(warnings: plan.warnings)

                    summaryGrid(summaryRows(plan, input, summary))

                    HStack(spacing: 8) {
                        PrimaryButton(title: "Copy") {
                            UIPasteboard.general.string = text
                            model.message = "Protocol copied"
                        }
                        ShareLink(item: text, subject: Text("Cell aliquot protocol")) { OutlineLabel(title: "Share") }
                            .buttonStyle(.plain)
                        OutlineButton(title: "Preset") { askPresetName = true }
                    }

                    Placemat(seed: 3).frame(height: 72)
                }
                .padding(.vertical, 16)
            }

            if showLabel { BleedLabel(text: ProtocolKt.caseLabel(plan: plan)) }
        }
        .padding(.horizontal, 20)
        .alert("Save preset", isPresented: $askPresetName) {
            TextField("e.g. HEK293", text: $presetName)
            Button("Save") { model.savePreset(named: presetName); presetName = "" }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Saves the target concentration and aliquot volume. Name it after the cell line.")
        }
    }

    private func stepText(_ step: Step) -> Text {
        step.parts.reduce(Text("")) { acc, part in
            acc + (part.bold ? Text(part.text).bold() : Text(part.text))
        }
    }

    private func figure(_ value: String, _ caption: String) -> some View {
        VStack(alignment: .leading) {
            Text(value).font(SheetFont.figure).foregroundColor(c.ink)
            Text(caption).font(SheetFont.caption).foregroundColor(c.inkMuted)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func subline(_ plan: AliquotPlan, _ s: Summary) -> String {
        var line = "\(ProtocolKt.caseLabel(plan: plan)) · max possible \(ProtocolKt.maxN(plan: plan))"
        if let d = plan as? AliquotPlan.Dilute {
            line += " · dilution 1 : \(FormatKt.formatFactor(factor: d.dilutionFactor))"
        } else if plan is AliquotPlan.Concentrate {
            line += " · stock is \(FormatKt.formatFactor(factor: 1 / s.concRatio))× too dilute"
        }
        return line
    }

    private func summaryRows(_ plan: AliquotPlan, _ input: AliquotInput, _ s: Summary) -> [(String, String)] {
        var rows: [(String, String)] = [
            ("Cells available", FormatKt.formatCells(value: s.cellsAvailable)),
            ("Cells per aliquot", FormatKt.formatCells(value: s.cellsPerAliquot)),
        ]
        if let d = plan as? AliquotPlan.Dilute {
            rows.append(("Dilution factor", "\(FormatKt.formatFactor(factor: d.dilutionFactor))×"))
        } else if plan is AliquotPlan.Concentrate {
            rows.append(("Recoverable after spin", FormatKt.formatCells(value: s.cellsAvailable * (1 - input.spinLoss))))
        } else if let i = plan as? AliquotPlan.Insufficient {
            rows.append(("Shortfall", "\(FormatKt.formatCells(value: i.shortfallCells)) cells"))
        } else {
            rows.append(("Stock concentration", "\(FormatKt.formatCells(value: s.effectiveStockConc)) /mL"))
        }
        rows.append(("Final concentration", "\(FormatKt.formatCells(value: s.finalConc)) /mL"))
        return rows
    }

    private func summaryGrid(_ rows: [(String, String)]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HairlineRule()
            LazyVGrid(columns: [GridItem(.flexible(), alignment: .topLeading), GridItem(.flexible(), alignment: .topLeading)],
                      alignment: .leading, spacing: 10) {
                ForEach(rows.indices, id: \.self) { i in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(rows[i].0).font(.system(size: 12)).foregroundColor(c.inkMuted)
                        Text(rows[i].1).font(SheetFont.body).foregroundColor(c.ink)
                    }
                }
            }
        }
    }
}
