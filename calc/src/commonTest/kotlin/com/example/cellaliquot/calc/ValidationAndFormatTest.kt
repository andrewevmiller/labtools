package com.example.cellaliquot.calc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ValidationTest {
    private val ok = AliquotInput(stockConc = 2.4e6, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0)

    @Test fun validInputHasNoErrors() = assertTrue(validate(ok).isEmpty())

    @Test fun nanAndInfiniteValuesAreRejected() {
        assertEquals(listOf(ValidationError.StockVol), validate(ok.copy(stockVolMl = Double.NaN)))
        assertEquals(listOf(ValidationError.AliquotVol), validate(ok.copy(aliquotVolMl = Double.POSITIVE_INFINITY)))
    }

    @Test fun nMustBePositive() {
        assertEquals(listOf(ValidationError.NRequested), validate(ok.copy(nRequested = 0)))
        assertEquals(listOf(ValidationError.NRequested), validate(ok.copy(nRequested = -3)))
    }

    @Test fun viabilityMustBeAbove0AndAtMost100Percent() {
        assertEquals(listOf(ValidationError.Viability), validate(ok.copy(viability = 0.0)))
        assertEquals(listOf(ValidationError.Viability), validate(ok.copy(viability = 1.01)))
        assertTrue(validate(ok.copy(viability = 1.0)).isEmpty())
    }

    @Test fun overageAndSpinLossMustBeIn0ToBelow100Percent() {
        assertEquals(listOf(ValidationError.Overage), validate(ok.copy(overage = 1.0)))
        assertEquals(listOf(ValidationError.Overage), validate(ok.copy(overage = -0.01)))
        assertEquals(listOf(ValidationError.SpinLoss), validate(ok.copy(spinLoss = 1.0)))
        assertTrue(validate(ok.copy(overage = 0.0, spinLoss = 0.0)).isEmpty())
    }

    @Test fun aliquotLargerThanStockIsAnErrorInTheSplitCaseOnly() {
        val split = AliquotInput(stockConc = 1e6, stockVolMl = 0.5, targetConc = 1e6, aliquotVolMl = 1.0)
        assertEquals(listOf(ValidationError.AliquotExceedsStock), validate(split))
        // In the dilute case the aliquot can exceed the stock volume.
        assertTrue(validate(ok.copy(stockVolMl = 0.5)).isEmpty())
    }

    @Test fun noCellsForOneAliquotWarns() {
        val p = planAliquots(ok.copy(stockVolMl = 0.1, overage = 0.0))
        assertEquals(0, maxN(p))
        assertTrue(p.warnings.contains(NOT_ENOUGH_FOR_ONE))
    }

    @Test fun tinyBulkStockSuggestsAnIntermediateDilution() {
        val p = planAliquots(AliquotInput(stockConc = 1e9, stockVolMl = 1.0, targetConc = 1e5, aliquotVolMl = 0.01, nRequested = 1, overage = 0.0))
        p as AliquotPlan.Dilute
        assertEquals(0.001, p.bulkStockMl * 1000, absoluteTolerance = 1e-9) // 1 nL of stock
        assertTrue(p.warnings.any { it.contains("1:1000 intermediate dilution") })
    }
}

class FormatTest {
    @Test fun mantissaAndExponentParse() {
        assertEquals(2.4e6, parseSci("2.4", "6")!!, absoluteTolerance = 1e-6)
        assertEquals(2.4e6, parseSci("2,4", "6")!!, absoluteTolerance = 1e-6)
        assertEquals(5.0, parseSci("5", "")!!, absoluteTolerance = 0.0)
        assertEquals(1e-3, parseSci("1", "-3")!!, absoluteTolerance = 1e-15)
        assertNull(parseSci("", "6"))
        assertNull(parseSci("abc", "6"))
        assertNull(parseSci("1", "x"))
    }

    @Test fun tosciSplitsAValue() {
        toSci(2.4e6).let { assertEquals(2.4, it.first, absoluteTolerance = 1e-9); assertEquals(6, it.second) }
        assertEquals(1 to 0, toSci(1.0).let { it.first.toInt() to it.second })
    }

    @Test fun cellsUseScientificNotationWithSuperscripts() {
        assertEquals("2.40 × 10⁶", formatCells(2.4e6))
        assertEquals("6.00 × 10⁶", formatCells(6.0e6))
        assertEquals("1.00 × 10⁷", formatCells(9.999e6))
    }

    @Test fun volumesPickMLOrL() {
        assertEquals("10.00 mL", formatVolume(10.0))
        assertEquals("416.7 µL", formatVolume(0.41666666))
        assertEquals("0.42 mL", formatVolume(0.41666666, forced = VolumeUnit.ML))
        assertEquals("24000.0 µL", formatVolume(24.0, forced = VolumeUnit.UL))
        assertEquals("417 µL", formatVolume(0.41666666, ulDecimals = 0))
    }

    @Test fun unitToggleConverts() {
        assertEquals(0.25, VolumeUnit.UL.toMl(250.0), absoluteTolerance = 1e-12)
        assertEquals(250.0, VolumeUnit.UL.fromMl(0.25), absoluteTolerance = 1e-9)
        assertEquals(2.0, VolumeUnit.ML.toMl(2.0), absoluteTolerance = 0.0)
        assertEquals("1000", convertVolumeText("1", VolumeUnit.ML, VolumeUnit.UL))
        assertEquals("0.25", convertVolumeText("250", VolumeUnit.UL, VolumeUnit.ML))
        assertEquals("0.0005", convertVolumeText("0,5", VolumeUnit.UL, VolumeUnit.ML))
        assertEquals("abc", convertVolumeText("abc", VolumeUnit.UL, VolumeUnit.ML))
    }

    @Test fun precisionToDecimals() {
        assertEquals(1, decimalsFor(0.1))
        assertEquals(2, decimalsFor(0.01))
        assertEquals(0, decimalsFor(1.0))
    }

    @Test fun percentAndFactor() {
        assertEquals("15%", formatPercent(0.15))
        assertEquals("2.5%", formatPercent(0.025))
        assertEquals("2.4", formatFactor(2.4))
        assertEquals("10", formatFactor(10.0))
    }
}

class ProtocolTest {
    @Test fun diluteProtocolReadsLikeTheSpecExample() {
        val input = AliquotInput(stockConc = 2.4e6, stockVolMl = 10.0, targetConc = 1e6, aliquotVolMl = 1.0, overage = 0.0)
        val steps = protocolSteps(planAliquots(input), input).map { it.text }
        assertEquals(
            listOf("Combine 10.00 mL cell stock + 14.00 mL medium (24.00 mL total).", "Mix gently.", "Dispense 24 × 1.00 mL."),
            steps
        )
    }

    @Test fun concentrateProtocol() {
        val input = AliquotInput(stockConc = 5e5, stockVolMl = 20.0, targetConc = 2e6, aliquotVolMl = 0.5, nRequested = 8, overage = 0.0)
        val steps = protocolSteps(planAliquots(input), input).map { it.text }
        assertEquals("Spin down 18.82 mL of stock.", steps[0])
        assertEquals("Resuspend the pellet in 4.00 mL.", steps[2])
        assertEquals("Dispense 8 × 500.0 µL.", steps[3])
    }

    @Test fun shareTextIncludesStepsAndWarnings() {
        val input = AliquotInput(stockConc = 1e8, stockVolMl = 1.0, targetConc = 1e5, aliquotVolMl = 1.0, nRequested = 10, overage = 0.0)
        val text = protocolText(planAliquots(input), input)
        assertTrue(text.startsWith("Cell aliquot plan — Dilute"))
        assertTrue(text.contains("1. Combine"))
        assertTrue(text.contains("Per tube (alternative): 1.0 µL stock"))
        assertTrue(text.contains("! $PER_TUBE_TOO_SMALL"))
    }
}
