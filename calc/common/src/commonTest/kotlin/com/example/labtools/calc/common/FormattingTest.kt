package com.example.labtools.calc.common

import kotlin.test.Test
import kotlin.test.assertEquals

/** safeFloor, fixed, formatDecimals, plainNumber, formatSci, formatPercent (Common.kt KDoc). */
class FormattingTest {

    // ---- safeFloor: floor with a 1e-9 guard (CLAUDE.md: every "how many fit" count) ----

    @Test
    fun safeFloor_kdocExample_binaryErrorCountsUp() = assertEquals(24, safeFloor(23.999999999999996))

    @Test
    fun safeFloor_pointThreeOverPointOne_is3() {
        // 0.3 / 0.1 = 2.9999999999999996 in binary; plain floor would give 2.
        assertEquals(3, safeFloor(0.3 / 0.1))
    }

    @Test
    fun safeFloor_withinGuard_countsUp() = assertEquals(3, safeFloor(2.9999999995))

    @Test
    fun safeFloor_clearlyBelow_floorsDown() {
        assertEquals(2, safeFloor(2.99999999))
        assertEquals(2, safeFloor(2.9999))
        assertEquals(2, safeFloor(2.5))
    }

    @Test
    fun safeFloor_wholeAndJustAbove() {
        assertEquals(5, safeFloor(5.0))
        assertEquals(1, safeFloor(1.0000000001))
        assertEquals(0, safeFloor(0.0))
        assertEquals(0, safeFloor(0.999))
    }

    // ---- fixed: halves away from zero (Excel ROUND), never "-0" ----

    @Test
    fun fixed_kdocExample_2_0785() = assertEquals("2.079", fixed(2.0785, 3))

    @Test
    fun fixed_kdocExample_negativeRoundsToZeroPrintsUnsigned() = assertEquals("0.000", fixed(-0.0004, 3))

    @Test
    fun fixed_halvesAwayFromZero() {
        assertEquals("3", fixed(2.5, 0))
        assertEquals("-3", fixed(-2.5, 0))
        assertEquals("0.13", fixed(0.125, 2))
        assertEquals("-0.13", fixed(-0.125, 2))
        assertEquals("1", fixed(0.5, 0))
    }

    @Test
    fun fixed_padsTrailingZeros() {
        assertEquals("10.00", fixed(10.0, 2))
        assertEquals("6.325", fixed(6.325, 3))
        assertEquals("9.990", fixed(9.99, 3))
    }

    @Test
    fun fixed_zeroDecimals_noPoint() {
        assertEquals("7", fixed(7.2, 0))
        assertEquals("0", fixed(0.0, 0))
    }

    @Test
    fun fixed_noNegativeZero() {
        assertEquals("0.00", fixed(-0.0, 2))
        assertEquals("0.00", fixed(-0.004, 2))
        assertEquals("0", fixed(-0.4, 0))
    }

    @Test
    fun fixed_ordinaryNegative() = assertEquals("-1.50", fixed(-1.5, 2))

    // ---- formatDecimals: Excel "0.0#" ----

    @Test
    fun formatDecimals_kdocExamples() {
        assertEquals("16.22", formatDecimals(16.220427, 1, 2))
        assertEquals("13.0", formatDecimals(13.0, 1, 2))
        assertEquals("4.5", formatDecimals(4.503295, 1, 2))
    }

    @Test
    fun formatDecimals_specLoadingA_OTX5_16_22() {
        // Spec §3.5 Loading scenario A: "Below target: lane holds only 16.22 µg"
        assertEquals("16.22", formatDecimals(16.220427, 1, 2))
    }

    @Test
    fun formatDecimals_specLoadingA_Dilute_7_32() {
        // Spec §3.5 Loading scenario A/B: "...only 7.32 µg", "loaded at 7.32 µg per lane"
        assertEquals("7.32", formatDecimals(7.317854, 1, 2))
    }

    @Test
    fun formatDecimals_specW2_13_0() {
        // Spec §3.5 W2: "Below target: lane holds only 13.0 µg"
        assertEquals("13.0", formatDecimals(13.0, 1, 2))
    }

    @Test
    fun formatDecimals_specLoadingC_Dilute_4_5() {
        // Spec §3.5 Loading scenario C: "Below target: lane holds only 4.5 µg"
        assertEquals("4.5", formatDecimals(4.503295, 1, 2))
    }

    @Test
    fun formatDecimals_specLoadingC_OTX5_9_98() {
        // Spec §3.5 Loading scenario C: "Below target: lane holds only 9.98 µg"
        assertEquals("9.98", formatDecimals(9.981801, 1, 2))
    }

    @Test
    fun formatDecimals_halvesAwayFromZero() {
        assertEquals("0.13", formatDecimals(0.125, 1, 2))
        assertEquals("2.5", formatDecimals(2.4999999, 1, 2))
    }

    @Test
    fun formatDecimals_roundsUpIntoMinDecimals() {
        // 2.999 → 3.00 → trailing zero beyond minDecimals dropped → "3.0"
        assertEquals("3.0", formatDecimals(2.999, 1, 2))
    }

    @Test
    fun formatDecimals_otherMinMax() {
        assertEquals("1.50", formatDecimals(1.5, 2, 3))
        assertEquals("1.125", formatDecimals(1.125, 2, 3))
        assertEquals("1.25", formatDecimals(1.25, 2, 4))
    }

    // ---- plainNumber ----

    @Test
    fun plainNumber_kdocExamples() {
        assertEquals("20", plainNumber(20.0))
        assertEquals("0.5", plainNumber(0.5))
        assertEquals("0", plainNumber(1e-7))
    }

    @Test
    fun plainNumber_q6Examples() {
        // docs/QUESTIONS.md Q6: 20 → "20", 12.5 → "12.5"
        assertEquals("12.5", plainNumber(12.5))
    }

    @Test
    fun plainNumber_atMostSixDecimals() {
        assertEquals("0.123457", plainNumber(0.123456789))
        assertEquals("0.000001", plainNumber(0.000001))
    }

    @Test
    fun plainNumber_trailingZerosRemoved() {
        assertEquals("1.1", plainNumber(1.10))
        assertEquals("100", plainNumber(100.0))
        assertEquals("0", plainNumber(0.0))
    }

    // ---- formatSci ----

    @Test
    fun formatSci_kdocExample_50000() = assertEquals("5.00 × 10⁴", formatSci(50000.0))

    @Test
    fun formatSci_kdocExample_fourSigDigits() = assertEquals("1.061 × 10⁶", formatSci(1.061e6, 4))

    @Test
    fun formatSci_zeroPrintsAsZero() = assertEquals("0", formatSci(0.0))

    @Test
    fun formatSci_roundsMantissaToSigDigits() = assertEquals("1.23 × 10⁵", formatSci(123456.0))

    @Test
    fun formatSci_mantissaRoundingCarriesIntoExponent() = assertEquals("1.00 × 10⁵", formatSci(99960.0))

    @Test
    fun formatSci_multiDigitSuperscriptExponent() = assertEquals("1.50 × 10¹⁰", formatSci(1.5e10))

    @Test
    fun formatSci_everySuperscriptDigit() {
        assertEquals("2.00 × 10²", formatSci(200.0))
        assertEquals("3.00 × 10³", formatSci(3000.0))
        assertEquals("5.00 × 10⁵", formatSci(5e5))
        assertEquals("7.00 × 10⁷", formatSci(7e7))
        assertEquals("8.00 × 10⁸", formatSci(8e8))
        assertEquals("9.00 × 10⁹", formatSci(9e9))
        assertEquals("1.00 × 10¹", formatSci(10.0))
    }

    // ---- formatPercent ----

    @Test
    fun formatPercent_kdocExample() = assertEquals("0.10 %", formatPercent(0.001, 2))

    @Test
    fun formatPercent_defaultOneDecimal() {
        assertEquals("10.0 %", formatPercent(0.10))
        assertEquals("50.0 %", formatPercent(0.5))
    }

    @Test
    fun formatPercent_specD4_vehicle() {
        // Spec §2.4 D4: "Final DMSO = 0.10%" / "0.01%" (fractions 0.001 and 0.0001)
        assertEquals("0.10 %", formatPercent(0.001, 2))
        assertEquals("0.01 %", formatPercent(0.0001, 2))
    }
}
