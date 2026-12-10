package com.example.labtools.calc.compounds

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Module spec §2.1 and the stock half of §2.3. */
class StockMakerTest {

    @Test
    fun solvesVolume_withPurityBelowOne() {
        // effective mass 10 × 0.98 = 9.8 mg; V = 9.8 / (500 × 10) × 1000 = 1.96 mL
        val r = planStock(StockInput(mwGPerMol = 500.0, purity = 0.98, massMg = 10.0, concMm = 10.0))
        assertClose(1.96, r.volumeMl, "volumeMl")
        assertClose(10.0, r.massMg, "massMg echoes input")
        assertClose(10.0, r.concMm, "concMm echoes input")
        assertClose(5.0, r.mgPerMl, "mgPerMl = 10 × 500 / 1000")
    }

    @Test
    fun solvesMass_withPurityBelowOne() {
        // mass = 10 × 2 × 500 / 1000 / 0.8 = 12.5 mg
        val r = planStock(StockInput(mwGPerMol = 500.0, purity = 0.8, volumeMl = 2.0, concMm = 10.0))
        assertClose(12.5, r.massMg, "massMg")
        assertClose(2.0, r.volumeMl, "volumeMl echoes input")
        assertClose(10.0, r.concMm, "concMm echoes input")
        assertClose(5.0, r.mgPerMl, "mgPerMl")
    }

    @Test
    fun solvesConcentration_withPurityBelowOne() {
        // effective mass 5 × 0.9 = 4.5 mg; C = 4.5 / (400 × 1.125) × 1000 = 10 mM
        val r = planStock(StockInput(mwGPerMol = 400.0, purity = 0.9, massMg = 5.0, volumeMl = 1.125))
        assertClose(10.0, r.concMm, "concMm")
        assertClose(5.0, r.massMg, "massMg echoes input")
        assertClose(1.125, r.volumeMl, "volumeMl echoes input")
        assertClose(4.0, r.mgPerMl, "mgPerMl = 10 × 400 / 1000")
    }

    @Test
    fun mgPerMl_isConcTimesMwOver1000() {
        val r = planStock(StockInput(mwGPerMol = 321.4, massMg = 3.214, concMm = 20.0))
        assertClose(20.0 * 321.4 / 1000.0, r.mgPerMl, "mgPerMl")
    }

    @Test
    fun nAliquots_isFloorOfVolumeOverAliquotSize() {
        // D1 stock: 510.54 µL / 50 µL → 10 aliquots
        val r = planStock(
            StockInput(mwGPerMol = 450.5, massMg = 2.3, concMm = 10.0, aliquotVolUl = 50.0)
        )
        assertEquals(10, r.nAliquots)
    }

    @Test
    fun nAliquots_usesSafeFloorGuard() {
        // 0.29 mL = 290 µL, / 10 µL = 29 exactly; 0.29 / (10 / 1000) is
        // 28.999999999999996 in binary, so a plain floor would give 28.
        val r = planStock(
            StockInput(mwGPerMol = 500.0, volumeMl = 0.29, concMm = 10.0, aliquotVolUl = 10.0)
        )
        assertEquals(29, r.nAliquots)
    }

    @Test
    fun nAliquots_isNullWithoutAliquotSize() {
        val r = planStock(StockInput(mwGPerMol = 500.0, volumeMl = 1.0, concMm = 10.0))
        assertNull(r.nAliquots)
    }

    @Test
    fun maxSolubility_warnsWhenConcExceedsIt() {
        val r = planStock(
            StockInput(mwGPerMol = 500.0, volumeMl = 1.0, concMm = 50.0, maxSolubilityMm = 20.0)
        )
        assertHasWarning(r.warnings, "50 mM stock, solubility 20 mM")
    }

    @Test
    fun maxSolubility_warnsWhenSolvedConcExceedsIt() {
        // C = 10 / (500 × 0.5) × 1000 = 40 mM > 20 mM
        val r = planStock(
            StockInput(mwGPerMol = 500.0, massMg = 10.0, volumeMl = 0.5, maxSolubilityMm = 20.0)
        )
        assertHasWarning(r.warnings, "solved 40 mM stock, solubility 20 mM")
    }

    @Test
    fun maxSolubility_noWarningWhenBelow() {
        val r = planStock(
            StockInput(mwGPerMol = 500.0, volumeMl = 1.0, concMm = 10.0, maxSolubilityMm = 20.0)
        )
        assertNoWarnings(r.warnings, "10 mM stock, solubility 20 mM")
    }

    @Test
    fun maxSolubility_notCheckedWhenNull() {
        val r = planStock(StockInput(mwGPerMol = 500.0, volumeMl = 1.0, concMm = 500.0))
        assertNoWarnings(r.warnings, "no solubility given")
    }
}
