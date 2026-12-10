package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Module spec §2.2 and §2.3 (vehicle and solubility checks). */
class C1V1Test {

    private val tenMm = Conc(10.0, ConcUnit.MM)
    private val fiftyUm = Conc(50.0, ConcUnit.UM)

    // --- Solving each unknown (mM stock → µM working, mixed units) ----------

    @Test
    fun solvesV1_mMStockToMicromolar() {
        // V1 = 50 µM × 1000 µL / 10 000 µM = 5 µL
        val r = planC1V1(C1V1Input(c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0))
        assertClose(5.0, r.v1Ul, "v1Ul")
        assertConc(10.0, ConcUnit.MM, r.c1, "c1 keeps its unit")
        assertConc(50.0, ConcUnit.UM, r.c2, "c2 keeps its unit")
        assertClose(1000.0, r.v2Ul, "v2Ul")
    }

    @Test
    fun solvesC1_inC2Unit() {
        // C1 = 50 µM × 1000 / 5 = 10 000 µM, expressed in C2's unit (µM)
        val r = planC1V1(C1V1Input(v1Ul = 5.0, c2 = fiftyUm, v2Ul = 1000.0))
        assertConc(10_000.0, ConcUnit.UM, r.c1, "solved c1")
    }

    @Test
    fun solvesC2_inC1Unit() {
        // C2 = 10 mM × 5 / 1000 = 0.05 mM, expressed in C1's unit (mM)
        val r = planC1V1(C1V1Input(c1 = tenMm, v1Ul = 5.0, v2Ul = 1000.0))
        assertConc(0.05, ConcUnit.MM, r.c2, "solved c2")
    }

    @Test
    fun solvesV2() {
        // V2 = 10 000 µM × 5 µL / 50 µM = 1000 µL
        val r = planC1V1(C1V1Input(c1 = tenMm, v1Ul = 5.0, c2 = fiftyUm))
        assertClose(1000.0, r.v2Ul, "v2Ul")
        assertClose(995.0, r.diluentUl, "diluentUl")
    }

    @Test
    fun massUnits_mgPerMlToUgPerMl_needNoMw() {
        // 1 mg/mL → 10 µg/mL in 1000 µL: V1 = 10 µL
        val input = C1V1Input(
            c1 = Conc(1.0, ConcUnit.MG_PER_ML),
            c2 = Conc(10.0, ConcUnit.UG_PER_ML),
            v2Ul = 1000.0
        )
        assertTrue(validateC1V1(input).isEmpty(), "same kind: no MW needed")
        val r = planC1V1(input)
        assertClose(10.0, r.v1Ul, "v1Ul")
        assertClose(990.0, r.diluentUl, "diluentUl")
    }

    @Test
    fun molarToMass_usesMw_solveV1() {
        // 10 mM × 450.5 g/mol = 4.505 mg/mL; 45.05 µg/mL is 1:100 → V1 = 10 µL
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm,
                c2 = Conc(45.05, ConcUnit.UG_PER_ML),
                v2Ul = 1000.0,
                mwGPerMol = 450.5
            )
        )
        assertClose(10.0, r.v1Ul, "v1Ul")
    }

    @Test
    fun molarToMass_usesMw_solveC2InC1Unit() {
        // 10 mM × 10 / 1000 = 0.1 mM (C1's unit), even though nothing else is mass
        val r = planC1V1(
            C1V1Input(c1 = tenMm, v1Ul = 10.0, v2Ul = 1000.0, mwGPerMol = 450.5)
        )
        assertConc(0.1, ConcUnit.MM, r.c2, "solved c2")
    }

    @Test
    fun massToMolar_usesMw_solveC1InC2Unit() {
        // C2 = 45.05 µg/mL, V1 10, V2 1000 → C1 = 4505 µg/mL (C2's unit)
        val r = planC1V1(
            C1V1Input(
                v1Ul = 10.0,
                c2 = Conc(45.05, ConcUnit.UG_PER_ML),
                v2Ul = 1000.0,
                mwGPerMol = 450.5
            )
        )
        assertConc(4505.0, ConcUnit.UG_PER_ML, r.c1, "solved c1")
    }

    // --- Diluent and vehicle fraction --------------------------------------

    @Test
    fun diluentIsV2MinusV1() {
        val r = planC1V1(C1V1Input(c1 = tenMm, c2 = Conc(20.0, ConcUnit.UM), v2Ul = 2500.0))
        assertClose(5.0, r.v1Ul, "v1Ul")
        assertClose(2495.0, r.diluentUl, "diluentUl = V2 − V1")
        assertNull(r.intermediate)
        assertClose(5.0, r.finalTransferUl, "finalTransferUl = V1 without intermediate")
        assertClose(2495.0, r.finalDiluentUl, "finalDiluentUl = V2 − V1 without intermediate")
    }

    @Test
    fun vehicleFraction_vehicleStock_isV1OverV2() {
        val r = planC1V1(C1V1Input(c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0, stockInVehicle = true))
        assertClose(0.005, r.vehicleFraction, "vehicleFraction = 5 / 1000")
    }

    @Test
    fun vehicleFraction_aqueousStock_isZero() {
        val r = planC1V1(C1V1Input(c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0, stockInVehicle = false))
        assertClose(0.0, r.vehicleFraction, "aqueous stock carries no vehicle")
    }

    @Test
    fun vehicleFraction_aqueousStockWithIntermediate_isZero() {
        // D4 setup (intermediate needed) with an aqueous stock
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm,
                c2 = Conc(1.0, ConcUnit.UM),
                v2Ul = 10_000.0,
                stockInVehicle = false,
                intermediateDiluent = IntermediateDiluent.SOLVENT
            )
        )
        assertNotNull(r.intermediate)
        assertClose(0.0, r.vehicleFraction, "aqueous stock carries no vehicle")
    }

    // --- Warnings (§2.3) ---------------------------------------------------

    @Test
    fun vehicleAboveMax_warns() {
        // 5 µL DMSO stock in 1000 µL → 0.5 % > 0.1 %
        val r = planC1V1(C1V1Input(c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0, maxVehicle = 0.001))
        assertHasWarning(r.warnings, "vehicle 0.5 % > max 0.1 %")
    }

    @Test
    fun vehicleBelowMax_noWarning() {
        // 5 µL DMSO stock in 10 000 µL → 0.05 % < 0.1 %
        val r = planC1V1(
            C1V1Input(c1 = tenMm, c2 = Conc(5.0, ConcUnit.UM), v2Ul = 10_000.0, maxVehicle = 0.001)
        )
        assertNoWarnings(r.warnings, "vehicle 0.05 % ≤ max 0.1 %")
    }

    @Test
    fun aqueousStock_noVehicleWarning() {
        val r = planC1V1(
            C1V1Input(c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0, maxVehicle = 0.001, stockInVehicle = false)
        )
        assertNoWarnings(r.warnings, "aqueous stock, vehicle 0")
    }

    @Test
    fun c2AboveMaxAqueous_warnsMayPrecipitate() {
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0,
                stockInVehicle = false,
                maxAqueousConc = Conc(10.0, ConcUnit.UM)
            )
        )
        assertHasWarning(r.warnings, "50 µM > max aqueous 10 µM")
    }

    @Test
    fun c2AboveMaxAqueous_differentUnitSameKind_warns() {
        // 50 µM > 0.01 mM (= 10 µM)
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0,
                stockInVehicle = false,
                maxAqueousConc = Conc(0.01, ConcUnit.MM)
            )
        )
        assertHasWarning(r.warnings, "50 µM > max aqueous 0.01 mM")
    }

    @Test
    fun c2AboveMaxAqueous_differentKindWithMw_warns() {
        // 50 µM × 500 g/mol = 25 µg/mL > 10 µg/mL
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0,
                mwGPerMol = 500.0,
                stockInVehicle = false,
                maxAqueousConc = Conc(10.0, ConcUnit.UG_PER_ML)
            )
        )
        assertHasWarning(r.warnings, "25 µg/mL > max aqueous 10 µg/mL")
    }

    @Test
    fun c2BelowMaxAqueous_noWarning() {
        val r = planC1V1(
            C1V1Input(
                c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0,
                stockInVehicle = false,
                maxAqueousConc = Conc(100.0, ConcUnit.UM)
            )
        )
        assertNoWarnings(r.warnings, "50 µM < max aqueous 100 µM")
    }

    /** docs/QUESTIONS.md Q12: different kinds and no MW → skip the check, no warning, no error. */
    @Test
    fun Q12_maxAqueousDifferentKindWithoutMw_noWarning() {
        val input = C1V1Input(
            c1 = tenMm, c2 = fiftyUm, v2Ul = 1000.0,
            mwGPerMol = null,
            stockInVehicle = false,
            // 1 µg/mL would be exceeded by 50 µM for any MW above 0.02 g/mol
            maxAqueousConc = Conc(1.0, ConcUnit.UG_PER_ML)
        )
        assertTrue(validateC1V1(input).isEmpty(), "Q12 is not a validation error")
        val r = planC1V1(input)
        assertNoWarnings(r.warnings, "Q12: check skipped")
    }
}
