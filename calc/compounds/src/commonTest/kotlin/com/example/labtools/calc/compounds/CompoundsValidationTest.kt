package com.example.labtools.calc.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * validateStock / validateC1V1: each error names the input property exactly
 * as written in the data class; planX throws IllegalArgumentException.
 */
class CompoundsValidationTest {

    // ----------------------------------------------------------------------
    // Stock maker
    // ----------------------------------------------------------------------

    private val validStock = StockInput(mwGPerMol = 500.0, purity = 0.98, massMg = 10.0, concMm = 10.0)
    private val stockUnknowns = setOf("massMg", "volumeMl", "concMm")

    private fun stockError(input: StockInput, field: String) {
        assertErrorOn(validateStock(input), field)
        assertFailsWith<IllegalArgumentException> { planStock(input) }
    }

    @Test
    fun stock_validInput_noErrors() {
        assertTrue(validateStock(validStock).isEmpty())
        assertTrue(validateStock(validStock.copy(purity = 1.0)).isEmpty(), "purity 1.0 is allowed")
    }

    @Test
    fun stock_noUnknown_isError() {
        // QUESTIONS.md Q14: which field is named is not specified; any of the three is accepted.
        val input = validStock.copy(volumeMl = 1.96)
        assertErrorOnOneOf(validateStock(input), stockUnknowns)
        assertFailsWith<IllegalArgumentException> { planStock(input) }
    }

    @Test
    fun stock_twoUnknowns_isError() {
        val input = StockInput(mwGPerMol = 500.0, massMg = 10.0)
        assertErrorOnOneOf(validateStock(input), stockUnknowns)
        assertFailsWith<IllegalArgumentException> { planStock(input) }
    }

    @Test
    fun stock_nonPositiveMw_isError() {
        stockError(validStock.copy(mwGPerMol = 0.0), "mwGPerMol")
        stockError(validStock.copy(mwGPerMol = -450.5), "mwGPerMol")
    }

    @Test
    fun stock_nonPositiveMass_isError() {
        stockError(validStock.copy(massMg = 0.0), "massMg")
        stockError(validStock.copy(massMg = -1.0), "massMg")
    }

    @Test
    fun stock_nonPositiveVolume_isError() {
        val base = StockInput(mwGPerMol = 500.0, volumeMl = 1.0, concMm = 10.0)
        stockError(base.copy(volumeMl = 0.0), "volumeMl")
        stockError(base.copy(volumeMl = -1.0), "volumeMl")
    }

    @Test
    fun stock_nonPositiveConc_isError() {
        stockError(validStock.copy(concMm = 0.0), "concMm")
        stockError(validStock.copy(concMm = -10.0), "concMm")
    }

    @Test
    fun stock_nonPositiveAliquotVolume_isError() {
        stockError(validStock.copy(aliquotVolUl = 0.0), "aliquotVolUl")
        stockError(validStock.copy(aliquotVolUl = -20.0), "aliquotVolUl")
    }

    @Test
    fun stock_purityOutsideZeroToOne_isError() {
        stockError(validStock.copy(purity = 0.0), "purity")
        stockError(validStock.copy(purity = -0.5), "purity")
        stockError(validStock.copy(purity = 1.01), "purity")
        stockError(validStock.copy(purity = 98.0), "purity")
    }

    // ----------------------------------------------------------------------
    // C1V1
    // ----------------------------------------------------------------------

    private val validC1V1 = C1V1Input(
        c1 = Conc(10.0, ConcUnit.MM),
        c2 = Conc(10.0, ConcUnit.UM),
        v2Ul = 10_000.0
    )
    private val c1v1Unknowns = setOf("c1", "v1Ul", "c2", "v2Ul")

    private fun c1v1Error(input: C1V1Input, field: String) {
        assertErrorOn(validateC1V1(input), field)
        assertFailsWith<IllegalArgumentException> { planC1V1(input) }
    }

    @Test
    fun c1v1_validInput_noErrors() {
        assertTrue(validateC1V1(validC1V1).isEmpty())
    }

    @Test
    fun c1v1_noUnknown_isError() {
        val input = validC1V1.copy(v1Ul = 10.0)
        assertErrorOnOneOf(validateC1V1(input), c1v1Unknowns)
        assertFailsWith<IllegalArgumentException> { planC1V1(input) }
    }

    @Test
    fun c1v1_twoUnknowns_isError() {
        val input = C1V1Input(c1 = Conc(10.0, ConcUnit.MM), v2Ul = 10_000.0)
        assertErrorOnOneOf(validateC1V1(input), c1v1Unknowns)
        assertFailsWith<IllegalArgumentException> { planC1V1(input) }
    }

    @Test
    fun c1v1_nonPositiveC1_isError() {
        c1v1Error(validC1V1.copy(c1 = Conc(0.0, ConcUnit.MM)), "c1")
        c1v1Error(validC1V1.copy(c1 = Conc(-10.0, ConcUnit.MM)), "c1")
    }

    @Test
    fun c1v1_nonPositiveV1_isError() {
        val base = C1V1Input(c1 = Conc(10.0, ConcUnit.MM), v1Ul = 10.0, c2 = Conc(10.0, ConcUnit.UM))
        c1v1Error(base.copy(v1Ul = 0.0), "v1Ul")
        c1v1Error(base.copy(v1Ul = -10.0), "v1Ul")
    }

    @Test
    fun c1v1_nonPositiveC2_isError() {
        c1v1Error(validC1V1.copy(c2 = Conc(0.0, ConcUnit.UM)), "c2")
        c1v1Error(validC1V1.copy(c2 = Conc(-10.0, ConcUnit.UM)), "c2")
    }

    @Test
    fun c1v1_nonPositiveV2_isError() {
        c1v1Error(validC1V1.copy(v2Ul = 0.0), "v2Ul")
        c1v1Error(validC1V1.copy(v2Ul = -10_000.0), "v2Ul")
    }

    @Test
    fun c1v1_molarToMassWithoutMw_isError() {
        val input = validC1V1.copy(c2 = Conc(4.505, ConcUnit.UG_PER_ML), mwGPerMol = null)
        c1v1Error(input, "mwGPerMol")
    }

    @Test
    fun c1v1_molarToMassWithNonPositiveMw_isError() {
        val input = validC1V1.copy(c2 = Conc(4.505, ConcUnit.UG_PER_ML))
        c1v1Error(input.copy(mwGPerMol = 0.0), "mwGPerMol")
        c1v1Error(input.copy(mwGPerMol = -450.5), "mwGPerMol")
    }

    @Test
    fun c1v1_massToMolarWithoutMw_isError() {
        // mg/mL stock to a µM working concentration (solving V2), no MW
        val input = C1V1Input(
            c1 = Conc(1.0, ConcUnit.MG_PER_ML),
            v1Ul = 10.0,
            c2 = Conc(10.0, ConcUnit.UM),
            mwGPerMol = null
        )
        c1v1Error(input, "mwGPerMol")
    }
}
