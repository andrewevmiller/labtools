package com.example.labtools.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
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
class PlateGridTest {
    @get:Rule val rule = createComposeRule()

    private var plate by mutableStateOf(PlateMap())
    private var mode by mutableStateOf(PlateMode.LABEL)
    private var brush by mutableStateOf("S1")
    private val events = mutableListOf<PlateEvent>()

    private fun show() {
        rule.setContent {
            LabToolsTheme(dark = false) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PlateGrid(
                        plate, mode, { mode = it },
                        onEvent = { events += it; plate = plate.apply(it) },
                        brushLabel = brush, onBrushLabelChange = { brush = it }
                    )
                }
            }
        }
    }

    private val A1 = WellPosition(0, 0)
    private val B2 = WellPosition(1, 1)
    private val C3 = WellPosition(2, 2)

    @Test
    fun labelMode_tapSendsSetLabelWithTheBrush() {
        show()
        rule.onNodeWithTag("plateMode_Label").assertIsSelected()
        rule.onNodeWithTag("well_A1").performClick()
        rule.waitForIdle()
        assertEquals(listOf<PlateEvent>(PlateEvent.SetLabel(A1, "S1")), events)
        assertEquals("S1", plate[A1].label)
        assertEquals(WellKind.STANDARD, classifyWell(plate[A1]))

        // A new brush labels a sample; a blank brush clears the label.
        rule.onNodeWithTag("plateBrush").performTextReplacement("  Ctrl ")
        rule.onNodeWithTag("well_B2").performClick()
        rule.waitForIdle()
        assertEquals(PlateEvent.SetLabel(B2, "Ctrl"), events.last())
        assertEquals(WellKind.SAMPLE, classifyWell(plate[B2]))

        rule.onNodeWithTag("plateBrush").performTextReplacement("")
        rule.onNodeWithTag("well_A1").performClick()
        rule.waitForIdle()
        assertEquals(PlateEvent.SetLabel(A1, null), events.last())
        assertNull(plate[A1].label)
    }

    @Test
    fun excludeMode_tapSendsToggleExcluded() {
        show()
        rule.onNodeWithTag("plateMode_Exclude").performClick()
        rule.waitForIdle()
        assertEquals(PlateMode.EXCLUDE, mode)
        rule.onNodeWithTag("plateMode_Exclude").assertIsSelected()
        rule.onNodeWithTag("plateBrush").assertDoesNotExist()

        rule.onNodeWithTag("well_B2").performClick()
        rule.waitForIdle()
        assertEquals(listOf<PlateEvent>(PlateEvent.ToggleExcluded(B2)), events)
        assertTrue(plate[B2].excluded)

        rule.onNodeWithTag("well_B2").performClick()
        rule.waitForIdle()
        assertFalse(plate[B2].excluded)
    }

    @Test
    fun emptyMode_tapSendsToggleEmpty() {
        show()
        rule.onNodeWithTag("plateMode_Empty").performClick()
        rule.onNodeWithTag("well_C3").performClick()
        rule.waitForIdle()
        assertEquals(listOf<PlateEvent>(PlateEvent.ToggleEmpty(C3)), events)
        assertTrue(plate[C3].empty)
        assertEquals(WellKind.EMPTY, classifyWell(plate[C3]))
    }

    @Test
    fun excludedWells_areStruckThrough() {
        plate = PlateMap()
            .update(C3) { it.copy(label = "S2", excluded = true, text = "0.512") }
            .update(B2) { it.copy(label = "S2", text = "0.498") }
        show()

        rule.onNodeWithTag("well_C3").assert(SemanticsMatcher.expectValue(StruckThrough, true))
        rule.onNodeWithTag("well_B2").assert(SemanticsMatcher.expectValue(StruckThrough, false))
        rule.onNodeWithTag("well_C3").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("C3, S2, standard, excluded, 0.512"))
        )

        // The label and text inside the excluded well carry a line-through; the included well's don't.
        fun decorations(wellTag: String, text: String): List<TextDecoration?> {
            val node = rule.onNode(hasText(text) and hasAnyAncestor(hasTestTag(wellTag)), useUnmergedTree = true).fetchSemanticsNode()
            val s = node.config.getOrNull(SemanticsProperties.Text)!!.first()
            return s.spanStyles.map { it.item.textDecoration }
        }
        assertEquals(listOf(TextDecoration.LineThrough), decorations("well_C3", "S2"))
        assertEquals(listOf(TextDecoration.LineThrough), decorations("well_C3", "0.512"))
        assertEquals(listOf<TextDecoration?>(null), decorations("well_B2", "S2"))
    }

    @Test
    fun excludingAWellByTap_strikesItThrough() {
        plate = PlateMap().update(A1) { it.copy(label = "KO") }
        mode = PlateMode.EXCLUDE
        show()
        rule.onNodeWithTag("well_A1").assert(SemanticsMatcher.expectValue(StruckThrough, false))
        rule.onNodeWithTag("well_A1").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("well_A1").assert(SemanticsMatcher.expectValue(StruckThrough, true))
    }

    @Test
    fun legendShowsTheFourKinds() {
        show()
        rule.onNodeWithTag("plateLegend").performScrollTo().assertIsDisplayed()
        listOf("Standard", "Sample", "Excluded (struck through)", "Empty (blank)").forEach {
            rule.onAllNodesWithText(it).fetchSemanticsNodes().let { nodes -> assertEquals(it, 1, nodes.size) }
        }
    }

    @Test
    fun atPhoneWidth_wellsKeep48dpTargets_andFarWellsScrollIntoReach() {
        // Robolectric's default screen is 320 dp wide: 12 × 48 dp does not fit, so the wells scroll.
        show()
        rule.onNodeWithTag("well_A1").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        // Bring row H into view on the page, then scroll the plate sideways to column 12.
        rule.onNodeWithTag("plateLegend").performScrollTo()
        rule.onNodeWithTag("well_H12").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("well_H12").performClick()
        rule.waitForIdle()
        assertEquals(PlateEvent.SetLabel(WellPosition(7, 11), "S1"), events.last())
    }

    @Test
    fun applyAndClassify_arePlainFunctions() {
        var p = PlateMap()
        assertEquals(96, p.wells.size)
        assertEquals("H12", p.positions.last().name)
        p = p.apply(PlateEvent.SetLabel(A1, " s3 "))
        assertEquals("s3", p[A1].label)
        assertEquals(WellKind.STANDARD, classifyWell(p[A1])) // case-insensitive, trimmed
        assertEquals(WellKind.SAMPLE, classifyWell(p[A1], standardIds = setOf("Std1")))
        assertEquals(WellKind.UNUSED, classifyWell(p[B2]))
        p = p.apply(PlateEvent.ToggleEmpty(A1))
        assertEquals(WellKind.EMPTY, classifyWell(p[A1]))
    }
}
