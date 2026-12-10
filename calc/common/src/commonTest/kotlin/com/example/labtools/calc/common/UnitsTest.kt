package com.example.labtools.calc.common

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Relative comparison for unit conversions (exact up to binary error). */
internal fun assertClose(expected: Double, actual: Double?, relTol: Double = 1e-12, msg: String? = null) {
    assertNotNull(actual, msg ?: "expected $expected but was null")
    val scale = maxOf(abs(expected), 1e-300)
    assertTrue(
        abs(actual - expected) / scale <= relTol,
        (msg?.let { "$it: " } ?: "") + "expected $expected but was $actual"
    )
}

/** Spec §0.2 QuantityField units and Common.kt unit KDoc. */
class UnitsTest {

    // ---- Volume (spec §0.2: nL / µL / mL / L) ----

    @Test
    fun volume_spec02_mlToUl() = assertClose(1000.0, convertVolume(1.0, VolumeUnit.ML, VolumeUnit.UL))

    @Test
    fun volume_spec02_ulToMl() = assertClose(9.99, convertVolume(9990.0, VolumeUnit.UL, VolumeUnit.ML))

    @Test
    fun volume_spec02_litreToUl() = assertClose(2.5e6, convertVolume(2.5, VolumeUnit.L, VolumeUnit.UL))

    @Test
    fun volume_spec02_nlToUl() = assertClose(0.5, convertVolume(500.0, VolumeUnit.NL, VolumeUnit.UL))

    @Test
    fun volume_spec02_nlToLitre() = assertClose(1e-9, convertVolume(1.0, VolumeUnit.NL, VolumeUnit.L))

    @Test
    fun volume_spec02_sameUnitIsIdentity() {
        for (u in VolumeUnit.entries) assertClose(3.7, convertVolume(3.7, u, u), msg = u.name)
    }

    @Test
    fun volume_spec02_roundTripAllPairs() {
        for (a in VolumeUnit.entries) for (b in VolumeUnit.entries) {
            val there = convertVolume(42.0, a, b)
            assertClose(42.0, convertVolume(there, b, a), msg = "$a -> $b -> $a")
        }
    }

    // ---- Mass (spec §0.2: µg / mg / g) ----

    @Test
    fun mass_spec02_gToUg() = assertClose(1e6, convertMass(1.0, MassUnit.G, MassUnit.UG))

    @Test
    fun mass_spec02_mgToG() = assertClose(0.25, convertMass(250.0, MassUnit.MG, MassUnit.G))

    @Test
    fun mass_spec02_ugToMg() = assertClose(0.02, convertMass(20.0, MassUnit.UG, MassUnit.MG))

    @Test
    fun mass_spec02_sameUnitIsIdentity() {
        for (u in MassUnit.entries) assertClose(1.25, convertMass(1.25, u, u), msg = u.name)
    }

    // ---- Concentration, same kind (spec §0.2: molar pM..M; mass ng/mL..mg/mL) ----

    @Test
    fun conc_spec02_molar_mMToUM() =
        assertClose(10_000.0, convertConc(Conc(10.0, ConcUnit.MM), ConcUnit.UM))

    @Test
    fun conc_spec02_molar_uMToNM() =
        assertClose(1000.0, convertConc(Conc(1.0, ConcUnit.UM), ConcUnit.NM))

    @Test
    fun conc_spec02_molar_nMToPM() =
        assertClose(1000.0, convertConc(Conc(1.0, ConcUnit.NM), ConcUnit.PM))

    @Test
    fun conc_spec02_molar_mToMM() =
        assertClose(1000.0, convertConc(Conc(1.0, ConcUnit.M), ConcUnit.MM))

    @Test
    fun conc_spec02_mass_mgPerMlToUgPerMl() =
        assertClose(1000.0, convertConc(Conc(1.0, ConcUnit.MG_PER_ML), ConcUnit.UG_PER_ML))

    @Test
    fun conc_spec02_mass_ugPerMlToNgPerMl() =
        assertClose(1000.0, convertConc(Conc(1.0, ConcUnit.UG_PER_ML), ConcUnit.NG_PER_ML))

    @Test
    fun conc_spec02_sameKindNeedsNoMw() {
        // KDoc: null only when the conversion crosses kinds. Same kind works with no MW...
        assertNotNull(convertConc(Conc(5.0, ConcUnit.UM), ConcUnit.NM, null))
        assertNotNull(convertConc(Conc(5.0, ConcUnit.UG_PER_ML), ConcUnit.MG_PER_ML, null))
    }

    @Test
    fun conc_spec02_sameKindIgnoresInvalidMw() {
        // ...and also when an MW that is not > 0 is passed, since it isn't needed.
        assertClose(5000.0, convertConc(Conc(5.0, ConcUnit.UM), ConcUnit.NM, 0.0))
        assertClose(0.005, convertConc(Conc(5.0, ConcUnit.UG_PER_ML), ConcUnit.MG_PER_ML, -1.0))
    }

    @Test
    fun conc_spec02_sameUnitIsIdentity() {
        for (u in ConcUnit.entries) assertClose(7.5, convertConc(Conc(7.5, u), u), msg = u.name)
    }

    // ---- Concentration, molar <-> mass (KDoc: needs MW in g/mol) ----

    @Test
    fun conc_crossKind_molarToMass_withMw() {
        // 1 mM × 500 g/mol = 0.5 g/L = 0.5 mg/mL = 500 µg/mL
        assertClose(0.5, convertConc(Conc(1.0, ConcUnit.MM), ConcUnit.MG_PER_ML, 500.0))
        assertClose(500.0, convertConc(Conc(1.0, ConcUnit.MM), ConcUnit.UG_PER_ML, 500.0))
    }

    @Test
    fun conc_crossKind_massToMolar_withMw() {
        // 1 mg/mL = 1 g/L; / 250 g/mol = 0.004 M = 4 mM
        assertClose(4.0, convertConc(Conc(1.0, ConcUnit.MG_PER_ML), ConcUnit.MM, 250.0))
        // 10 µg/mL = 0.01 g/L; / 1000 g/mol = 1e-5 M = 10 µM
        assertClose(10.0, convertConc(Conc(10.0, ConcUnit.UG_PER_ML), ConcUnit.UM, 1000.0))
    }

    @Test
    fun conc_crossKind_roundTrip() {
        val mass = convertConc(Conc(2.0, ConcUnit.UM), ConcUnit.NG_PER_ML, 342.3)
        assertNotNull(mass)
        assertClose(2.0, convertConc(Conc(mass, ConcUnit.NG_PER_ML), ConcUnit.UM, 342.3))
    }

    @Test
    fun conc_crossKind_noMw_returnsNull() {
        assertNull(convertConc(Conc(1.0, ConcUnit.MM), ConcUnit.MG_PER_ML))
        assertNull(convertConc(Conc(1.0, ConcUnit.MG_PER_ML), ConcUnit.MM, null))
    }

    @Test
    fun conc_crossKind_mwNotPositive_returnsNull() {
        assertNull(convertConc(Conc(1.0, ConcUnit.MM), ConcUnit.MG_PER_ML, 0.0))
        assertNull(convertConc(Conc(1.0, ConcUnit.MG_PER_ML), ConcUnit.UM, -100.0))
        assertNull(convertConc(Conc(1.0, ConcUnit.UM), ConcUnit.UG_PER_ML, Double.NaN))
    }
}
