package com.example.labtools.core.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResultTableTest {
    @get:Rule val rule = createComposeRule()

    private val header = listOf("Sample", "Mean OD", "µg/µL", "Flag")
    private val rows = listOf(
        cells("Ctrl", "0.412", "1.84", "OK"),
        listOf(TableCell("KO"), TableCell("0.781"), TableCell("3.62", highlighted = true), TableCell("Above 3", highlighted = true)),
        listOf(TableCell("Rescue"), TableCell("0.133")) // short row: padded with blanks
    )

    private fun show() = rule.setContent { LabToolsTheme { ResultTable(header, rows) } }

    @Test
    fun rendersHeaderAndCells() {
        show()
        rule.onNodeWithTag("resultTable").assertIsDisplayed()
        rule.onNodeWithTag("resultHeader_0").assertTextEquals("SAMPLE")
        rule.onNodeWithTag("resultHeader_3").assertTextEquals("FLAG")
        rule.onNodeWithTag("resultCell_0_0").assertTextEquals("Ctrl")
        rule.onNodeWithTag("resultCell_1_2").assertTextEquals("3.62")
        rule.onNodeWithTag("resultCell_2_1").assertTextEquals("0.133")
        rule.onNodeWithTag("resultCell_2_3").assertTextEquals("")
        rule.onNodeWithTag("resultCell_3_0").assertDoesNotExist()
        rule.onNodeWithTag("resultHeader_0").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun highlightedCells_areMarkedForScreenReaders() {
        show()
        rule.onNodeWithTag("resultCell_1_2").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Out of range"))
        rule.onNodeWithTag("resultCell_1_3").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Out of range"))
        rule.onNodeWithTag("resultCell_1_1").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        rule.onNodeWithTag("resultCell_0_2").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun columnsLineUpAcrossRows() {
        show()
        for (col in 0 until 4) {
            val h = rule.onNodeWithTag("resultHeader_$col").getBoundsInRoot()
            val a = rule.onNodeWithTag("resultCell_0_$col").getBoundsInRoot()
            val b = rule.onNodeWithTag("resultCell_1_$col").getBoundsInRoot()
            assertEquals(h.left, a.left)
            assertEquals(h.right, b.right)
        }
        // Cells in one row share its height.
        val first = rule.onNodeWithTag("resultCell_1_0").getBoundsInRoot()
        val last = rule.onNodeWithTag("resultCell_1_3").getBoundsInRoot()
        assertEquals(first.top, last.top)
        assertEquals(first.bottom, last.bottom)
    }
}
