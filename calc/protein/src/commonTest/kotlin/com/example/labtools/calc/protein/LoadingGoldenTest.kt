package com.example.labtools.calc.protein

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * Golden tests for the loading calculator: spec §3.5 Loading scenarios A, B, C
 * and W1–W3, plus §3.1 summary messages, "No concentration", per-gel loads and
 * lane maps (docs/QUESTIONS.md Q8). Workbook columns refer to the Loading tab,
 * rows 17–40 (see docs/reference/golden/scenario-*.json):
 *   C Vtarget, D Mmax, E Mused, F lysate, G LDS, H RA, I water, J final,
 *   K status, L–P totals ×N, Q gel, R Mgel, S load volume, T protein loaded.
 */
class LoadingGoldenTest {

    private val planA: LoadingPlan by lazy { planLoading(LoadingInput(Golden.LOADING_SAMPLES)) }
    private val planB: LoadingPlan by lazy {
        planLoading(LoadingInput(Golden.LOADING_SAMPLES, LoadingSettings(adjustToLowest = true)))
    }
    private val planC: LoadingPlan by lazy {
        planLoading(LoadingInput(Golden.LOADING_SAMPLES, LoadingSettings(availableLysateUl = 40.0)))
    }

    private fun LoadingPlan.row(name: String): LoadingRow = rows.single { it.name == name }

    private class Expect(
        val name: String,
        val vTarget: Double? = null,
        val mMax: Double? = null,
        val mUsed: Double,
        val lysate: Double,
        val water: Double,
        val status: String,
        val gel: Int,
        val mGel: Double,
        val loadVol: Double
    )

    private fun check(plan: LoadingPlan, e: Expect) {
        val r = plan.row(e.name)
        val n = e.name
        assertEquals(e.gel, r.gel, "$n gel (Q)")
        e.vTarget?.let { assertGolden(it, r.volForTargetUl, "$n Vtarget (C)") }
        e.mMax?.let { assertGolden(it, r.maxLoadableUg, "$n Mmax (D)") }
        assertGolden(e.mUsed, r.usedUg, "$n Mused (E)")
        assertGolden(e.lysate, r.lysateUl, "$n lysate (F)")
        assertGolden(5.0, r.ldsUl, "$n LDS (G)")
        assertGolden(2.0, r.reducingAgentUl, "$n reducing agent (H)")
        assertGolden(e.water, r.waterUl, "$n water (I)")
        assertGolden(20.0, r.finalVolUl, "$n final volume (J)")
        assertEquals(e.status, r.status, "$n status (K)")
        assertGolden(e.mGel, r.gelMinUg, "$n Mgel (R)")
        assertGolden(e.loadVol, r.loadVolUl, "$n load volume (S)")
        assertGolden(e.mGel, r.loadedUg, "$n protein loaded (T) = Mgel")
        assertTrue(r.warnings.isEmpty(), "$n: no min-pipette warning (lysate ≥ 2 µL), got ${r.warnings}")
    }

    // Scenario A: Adjust = No, Vavail blank ------------------------------------

    @Test
    fun LoadingA_summary() {
        assertGolden(13.0, planA.roomUl, "room (Loading!B9)")
        assertGolden(13.0, planA.laneCapacityUl, "L (Loading!B10)")
        assertEquals("Dilute", planA.lowestSample, "Loading!B11")
        assertGolden(0.5629118, planA.lowestConcUgPerUl, "Loading!B12")
        assertGolden(20.0, planA.proteinPerLaneUg, "Loading!B13")
        assertEquals(Golden.ADJUST_OFF_MESSAGE_20, planA.message, "Loading!A14 (spec §3.1 text)")
        assertEquals(listOf("Ctrl", "OTX-1", "OTX-5", "Dilute"), planA.rows.map { it.name }, "input order")
    }

    @Test
    fun LoadingA_ctrl() = check(planA, Expect("Ctrl", 10.920929, 23.807499, 20.0, 10.920929, 2.079071, "OK", 1, 20.0, 20.000))

    @Test
    fun LoadingA_otx1() = check(planA, Expect("OTX-1", 8.066823, 32.230781, 20.0, 8.066823, 4.933177, "OK", 1, 20.0, 20.000))

    @Test
    fun LoadingA_otx5() = check(
        planA,
        Expect("OTX-5", 16.029171, 16.220427, 16.220427, 13.0, 0.0, "Below target: lane holds only 16.22 µg", 2, 7.317854, 9.023010)
    )

    @Test
    fun LoadingA_dilute() = check(
        planA,
        Expect("Dilute", 35.529543, 7.317854, 7.317854, 13.0, 0.0, "Below target: lane holds only 7.32 µg", 2, 7.317854, 20.000)
    )

    @Test
    fun LoadingA_totalsX5ForCtrl() {
        val t = assertNotNull(planA.row("Ctrl").totals, "Ctrl totals")
        assertGolden(54.604643, t.lysateUl, "lysate ×5 (Loading!L17)")
        assertGolden(10.395357, t.waterUl, "water ×5 (Loading!M17)")
        assertGolden(25.0, t.ldsUl, "LDS ×5 (Loading!N17)")
        assertGolden(10.0, t.reducingAgentUl, "RA ×5 (Loading!O17)")
        assertGolden(100.0, t.totalUl, "total mix ×5 (Loading!P17)")
    }

    @Test
    fun LoadingA_gelLoadTable() {
        assertEquals(listOf(1, 2), planA.gels.map { it.gel }, "sorted by gel")
        assertGolden(20.0, planA.gels[0].minUg, "gel 1 Mgel")
        assertEquals(listOf("Ctrl", "OTX-1"), planA.gels[0].samples)
        assertGolden(7.317854, planA.gels[1].minUg, "gel 2 Mgel")
        assertEquals(listOf("OTX-5", "Dilute"), planA.gels[1].samples)
    }

    // Scenario B: Adjust = Yes ------------------------------------------------

    @Test
    fun LoadingB_summary() {
        assertGolden(13.0, planB.roomUl, "room")
        assertGolden(13.0, planB.laneCapacityUl, "L")
        assertEquals("Dilute", planB.lowestSample)
        assertGolden(0.5629118, planB.lowestConcUgPerUl, "lowest conc")
        assertGolden(7.317854, planB.proteinPerLaneUg, "protein for all (Loading!B13)")
        assertEquals(
            "Adjusted: every sample loaded at 7.32 µg per lane – limited by Dilute (0.563 µg/µL).",
            planB.message,
            "Loading!A14"
        )
    }

    @Test
    fun LoadingB_ctrl() = check(planB, Expect("Ctrl", mUsed = 7.317854, lysate = 3.995888, water = 9.004112, status = "OK", gel = 1, mGel = 7.317854, loadVol = 20.0))

    @Test
    fun LoadingB_otx1() = check(planB, Expect("OTX-1", mUsed = 7.317854, lysate = 2.951591, water = 10.048409, status = "OK", gel = 1, mGel = 7.317854, loadVol = 20.0))

    @Test
    fun LoadingB_otx5() = check(planB, Expect("OTX-5", mUsed = 7.317854, lysate = 5.864957, water = 7.135043, status = "OK", gel = 2, mGel = 7.317854, loadVol = 20.0))

    @Test
    fun LoadingB_dilute() = check(planB, Expect("Dilute", mUsed = 7.317854, lysate = 13.0, water = 0.0, status = "OK", gel = 2, mGel = 7.317854, loadVol = 20.0))

    // Scenario C: Adjust = No, Vavail = 40 µL ---------------------------------

    @Test
    fun LoadingC_summary() {
        assertGolden(13.0, planC.roomUl, "room (Loading!B9)")
        assertGolden(8.0, planC.laneCapacityUl, "L = min(13, 40/5) (Loading!B10)")
        assertEquals("Dilute", planC.lowestSample)
        assertGolden(0.5629118, planC.lowestConcUgPerUl, "lowest conc")
        assertGolden(20.0, planC.proteinPerLaneUg, "Adjust No: Mtarget")
        assertEquals(Golden.ADJUST_OFF_MESSAGE_20, planC.message)
    }

    @Test
    fun LoadingC_ctrl() = check(planC, Expect("Ctrl", mUsed = 14.650769, lysate = 8.0, water = 5.0, status = "Below target: lane holds only 14.65 µg", gel = 1, mGel = 14.650769, loadVol = 20.000))

    @Test
    fun LoadingC_otx1() = check(planC, Expect("OTX-1", mUsed = 19.834327, lysate = 8.0, water = 5.0, status = "Below target: lane holds only 19.83 µg", gel = 1, mGel = 14.650769, loadVol = 14.773144))

    @Test
    fun LoadingC_otx5() = check(planC, Expect("OTX-5", mUsed = 9.981801, lysate = 8.0, water = 5.0, status = "Below target: lane holds only 9.98 µg", gel = 2, mGel = 4.503295, loadVol = 9.023010))

    @Test
    fun LoadingC_dilute() = check(planC, Expect("Dilute", mUsed = 4.503295, lysate = 8.0, water = 5.0, status = "Below target: lane holds only 4.5 µg", gel = 2, mGel = 4.503295, loadVol = 20.000))

    // W1–W3 (precision as shown in the spec) -----------------------------------

    private val w1Samples = listOf(
        SampleConcentration("A", 2.0, null, source = "manual"),
        SampleConcentration("B", 3.0, null, source = "manual")
    )

    @Test
    fun W1_manualEntryDefaults() {
        val plan = planLoading(LoadingInput(w1Samples))
        val a = plan.row("A")
        val b = plan.row("B")
        assertNear(10.000, a.lysateUl, 0.0005, "A lysate")
        assertNear(3.000, a.waterUl, 0.0005, "A water")
        assertNear(6.667, b.lysateUl, 0.0005, "B lysate")
        assertNear(6.333, b.waterUl, 0.0005, "B water")
        assertEquals("OK", a.status)
        assertEquals("OK", b.status)
        val t = assertNotNull(a.totals, "A totals")
        assertNear(50.0, t.lysateUl, 0.0005, "A lysate ×5")
        assertNear(15.0, t.waterUl, 0.0005, "A water ×5")
        assertNear(100.0, t.totalUl, 0.0005, "A total ×5")
        // No gel numbers: no per-gel equalising.
        assertNull(a.gelMinUg)
        assertNull(a.loadVolUl)
        assertNull(a.loadedUg)
        assertTrue(plan.gels.isEmpty())
        assertTrue(a.warnings.isEmpty() && b.warnings.isEmpty(), "lysate ≥ 2 µL: no warnings")
    }

    @Test
    fun W2_lowSampleOnSharedGel() {
        val samples = listOf(
            SampleConcentration("A", 2.0, 1, source = "manual"),
            SampleConcentration("B", 3.0, 1, source = "manual"),
            SampleConcentration("C", 1.0, 1, source = "manual")
        )
        val plan = planLoading(LoadingInput(samples))
        val c = plan.row("C")
        assertNear(13.0, c.maxLoadableUg, 1e-9, "C Mmax")
        assertNear(13.0, c.lysateUl, 1e-9, "C lysate")
        assertNear(0.0, c.waterUl, 1e-9, "C water")
        assertEquals("Below target: lane holds only 13.0 µg", c.status)
        for (r in plan.rows) assertNear(13.0, r.gelMinUg, 1e-9, "${r.name} Mgel")
        assertNear(13.000, plan.row("A").loadVolUl, 0.0005, "A load volume")
        assertNear(13.000, plan.row("B").loadVolUl, 0.0005, "B load volume")
        assertNear(20.000, c.loadVolUl, 0.0005, "C load volume")
        assertEquals("C", plan.lowestSample)
        assertNear(1.0, plan.lowestConcUgPerUl, 1e-9, "lowest conc")
    }

    @Test
    fun W3_minPipetteWarning() {
        val plan = planLoading(LoadingInput(listOf(SampleConcentration("Hi", 15.0, null, source = "manual"))))
        val r = plan.row("Hi")
        assertNear(1.333, r.lysateUl, 0.0005, "lysate")
        assertEquals("OK", r.status, "the warning is an app addition, not a status")
        assertEquals(1, r.warnings.size, "one min-pipette warning, got ${r.warnings}")
        assertTrue(r.warnings[0].contains("dilut", ignoreCase = true), "suggests diluting: ${r.warnings[0]}")
    }

    @Test
    fun W3_noWarningWhenMinPipetteIsLower() {
        val plan = planLoading(
            LoadingInput(listOf(SampleConcentration("Hi", 15.0, null)), LoadingSettings(minPipetteUl = 1.0))
        )
        assertTrue(plan.row("Hi").warnings.isEmpty())
    }

    // Summary messages (spec §3.1) and Q6 number format --------------------------

    @Test
    fun message_noSamples() {
        val plan = planLoading(LoadingInput(emptyList()))
        assertEquals("No quantified samples yet – complete Setup and the Plate Map.", plan.message)
        assertNull(plan.lowestSample)
        assertNull(plan.lowestConcUgPerUl)
        assertNull(plan.proteinPerLaneUg)
        assertTrue(plan.rows.isEmpty())
    }

    @Test
    fun message_adjustOnTargetAchievable() {
        val plan = planLoading(LoadingInput(w1Samples, LoadingSettings(adjustToLowest = true)))
        assertEquals("Target of 20 µg per lane is achievable for every sample.", plan.message)
        assertNear(20.0, plan.proteinPerLaneUg, 1e-9, "protein for all")
    }

    @Test
    fun message_Q6_targetFormatIsPlainNumber() {
        // Workbook: "…"&Target_Mass&"…" (Loading!A14), Excel General format: 12.5 → "12.5".
        val off = planLoading(LoadingInput(w1Samples, LoadingSettings(targetUg = 12.5)))
        assertEquals(
            "Adjust is off: each sample is at 12.5 µg, or the most its lane holds (flagged below). The load volumes equalise each gel.",
            off.message
        )
        val on = planLoading(LoadingInput(w1Samples, LoadingSettings(targetUg = 12.5, adjustToLowest = true)))
        assertEquals("Target of 12.5 µg per lane is achievable for every sample.", on.message)
    }

    // "No concentration" ---------------------------------------------------------

    @Test
    fun noConcentration_rowHasNullsAndIsNotQuantified() {
        val samples = listOf(
            SampleConcentration("Zero", 0.0, 1),
            SampleConcentration("A", 2.0, 1),
            SampleConcentration("Neg", -1.0, 1),
            SampleConcentration("NaN", Double.NaN, 1)
        )
        val plan = planLoading(LoadingInput(samples))
        for (name in listOf("Zero", "Neg", "NaN")) {
            val r = plan.row(name)
            assertEquals("No concentration", r.status, "$name status (Loading!K17)")
            assertNull(r.volForTargetUl, "$name Vtarget")
            assertNull(r.maxLoadableUg, "$name Mmax")
            assertNull(r.usedUg, "$name Mused")
            assertNull(r.lysateUl, "$name lysate")
            assertNull(r.waterUl, "$name water")
            assertNull(r.totals, "$name totals")
            assertNull(r.gelMinUg, "$name Mgel")
            assertNull(r.loadVolUl, "$name load volume")
            assertNull(r.loadedUg, "$name loaded")
        }
        assertEquals(listOf("Zero", "A", "Neg", "NaN"), plan.rows.map { it.name }, "rows kept in input order")
        assertEquals("A", plan.lowestSample, "only quantified samples count")
        assertNear(20.0, plan.row("A").gelMinUg, 1e-9, "A alone sets gel 1's Mgel")
        assertNear(20.0, plan.row("A").loadVolUl, 1e-9, "A load volume")
    }

    @Test
    fun noConcentration_onlyUnquantifiedSamplesGivesNoSamplesMessage() {
        val plan = planLoading(LoadingInput(listOf(SampleConcentration("Zero", 0.0, null))))
        assertEquals("No quantified samples yet – complete Setup and the Plate Map.", plan.message)
        assertNull(plan.lowestSample)
        assertEquals("No concentration", plan.row("Zero").status)
    }

    // Lane maps (app addition, docs/QUESTIONS.md Q8) ---------------------------------

    @Test
    fun laneMaps_scenarioA() {
        val maps = laneMaps(planA, replicates = 5)
        assertEquals(setOf(1, 2), maps.keys)

        val gel1 = maps.getValue(1)
        assertEquals(11, gel1.size, "ladder + 2 samples × 5")
        assertEquals((1..11).toList(), gel1.map { it.number })
        assertEquals(listOf("Ladder") + List(5) { "Ctrl" } + List(5) { "OTX-1" }, gel1.map { it.sample })
        assertNull(gel1[0].loadedUg, "ladder µg")
        assertNull(gel1[0].loadVolUl, "ladder volume")
        for (lane in gel1.drop(1)) {
            assertGolden(20.0, lane.loadedUg, "gel 1 lane ${lane.number} µg")
            assertGolden(20.0, lane.loadVolUl, "gel 1 lane ${lane.number} volume")
        }

        val gel2 = maps.getValue(2)
        assertEquals(listOf("Ladder") + List(5) { "OTX-5" } + List(5) { "Dilute" }, gel2.map { it.sample })
        for (lane in gel2.subList(1, 6)) {
            assertGolden(7.317854, lane.loadedUg, "OTX-5 lane ${lane.number} µg")
            assertGolden(9.023010, lane.loadVolUl, "OTX-5 lane ${lane.number} volume")
        }
        for (lane in gel2.subList(6, 11)) {
            assertGolden(7.317854, lane.loadedUg, "Dilute lane ${lane.number} µg")
            assertGolden(20.0, lane.loadVolUl, "Dilute lane ${lane.number} volume")
        }
    }

    @Test
    fun laneMaps_noLaneLimitAndSamplesWithoutGelLeftOut() {
        val samples = List(7) { SampleConcentration("S$it", 2.0, 1) } + SampleConcentration("NoGel", 2.0, null)
        val plan = planLoading(LoadingInput(samples))
        val maps = laneMaps(plan, replicates = 5)
        assertEquals(setOf(1), maps.keys)
        assertEquals(36, maps.getValue(1).size, "ladder + 7 × 5, no per-gel lane limit")
        assertTrue(maps.getValue(1).none { it.sample == "NoGel" })
    }

    @Test
    fun laneMaps_emptyWhenNoGels() {
        assertTrue(laneMaps(planLoading(LoadingInput(w1Samples)), replicates = 5).isEmpty())
    }
}
