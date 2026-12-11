package com.example.labtools.calc.western

import kotlin.test.Test
import kotlin.test.assertTrue

/** Lead-written: rules VERIFICATION.md F2 found implemented but untested (Q19). */
class VerificationGapTest {
    @Test fun ratioBelowOne_isAnError() {
        val errors = validateAntibody(AntibodyInput(AntibodyMode.Ratio(0.5), volPerMembraneMl = 10.0))
        assertTrue(errors.any { it.field == "n" }, errors.toString())
    }

    @Test fun ratioOfOne_isValid() {
        assertTrue(validateAntibody(AntibodyInput(AntibodyMode.Ratio(1.0), volPerMembraneMl = 10.0)).isEmpty())
    }

    @Test fun targetAboveStock_isAnError() {
        // 1 mg/mL stock = 1000 µg/mL; asking for 1500 µg/mL is impossible.
        val errors = validateAntibody(AntibodyInput(AntibodyMode.Concentration(stockMgPerMl = 1.0, targetUgPerMl = 1500.0), volPerMembraneMl = 10.0))
        assertTrue(errors.any { it.field == "targetUgPerMl" }, errors.toString())
    }
}
