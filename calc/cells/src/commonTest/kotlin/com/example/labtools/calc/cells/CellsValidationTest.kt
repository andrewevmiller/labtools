package com.example.labtools.calc.cells

import com.example.labtools.calc.common.FieldError
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * validateX() names the input property at fault in FieldError.field; planX()
 * throws IllegalArgumentException on the same input.
 *
 * Values where zero is debatable (hours, currentCells) and errors inside nested
 * values (SeedingMode, SplitTarget, CellLine) follow docs/QUESTIONS.md Q14.
 */
class CellsValidationTest {

    private val nan = Double.NaN
    private val inf = Double.POSITIVE_INFINITY

    /** Zero, negative and non-finite. */
    private val notPositive = listOf(0.0, -1.0, nan, inf, Double.NEGATIVE_INFINITY)
    /** Negative and non-finite (zero is allowed or undecided). */
    private val negativeOrNonFinite = listOf(-1.0, nan, inf, Double.NEGATIVE_INFINITY)

    private fun assertField(field: String, errors: List<FieldError>, case: String) {
        assertTrue(
            errors.any { it.field == field },
            "$case: expected a FieldError on \"$field\", got $errors"
        )
    }

    private fun vessel(name: String): Vessel = DEFAULT_VESSELS.single { it.name == name }

    // -----------------------------------------------------------------------
    // Seeding
    // -----------------------------------------------------------------------

    private val seeding = SeedingInput(
        vessel = vessel("96-well"),
        nWells = 60,
        mode = SeedingMode.CellsPerWell(5_000.0),
        workingVolMl = 0.1,
        stockConc = 1.2e6,
        overage = 0.10
    )

    private fun checkSeeding(field: String, bad: SeedingInput, case: String) {
        assertField(field, validateSeeding(bad), case)
        assertFailsWith<IllegalArgumentException>(case) { planSeeding(bad) }
    }

    @Test
    fun seeding_validInputHasNoErrors() {
        assertTrue(validateSeeding(seeding).isEmpty())
        assertTrue(validateSeeding(seeding.copy(viability = 1.0, stockVolMl = 1.0, overage = 0.0)).isEmpty())
    }

    @Test
    fun seeding_nWellsBelowOne() {
        for (n in listOf(0, -1)) checkSeeding("nWells", seeding.copy(nWells = n), "nWells=$n")
    }

    @Test
    fun seeding_workingVolMl() {
        for (v in notPositive) checkSeeding("workingVolMl", seeding.copy(workingVolMl = v), "workingVolMl=$v")
    }

    @Test
    fun seeding_stockConc() {
        for (v in notPositive) checkSeeding("stockConc", seeding.copy(stockConc = v), "stockConc=$v")
    }

    @Test
    fun seeding_viabilityOutsideZeroToOne() {
        for (v in listOf(0.0, -0.1, 1.0001, 1.5, nan, inf)) {
            checkSeeding("viability", seeding.copy(viability = v), "viability=$v")
        }
    }

    @Test
    fun seeding_stockVolMl() {
        for (v in notPositive) checkSeeding("stockVolMl", seeding.copy(stockVolMl = v), "stockVolMl=$v")
    }

    @Test
    fun seeding_overage() {
        for (v in negativeOrNonFinite) checkSeeding("overage", seeding.copy(overage = v), "overage=$v")
    }

    @Test
    fun seeding_spinLoss() {
        // As in the aliquot calculator: 0 ≤ spinLoss < 1.
        for (v in listOf(-0.1, 1.0, nan, inf)) {
            checkSeeding("spinLoss", seeding.copy(spinLoss = v), "spinLoss=$v")
        }
    }

    @Test
    fun seeding_minPipetteUl() {
        for (v in notPositive) checkSeeding("minPipetteUl", seeding.copy(minPipetteUl = v), "minPipetteUl=$v")
    }

    @Test
    fun seeding_modeValue() {
        for (v in notPositive) {
            checkSeeding("mode", seeding.copy(mode = SeedingMode.CellsPerWell(v)), "CellsPerWell($v)")
            checkSeeding("mode", seeding.copy(mode = SeedingMode.CellsPerCm2(v)), "CellsPerCm2($v)")
            checkSeeding("mode", seeding.copy(mode = SeedingMode.CellsPerMl(v)), "CellsPerMl($v)")
        }
    }

    // -----------------------------------------------------------------------
    // Split mode A
    // -----------------------------------------------------------------------

    private val ratio = SplitRatioInput(
        resuspendedVolMl = 10.0, sourceAreaCm2 = 75.0, ratioN = 5.0,
        destAreaCm2 = 75.0, destWorkingVolMl = 15.0
    )

    private fun checkRatio(field: String, bad: SplitRatioInput, case: String) {
        assertField(field, validateSplitRatio(bad), case)
        assertFailsWith<IllegalArgumentException>(case) { planSplitByRatio(bad) }
    }

    @Test
    fun splitRatio_validInputHasNoErrors() {
        assertTrue(validateSplitRatio(ratio).isEmpty())
    }

    @Test
    fun splitRatio_eachField() {
        for (v in notPositive) {
            checkRatio("resuspendedVolMl", ratio.copy(resuspendedVolMl = v), "resuspendedVolMl=$v")
            checkRatio("sourceAreaCm2", ratio.copy(sourceAreaCm2 = v), "sourceAreaCm2=$v")
            checkRatio("ratioN", ratio.copy(ratioN = v), "ratioN=$v")
            checkRatio("destAreaCm2", ratio.copy(destAreaCm2 = v), "destAreaCm2=$v")
            checkRatio("destWorkingVolMl", ratio.copy(destWorkingVolMl = v), "destWorkingVolMl=$v")
        }
    }

    // -----------------------------------------------------------------------
    // Split mode B
    // -----------------------------------------------------------------------

    private val count = SplitCountInput(
        stockConc = 1e6, target = SplitTarget.CellsPerCm2(2e4),
        destAreaCm2 = 75.0, destWorkingVolMl = 15.0, resuspendedVolMl = 10.0
    )

    private fun checkCount(field: String, bad: SplitCountInput, case: String) {
        assertField(field, validateSplitCount(bad), case)
        assertFailsWith<IllegalArgumentException>(case) { planSplitByCount(bad) }
    }

    @Test
    fun splitCount_validInputHasNoErrors() {
        assertTrue(validateSplitCount(count).isEmpty())
        assertTrue(validateSplitCount(count.copy(resuspendedVolMl = null)).isEmpty())
        assertTrue(validateSplitCount(count.copy(target = SplitTarget.CellsPerVessel(2e6))).isEmpty())
    }

    @Test
    fun splitCount_eachField() {
        for (v in notPositive) {
            checkCount("stockConc", count.copy(stockConc = v), "stockConc=$v")
            checkCount("target", count.copy(target = SplitTarget.CellsPerVessel(v)), "CellsPerVessel($v)")
            checkCount("target", count.copy(target = SplitTarget.CellsPerCm2(v)), "CellsPerCm2($v)")
            checkCount("destAreaCm2", count.copy(destAreaCm2 = v), "destAreaCm2=$v")
            checkCount("destWorkingVolMl", count.copy(destWorkingVolMl = v), "destWorkingVolMl=$v")
            checkCount("resuspendedVolMl", count.copy(resuspendedVolMl = v), "resuspendedVolMl=$v")
        }
    }

    // -----------------------------------------------------------------------
    // Passage
    // -----------------------------------------------------------------------

    private val line = CellLine(name = "Test line", doublingTimeH = 24.0, lagH = 0.0, confluentDensityPerCm2 = 1e5)

    /** Cell lines with one bad value each; errors are reported on "cellLine" (Q14). */
    private val badLines: List<Pair<String, CellLine>> =
        notPositive.map { "doublingTimeH=$it" to line.copy(doublingTimeH = it) } +
            notPositive.map { "confluentDensityPerCm2=$it" to line.copy(confluentDensityPerCm2 = it) } +
            negativeOrNonFinite.map { "lagH=$it" to line.copy(lagH = it) }

    private val forward = PassageForwardInput(n0 = 1e6, areaCm2 = 75.0, cellLine = line, hours = 48.0)

    private fun checkForward(field: String, bad: PassageForwardInput, case: String) {
        assertField(field, validatePassageForward(bad), case)
        assertFailsWith<IllegalArgumentException>(case) { planPassageForward(bad) }
    }

    @Test
    fun passageForward_validInputHasNoErrors() {
        assertTrue(validatePassageForward(forward).isEmpty())
    }

    @Test
    fun passageForward_eachField() {
        for (v in notPositive) {
            checkForward("n0", forward.copy(n0 = v), "n0=$v")
            checkForward("areaCm2", forward.copy(areaCm2 = v), "areaCm2=$v")
        }
        for (v in negativeOrNonFinite) checkForward("hours", forward.copy(hours = v), "hours=$v")
        for ((case, bad) in badLines) checkForward("cellLine", forward.copy(cellLine = bad), case)
    }

    private val backward = PassageBackwardInput(
        areaCm2 = 75.0, cellLine = line, targetConfluence = 0.8, hours = 72.0, currentCells = 8e6
    )

    private fun checkBackward(field: String, bad: PassageBackwardInput, case: String) {
        assertField(field, validatePassageBackward(bad), case)
        assertFailsWith<IllegalArgumentException>(case) { planPassageBackward(bad) }
    }

    @Test
    fun passageBackward_validInputHasNoErrors() {
        assertTrue(validatePassageBackward(backward).isEmpty())
        assertTrue(validatePassageBackward(backward.copy(currentCells = null)).isEmpty())
    }

    @Test
    fun passageBackward_eachField() {
        for (v in notPositive) {
            checkBackward("areaCm2", backward.copy(areaCm2 = v), "areaCm2=$v")
            checkBackward("targetConfluence", backward.copy(targetConfluence = v), "targetConfluence=$v")
        }
        for (v in negativeOrNonFinite) {
            checkBackward("hours", backward.copy(hours = v), "hours=$v")
            checkBackward("currentCells", backward.copy(currentCells = v), "currentCells=$v")
        }
        for ((case, bad) in badLines) checkBackward("cellLine", backward.copy(cellLine = bad), case)
    }

    // -----------------------------------------------------------------------
    // Doubling time
    // -----------------------------------------------------------------------

    private fun checkDoubling(field: String, n1: Double, n2: Double, dt: Double) {
        val case = "n1=$n1, n2=$n2, deltaHours=$dt"
        assertField(field, validateDoublingTime(n1, n2, dt), case)
        assertFailsWith<IllegalArgumentException>(case) { doublingTime(n1, n2, dt) }
    }

    @Test
    fun doublingTime_validInputHasNoErrors() {
        assertTrue(validateDoublingTime(1e6, 4e6, 48.0).isEmpty())
    }

    @Test
    fun doublingTime_n2NotAboveN1() {
        // Q11: N2 ≤ N1 is a validation error on n2.
        checkDoubling("n2", 1e6, 1e6, 48.0)
        checkDoubling("n2", 4e6, 1e6, 48.0)
        checkDoubling("n2", 1e6, nan, 48.0)
        checkDoubling("n2", 1e6, inf, 48.0)
    }

    @Test
    fun doublingTime_n1NotPositive() {
        for (v in notPositive) checkDoubling("n1", v, 4e6, 48.0)
    }

    @Test
    fun doublingTime_deltaHoursNotPositive() {
        for (v in notPositive) checkDoubling("deltaHours", 1e6, 4e6, v)
    }
}
