package com.example.labtools.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WarningCardTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun noWarnings_rendersNothing() {
        rule.setContent {
            LabToolsTheme {
                Column {
                    Text("before")
                    WarningCard(emptyList())
                }
            }
        }
        rule.onNodeWithText("before").assertIsDisplayed()
        rule.onNodeWithTag("warnings").assertDoesNotExist()
        rule.onNodeWithText("CHECK").assertDoesNotExist()
        rule.onNodeWithTag("warning_0").assertDoesNotExist()
    }

    @Test
    fun twoWarnings_showsTitleAndBothLinesInOrder() {
        val w = listOf(
            "V1 (0.8 µL) is below the minimum pipetting volume (2 µL).",
            "DMSO in the well is 0.25 %, above the 0.1 % limit."
        )
        rule.setContent { LabToolsTheme { WarningCard(w) } }
        rule.onNodeWithTag("warnings").assertIsDisplayed()
        rule.onNodeWithText("CHECK").assertIsDisplayed()
        rule.onNodeWithTag("warning_0").assertTextEquals(w[0])
        rule.onNodeWithTag("warning_1").assertTextEquals(w[1])
        rule.onNodeWithTag("warning_2").assertDoesNotExist()
    }
}
