package com.example.labtools.data

import com.example.labtools.calc.cells.CellLine
import com.example.labtools.calc.cells.DEFAULT_VESSELS
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.protein.AssayInput
import com.example.labtools.calc.protein.AssaySettings
import com.example.labtools.calc.protein.AssayStatus
import com.example.labtools.calc.protein.DEFAULT_STANDARDS
import com.example.labtools.calc.protein.LoadingSettings
import com.example.labtools.calc.protein.PLATE_COLS
import com.example.labtools.calc.protein.PLATE_ROWS
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.Sample
import com.example.labtools.calc.protein.Standard
import com.example.labtools.calc.protein.Well
import com.example.labtools.calc.protein.analyzeAssay
import com.example.labtools.calc.western.AntibodyMode
import com.example.labtools.calc.western.BufferComponent
import com.example.labtools.calc.western.BufferRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Calc type → DTO/entity → calc type, and through the JSON the database stores. */
class MapperTest {
    private val converters = Converters()

    /** A full 96-well plate: every well has an OD; labels, Excluded and Empty wells mixed in. */
    private fun fullPlate(): Plate = Plate(
        PLATE_ROWS.flatMapIndexed { r, row ->
            PLATE_COLS.map { col ->
                val label = when {
                    row in "ABC" && col <= 6 -> "S${col - 1}"
                    row in "EFG" -> "Sample ${col}"
                    else -> null
                }
                Well(
                    row = row,
                    col = col,
                    label = label,
                    od = 0.05 + r * 0.1 + col * 0.01 + 1e-12 * col,
                    excluded = row == 'G' && col == 12,
                    empty = row == 'H' && col <= 3
                )
            }
        }
    )

    private fun fullInput() = AssayInput(
        plate = fullPlate(),
        standards = DEFAULT_STANDARDS.map { if (it.id == "S6") Standard("S6", 16.0, 4.0) else it },
        samples = (1..12).map { Sample("Sample $it", gel = if (it % 3 == 0) null else it % 2 + 1) },
        settings = AssaySettings(
            experimentName = "Plate 7 – lysates, \"rerun\"",
            reagentVolPerWellMl = 0.25,
            bsaSourceConcUgPerUl = 2.0,
            loadVolUl = 5.0,
            flagBelowUgPerUl = 0.5,
            flagAboveUgPerUl = 4.0,
            initialSampleVolUl = 10.0,
            waterAddedUl = 5.0
        )
    )

    @Test
    fun assayInput_full96WellPlate_roundTrips() {
        val input = fullInput()
        assertEquals(96, input.plate.wells.size)
        assertEquals(input, input.toDto().toAssayInput())
    }

    @Test
    fun assayInput_roundTripsThroughStoredJson() {
        val input = fullInput()
        val json = converters.assayInputToJson(input.toDto())
        val back = converters.jsonToAssayInput(json).toAssayInput()
        assertEquals(input, back)
        // Full precision is kept: the stored run recalculates to the same result.
        assertEquals(analyzeAssay(input), analyzeAssay(back))
    }

    @Test
    fun assayInput_keepsNullAndNonFiniteOds() {
        val plate = Plate.defaultTemplate()
            .update("A1") { it.copy(od = Double.NaN) }
            .update("A2") { it.copy(od = Double.POSITIVE_INFINITY) }
        val input = AssayInput(plate = plate, samples = emptyList(), settings = AssaySettings(bsaSourceConcUgPerUl = null))
        val back = converters.jsonToAssayInput(converters.assayInputToJson(input.toDto())).toAssayInput()
        assertTrue(back.plate["A1"].od!!.isNaN())
        assertEquals(Double.POSITIVE_INFINITY, back.plate["A2"].od!!, 0.0)
        assertNull(back.plate["A3"].od)
        assertNull(back.settings.bsaSourceConcUgPerUl)
    }

    @Test
    fun plateLayout_dropsOdsAndKeepsFlags() {
        val plate = fullPlate()
        val layout = plate.toLayoutDto()
        val back = converters.jsonToPlateLayout(converters.plateLayoutToJson(layout)).toPlate()
        assertEquals(plate.wells.map { it.copy(od = null) }, back.wells)
        assertEquals(Plate.defaultTemplate(), Plate.defaultTemplate().toTemplateEntity("t").toPlate())
    }

    @Test
    fun resultSummary_copiesTheResult() {
        val input = fullInput()
        val result = analyzeAssay(input)
        val summary = converters.jsonToSummary(converters.summaryToJson(result.toSummaryDto()))
        assertEquals(result.status.text, summary.statusText)
        assertEquals(result.status is AssayStatus.Ready, summary.ready)
        assertEquals(result.fit.slope, summary.slope)
        assertEquals(result.fit.r2, summary.r2)
        assertEquals(result.blankOd, summary.blankOd, 0.0)
        assertEquals(result.samples.map { it.name to it.ugPerUl }, summary.samples.map { it.name to it.ugPerUl })
        assertEquals(result.samples.map { it.flag }, summary.samples.map { it.flag })
    }

    @Test
    fun assayRun_storesInputAndLoadingSettings() {
        val input = fullInput()
        val loading = LoadingSettings(targetUg = 25.0, replicates = 3, availableLysateUl = 40.0, adjustToLowest = true)
        val run = assayRunEntity("Run", 123L, input, analyzeAssay(input), loading)
        assertEquals(input, run.toAssayInput())
        assertEquals(loading, run.loadingSettings!!.toLoadingSettings())
        assertEquals(
            loading,
            converters.jsonToLoadingSettings(converters.loadingSettingsToJson(loading.toDto()))!!.toLoadingSettings()
        )
        assertNull(converters.loadingSettingsToJson(null))
        assertEquals(LoadingSettings(), LoadingSettings().toDto().toLoadingSettings())
    }

    @Test
    fun cellLine_roundTrips() {
        val full = CellLine("HeLa", doublingTimeH = 22.5, lagH = 6.0, confluentDensityPerCm2 = 1.4e5, minSeedingDensityPerCm2 = 4e3)
        assertEquals(full, full.toEntity(notes = "n").toCellLine())
        val minimal = CellLine("X", doublingTimeH = 30.0, confluentDensityPerCm2 = 1e5)
        assertEquals(minimal, minimal.toEntity().toCellLine())
        assertEquals("n", full.toEntity(id = 4, notes = "n").notes)
    }

    @Test
    fun vessels_roundTrip() {
        for (v in DEFAULT_VESSELS) assertEquals(v, v.toEntity().toVessel())
    }

    @Test
    fun conc_roundTripsEveryUnit() {
        for (u in ConcUnit.entries) {
            val c = Conc(1.25, u)
            assertEquals(c, converters.jsonToStoredConc(converters.storedConcToJson(c.toStored()))!!.toConc())
        }
        assertNull(StoredConc(1.0, "furlongs").toConc())
        assertNull(converters.storedConcToJson(null))
    }

    @Test
    fun bufferRecipe_everyComponentKindRoundTrips() {
        val recipe = BufferRecipe(
            "Everything",
            listOf(
                BufferComponent.Molar("Tris", 50.0, 121.14),
                BufferComponent.PercentWV("SDS", 0.1),
                BufferComponent.PercentVV("Methanol", 20.0),
                BufferComponent.FromStock("10× TBS", stockX = 10.0, finalX = 2.0)
            )
        )
        assertEquals(recipe, recipe.toEntity().toBufferRecipe())
        val json = converters.bufferComponentsToJson(recipe.components.map { it.toDto() })
        assertEquals(recipe.components, converters.jsonToBufferComponents(json).map { it.toBufferComponent() })
    }

    @Test
    fun antibodyDilution_roundTrips() {
        for (mode in listOf(AntibodyMode.Ratio(5000.0), AntibodyMode.Concentration(1.0, 0.2))) {
            assertEquals(mode, converters.jsonToDilution(converters.dilutionToJson(mode.toDto())).toAntibodyMode())
        }
    }

    @Test
    fun doubleList_roundTrips() {
        val list = listOf(10.0, 0.1, 1e-9)
        assertEquals(list, converters.jsonToDoubleList(converters.doubleListToJson(list)))
        assertEquals(emptyList<Double>(), converters.jsonToDoubleList(converters.doubleListToJson(emptyList())))
    }
}
