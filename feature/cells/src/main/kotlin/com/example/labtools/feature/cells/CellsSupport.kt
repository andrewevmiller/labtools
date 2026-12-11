package com.example.labtools.feature.cells

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.labtools.calc.cells.CellLine
import com.example.labtools.calc.cells.PassagePlan
import com.example.labtools.calc.cells.SeedingInput
import com.example.labtools.calc.cells.SeedingPlan
import com.example.labtools.calc.cells.SplitPlan
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.formatPercent
import com.example.labtools.calc.common.formatSci
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.StepPart
import com.example.labtools.core.ui.bold
import com.example.labtools.core.ui.plain
import com.example.labtools.data.CellLineEntity

// ---------------------------------------------------------------------------
// Parsing helpers (typed text to numbers; display text is never parsed back)
// ---------------------------------------------------------------------------

/** A whole number of wells, vessels or similar counts (1 or more). */
internal fun parseWholeCount(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it >= 1 }

/** A percentage typed by the user, as a fraction: "10" → 0.10. */
internal fun parsePercentFraction(text: String): Double? =
    com.example.labtools.calc.common.parseDecimal(text)?.div(100.0)

// ---------------------------------------------------------------------------
// Display helpers (formatting only)
// ---------------------------------------------------------------------------

/** A volume in mL for protocol text: 2 decimals, or 3 below 1 mL. */
internal fun fmtMl(ml: Double): String = if (ml < 1.0) fixed(ml, 3) + " mL" else fixed(ml, 2) + " mL"

/** A volume in µL for protocol text: 1 decimal, as the spec's example shows. */
internal fun fmtUl(ul: Double): String = fixed(ul, 1) + " µL"

/** Converts a typed volume entry to mL. Null if blank, invalid, or not a number. */
internal fun volumeToMl(entry: QuantityEntry<VolumeUnit>): Double? =
    entry.value?.let { convertVolume(it, entry.unit, VolumeUnit.ML) }

/** Converts a volume in mL to the given display unit, as plain text for a field. */
internal fun mlToEntryText(ml: Double, unit: VolumeUnit): String =
    plainNumber(convertVolume(ml, VolumeUnit.ML, unit))

// ---------------------------------------------------------------------------
// Protocol text (spec §1.1 wording for the Direct result; the rest follows its style)
// ---------------------------------------------------------------------------

internal fun seedingSteps(input: SeedingInput, plan: SeedingPlan, label: String? = null): List<ProtocolStep> {
    val prefix: List<StepPart> = if (label == null) emptyList() else listOf(plain("$label: "))
    val wells = input.nWells
    val wellUl = input.workingVolMl * 1000.0
    return listOf(
        when (plan) {
            is SeedingPlan.Direct -> ProtocolStep(
                prefix + listOf(
                    plain("Mix "), bold(fmtUl(plan.stockVolMl * 1000.0)), plain(" cell suspension + "),
                    bold(fmtMl(plan.mediumVolMl)), plain(" medium (${fixed(plan.totalVolMl, 2)} mL at " +
                        "${formatSci(plan.seedConc)} cells/mL). Dispense "),
                    bold("${plainNumber(wellUl)} µL/well"), plain(" into $wells wells.")
                )
            )
            is SeedingPlan.Concentrate -> ProtocolStep(
                prefix + listOf(
                    plain("Spin down "), bold(fmtMl(plan.spinStockMl)), plain(" of cell suspension, discard the " +
                        "supernatant, and resuspend the pellet in "), bold(fmtMl(plan.resuspendMl)),
                    plain(" medium (${formatSci(plan.seedConc)} cells/mL). Dispense "),
                    bold("${plainNumber(wellUl)} µL/well"), plain(" into $wells wells.")
                )
            )
            is SeedingPlan.Insufficient -> ProtocolStep(
                prefix + if (plan.maxWells == 0) {
                    listOf(plain("This stock cannot seed even one well at this amount. Add more stock."))
                } else {
                    listOf(
                        plain("Not enough stock for $wells wells. The stock seeds "),
                        bold(if (plan.maxWells == 1) "1 well" else "${plan.maxWells} wells"), plain(" at this amount."),
                    )
                }
            )
        }
    )
}

internal fun splitSteps(plan: SplitPlan, destName: String, ratioText: String?): List<ProtocolStep> {
    val first = if (ratioText != null) {
        ProtocolStep(
            plain("Transfer "), bold(fmtMl(plan.transferVolMl)), plain(" of resuspended cells into $destName with "),
            bold(fmtMl(plan.mediumVolMl)), plain(" fresh medium (1:$ratioText split).")
        )
    } else {
        ProtocolStep(
            plain("Transfer "), bold(fmtMl(plan.transferVolMl)), plain(" of cell suspension into $destName with "),
            bold(fmtMl(plan.mediumVolMl)), plain(" fresh medium.")
        )
    }
    val max = plan.maxVessels ?: return listOf(first)
    return listOf(first, ProtocolStep(plain("Enough suspension for up to $max vessels at this transfer.")))
}

internal fun passageForwardSteps(hours: Double, cells: Double, confluence: Double, areaCm2: Double): List<ProtocolStep> =
    listOf(
        ProtocolStep(
            plain("After "), bold("${plainNumber(hours)} h"), plain(": about "), bold("${formatSci(cells)} cells"),
            plain(", "), bold("${formatPercent(confluence, 1)} confluence"),
            plain(" in a ${plainNumber(areaCm2)} cm² vessel.")
        )
    )

internal fun passageBackwardSteps(plan: PassagePlan, hours: Double, targetConfluence: Double, areaCm2: Double): List<ProtocolStep> {
    val steps = mutableListOf(
        ProtocolStep(
            plain("Seed "), bold("${formatSci(plan.n0, 4)} cells"), plain(" into a ${plainNumber(areaCm2)} cm² vessel. " +
                "At "), bold("${plainNumber(hours)} h"), plain(" the culture should reach "),
            bold(formatPercent(targetConfluence, 0)), plain(" confluence (${formatSci(plan.targetCells)} cells).")
        )
    )
    plan.splitRatio?.let { ratio ->
        steps += ProtocolStep(plain("Equivalent to a split of "), bold("≈1:${fixed(ratio, 1)}"),
            plain(" from your current cell count."))
    }
    return steps
}

internal fun doublingSteps(td: Double, n1: Double, n2: Double, deltaHours: Double): List<ProtocolStep> = listOf(
    ProtocolStep(
        plain("Doubling time: "), bold("${fixed(td, 1)} h"),
        plain(" (from ${formatSci(n1)} to ${formatSci(n2)} cells in ${plainNumber(deltaHours)} h).")
    )
)

/** A cell line's parts for the calc API, from its library row. */
internal fun CellLineEntity.calcLine(): CellLine = CellLine(
    name = name,
    doublingTimeH = doublingTimeH,
    lagH = lagH,
    confluentDensityPerCm2 = confluentDensityPerCm2,
    minSeedingDensityPerCm2 = minSeedingDensityPerCm2,
)

// ---------------------------------------------------------------------------
// Compose pieces shared by the four screens
// ---------------------------------------------------------------------------

/** Scrollable screen body with the tool title on top. */
@Composable
internal fun CellsColumn(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalSheet.current
    Column(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow(title)
        content()
        // Each cells screen gets its own contours, seeded by its title.
        ScreenPlacemat(seed = title.hashCode())
        Spacer(Modifier.height(SectionGap))
    }
}

/**
 * A plain text field with a label above it and its error line below. [tag] is
 * the field's test tag; its error line is `error_<tag>`.
 */
@Composable
internal fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    error: String?,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        SheetField(
            value = value,
            onValueChange = onValueChange,
            description = label,
            modifier = Modifier.testTag(tag),
            keyboardType = keyboardType,
            isError = error != null,
            errorText = error,
        )
        FieldErrorText(error, "error_$tag")
    }
}

/**
 * A field that opens a list of options. Test tags: `${tag}Field` (the box),
 * `${tag}Option_<index>` (each option, from 0). [options] pairs an id with its label.
 */
@Composable
internal fun <T> PickerField(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val c = LocalSheet.current
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouch)
                .border(Hairline, c.hairline)
                .clickable(role = Role.DropdownList, onClickLabel = "Change $label") { open = !open }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("${tag}Field"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(selectedLabel, style = SheetType.field, color = c.ink)
        }
        if (open) {
            Column(Modifier.fillMaxWidth().border(Hairline, c.hairline).testTag(tag)) {
                options.forEachIndexed { i, (id, text) ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTouch)
                            .clickable(role = Role.Button) {
                                onSelect(id)
                                open = false
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("${tag}Option_$i"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(text, style = SheetType.body, color = c.ink)
                    }
                }
            }
        }
        FieldErrorText(error, "error_$tag")
    }
}
