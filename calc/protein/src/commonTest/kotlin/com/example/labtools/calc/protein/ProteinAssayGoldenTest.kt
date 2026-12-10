package com.example.labtools.calc.protein

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * Golden tests for the BSA protein assay, spec §3.5 B1–B13, plus the §3.0
 * status order, display columns and the §4.1 handoff.
 * Workbook cells are noted per assertion; see docs/reference/golden/scenario-A.json.
 */
class ProteinAssayGoldenTest {

    private val resultA: AssayResult by lazy { analyzeAssay(Golden.scenarioAInput()) }

    private fun AssayResult.sample(name: String): SampleResult = samples.single { it.name == name }
    private fun AssayResult.standard(id: String): StandardResult = standards.single { it.id == id }

    private fun assertValue(expected: Double, cell: WellResult?, what: String) {
        val v = assertIs<WellResult.Value>(cell, "$what: expected a value, got $cell")
        assertGolden(expected, v.ugPerUl, what)
    }

    // B1 -------------------------------------------------------------------

    @Test
    fun B1_plateChecks() {
        val c = resultA.checks
        assertEquals(33, c.readings, "readings (Setup!B26)")
        assertEquals(5, c.standardsUsed, "standards used (Setup!B27 = 'Standard Curve'!B11)")
        assertEquals(0, c.labelledNoOd, "labelledNoOD (Setup!B28)")
        assertEquals(0, c.unknownLabels, "unknownLabels (Setup!B29)")
        assertEquals(5, resultA.fit.nUsed, "fit nUsed ('Standard Curve'!B11)")
    }

    // B2 -------------------------------------------------------------------

    @Test
    fun B2_blank() {
        assertGolden(0.098, resultA.blankOd, "blankOD ('Standard Curve'!B14)")
        assertEquals(3, resultA.nEmpty, "nEmpty ('Standard Curve'!B15)")
    }

    // B3 -------------------------------------------------------------------

    @Test
    fun B3_standardMeanOds() {
        val expected = listOf(
            "S0" to 0.017000, "S1" to 0.1223333, "S2" to 0.2286667,
            "S3" to 0.4503333, "S4" to 0.8646667
        )
        for ((id, od) in expected) {
            val s = resultA.standard(id)
            assertEquals(3, s.n, "$id n ('Standard Curve'!C26:C30)")
            // spec gives 7 digits; the exact means are 0.017, 0.12233333…, etc.
            assertGolden(od, s.meanOd, "$id mean OD ('Standard Curve'!D26:D30)")
            assertTrue(s.used, "$id used ('Standard Curve'!G26:G30)")
        }
        val s5 = resultA.standard("S5")
        assertEquals(0, s5.n, "S5 n: all three wells excluded ('Standard Curve'!C31)")
        assertNull(s5.meanOd, "S5 mean OD ('Standard Curve'!D31)")
        assertFalse(s5.used, "S5 used ('Standard Curve'!G31)")
        assertGolden(12.0, s5.massUg, "S5 mass is still defined (Setup!E41)")
        for (id in listOf("S6", "S7", "S8", "S9", "S10")) {
            val s = resultA.standard(id)
            assertNull(s.massUg, "$id mass")
            assertEquals(0, s.n, "$id n")
            assertFalse(s.used, "$id used")
        }
        assertEquals(STANDARD_IDS, resultA.standards.map { it.id }, "all 11 standards, in order")
    }

    @Test
    fun B3_standardMassesAndDisplayColumns() {
        // Cached values in the workbook: Setup!D36:G41 (Csrc 1, reagent 0.2 mL).
        val mass = listOf(0.0, 1.0, 2.0, 4.0, 8.0, 12.0)
        val conc = listOf(0.0, 4.5454545454545459, 9.0909090909090917, 18.181818181818183, 36.363636363636367, 54.545454545454547)
        for (i in 0..5) {
            val s = resultA.standard("S$i")
            assertGolden(mass[i], s.massUg, "S$i mass (Setup!E${36 + i})")
            assertGolden(20.0, s.totalAddedUl, "S$i total added (Setup!D${36 + i})")
            assertGolden(0.22, s.wellVolMl, "S$i well volume (Setup!F${36 + i})")
            assertGolden(conc[i], s.concInWellUgPerMl, "S$i in-well conc (Setup!G${36 + i})")
        }
        val s6 = resultA.standard("S6")
        assertNull(s6.totalAddedUl, "S6 total added (Setup!D42 blank)")
        assertNull(s6.wellVolMl, "S6 well volume (Setup!F42 blank)")
        assertNull(s6.concInWellUgPerMl, "S6 in-well conc (Setup!G42 blank)")
    }

    // B4 -------------------------------------------------------------------

    @Test
    fun B4_fit() {
        val f = resultA.fit
        assertGolden(0.10623333, f.slope, "slope ('Standard Curve'!B7 = SLOPE(F26:F36,E26:E36))")
        assertGolden(0.0179, f.intercept, "intercept ('Standard Curve'!B8 = INTERCEPT(F26:F36,E26:E36))")
        assertGolden(0.99991938, f.r, "R ('Standard Curve'!B9 = CORREL(F26:F36,E26:E36))")
        assertGolden(0.99983876, f.r2, "R² ('Standard Curve'!B10 = B9^2)")
        assertTrue(f.ok, "curve OK ('Standard Curve'!B13)")
    }

    // B5 -------------------------------------------------------------------

    @Test
    fun B5_status() {
        val st = assertIs<AssayStatus.Ready>(resultA.status)
        assertEquals("READY – R = 0.9999, R² = 0.9998", st.text, "Setup!B30")
        assertGolden(0.99991938, st.r, "Ready.r")
        assertGolden(0.99983876, st.r2, "Ready.r2")
    }

    @Test
    fun B5_readyTextUsesFourDecimals() {
        // Setup!B30: TEXT(R,"0.0000") and TEXT(R²,"0.0000"): trailing zeros kept.
        assertEquals("READY – R = 0.9500, R² = 0.9025", AssayStatus.Ready(0.95, 0.9025).text)
    }

    // B6–B9 ----------------------------------------------------------------

    @Test
    fun dilutionFactor() {
        assertGolden(2.0, resultA.dilutionFactor, "DF (Setup!B52)")
    }

    @Test
    fun B6_ctrl() {
        val s = resultA.sample("Ctrl")
        assertEquals(1, s.gel)
        assertEquals(3, s.n, "n (Results!B20)")
        assertGolden(0.407, s.meanOd, "mean OD (Results!C20)")
        assertGolden(3.6626922, s.ugPerWell, "µg/well (Results!D20)")
        assertGolden(1.8313461, s.ugPerUl, "µg/µL (Results!E20)")
        assertEquals("OK", s.flag, "flag (Results!F20)")
        assertEquals(0, s.excludedCount, "excluded (Results!G20)")
    }

    @Test
    fun B7_otx1() {
        val s = resultA.sample("OTX-1")
        assertEquals(1, s.gel)
        assertEquals(3, s.n, "n (Results!B21)")
        assertGolden(0.5446667, s.meanOd, "mean OD (Results!C21)")
        assertGolden(4.9585817, s.ugPerWell, "µg/well (Results!D21)")
        assertGolden(2.4792909, s.ugPerUl, "µg/µL (Results!E21)")
        assertEquals("OK", s.flag, "flag (Results!F21)")
        assertEquals(0, s.excludedCount, "excluded (Results!G21)")
    }

    @Test
    fun B8_otx5() {
        val s = resultA.sample("OTX-5")
        assertEquals(2, s.gel)
        assertEquals(3, s.n, "n (Results!B22)")
        assertGolden(0.283, s.meanOd, "mean OD (Results!C22)")
        assertGolden(2.4954503, s.ugPerWell, "µg/well (Results!D22)")
        assertGolden(1.2477251, s.ugPerUl, "µg/µL (Results!E22)")
        assertEquals("OK", s.flag, "flag (Results!F22)")
        assertEquals(0, s.excludedCount, "excluded (Results!G22)")
    }

    @Test
    fun B9_dilute() {
        val s = resultA.sample("Dilute")
        assertEquals(2, s.gel)
        assertEquals(2, s.n, "n (Results!B23): G4 excluded")
        assertGolden(0.1375, s.meanOd, "mean OD (Results!C23)")
        assertGolden(1.1258237, s.ugPerWell, "µg/well (Results!D23)")
        assertGolden(0.5629118, s.ugPerUl, "µg/µL (Results!E23)")
        assertEquals("Below 1", s.flag, "flag (Results!F23)")
        assertEquals(1, s.excludedCount, "excluded (Results!G23)")
    }

    @Test
    fun B6toB9_samplesInListOrder() {
        assertEquals(listOf("Ctrl", "OTX-1", "OTX-5", "Dilute"), resultA.samples.map { it.name })
    }

    // B10 ------------------------------------------------------------------

    @Test
    fun B10_perWellGrid() {
        val w = resultA.wells
        assertEquals(96, w.size, "all 96 wells present")
        assertValue(1.8642924, w["E1"], "E1 (Results!B11)")
        assertValue(1.7983997, w["F1"], "F1 (Results!B12)")
        assertValue(1.8313461, w["G1"], "G1 (Results!B13)")
        assertValue(2.4667399, w["E2"], "E2 (Results!C11)")
        assertEquals(WellResult.Excluded, w["G4"], "G4 (Results!E13)")
        assertEquals(WellResult.Excluded, w["A6"], "A6: excluded beats standard ID (Results!G7)")
        assertEquals(WellResult.StandardId("S0"), w["A1"], "A1 (Results!B7)")
    }

    @Test
    fun B10_perWellGridFirstMatchOrder() {
        val w = resultA.wells
        // Blank wells are unlabelled: "no label → blank" comes before "empty" (Results!H7).
        assertEquals(WellResult.Unlabelled, w["A7"], "A7 unlabelled blank well")
        assertEquals(WellResult.Unlabelled, w["H12"], "H12 untouched well")
        assertEquals(WellResult.StandardId("S4"), w["C5"], "C5")
        // A labelled Empty well shows "Empty".
        val b = Golden.scenarioAPlateBuilder()
        b.modify("A7") { it.copy(label = "Blank") }
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(WellResult.Empty, r.wells["A7"], "A7 labelled and Empty")
        assertEquals(0, r.checks.unknownLabels, "an Empty well's label is not an unknown label")
    }

    // B11 ------------------------------------------------------------------

    @Test
    fun B11_unlabelledAndUnknownWells() {
        val b = Golden.scenarioAPlateBuilder()
        b.set("H11", label = "Ctrl")
        b.set("H12", label = "Mystery", od = 0.300)
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(34, r.checks.readings, "readings (Setup!B26)")
        assertEquals(1, r.checks.labelledNoOd, "labelledNoOD (Setup!B28)")
        assertEquals(1, r.checks.unknownLabels, "unknownLabels (Setup!B29)")
        assertEquals(AssayStatus.LabelledNoOd(1), r.status)
        assertEquals("CHECK: 1 labelled well(s) have no OD reading", r.status.text, "Setup!B30")
        assertEquals(WellResult.NoOd, r.wells["H11"], "H11 (Results!L14)")
        assertValue(0.8664889, r.wells["H12"], "H12 (Results!M14)")
        // Ctrl itself is unchanged: H11 has no OD.
        val ctrl = r.sample("Ctrl")
        assertEquals(3, ctrl.n)
        assertGolden(1.8313461, ctrl.ugPerUl, "Ctrl µg/µL")
    }

    // B12 ------------------------------------------------------------------

    @Test
    fun B12_noCurveWhenOnlyOneStandardHasAVolume() {
        val standards = DEFAULT_STANDARDS.map { if (it.id == "S0") it else it.copy(bsaVolUl = null) }
        val r = analyzeAssay(Golden.scenarioAInput().copy(standards = standards))
        assertEquals(1, r.checks.standardsUsed, "standards used (Setup!B27)")
        assertEquals(1, r.fit.nUsed)
        assertFalse(r.fit.ok, "curve not fitted ('Standard Curve'!B13)")
        assertNull(r.fit.slope, "slope ('Standard Curve'!B7 is blank when n < 2)")
        assertNull(r.fit.intercept, "intercept ('Standard Curve'!B8)")
        assertNull(r.fit.r, "R ('Standard Curve'!B9)")
        assertNull(r.fit.r2, "R² ('Standard Curve'!B10)")
        assertEquals(AssayStatus.NoCurve, r.status)
        assertEquals("CHECK: need at least 2 standards with a BSA volume and OD readings", r.status.text)
        // Downstream: samples and wells say "No curve".
        val ctrl = r.sample("Ctrl")
        assertEquals("No curve", ctrl.flag, "Results!F20")
        assertGolden(0.407, ctrl.meanOd, "mean OD still computed (Results!C20)")
        assertNull(ctrl.ugPerWell)
        assertNull(ctrl.ugPerUl)
        assertEquals(WellResult.NoCurve, r.wells["E1"], "E1 (Results!B11)")
        assertTrue(r.toSampleConcentrations().isEmpty(), "nothing to send to Loading")
    }

    // B13 ------------------------------------------------------------------

    @Test
    fun B13_emptyPlate() {
        val b = Golden.scenarioAPlateBuilder()
        b.clearAllOds()
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(0, r.checks.readings)
        assertEquals(AssayStatus.NoReadings, r.status, "no readings comes first, before labelledNoOD")
        assertEquals("CHECK: no plate readings – paste the 8 × 12 block", r.status.text)
    }

    @Test
    fun B13_blankPlateAndNoSamples() {
        val r = analyzeAssay(AssayInput(plate = PlateBuilder().build(), samples = emptyList()))
        assertEquals(0, r.checks.readings)
        assertEquals(AssayStatus.NoReadings, r.status)
        assertEquals("CHECK: no plate readings – paste the 8 × 12 block", r.status.text)
        assertGolden(0.0, r.blankOd, "blankOD is 0 with no Empty wells ('Standard Curve'!B14)")
        assertEquals(0, r.nEmpty)
    }

    // Status order (spec §3.0 "Checks and status") ---------------------------

    @Test
    fun status_noSourceConcWhenCsrcIsNull() {
        val input = Golden.scenarioAInput().copy(settings = Golden.SETTINGS.copy(bsaSourceConcUgPerUl = null))
        val r = analyzeAssay(input)
        assertEquals(AssayStatus.NoSourceConc, r.status, "Csrc missing comes before the curve check")
        assertEquals("CHECK: enter the BSA source concentration", r.status.text)
        assertNull(r.standard("S1").massUg, "mass needs Csrc (Setup!E37)")
        assertFalse(r.fit.ok)
    }

    @Test
    fun status_noReadingsBeatsNoSourceConc() {
        val b = Golden.scenarioAPlateBuilder()
        b.clearAllOds()
        val input = Golden.scenarioAInput(b.build()).copy(settings = Golden.SETTINGS.copy(bsaSourceConcUgPerUl = null))
        assertEquals(AssayStatus.NoReadings, analyzeAssay(input).status)
    }

    @Test
    fun status_unknownLabelsWhenItIsTheFirstIssue() {
        val b = Golden.scenarioAPlateBuilder()
        b.set("H12", label = "Mystery", od = 0.300)
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(0, r.checks.labelledNoOd)
        assertEquals(1, r.checks.unknownLabels)
        assertEquals(AssayStatus.UnknownLabels(1), r.status)
        assertEquals("CHECK: 1 sample well(s) are not in the sample list", r.status.text)
    }

    @Test
    fun status_labelledNoOdIgnoresExcludedAndEmptyWells() {
        val b = Golden.scenarioAPlateBuilder()
        b.set("H1", label = "Ctrl", excluded = true) // no OD, but excluded
        b.set("H2", label = "OTX-1", empty = true) // no OD, but Empty
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(0, r.checks.labelledNoOd, "Setup!B28 skips excluded and empty wells")
        assertEquals(1, r.sample("Ctrl").excludedCount, "H1 counts as an excluded Ctrl well")
        assertIs<AssayStatus.Ready>(r.status)
    }

    // Label matching (spec §3.0 "OD entry"): case-insensitive, like Excel =, COUNTIF and AVERAGEIFS.

    @Test
    fun labels_matchCaseInsensitively() {
        val b = Golden.scenarioAPlateBuilder()
        b.modify("E1") { it.copy(label = "CTRL") }
        b.modify("A5") { it.copy(label = "s4") }
        val r = analyzeAssay(Golden.scenarioAInput(b.build()))
        assertEquals(0, r.checks.unknownLabels)
        assertEquals(3, r.sample("Ctrl").n)
        assertGolden(1.8313461, r.sample("Ctrl").ugPerUl, "Ctrl µg/µL")
        assertEquals(3, r.standard("S4").n)
        assertGolden(0.10623333, r.fit.slope, "slope unchanged")
    }

    // §4.1 handoff (docs/QUESTIONS.md Q7) -----------------------------------

    @Test
    fun toSampleConcentrations_scenarioA() {
        val list = resultA.toSampleConcentrations()
        assertEquals(listOf("Ctrl", "OTX-1", "OTX-5", "Dilute"), list.map { it.name })
        assertEquals(listOf(1, 1, 2, 2), list.map { it.gel })
        assertTrue(list.all { it.source == "BSA assay" })
        assertGolden(1.8313461, list[0].ugPerUl, "Ctrl")
        assertGolden(2.4792909, list[1].ugPerUl, "OTX-1")
        assertGolden(1.2477251, list[2].ugPerUl, "OTX-5")
        assertGolden(0.5629118, list[3].ugPerUl, "Dilute")
    }

    @Test
    fun toSampleConcentrations_dropsUnquantifiedSamples() {
        val input = Golden.scenarioAInput().copy(
            samples = listOf(Sample("Ghost", gel = 3)) + Golden.SAMPLES
        )
        val r = analyzeAssay(input)
        val ghost = r.sample("Ghost")
        assertEquals(0, ghost.n)
        assertNull(ghost.meanOd)
        assertNull(ghost.ugPerUl)
        assertEquals("No OD readings", ghost.flag, "Results!F20 rule")
        assertEquals(listOf("Ctrl", "OTX-1", "OTX-5", "Dilute"), r.toSampleConcentrations().map { it.name })
    }

    @Test
    fun endToEnd_assayToLoadingScenarioA() {
        val plan = planLoading(LoadingInput(resultA.toSampleConcentrations()))
        val ctrl = plan.rows.single { it.name == "Ctrl" }
        assertGolden(10.920929, ctrl.lysateUl, "Ctrl lysate")
        assertEquals("Dilute", plan.lowestSample)
        assertGolden(0.5629118, plan.lowestConcUgPerUl, "lowest conc")
    }
}
