package com.example.labtools.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.labtools.calc.common.parseSci

/**
 * What the user typed in a [SciNumberField]: a mantissa and a power of ten.
 * [value] is parsed with `parseSci` from `:calc:common`.
 */
@Immutable
data class SciEntry(val mantissa: String = "", val exponent: String = "") {
    /** The number, or null if blank or unparseable. */
    val value: Double? get() = parseSci(mantissa, exponent)

    /** True when nothing has been typed. */
    val isBlank: Boolean get() = mantissa.isBlank() && exponent.isBlank()

    /** True when something was typed that `parseSci` rejects. */
    val isInvalid: Boolean get() = !isBlank && value == null
}

/** The inline error a [SciNumberField] shows for input that `parseSci` rejects. */
const val SCI_PARSE_ERROR = "Enter a number and a whole power of ten from -30 to 30."

/**
 * Mantissa × 10^exponent entry (spec §0.2), e.g. a cell count of 1.5 × 10⁶.
 *
 * The parsed value is `entry.value` (`parseSci`). When the text can't be
 * parsed, the field shows [SCI_PARSE_ERROR] inline; a caller's [error] (for
 * example a validation message) is shown instead when given. A blank field
 * shows no error.
 *
 * Test tags: `${tag}Mantissa`, `${tag}Exponent`, `error_$tag`.
 */
@Composable
fun SciNumberField(
    label: String,
    entry: SciEntry,
    onEntryChange: (SciEntry) -> Unit,
    modifier: Modifier = Modifier,
    unit: String? = null,
    error: String? = null,
    tag: String = "sci"
) {
    val c = LocalSheet.current
    val shown = error ?: if (entry.isInvalid) SCI_PARSE_ERROR else null
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SheetField(
                entry.mantissa, { onEntryChange(entry.copy(mantissa = it)) },
                description = "$label, number",
                modifier = Modifier.width(104.dp).testTag("${tag}Mantissa"),
                isError = shown != null, errorText = shown
            )
            Text("  × 10", style = SheetType.field, color = c.ink)
            // The exponent box sits high, like a superscript.
            SheetField(
                entry.exponent, { onEntryChange(entry.copy(exponent = it)) },
                description = "$label, power of ten",
                modifier = Modifier.width(60.dp).padding(bottom = 10.dp).testTag("${tag}Exponent"),
                keyboardType = KeyboardType.Number,
                isError = shown != null, errorText = shown,
                textStyle = SheetType.field.copy(fontSize = 17.sp)
            )
            if (unit != null) {
                Spacer(Modifier.width(10.dp))
                Text(unit, style = SheetType.caption, color = c.inkMuted)
            }
        }
        FieldErrorText(shown, "error_$tag")
    }
}

@Preview(name = "SciNumberField", widthDp = 360)
@Composable
private fun SciNumberFieldPreview() {
    PreviewSheet {
        var e by remember { mutableStateOf(SciEntry("1.5", "6")) }
        SciNumberField("Stock concentration", e, { e = it }, unit = "cells/mL")
        Spacer(Modifier.height(16.dp))
        SciNumberField("Bad entry", SciEntry("1.5x", "6"), {}, unit = "cells/mL", tag = "bad")
    }
}

@Preview(name = "SciNumberField dark", widthDp = 360)
@Composable
private fun SciNumberFieldDarkPreview() {
    PreviewSheet(dark = true) {
        SciNumberField("Target concentration", SciEntry("2", "5"), {}, unit = "cells/mL")
    }
}
