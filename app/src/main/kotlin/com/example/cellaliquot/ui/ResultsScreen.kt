package com.example.cellaliquot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cellaliquot.ResultState
import com.example.cellaliquot.calc.AliquotPlan
import com.example.cellaliquot.calc.WORKINGS_ROUNDING_NOTE
import com.example.cellaliquot.calc.WorkingStep
import com.example.cellaliquot.calc.caseLabel
import com.example.cellaliquot.calc.formatCells
import com.example.cellaliquot.calc.formatFactor
import com.example.cellaliquot.calc.headline
import com.example.cellaliquot.calc.maxN
import com.example.cellaliquot.calc.protocolSteps
import com.example.cellaliquot.calc.summarize
import com.example.cellaliquot.calc.workingSteps

@Composable
fun ResultsScreen(
    result: ResultState,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSavePreset: () -> Unit,
    showLabel: Boolean = true,
    /** Shell hooks. A null hides the button. */
    onUseInSeeding: (() -> Unit)? = null,
    onSaveToLog: (() -> Unit)? = null
) {
    val c = LocalSheet.current
    val (input, plan, opts) = result
    val summary = summarize(input)

    val subline = buildString {
        append(caseLabel(plan))
        append(" · max possible ${maxN(plan)}")
        when (plan) {
            is AliquotPlan.Dilute -> append(" · dilution 1 : ${formatFactor(plan.dilutionFactor)}")
            is AliquotPlan.Concentrate -> append(" · stock is ${formatFactor(1 / summary.concRatio)}× too dilute")
            else -> {}
        }
    }

    Column(Modifier.padding(horizontal = ScreenPadding)) {
        KickerRow("Result") { TextAction("Edit inputs", onEdit, Modifier.testTag("editInputs")) }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = SectionGap, bottom = SectionGap),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                Text(
                    headline(plan, input, opts), style = SheetType.heading, color = c.ink,
                    modifier = Modifier.semantics { heading() }.testTag("headline")
                )
                Spacer(Modifier.height(6.dp))
                Text(subline, style = SheetType.caption, color = c.inkMuted, modifier = Modifier.testTag("caseLine"))
            }

            Column(Modifier.testTag("protocol"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FieldLabel("Protocol")
                protocolSteps(plan, input, opts).forEachIndexed { i, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        IndexChip(i + 1)
                        Spacer(Modifier.width(12.dp))
                        Text(step.parts.toAnnotated(), style = SheetType.body, color = c.ink)
                    }
                }
            }

            if (plan is AliquotPlan.Dilute && plan.n > 0) {
                Column(
                    Modifier.fillMaxWidth().border(Hairline, c.hairline).padding(14.dp).testTag("perTube"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FieldLabel("Per tube")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(opts.ul(plan.perTubeStockUl), style = SheetType.figure, color = c.ink)
                            Text("cell stock", style = SheetType.caption, color = c.inkMuted)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(opts.ul(plan.perTubeDiluentUl), style = SheetType.figure, color = c.ink)
                            Text(opts.diluentName, style = SheetType.caption, color = c.inkMuted)
                        }
                    }
                }
            }

            WarningCard(plan.warnings)

            val rows = buildList {
                add("Cells available" to formatCells(summary.cellsAvailable))
                add("Cells per aliquot" to formatCells(summary.cellsPerAliquot))
                when (plan) {
                    is AliquotPlan.Dilute -> add("Dilution factor" to "${formatFactor(plan.dilutionFactor)}×")
                    is AliquotPlan.Concentrate -> add("Recoverable after spin" to formatCells(summary.cellsAvailable * (1 - input.spinLoss)))
                    is AliquotPlan.Insufficient -> add("Shortfall" to "${formatCells(plan.shortfallCells)} cells")
                    is AliquotPlan.SplitOnly -> add("Stock concentration" to "${formatCells(summary.effectiveStockConc)} /mL")
                }
                add("Final concentration" to "${formatCells(summary.finalConc)} /mL")
            }
            SummaryGrid(rows)

            // "Show the math": the working behind the result, hidden until asked for.
            // A new result closes it again. Opening it scrolls the button to the top
            // of the screen so the working starts in view rather than below the fold.
            var showMath by rememberSaveable(input, plan) { mutableStateOf(false) }
            val mathInView = remember { BringIntoViewRequester() }
            LaunchedEffect(showMath) {
                if (showMath) {
                    withFrameNanos { } // let the panel lay out first
                    mathInView.bringIntoView()
                }
            }
            Column(
                Modifier.bringIntoViewRequester(mathInView),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                OutlineButton(
                    if (showMath) "Hide the math" else "Show the math",
                    { showMath = !showMath },
                    Modifier.fillMaxWidth().testTag("showMath")
                        .semantics { stateDescription = if (showMath) "Expanded" else "Collapsed" }
                )
                if (showMath) Workings(workingSteps(plan, input, opts))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Copy", onCopy, Modifier.weight(1f).testTag("copy"))
                OutlineButton("Share", onShare, Modifier.weight(1f).testTag("share"))
                OutlineButton("Preset", onSavePreset, Modifier.weight(1f).testTag("savePreset"))
            }

            if (onUseInSeeding != null || onSaveToLog != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onUseInSeeding != null) {
                        OutlineButton("Use in Seeding", onUseInSeeding, Modifier.weight(1f).testTag("useInSeeding"))
                    }
                    if (onSaveToLog != null) {
                        OutlineButton("Save to log", onSaveToLog, Modifier.weight(1f).testTag("saveToLog"))
                    }
                }
            }

            Placemat(Modifier.fillMaxWidth().height(72.dp), seed = 3)
        }
        if (showLabel) BleedLabel(caseLabel(plan))
    }
}

/** The working, one quantity per block: what it is, the formula, the numbers, the answer. */
@Composable
private fun Workings(steps: List<WorkingStep>) {
    val c = LocalSheet.current
    Column(
        Modifier.fillMaxWidth().border(Hairline, c.hairline).padding(14.dp).testTag("workings"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FieldLabel("The math, step by step")
        steps.forEachIndexed { i, step ->
            Column(Modifier.testTag("workingStep$i"), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(step.title, style = SheetType.body.copy(fontWeight = FontWeight.Bold), color = c.ink)
                Text(step.formula, style = SheetType.caption, color = c.inkMuted)
                Text(step.substitution, style = SheetType.body, color = c.ink)
                Text("= ${step.result}", style = SheetType.body.copy(fontWeight = FontWeight.Bold), color = c.ink)
                step.note?.let { Text(it, style = SheetType.caption, color = c.inkMuted) }
            }
        }
        Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
        Text(WORKINGS_ROUNDING_NOTE, style = SheetType.caption, color = c.inkMuted)
    }
}
