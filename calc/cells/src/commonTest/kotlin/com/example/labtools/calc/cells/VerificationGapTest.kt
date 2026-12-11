package com.example.labtools.calc.cells

import kotlin.test.Test
import kotlin.test.assertTrue

/** Lead-written: rules VERIFICATION.md F2 found implemented but untested (Q22). */
class VerificationGapTest {
    private val line = CellLine("HeLa", doublingTimeH = 24.0, confluentDensityPerCm2 = 1.0e5)

    @Test fun zeroCurrentCells_isAnError() {
        val errors = validatePassageBackward(PassageBackwardInput(75.0, line, 0.8, 48.0, currentCells = 0.0))
        assertTrue(errors.any { it.field == "currentCells" }, errors.toString())
    }

    @Test fun positiveCurrentCells_isValid() {
        assertTrue(validatePassageBackward(PassageBackwardInput(75.0, line, 0.8, 48.0, currentCells = 1.0e6)).isEmpty())
    }
}
