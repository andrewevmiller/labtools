package com.example.labtools.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class KickerCaseTest {
    @Test fun keepsMicroSign() = assertEquals("µG/µL", "µg/µL".kickerCase())
    @Test fun keepsGreekMu() = assertEquals("μM", "μm".kickerCase())
    @Test fun upperCasesTheRest() = assertEquals("MEAN OD", "Mean OD".kickerCase())
}
