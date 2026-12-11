package com.example.labtools.feature.protein

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.labtools.calc.protein.SampleConcentration
import com.example.labtools.calc.protein.LoadingPlan
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TableCell
import com.example.labtools.core.ui.TextAction
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.core.ui.bold
import com.example.labtools.core.ui.plain
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.calc.common.fixed
import androidx.compose.foundation.layout.Box

/**
 * The Loading calculator (spec §3.1). Samples handed over from the BSA assay
 * come in through [handoff]; the user can also enter samples by hand.
 */
@Composable
fun LoadingRoute(
    viewModel: ProteinViewModel,
    handoff: List<SampleConcentration> = emptyList(),
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(handoff) {
        if (handoff.isNotEmpty()) viewModel.replaceLoadingSamples(handoff)
    }
    val lf = state.loadingForm
    val plan = state.derived.loadingPlan
    val c = LocalSheet.current
    ScreenColumn(modifier, seed = 83) {
        KickerRow("Loading")
        Text(
            "Heat at ${state.settings.heatBeforeLoading} before loading",
            style = SheetType.body,
            color = c.ink,
            modifier = Modifier.testTag("heatReminder"),
        )

        KickerRow("Inputs")
        NumberField("Target protein per lane (µg)", lf.targetText, "target", { v -> viewModel.editLoading { it.copy(targetText = v) } })
        NumberField("Replicates (lanes per sample) N", lf.repsText, "reps", { v -> viewModel.editLoading { it.copy(repsText = v) } }, keyboardType = KeyboardType.Number)
        NumberField("Final volume per lane (µL)", lf.finalText, "finalVol", { v -> viewModel.editLoading { it.copy(finalText = v) } })
        NumberField("LDS sample buffer per lane (µL)", lf.ldsText, "lds", { v -> viewModel.editLoading { it.copy(ldsText = v) } })
        NumberField("Reducing agent per lane (µL)", lf.raText, "ra", { v -> viewModel.editLoading { it.copy(raText = v) } })
        NumberField("Available lysate per sample (µL, blank = not limiting)", lf.availableText, "avail", { v -> viewModel.editLoading { it.copy(availableText = v) } })
        Text("Adjust to lowest-concentration sample", style = SheetType.caption, color = c.ink)
        Segmented(
            options = listOf(false, true),
            selected = lf.adjustToLowest,
            label = { if (it) "Yes" else "No" },
            onSelect = { v -> viewModel.editLoading { it.copy(adjustToLowest = v) } },
            tagPrefix = "adjust_",
        )

        KickerRow("Samples")
        lf.samples.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().testTag("lsample_$i"), verticalAlignment = Alignment.CenterVertically) {
                SheetField(
                    value = s.name,
                    onValueChange = { v -> viewModel.editLoading { f -> f.copy(samples = f.samples.replaceAt(i, s.copy(name = v))) } },
                    description = "Loading sample name ${i + 1}",
                    modifier = Modifier.weight(1f).testTag("lsample_name_$i"),
                    keyboardType = KeyboardType.Text,
                )
                Spacer(Modifier.width(8.dp))
                val fixedValue = s.fixedUgPerUl
                if (fixedValue != null) {
                    Text(
                        "${fixed(fixedValue, 3)} µg/µL",
                        style = SheetType.caption,
                        color = c.ink,
                        modifier = Modifier.width(110.dp).testTag("lsample_conc_$i"),
                    )
                } else {
                    SheetField(
                        value = s.concText,
                        onValueChange = { v -> viewModel.editLoading { f -> f.copy(samples = f.samples.replaceAt(i, s.copy(concText = v))) } },
                        description = "Concentration µg/µL ${i + 1}",
                        modifier = Modifier.width(110.dp).testTag("lsample_conc_$i"),
                    )
                }
                Spacer(Modifier.width(8.dp))
                SheetField(
                    value = s.gelText,
                    onValueChange = { v -> viewModel.editLoading { f -> f.copy(samples = f.samples.replaceAt(i, s.copy(gelText = v))) } },
                    description = "Gel for loading sample ${i + 1}",
                    modifier = Modifier.width(72.dp).testTag("lsample_gel_$i"),
                    keyboardType = KeyboardType.Number,
                )
                TextAction("Remove", onClick = {
                    viewModel.editLoading { f -> f.copy(samples = f.samples.filterIndexed { j, _ -> j != i }) }
                }, modifier = Modifier.testTag("lsample_remove_$i"))
            }
        }
        OutlineButton(
            "Add sample",
            onClick = {
                viewModel.editLoading { f -> f.copy(samples = f.samples + LoadingSampleForm("", "", "")) }
            },
            modifier = Modifier.testTag("add_lsample"),
        )

        KickerRow("Plan")
        Text(plan.message, style = SheetType.body, color = c.ink, modifier = Modifier.testTag("planMessage"))
        plan.lowestSample?.let { name ->
            Text(
                "Lowest-concentration sample: $name (${fmt(plan.lowestConcUgPerUl, 3)} µg/µL). Lane capacity ${fmt(plan.laneCapacityUl, 2)} µL.",
                style = SheetType.caption,
                color = c.ink,
            )
        }
        WarningCard(warnings = plan.rows.flatMap { it.warnings })

        KickerRow("Per-sample")
        ResultTable(
            header = listOf(
                "Sample", "µg/µL", "Vtarget µL", "Mmax µg", "Mused µg", "Lysate µL", "LDS µL", "RA µL",
                "Water µL", "Final µL", "Status", "Gel", "Mgel µg", "Load µL",
            ),
            rows = plan.rows.map { r ->
                listOf(
                    TableCell(r.name),
                    TableCell(fmt(r.ugPerUl, 3)),
                    TableCell(fmt(r.volForTargetUl, 6)),
                    TableCell(fmt(r.maxLoadableUg, 6)),
                    TableCell(fmt(r.usedUg, 6)),
                    TableCell(fmt(r.lysateUl, 6)),
                    TableCell(fmt(r.ldsUl, 2)),
                    TableCell(fmt(r.reducingAgentUl, 2)),
                    TableCell(fmt(r.waterUl, 6)),
                    TableCell(fmt(r.finalVolUl, 2)),
                    TableCell(r.status, highlighted = r.status != "OK"),
                    TableCell(r.gel?.toString() ?: "–"),
                    TableCell(fmt(r.gelMinUg, 6)),
                    TableCell(fmt(r.loadVolUl, 3)),
                )
            },
            highlightDescription = "Check status",
        )

        KickerRow("Totals for ${state.derived.loadingInput.settings.replicates} lanes")
        ResultTable(
            header = listOf("Sample", "Lysate µL", "Water µL", "LDS µL", "RA µL", "Total µL"),
            rows = plan.rows.map { r ->
                val t = r.totals
                listOf(
                    TableCell(r.name),
                    TableCell(fmt(t?.lysateUl, 3)),
                    TableCell(fmt(t?.waterUl, 3)),
                    TableCell(fmt(t?.ldsUl, 3)),
                    TableCell(fmt(t?.reducingAgentUl, 3)),
                    TableCell(fmt(t?.totalUl, 3)),
                )
            },
        )

        KickerRow("Per-gel load")
        ResultTable(
            header = listOf("Gel", "Lowest protein µg", "Samples"),
            rows = plan.gels.map { g ->
                listOf(TableCell(g.gel.toString()), TableCell(fmt(g.minUg, 3)), TableCell(g.samples.joinToString()))
            },
        )

        state.derived.laneMaps.forEach { (gel, lanes) ->
            KickerRow("Lane map, gel $gel")
            ResultTable(
                header = listOf("Lane", "Sample", "µg loaded", "Mix to load µL"),
                rows = lanes.map { l ->
                    listOf(TableCell(l.number.toString()), TableCell(l.sample), TableCell(fmt(l.loadedUg, 3)), TableCell(fmt(l.loadVolUl, 3)))
                },
            )
        }

        val steps = protocolSteps(plan, state.settings.heatBeforeLoading, state.derived.loadingInput.settings.replicates)
        ProtocolCard(
            steps = steps,
            title = "Loading protocol",
            onCopied = { viewModel.setMessage("Copied the loading protocol.") },
        )
        if (onSaveToLog != null) {
            OutlineButton(
                "Save to log",
                onClick = {
                    onSaveToLog(
                        "Loading",
                        logInputsJson(
                            "targetUgPerLane" to lf.targetText,
                            "replicates" to lf.repsText,
                            "finalVolUl" to lf.finalText,
                            "ldsUl" to lf.ldsText,
                            "reducingAgentUl" to lf.raText,
                            "samples" to lf.samples.joinToString("; ") { it.name },
                        ),
                        protocolPlainText(steps, "Loading protocol"),
                    )
                },
                modifier = Modifier.testTag("saveToLog"),
            )
        }
    }
}

private fun protocolSteps(plan: LoadingPlan, heat: String, replicates: Int): List<ProtocolStep> = buildList {
    add(ProtocolStep(plain("Heat at "), bold(heat), plain(" before loading.")))
    plan.rows.forEach { r ->
        val water = r.waterUl
        if (r.status == "No concentration") {
            add(ProtocolStep.plain("${r.name}: no concentration, not loaded."))
        } else if (water != null && r.lysateUl != null) {
            add(
                ProtocolStep(
                    plain("${r.name}: add "), bold("${fmt(r.lysateUl, 2)} µL lysate"),
                    plain(", "), bold("${fmt(water, 2)} µL water"),
                    plain(", "), bold("${fmt(r.ldsUl, 2)} µL LDS"),
                    plain(", "), bold("${fmt(r.reducingAgentUl, 2)} µL reducing agent"),
                    plain(" to ${fmt(r.finalVolUl, 2)} µL per lane. Make $replicates lanes ("),
                    bold("${fmt(r.totals?.totalUl, 2)} µL total"),
                    plain(")."),
                ),
            )
        }
    }
    plan.rows.forEach { r ->
        val load = r.loadVolUl
        if (load != null) {
            add(
                ProtocolStep(
                    plain("Load "), bold("${fmt(load, 2)} µL"),
                    plain(" of ${r.name} mix on gel ${r.gel ?: "–"}."),
                ),
            )
        }
    }
}

private fun <T> List<T>.replaceAt(index: Int, value: T): List<T> = mapIndexed { i, x -> if (i == index) value else x }
