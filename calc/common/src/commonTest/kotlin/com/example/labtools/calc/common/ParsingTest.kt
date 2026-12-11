package com.example.labtools.calc.common

import kotlin.test.Test
import kotlin.test.assertNull

/** parseDecimal / parseSci KDoc (spec §0.2 SciNumberField). */
class ParsingTest {

    // ---- parseDecimal ----

    @Test
    fun parseDecimal_plainNumbers() {
        assertClose(1.5, parseDecimal("1.5"))
        assertClose(42.0, parseDecimal("42"))
        assertClose(-3.25, parseDecimal("-3.25"))
        assertClose(0.0, parseDecimal("0"))
    }

    @Test
    fun parseDecimal_commaDecimalSeparator() {
        assertClose(1.5, parseDecimal("1,5"))
        assertClose(-3.5, parseDecimal("-3,5"))
        assertClose(0.25, parseDecimal("0,25"))
    }

    @Test
    fun parseDecimal_trimsWhitespace() {
        assertClose(2.5, parseDecimal("  2.5  "))
        assertClose(2.5, parseDecimal("\t2,5\n"))
    }

    @Test
    fun parseDecimal_exponents() {
        assertClose(1e-3, parseDecimal("1e-3"))
        assertClose(2.5e6, parseDecimal("2.5e6"))
    }

    @Test
    fun parseDecimal_blank_returnsNull() {
        assertNull(parseDecimal(""))
        assertNull(parseDecimal("   "))
    }

    @Test
    fun parseDecimal_garbage_returnsNull() {
        assertNull(parseDecimal("abc"))
        assertNull(parseDecimal("12abc"))
        assertNull(parseDecimal("1.2.3"))
        assertNull(parseDecimal("-"))
        assertNull(parseDecimal("."))
        assertNull(parseDecimal("e5"))
    }

    @Test
    fun parseDecimal_nanAndInfinity_returnNull() {
        assertNull(parseDecimal("NaN"))
        assertNull(parseDecimal("Infinity"))
        assertNull(parseDecimal("-Infinity"))
    }

    @Test
    fun parseDecimal_overflowToInfinity_returnsNull() {
        assertNull(parseDecimal("1e400"))
    }

    // ---- parseSci: mantissa × 10^exponent ----

    @Test
    fun parseSci_basic() {
        assertClose(50_000.0, parseSci("5", "4"))
        assertClose(1.061e6, parseSci("1.061", "6"))
        assertClose(2.5e-3, parseSci("2.5", "-3"))
    }

    @Test
    fun parseSci_commaInMantissa() {
        // Lead brief: comma decimals apply to parseSci as well as parseDecimal.
        assertClose(1.5e6, parseSci("1,5", "6"))
    }

    @Test
    fun parseSci_blankExponentMeansZero() {
        assertClose(2.5, parseSci("2.5", ""))
        assertClose(2.5, parseSci("2.5", "   "))
    }

    @Test
    fun parseSci_trimsWhitespace() {
        assertClose(3e5, parseSci(" 3 ", " 5 "))
    }

    @Test
    fun parseSci_blankMantissa_returnsNull() {
        assertNull(parseSci("", "4"))
        assertNull(parseSci("  ", "4"))
    }

    @Test
    fun parseSci_garbage_returnsNull() {
        assertNull(parseSci("abc", "4"))
        assertNull(parseSci("5", "x"))
        assertNull(parseSci("5", "4x"))
    }

    @Test
    fun parseSci_nanOrInfiniteMantissa_returnsNull() {
        assertNull(parseSci("NaN", "2"))
        assertNull(parseSci("Infinity", "0"))
    }

    @Test
    fun parseSci_exponentLimitInclusive30() {
        assertClose(5e30, parseSci("5", "30"))
        assertClose(5e-30, parseSci("5", "-30"))
    }

    @Test
    fun parseSci_exponentOutsidePlusMinus30_returnsNull() {
        assertNull(parseSci("5", "31"))
        assertNull(parseSci("5", "-31"))
        assertNull(parseSci("1", "400"))
    }

    @Test
    fun parseSci_nonFiniteResult_returnsNull() {
        // mantissa finite, exponent within ±30, but the product overflows.
        assertNull(parseSci("1e300", "30"))
    }
}
