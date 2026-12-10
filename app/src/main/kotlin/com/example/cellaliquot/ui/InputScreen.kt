package com.example.cellaliquot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cellaliquot.FormState
import com.example.cellaliquot.calc.ValidationError.Field
import com.example.cellaliquot.calc.VolumeUnit
import com.example.cellaliquot.data.Preset

private val UNITS = listOf(VolumeUnit.UL, VolumeUnit.ML)

/** Concentration entered as mantissa × 10^exponent. */
@Composable
private fun SciInput(
    label: String,
    mantissa: String,
    exponent: String,
    onMantissa: (String) -> Unit,
    onExponent: (String) -> Unit,
    error: String?,
    tag: String
) {
    val c = LocalSheet.current
    Column {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SheetField(
                mantissa, onMantissa, Modifier.width(104.dp).testTag("${tag}Mantissa"),
                description = "$label, number", isError = error != null, errorText = error
            )
            Text("  × 10", style = SheetType.field, color = c.ink)
            // The exponent box sits high, like a superscript.
            SheetField(
                exponent, onExponent,
                Modifier.width(56.dp).padding(bottom = 10.dp).testTag("${tag}Exponent"),
                keyboardType = KeyboardType.Number,
                description = "$label, power of ten", isError = error != null, errorText = error,
                height = 40.dp, textStyle = SheetType.field.copy(fontSize = 17.sp)
            )
            Spacer(Modifier.width(10.dp))
            Text("cells/mL", style = SheetType.caption, color = c.inkMuted)
        }
        FieldError(error, "error_$tag")
    }
}

@Composable
private fun VolumeInput(
    label: String,
    value: String,
    unit: VolumeUnit,
    onValue: (String) -> Unit,
    onUnit: (VolumeUnit) -> Unit,
    error: String?,
    tag: String
) {
    Column {
        FieldLabel(label)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetField(
                value, onValue, Modifier.weight(1f).testTag(tag),
                description = "$label in ${unit.label}", isError = error != null, errorText = error
            )
            Segmented(UNITS, unit, { it.label }, onUnit, tagPrefix = "${tag}Unit_")
        }
        FieldError(error, "error_$tag")
    }
}

@Composable
private fun PercentInput(label: String, value: String, onValue: (String) -> Unit, error: String?, tag: String, placeholder: String = "", modifier: Modifier) {
    val c = LocalSheet.current
    Column(modifier) {
        Text(label, style = SheetType.caption.copy(fontSize = 12.sp), color = c.inkMuted)
        Spacer(Modifier.height(4.dp))
        SheetField(
            value, onValue, Modifier.fillMaxWidth().testTag(tag), description = "$label in percent",
            isError = error != null, errorText = error, placeholder = placeholder, height = 44.dp,
            textStyle = SheetType.field.copy(fontSize = 17.sp)
        )
    }
}

@Composable
fun InputScreen(
    form: FormState,
    errors: Map<Field, String>,
    presets: List<Preset>,
    onChange: (FormState.() -> FormState) -> Unit,
    onStockUnit: (VolumeUnit) -> Unit,
    onAliquotUnit: (VolumeUnit) -> Unit,
    onPreset: (Preset) -> Unit,
    onCalculate: () -> Unit,
    onSettings: () -> Unit,
    showLabel: Boolean
) {
    val c = LocalSheet.current
    Column(Modifier.padding(horizontal = ScreenPadding)) {
        KickerRow("Cell aliquot") { TextAction("Settings", onSettings, Modifier.testTag("openSettings")) }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = SectionGap, bottom = SectionGap),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (presets.isNotEmpty()) {
                Column {
                    FieldLabel("Presets")
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { p ->
                            Box(
                                Modifier
                                    .heightIn(min = 44.dp)
                                    .border(Hairline, c.hairline)
                                    .clickable(role = Role.Button, onClick = { onPreset(p) })
                                    .padding(horizontal = 14.dp)
                                    .semantics { contentDescription = "Load preset ${p.name}" },
                                contentAlignment = Alignment.Center
                            ) { Text(p.name, style = SheetType.caption.copy(fontSize = 15.sp), color = c.ink) }
                        }
                    }
                }
            }

            SciInput(
                "Stock concentration", form.stockMantissa, form.stockExponent,
                { v -> onChange { copy(stockMantissa = v) } }, { v -> onChange { copy(stockExponent = v) } },
                errors[Field.STOCK_CONC], "stock"
            )
            VolumeInput(
                "Stock volume", form.stockVolume, form.stockUnit,
                { v -> onChange { copy(stockVolume = v) } }, onStockUnit, errors[Field.STOCK_VOL], "stockVolume"
            )
            SciInput(
                "Target concentration", form.targetMantissa, form.targetExponent,
                { v -> onChange { copy(targetMantissa = v) } }, { v -> onChange { copy(targetExponent = v) } },
                errors[Field.TARGET_CONC], "target"
            )
            VolumeInput(
                "Aliquot volume", form.aliquotVolume, form.aliquotUnit,
                { v -> onChange { copy(aliquotVolume = v) } }, onAliquotUnit, errors[Field.ALIQUOT_VOL], "aliquotVolume"
            )

            Column {
                Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
                RadioRow("Max aliquots", !form.specificN, { onChange { copy(specificN = false) } }, "modeMax")
                RadioRow("Specific number", form.specificN, { onChange { copy(specificN = true) } }, "modeSpecific")
                if (form.specificN) {
                    Row(Modifier.padding(start = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                        SheetField(
                            form.nText, { v -> onChange { copy(nText = v) } }, Modifier.width(96.dp).testTag("nField"),
                            keyboardType = KeyboardType.Number, description = "Number of aliquots",
                            isError = errors[Field.N] != null, errorText = errors[Field.N], height = 44.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("aliquots", style = SheetType.caption, color = c.inkMuted)
                    }
                    Box(Modifier.padding(start = 30.dp)) { FieldError(errors[Field.N], "error_n") }
                }
            }

            Column {
                Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = { onChange { copy(advancedOpen = !advancedOpen) } })
                        .semantics { stateDescription = if (form.advancedOpen) "Expanded" else "Collapsed" }
                        .testTag("advancedToggle"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ADVANCED", style = SheetType.kicker, color = c.ink, modifier = Modifier.weight(1f))
                    val via = if (form.viabilityPct.isBlank()) "viability off" else "${form.viabilityPct}% viable"
                    Text(
                        if (form.advancedOpen) "Hide" else "${form.overagePct.ifBlank { "0" }}% over · $via",
                        style = SheetType.caption, color = c.inkMuted
                    )
                }
                if (form.advancedOpen) {
                    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PercentInput("Overage %", form.overagePct, { v -> onChange { copy(overagePct = v) } }, errors[Field.OVERAGE], "overage", modifier = Modifier.weight(1f))
                        PercentInput("Viability %", form.viabilityPct, { v -> onChange { copy(viabilityPct = v) } }, errors[Field.VIABILITY], "viability", placeholder = "off", modifier = Modifier.weight(1f))
                        PercentInput("Spin loss %", form.spinLossPct, { v -> onChange { copy(spinLossPct = v) } }, errors[Field.SPIN_LOSS], "spinLoss", modifier = Modifier.weight(1f))
                    }
                    FieldError(errors[Field.OVERAGE] ?: errors[Field.VIABILITY] ?: errors[Field.SPIN_LOSS], "error_advanced")
                    Spacer(Modifier.height(8.dp))
                }
                Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
            }

            PrimaryButton("Calculate", onCalculate, Modifier.fillMaxWidth().testTag("calculate"))
            Placemat(Modifier.fillMaxWidth().height(88.dp), seed = 7)
        }
        if (showLabel) BleedLabel("Input")
    }
}
