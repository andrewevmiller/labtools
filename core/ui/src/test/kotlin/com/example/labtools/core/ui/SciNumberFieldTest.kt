package com.example.labtools.core.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SciNumberFieldTest {
    @get:Rule val rule = createComposeRule()

    private var entry by mutableStateOf(SciEntry())

    private fun show(error: String? = null) {
        rule.setContent {
            LabToolsTheme(dark = false) {
                SciNumberField("Stock concentration", entry, { entry = it }, unit = "cells/mL", error = error, tag = "stock")
            }
        }
    }

    @Test
    fun typedMantissaAndExponent_parseWithParseSci() {
        show()
        rule.onNodeWithTag("stockMantissa").performTextInput("1.5")
        rule.onNodeWithTag("stockExponent").performTextInput("6")
        rule.waitForIdle()
        assertEquals("1.5", entry.mantissa)
        assertEquals("6", entry.exponent)
        assertEquals(1.5e6, entry.value!!, 1e-6)
        rule.onNodeWithTag("error_stock").assertDoesNotExist()
    }

    @Test
    fun blankExponentMeansTimesOne_andCommaDecimalIsAccepted() {
        show()
        rule.onNodeWithTag("stockMantissa").performTextInput("2,5")
        rule.waitForIdle()
        assertEquals(2.5, entry.value!!, 1e-12)
        rule.onNodeWithTag("error_stock").assertDoesNotExist()
    }

    @Test
    fun blankField_showsNoError() {
        show()
        assertTrue(entry.isBlank)
        assertNull(entry.value)
        rule.onNodeWithTag("error_stock").assertDoesNotExist()
    }

    @Test
    fun unparseableMantissa_showsInlineError() {
        show()
        rule.onNodeWithTag("stockMantissa").performTextInput("1.5x")
        rule.onNodeWithTag("stockExponent").performTextInput("6")
        rule.waitForIdle()
        assertNull(entry.value)
        assertTrue(entry.isInvalid)
        rule.onNodeWithTag("error_stock").assertIsDisplayed()
        rule.onNodeWithText(SCI_PARSE_ERROR).assertIsDisplayed()
        // The field itself carries the error for screen readers.
        rule.onNodeWithTag("stockMantissa").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, SCI_PARSE_ERROR))
    }

    @Test
    fun exponentOutOfRangeOrFractional_isAnError_andClearsWhenFixed() {
        show()
        rule.onNodeWithTag("stockMantissa").performTextInput("1")
        rule.onNodeWithTag("stockExponent").performTextInput("31")
        rule.waitForIdle()
        assertNull(entry.value)
        rule.onNodeWithTag("error_stock").assertIsDisplayed()

        rule.onNodeWithTag("stockExponent").performTextReplacement("1.5")
        rule.waitForIdle()
        assertNull(entry.value)
        rule.onNodeWithTag("error_stock").assertIsDisplayed()

        rule.onNodeWithTag("stockExponent").performTextReplacement("-3")
        rule.waitForIdle()
        assertEquals(1e-3, entry.value!!, 1e-15)
        assertFalse(entry.isInvalid)
        rule.onNodeWithTag("error_stock").assertDoesNotExist()
    }

    @Test
    fun callersError_isShownInsteadOfTheParseError() {
        entry = SciEntry("5", "4")
        show(error = "Must be greater than the target.")
        rule.onNodeWithTag("error_stock").assertIsDisplayed()
        rule.onNodeWithText("Must be greater than the target.").assertIsDisplayed()
    }

    @Test
    fun fieldsHaveContentDescriptions() {
        show()
        rule.onNodeWithTag("stockMantissa")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Stock concentration, number")))
        rule.onNodeWithTag("stockExponent")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Stock concentration, power of ten")))
    }
}
