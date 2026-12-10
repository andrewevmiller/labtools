package com.example.labtools.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.MassUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.calc.common.formatSci
import com.example.labtools.calc.common.plainNumber

/**
 * Throwaway demo screen that uses every core/ui component (Gate 2).
 * Not part of the app; the Integrator may delete it once features use the kit.
 * Call it inside [LabToolsTheme].
 */
@Composable
fun ComponentGallery(modifier: Modifier = Modifier) {
    val c = LocalSheet.current
    var cellCount by remember { mutableStateOf(SciEntry("1.5", "6")) }
    var volume by remember { mutableStateOf(QuantityEntry("250", VolumeUnit.UL)) }
    var conc by remember { mutableStateOf(QuantityEntry("10", ConcUnit.UM)) }
    var mass by remember { mutableStateOf(QuantityEntry("5", MassUnit.MG)) }
    var plate by remember { mutableStateOf(samplePlate()) }
    var mode by remember { mutableStateOf(PlateMode.LABEL) }
    var brush by remember { mutableStateOf("S1") }

    Column(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding, vertical = SectionGap)
            .testTag("componentGallery"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        KickerRow("Component gallery")

        SciNumberField("Cell count", cellCount, { cellCount = it }, unit = "cells/mL", tag = "galleryCells")
        Text("Parsed: ${cellCount.value?.let { formatSci(it) } ?: "—"}", style = SheetType.caption, color = c.inkMuted)

        QuantityField("Volume", volume, { volume = it }, QuantityUnits.volume(), tag = "galleryVolume")
        QuantityField(
            "Concentration (molar or mass, MW 342.3 g/mol)", conc, { conc = it },
            QuantityUnits.concentration(mwGPerMol = 342.3), tag = "galleryConc"
        )
        QuantityField("Mass", mass, { mass = it }, QuantityUnits.mass(), tag = "galleryMass")
        Text(
            "Parsed: ${volume.value?.let(::plainNumber) ?: "—"} ${volume.unit.label} · " +
                "${conc.value?.let(::plainNumber) ?: "—"} ${conc.unit.label} · " +
                "${mass.value?.let(::plainNumber) ?: "—"} ${mass.unit.label}",
            style = SheetType.caption, color = c.inkMuted
        )

        ProtocolCard(SampleSteps, title = "Working dilution")

        WarningCard(
            listOf(
                "V1 (0.8 µL) is below the minimum pipetting volume (2 µL). Use an intermediate dilution.",
                "DMSO in the well is 0.25 %, above the 0.1 % limit."
            )
        )
        WarningCard(emptyList()) // renders nothing

        PlateGrid(
            plate, mode, { mode = it }, { plate = plate.apply(it) },
            brushLabel = brush, onBrushLabelChange = { brush = it }
        )

        ResultTable(
            header = listOf("Sample", "Wells", "Mean OD", "µg/µL", "Flag"),
            rows = listOf(
                cells("Ctrl", "3", "0.412", "1.84", "OK"),
                listOf(TableCell("KO"), TableCell("2"), TableCell("0.781"), TableCell("3.62", true), TableCell("Above 3", true)),
                listOf(TableCell("Rescue"), TableCell("3"), TableCell("0.133"), TableCell("0.41", true), TableCell("Below 1", true))
            )
        )
    }
}

@Preview(name = "ComponentGallery", widthDp = 360, heightDp = 2400)
@Composable
private fun ComponentGalleryPreview() {
    LabToolsTheme(dark = false) { ComponentGallery() }
}

@Preview(name = "ComponentGallery dark", widthDp = 360, heightDp = 2400)
@Composable
private fun ComponentGalleryDarkPreview() {
    LabToolsTheme(dark = true) { ComponentGallery() }
}
