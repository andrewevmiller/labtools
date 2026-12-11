package com.example.labtools.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AliquotOverageSettingsTest {
    @Test fun defaultIs5Percent() = assertEquals(0.05, Settings().aliquotOverage, 0.0)

    @Test fun validatedLikeTheOtherOverage() {
        assertTrue(validateSettings(Settings(aliquotOverage = 1.0)).any { it.field == "aliquotOverage" })
        assertTrue(validateSettings(Settings(aliquotOverage = -0.01)).any { it.field == "aliquotOverage" })
        assertTrue(validateSettings(Settings(aliquotOverage = 0.0)).isEmpty())
    }
}
