package com.example.labtools.feature.protein

import com.example.labtools.core.ui.PlateEvent
import com.example.labtools.core.ui.WellPosition

/** Spec §3.5 golden plate (scenario A). S5 is marked Excluded, G4 is Excluded, A7–C7 are Empty. */
val scenarioAOds: Map<String, Double> = mapOf(
    "A1" to 0.112, "B1" to 0.118, "C1" to 0.115,
    "A2" to 0.221, "B2" to 0.214, "C2" to 0.226,
    "A3" to 0.327, "B3" to 0.333, "C3" to 0.320,
    "A4" to 0.548, "B4" to 0.541, "C4" to 0.556,
    "A5" to 0.962, "B5" to 0.975, "C5" to 0.951,
    "A6" to 1.301, "B6" to 1.322, "C6" to 1.288,
    "A7" to 0.098, "B7" to 0.101, "C7" to 0.095,
    "E1" to 0.512, "F1" to 0.498, "G1" to 0.505,
    "E2" to 0.640, "F2" to 0.655, "G2" to 0.633,
    "E3" to 0.382, "F3" to 0.371, "G3" to 0.390,
    "E4" to 0.231, "F4" to 0.240, "G4" to 0.410,
)

/** An 8 × 12 tab-separated block, well A1 first. Missing wells are blank cells. */
fun odBlock(ods: Map<String, Double>): String = (0 until 8).joinToString("\n") { r ->
    (1..12).joinToString("\t") { c -> ods["${'A' + r}$c"]?.toString().orEmpty() }
}

fun pos(name: String): WellPosition = WellPosition(name[0] - 'A', name.drop(1).toInt() - 1)

fun ProteinViewModel.label(name: String, text: String?) = onPlateEvent(PlateEvent.SetLabel(pos(name), text))

fun ProteinViewModel.toggleExcluded(name: String) = onPlateEvent(PlateEvent.ToggleExcluded(pos(name)))

fun ProteinViewModel.toggleEmpty(name: String) = onPlateEvent(PlateEvent.ToggleEmpty(pos(name)))

/** Sets up scenario A: plate ODs and labels, water added 4 µL (DF 2), the four samples with gels. */
fun ProteinViewModel.setUpScenarioA(extraOds: Map<String, Double> = emptyMap()) {
    pasteOdBlock(odBlock(scenarioAOds + extraOds))
    setUpScenarioALabels()
}

/** Labels, exclusions, empty wells, water and samples only (no readings). */
fun ProteinViewModel.setUpScenarioALabels() {
    toggleExcluded("A6"); toggleExcluded("B6"); toggleExcluded("C6")
    toggleEmpty("A7"); toggleEmpty("B7"); toggleEmpty("C7")
    listOf("E", "F", "G").forEach { r ->
        label("${r}1", "Ctrl")
        label("${r}2", "OTX-1")
        label("${r}3", "OTX-5")
        label("${r}4", "Dilute")
    }
    toggleExcluded("G4")
    editForm {
        it.copy(
            waterAddedText = "4",
            samples = listOf(
                SampleForm("Ctrl", "1"),
                SampleForm("OTX-1", "1"),
                SampleForm("OTX-5", "2"),
                SampleForm("Dilute", "2"),
            ),
        )
    }
}
