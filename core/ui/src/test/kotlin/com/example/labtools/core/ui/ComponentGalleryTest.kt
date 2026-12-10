package com.example.labtools.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ComponentGalleryTest {
    @get:Rule val rule = createComposeRule()

    private fun assertGalleryParts() {
        rule.onNodeWithTag("componentGallery").assertIsDisplayed()
        listOf("galleryCellsMantissa", "galleryVolume", "galleryConc", "galleryMass", "protocol", "warnings", "plateLegend", "resultTable")
            .forEach { rule.onNodeWithTag(it).performScrollTo().assertIsDisplayed() }
        // The plate scrolls sideways inside the page: bring it into view, then the well.
        rule.onNodeWithTag("plateGrid").performScrollTo()
        rule.onNodeWithTag("well_A1").assertIsDisplayed()
    }

    @Test
    fun rendersLight() {
        rule.setContent { LabToolsTheme(dark = false) { ComponentGallery() } }
        assertGalleryParts()
    }

    @Test
    fun rendersDark() {
        rule.setContent { LabToolsTheme(dark = true) { ComponentGallery() } }
        assertGalleryParts()
    }

    @Test
    fun rendersAtDoubleFontSize() {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
                LabToolsTheme { ComponentGallery() }
            }
        }
        assertGalleryParts()
    }

    @Test
    fun everyClickableHasA48dpTarget_andEveryFieldADescription() {
        rule.setContent { LabToolsTheme { ComponentGallery() } }
        val density = rule.density
        val min = with(density) { MinTouch.toPx() } - 0.5f

        val clickables = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue(clickables.size > 100) // 96 wells, segments, buttons, fields
        clickables.forEach { n ->
            // size is unclipped, so nodes scrolled out of view are measured too.
            val s = n.size
            val name = n.config.getOrNull(SemanticsProperties.TestTag) ?: n.config.getOrNull(SemanticsProperties.ContentDescription)
            assertTrue("$name is ${s.width} × ${s.height} px, below 48 dp", s.width >= min && s.height >= min)
        }

        val fields = rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
        assertTrue(fields.isNotEmpty())
        fields.forEach { n ->
            assertTrue(n.config.contains(SemanticsActions.SetText))
            val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)
            assertTrue("field ${n.config.getOrNull(SemanticsProperties.TestTag)} has no content description", !desc.isNullOrEmpty())
        }
    }
}
