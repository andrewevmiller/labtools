package com.example.labtools.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcKind
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.MassUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.convertConc
import com.example.labtools.calc.common.convertMass
import com.example.labtools.calc.common.convertVolume
import com.example.labtools.calc.common.formatDecimals
import com.example.labtools.calc.common.parseDecimal
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10

/**
 * The units a [QuantityField] offers, how to show them, and how to convert a
 * value between them (with the `:calc:common` converters). Build one with
 * [volume], [mass] or [concentration].
 */
@Immutable
class QuantityUnits<U : Any>(
    val units: List<U>,
    val label: (U) -> String,
    /** Converts a value; null when it can't (molar ↔ mass without a molecular weight). */
    val convert: (value: Double, from: U, to: U) -> Double?
) {
    init {
        require(units.isNotEmpty()) { "A QuantityField needs at least one unit." }
    }

    companion object {
        /** Volume: nL, µL, mL, L (or a subset). */
        fun volume(units: List<VolumeUnit> = VolumeUnit.entries): QuantityUnits<VolumeUnit> =
            QuantityUnits(units, { it.label }, ::convertVolume)

        /** Mass: µg, mg, g (or a subset). */
        fun mass(units: List<MassUnit> = MassUnit.entries): QuantityUnits<MassUnit> =
            QuantityUnits(units, { it.label }, ::convertMass)

        /**
         * Concentration, molar and/or mass per volume. Pass [units] to restrict
         * the choice (e.g. [MOLAR_UNITS]). Switching between a molar and a mass
         * unit converts only when [mwGPerMol] is given.
         */
        fun concentration(units: List<ConcUnit> = ConcUnit.entries, mwGPerMol: Double? = null): QuantityUnits<ConcUnit> =
            QuantityUnits(units, { it.label }) { v, from, to -> convertConc(Conc(v, from), to, mwGPerMol) }

        /** pM, nM, µM, mM, M. */
        val MOLAR_UNITS: List<ConcUnit> = ConcUnit.entries.filter { it.kind == ConcKind.MOLAR }

        /** ng/mL, µg/mL, mg/mL. */
        val MASS_CONC_UNITS: List<ConcUnit> = ConcUnit.entries.filter { it.kind == ConcKind.MASS }
    }
}

/** What the user typed in a [QuantityField] and the unit it is in. [value] is parsed with `parseDecimal`. */
@Immutable
data class QuantityEntry<U : Any>(val text: String, val unit: U) {
    /** The number, or null if blank or unparseable. */
    val value: Double? get() = parseDecimal(text)

    /** True when something was typed that `parseDecimal` rejects. */
    val isInvalid: Boolean get() = text.isNotBlank() && value == null
}

/** The inline error a [QuantityField] shows for text that isn't a number. */
const val QUANTITY_PARSE_ERROR = "Enter a number."

/**
 * The same quantity in unit [to]: the typed number is converted, like the
 * aliquot app's µL/mL toggle. The text is kept as typed when it isn't a
 * number, or when the conversion isn't possible (molar ↔ mass without a
 * molecular weight); then only the unit changes.
 */
fun <U : Any> QuantityEntry<U>.convertedTo(to: U, units: QuantityUnits<U>): QuantityEntry<U> {
    if (to == unit) return this
    val v = value ?: return copy(unit = to)
    val converted = units.convert(v, unit, to) ?: return copy(unit = to)
    return QuantityEntry(conversionText(converted), to)
}

/**
 * Text for a converted value: 6 significant digits but never fewer than 6
 * decimals, so 5 nL in litres stays "0.000000005" instead of rounding to 0.
 * Formatting itself is `formatDecimals` from `:calc:common`.
 */
internal fun conversionText(value: Double): String {
    if (value == 0.0 || !value.isFinite()) return formatDecimals(value, 0, 6)
    val magnitude = floor(log10(abs(value))).toInt()
    val decimals = (5 - magnitude).coerceIn(6, 15)
    return formatDecimals(value, 0, decimals)
}

/**
 * A number plus a unit dropdown (spec §0.2). Choosing another unit converts
 * the typed value ([convertedTo]). The caller reads `entry.value` (parsed, or
 * null) and `entry.unit`.
 *
 * Text that isn't a number shows [QUANTITY_PARSE_ERROR] inline; a caller's
 * [error] is shown instead when given.
 *
 * Test tags: `tag` (the text field), `${tag}Unit` (the dropdown button),
 * `${tag}Unit_<label>` (each menu item), `error_$tag`.
 */
@Composable
fun <U : Any> QuantityField(
    label: String,
    entry: QuantityEntry<U>,
    onEntryChange: (QuantityEntry<U>) -> Unit,
    units: QuantityUnits<U>,
    modifier: Modifier = Modifier,
    error: String? = null,
    tag: String = "quantity"
) {
    val c = LocalSheet.current
    val shown = error ?: if (entry.isInvalid) QUANTITY_PARSE_ERROR else null
    val unitLabel = units.label(entry.unit)
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SheetField(
                entry.text, { onEntryChange(entry.copy(text = it)) },
                description = "$label in $unitLabel",
                modifier = Modifier.weight(1f).testTag(tag),
                isError = shown != null, errorText = shown
            )
            Box {
                Box(
                    Modifier
                        .widthIn(min = 88.dp)
                        .heightIn(min = MinTouch)
                        .border(Hairline, c.hairline)
                        .clickable(role = Role.DropdownList, onClickLabel = "Change unit") { open = true }
                        .semantics {
                            contentDescription = "$label unit"
                            stateDescription = unitLabel
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("${tag}Unit"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$unitLabel  ▾", style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                        color = c.ink
                    )
                }
                DropdownMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                    containerColor = c.ground,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = BorderStroke(Hairline, c.hairline)
                ) {
                    units.units.forEach { u ->
                        val l = units.label(u)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    l, style = SheetType.body.copy(fontWeight = if (u == entry.unit) FontWeight.Bold else FontWeight.Normal),
                                    color = c.ink
                                )
                            },
                            onClick = {
                                open = false
                                onEntryChange(entry.convertedTo(u, units))
                            },
                            modifier = Modifier.testTag("${tag}Unit_$l")
                        )
                    }
                }
            }
        }
        FieldErrorText(shown, "error_$tag")
    }
}

@Preview(name = "QuantityField", widthDp = 360)
@Composable
private fun QuantityFieldPreview() {
    PreviewSheet {
        var vol by remember { mutableStateOf(QuantityEntry("250", VolumeUnit.UL)) }
        QuantityField("Aliquot volume", vol, { vol = it }, QuantityUnits.volume(), tag = "vol")
        Spacer(Modifier.height(16.dp))
        QuantityField(
            "Working concentration", QuantityEntry("10", ConcUnit.UM), {},
            QuantityUnits.concentration(QuantityUnits.MOLAR_UNITS), tag = "conc"
        )
        Spacer(Modifier.height(16.dp))
        QuantityField("Mass", QuantityEntry("1.2.3", MassUnit.MG), {}, QuantityUnits.mass(), tag = "mass")
    }
}

@Preview(name = "QuantityField dark", widthDp = 360)
@Composable
private fun QuantityFieldDarkPreview() {
    PreviewSheet(dark = true) {
        QuantityField("Stock volume", QuantityEntry("1.5", VolumeUnit.ML), {}, QuantityUnits.volume())
    }
}
