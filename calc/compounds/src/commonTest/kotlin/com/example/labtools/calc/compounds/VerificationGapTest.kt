package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import kotlin.test.Test
import kotlin.test.assertTrue

/** Lead-written: rules VERIFICATION.md F2 found implemented but untested (Q21). */
class VerificationGapTest {
    @Test fun c2AboveC1_isAnError() {
        val errors = validateC1V1(C1V1Input(c1 = Conc(1.0, ConcUnit.MM), c2 = Conc(2.0, ConcUnit.MM), v2Ul = 1000.0))
        assertTrue(errors.any { it.field == "c2" }, errors.toString())
    }

    @Test fun c2AboveC1_acrossUnits_isAnError() {
        val errors = validateC1V1(C1V1Input(c1 = Conc(1.0, ConcUnit.MM), c2 = Conc(2000.0, ConcUnit.UM), v2Ul = 1000.0))
        assertTrue(errors.any { it.field == "c2" }, errors.toString())
    }
}
