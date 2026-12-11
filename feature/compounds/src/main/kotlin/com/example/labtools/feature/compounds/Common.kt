package com.example.labtools.feature.compounds

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.labtools.calc.common.FieldError
import com.example.labtools.calc.common.parseDecimal
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.QUANTITY_PARSE_ERROR
import com.example.labtools.core.ui.QuantityEntry
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.data.CompoundEntity

/*
 * Input helpers shared by the three compounds screens. Errors are kept in a
 * map keyed by the calc (or data) field name, so each message sits under the
 * input that caused it.
 */

/** Adds calc validation errors to this map, keeping the first message for a field. */
internal fun MutableMap<String, String>.addFieldErrors(fieldErrors: List<FieldError>) {
    for (e in fieldErrors) if (e.field !in this) this[e.field] = e.message
}

/** The number in a required [QuantityEntry]; null with an error for [field] when blank or not a number. */
internal fun <U : Any> QuantityEntry<U>.requiredNumber(field: String, errors: MutableMap<String, String>): Double? {
    if (isInvalid) {
        errors[field] = QUANTITY_PARSE_ERROR
        return null
    }
    val v = value
    if (v == null) errors[field] = "Enter a value."
    return v
}

/** The number in an optional [QuantityEntry]: null when blank; an error for [field] when not a number above 0. */
internal fun <U : Any> QuantityEntry<U>.optionalNumber(field: String, errors: MutableMap<String, String>): Double? {
    if (isInvalid) {
        errors[field] = QUANTITY_PARSE_ERROR
        return null
    }
    val v = value ?: return null
    if (v <= 0.0) {
        errors[field] = "Enter a number above 0, or leave it empty."
        return null
    }
    return v
}

/** A required plain number typed into a text field. */
internal fun parseRequired(text: String, field: String, errors: MutableMap<String, String>, blank: String): Double? {
    if (text.isBlank()) {
        errors[field] = blank
        return null
    }
    val v = parseDecimal(text)
    if (v == null) errors[field] = QUANTITY_PARSE_ERROR
    return v
}

/** A labelled text (or number) field with its error line. */
@Composable
internal fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    placeholder: String = ""
) {
    Column(modifier) {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        SheetField(
            value, onValueChange, description = label,
            modifier = Modifier.fillMaxWidth().testTag(tag),
            keyboardType = keyboardType, isError = error != null, errorText = error, placeholder = placeholder
        )
        FieldErrorText(error, "error_$tag")
    }
}

/**
 * Picks a compound from the library, or none (MW typed by hand). The screen
 * decides what choosing a compound fills in.
 *
 * Test tags: [tag] (the button), `${tag}Option_none`, `${tag}Option_<id>`.
 */
@Composable
internal fun CompoundPicker(
    compounds: List<CompoundEntity>,
    selectedId: Long?,
    onSelect: (CompoundEntity?) -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "compound"
) {
    val c = LocalSheet.current
    var open by remember { mutableStateOf(false) }
    val shown = compounds.firstOrNull { it.id == selectedId }?.name ?: "No compound (enter MW)"
    Column(modifier) {
        FieldLabel("Compound from library")
        Spacer(Modifier.height(6.dp))
        Box {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouch)
                    .border(Hairline, c.hairline)
                    .clickable(role = Role.DropdownList, onClickLabel = "Choose compound") { open = true }
                    .padding(horizontal = 12.dp)
                    .testTag(tag),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    "$shown  ▾", style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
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
                DropdownMenuItem(
                    text = { Text("No compound (enter MW)", style = SheetType.body, color = c.ink) },
                    onClick = { open = false; onSelect(null) },
                    modifier = Modifier.testTag("${tag}Option_none")
                )
                compounds.forEach { comp ->
                    DropdownMenuItem(
                        text = { Text(comp.name, style = SheetType.body, color = c.ink) },
                        onClick = { open = false; onSelect(comp) },
                        modifier = Modifier.testTag("${tag}Option_${comp.id}")
                    )
                }
            }
        }
    }
}
