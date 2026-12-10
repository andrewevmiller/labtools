package com.example.labtools.calc.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** suggestIntermediate (spec §0.4, QUESTIONS Q1/Q2) and Defaults (spec §0.3). */
class IntermediateAndDefaultsTest {

    private fun assertIntermediate(
        expectedF: Int, stock: Double, diluent: Double, transfer: Double, actual: Intermediate?
    ) {
        assertNotNull(actual)
        assertEquals(expectedF, actual.factor, "factor")
        assertClose(stock, actual.stockUl, 1e-9, "stockUl")
        assertClose(diluent, actual.diluentUl, 1e-9, "diluentUl")
        assertClose(transfer, actual.transferUl, 1e-9, "transferUl")
    }

    // ---- spec §0.4 rule 1: v1 ≥ minPipette → null ----

    @Test
    fun spec04_v1AboveMin_returnsNull() = assertNull(suggestIntermediate(5.0, 2.0))

    @Test
    fun spec04_v1EqualsMin_returnsNull() = assertNull(suggestIntermediate(2.0, 2.0))

    // ---- spec acceptance rows ----

    @Test
    fun D4_c1v1_1uL_min2_F10() {
        // Spec §2.4 D4: V1 = 1 µL → F = 10: 10 µL stock + 90 µL diluent, then 10 µL intermediate.
        val r = suggestIntermediate(1.0, 2.0)
        assertIntermediate(10, 10.0, 90.0, 10.0, r)
        assertClose(100.0, r!!.madeUl, 1e-9, "madeUl")
    }

    @Test
    fun W6_antibody_1uL_min2_F10() {
        // Spec §3.5 W6: 1.0 µL → 1:10 pre-dilution (10 µL Ab + 90 µL diluent), then 10 µL of it.
        assertIntermediate(10, 10.0, 90.0, 10.0, suggestIntermediate(1.0, 2.0, 10.0))
    }

    // ---- spec §0.4 rule 2: smallest F in {10, 100, 1000} with v1 × F ≥ min ----

    @Test
    fun spec04_F10_atExactBoundary() {
        // 0.25 × 10 = 2.5 exactly = min → F = 10 (≥ is inclusive).
        assertIntermediate(10, 10.0, 90.0, 2.5, suggestIntermediate(0.25, 2.5))
    }

    @Test
    fun spec04_F100() {
        // 0.05 × 10 = 0.5 < 2; 0.05 × 100 = 5 ≥ 2
        assertIntermediate(100, 10.0, 990.0, 5.0, suggestIntermediate(0.05, 2.0))
    }

    @Test
    fun spec04_F100_atExactBoundary() {
        // 0.03125 × 100 = 3.125 exactly = min → F = 100.
        assertIntermediate(100, 10.0, 990.0, 3.125, suggestIntermediate(0.03125, 3.125))
    }

    @Test
    fun spec04_F1000() {
        // 0.005 × 100 = 0.5 < 2; 0.005 × 1000 = 5 ≥ 2
        assertIntermediate(1000, 10.0, 9990.0, 5.0, suggestIntermediate(0.005, 2.0))
    }

    @Test
    fun Q1_evenF1000NotEnough_defaultsTo1000() {
        // docs/QUESTIONS.md Q1: 0.001 × 1000 = 1 < 2 → F = 1000 anyway; transfer stays below min.
        assertIntermediate(1000, 10.0, 9990.0, 1.0, suggestIntermediate(0.001, 2.0))
    }

    // ---- spec §0.4 rule 3: stock = intermediateStockUl, diluent = stock × (F − 1), transfer = v1 × F ----

    @Test
    fun spec04_customIntermediateStockUl() {
        assertIntermediate(10, 20.0, 180.0, 10.0, suggestIntermediate(1.0, 2.0, 20.0))
    }

    @Test
    fun spec04_madeEqualsStockPlusDiluent() {
        val r = suggestIntermediate(0.05, 2.0)
        assertNotNull(r)
        assertClose(1000.0, r.madeUl, 1e-9, "madeUl")
    }

    // ---- spec §0.4 rule 4 / QUESTIONS Q2: scale up when made < 1.2 × transfer ----

    @Test
    fun Q2_scaleUp_smallIntermediateStock() {
        // v1 1, min 2 → F 10, transfer 10. Stock 1 → made 10 < 12 → stock 1.2, diluent 10.8, made 12.
        val r = suggestIntermediate(1.0, 2.0, 1.0)
        assertIntermediate(10, 1.2, 10.8, 10.0, r)
        assertClose(12.0, r!!.madeUl, 1e-9, "madeUl = 1.2 × transfer")
    }

    @Test
    fun Q2_scaleUp_defaultStock_largeV1() {
        // v1 9, min 10 → F 10, transfer 90. Default stock 10 → made 100 < 108 → stock 10.8, diluent 97.2.
        val r = suggestIntermediate(9.0, 10.0)
        assertIntermediate(10, 10.8, 97.2, 90.0, r)
        assertClose(108.0, r!!.madeUl, 1e-9, "madeUl = 1.2 × transfer")
    }

    @Test
    fun Q2_scaleUp_atF100() {
        // v1 0.05, min 2 → F 100, transfer 5. Stock 0.05 → made 5 < 6 → stock 0.06, diluent 5.94.
        assertIntermediate(100, 0.06, 5.94, 5.0, suggestIntermediate(0.05, 2.0, 0.05))
    }

    @Test
    fun Q2_noScaleUp_whenMadeIsEnough() {
        // D4: made 100 ≥ 1.2 × 10 = 12 → stock stays 10.
        assertIntermediate(10, 10.0, 90.0, 10.0, suggestIntermediate(1.0, 2.0))
    }

    // ---- Defaults (spec §0.3) ----

    @Test
    fun spec03_defaults() {
        assertEquals(2.0, Defaults.MIN_PIPETTE_UL, "Min pipetting volume 2 µL")
        assertEquals(0.1, Defaults.DISPLAY_PRECISION_UL, "Display precision 0.1 µL")
        assertEquals(0.10, Defaults.OVERAGE, "Default overage 10 %")
        assertEquals(0.001, Defaults.MAX_VEHICLE, "Default max vehicle 0.1 %")
        assertEquals(0.15, Defaults.SPIN_LOSS, "Default spin-down loss 15 %")
    }
}
