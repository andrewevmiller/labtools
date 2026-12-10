package com.example.cellaliquot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cellaliquot.calc.VolumeUnit
import com.example.cellaliquot.calc.parseDecimal
import com.example.cellaliquot.calc.plainNumber
import com.example.cellaliquot.data.Preset
import com.example.cellaliquot.data.Settings

@Composable
private fun SettingRow(
    number: Int, label: String, hint: String, value: String, unit: String,
    onValue: (String) -> Unit, error: String?, tag: String
) {
    val c = LocalSheet.current
    Column {
        Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            IndexChip(number)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, style = SheetType.body, color = c.ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SheetField(
                        value, onValue, Modifier.width(104.dp).testTag(tag), description = "$label in $unit",
                        isError = error != null, errorText = error, height = 44.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(unit, style = SheetType.caption, color = c.inkMuted)
                }
                FieldError(error, "error_$tag")
                Text(hint, style = SheetType.caption.copy(fontSize = 13.sp), color = c.inkMuted)
            }
        }
    }
}

private enum class UnitChoice(val label: String, val unit: VolumeUnit?) { AUTO("Auto", null), UL("µL", VolumeUnit.UL), ML("mL", VolumeUnit.ML) }

@Composable
fun SettingsScreen(
    settings: Settings,
    presets: List<Preset>,
    onSave: (Settings) -> Unit,
    onBack: () -> Unit,
    onDeletePreset: (String) -> Unit,
    showLabel: Boolean = true
) {
    val c = LocalSheet.current
    var minPipette by rememberSaveable { mutableStateOf(plainNumber(settings.minPipetteUl)) }
    var precision by rememberSaveable { mutableStateOf(plainNumber(settings.precisionUl)) }
    var overage by rememberSaveable { mutableStateOf(plainNumber(settings.defaultOverage * 100)) }
    var spinLoss by rememberSaveable { mutableStateOf(plainNumber(settings.defaultSpinLoss * 100)) }
    var unitChoice by rememberSaveable { mutableStateOf(UnitChoice.entries.first { it.unit == settings.forcedUnit }) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }

    fun save() {
        val e = mutableMapOf<String, String>()
        val mp = parseDecimal(minPipette)?.takeIf { it > 0 } ?: run { e["min"] = "Enter a volume above 0."; null }
        val pr = parseDecimal(precision)?.takeIf { it > 0 } ?: run { e["precision"] = "Enter a volume above 0."; null }
        val ov = parseDecimal(overage)?.takeIf { it >= 0 && it < 100 } ?: run { e["overage"] = "Enter 0 to below 100."; null }
        val sl = parseDecimal(spinLoss)?.takeIf { it >= 0 && it < 100 } ?: run { e["spin"] = "Enter 0 to below 100."; null }
        errors = e
        if (e.isEmpty()) onSave(Settings(mp!!, pr!!, ov!! / 100, sl!! / 100, unitChoice.unit))
    }

    Column(Modifier.padding(horizontal = ScreenPadding)) {
        KickerRow("Preferences") { TextAction("Back", onBack, Modifier.testTag("settingsBack")) }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = SectionGap, bottom = SectionGap),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Defaults for every plan", style = SheetType.heading, color = c.ink)
            SettingRow(1, "Min pipetting volume", "Warn when a volume to pipette falls below this.", minPipette, "µL", { minPipette = it }, errors["min"], "setMinPipette")
            SettingRow(2, "Display precision", "Rounding for display only. The math is never rounded.", precision, "µL", { precision = it }, errors["precision"], "setPrecision")
            SettingRow(3, "Default overage", "Extra volume for pipetting loss in the bulk mix.", overage, "%", { overage = it }, errors["overage"], "setOverage")
            SettingRow(4, "Default spin loss", "Cells lost to centrifugation when concentrating.", spinLoss, "%", { spinLoss = it }, errors["spin"], "setSpinLoss")

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
                FieldLabel("Volume units")
                Segmented(UnitChoice.entries, unitChoice, { it.label }, { unitChoice = it }, tagPrefix = "displayUnit_", segmentWidth = 72.dp)
            }

            if (presets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth().height(Hairline).background(c.hairline))
                    FieldLabel("Presets", Modifier.padding(top = 8.dp))
                    presets.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = SheetType.body, color = c.ink)
                                Text(
                                    "${p.targetMantissa} × 10^${p.targetExponent} cells/mL · ${p.aliquotVolume} ${p.aliquotUnit.label}",
                                    style = SheetType.caption, color = c.inkMuted
                                )
                            }
                            TextAction("Delete", { onDeletePreset(p.name) })
                        }
                    }
                }
            }

            PrimaryButton("Save", ::save, Modifier.fillMaxWidth().testTag("saveSettings"))
            Placemat(Modifier.fillMaxWidth().height(64.dp), seed = 11)
        }
        if (showLabel) BleedLabel("Settings")
    }
}
