package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Module spec §2.4, rows D1–D5. Tolerances are half a unit of the last digit
 * the spec shows (e.g. "510.5 µL" → ±0.05 µL).
 */
class CompoundsAcceptanceTest {

    // D1: MW 450.5, 2.3 mg, purity 100 %, target 10 mM → V = 510.5 µL
    @Test
    fun D1_stockVolumeFromMass() {
        val r = planStock(StockInput(mwGPerMol = 450.5, purity = 1.0, massMg = 2.3, concMm = 10.0))
        assertNear(510.5, r.volumeMl * 1000.0, 0.05, "V (µL)")
    }

    // D2: MW 1000, 50 mM, 2 mL → mass = 100.0 mg
    @Test
    fun D2_stockMassFromConcAndVolume() {
        val r = planStock(StockInput(mwGPerMol = 1000.0, concMm = 50.0, volumeMl = 2.0))
        assertNear(100.0, r.massMg, 0.05, "mass (mg)")
    }

    // D3: 10 mM → 10 µM, V2 10 mL → V1 = 10.0 µL + 9.990 mL; vehicle 0.1 %
    @Test
    fun D3_c1v1MillimolarToMicromolar() {
        val r = planC1V1(
            C1V1Input(
                c1 = Conc(10.0, ConcUnit.MM),
                c2 = Conc(10.0, ConcUnit.UM),
                v2Ul = 10_000.0
            )
        )
        assertNear(10.0, r.v1Ul, 0.05, "V1 (µL)")
        assertNear(9.990, r.diluentUl / 1000.0, 0.0005, "diluent (mL)")
        assertNull(r.intermediate, "no intermediate: V1 ≥ min pipette")
        // 0.1 % → fraction 0.001, ±0.05 % → ±0.0005
        assertNear(0.001, r.vehicleFraction, 0.0005, "vehicle fraction")
    }

    // D4: 10 mM → 1 µM, V2 10 mL, minPipette 2 µL. V1 = 1 µL → F = 10:
    // 10 µL stock + 90 µL diluent (1 mM), then 10 µL intermediate + 9.990 mL.
    // Final DMSO 0.10 % (intermediate in DMSO) or 0.01 % (in medium).
    private fun d4(diluent: IntermediateDiluent): C1V1Result {
        val r = planC1V1(
            C1V1Input(
                c1 = Conc(10.0, ConcUnit.MM),
                c2 = Conc(1.0, ConcUnit.UM),
                v2Ul = 10_000.0,
                minPipetteUl = 2.0,
                intermediateDiluent = diluent
            )
        )
        assertNear(1.0, r.v1Ul, 0.5, "V1 (µL)")
        val i = assertNotNull(r.intermediate, "intermediate expected: V1 < min pipette")
        assertEquals(10, i.factor, "F")
        assertNear(10.0, i.stockUl, 0.5, "intermediate stock (µL)")
        assertNear(90.0, i.diluentUl, 0.5, "intermediate diluent (µL)")
        assertNear(10.0, i.transferUl, 0.5, "intermediate transfer (µL)")
        val ic = assertNotNull(r.intermediateConc, "intermediate concentration")
        assertEquals(ConcUnit.MM, ic.unit, "intermediate conc is in C1's unit")
        assertNear(1.0, ic.value, 0.5, "intermediate conc (mM)")
        assertNear(10.0, r.finalTransferUl, 0.5, "final transfer (µL)")
        assertNear(9.990, r.finalDiluentUl / 1000.0, 0.0005, "final diluent (mL)")
        return r
    }

    @Test
    fun D4_intermediateInSolvent() {
        val r = d4(IntermediateDiluent.SOLVENT)
        // 0.10 % → 0.0010, ±0.005 % → ±0.00005
        assertNear(0.001, r.vehicleFraction, 0.00005, "vehicle fraction (SOLVENT)")
    }

    @Test
    fun D4_intermediateInAqueous() {
        val r = d4(IntermediateDiluent.AQUEOUS)
        // 0.01 % → 0.0001, ±0.005 % → ±0.00005
        assertNear(0.0001, r.vehicleFraction, 0.00005, "vehicle fraction (AQUEOUS)")
    }

    // D5: 10 mM, MW 450.5 → 4.505 mg/mL
    @Test
    fun D5_mgPerMlConversion() {
        val r = planStock(StockInput(mwGPerMol = 450.5, concMm = 10.0, volumeMl = 1.0))
        assertNear(4.505, r.mgPerMl, 0.0005, "mg/mL")
    }
}
