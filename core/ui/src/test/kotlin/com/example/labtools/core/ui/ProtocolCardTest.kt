package com.example.labtools.core.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProtocolCardTest {
    @get:Rule val rule = createComposeRule()

    private val steps = listOf(
        ProtocolStep(plain("Thaw the stock and mix by pipetting.")),
        ProtocolStep(plain("Add "), bold("37.5 µL"), plain(" of stock to "), bold("962.5 µL"), plain(" of medium.")),
        ProtocolStep.plain("Dispense 100 µL per well.")
    )

    private val expected = "Working dilution\n\n" +
        "1. Thaw the stock and mix by pipetting.\n" +
        "2. Add 37.5 µL of stock to 962.5 µL of medium.\n" +
        "3. Dispense 100 µL per well."

    @Test
    fun plainText_isNumberedWithNoMarkup() {
        assertEquals(expected, protocolPlainText(steps, "Working dilution"))
        assertEquals("1. Thaw the stock and mix by pipetting.", protocolPlainText(steps.take(1)))
    }

    @Test
    fun showsNumberedSteps_withBoldParts() {
        rule.setContent { LabToolsTheme { ProtocolCard(steps, title = "Working dilution") } }
        rule.onNodeWithText("01").assertIsDisplayed()
        rule.onNodeWithText("03").assertIsDisplayed()
        rule.onNodeWithText("Add 37.5 µL of stock to 962.5 µL of medium.").assertIsDisplayed()

        val text = rule.onNodeWithText("Add 37.5 µL of stock to 962.5 µL of medium.").fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)!!.first()
        val boldRuns = text.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }.map { text.text.substring(it.start, it.end) }
        assertEquals(listOf("37.5 µL", "962.5 µL"), boldRuns)
    }

    @Test
    fun copy_putsThePlainTextOnTheClipboard() {
        var copied = 0
        rule.setContent { LabToolsTheme { ProtocolCard(steps, title = "Working dilution", onCopied = { copied++ }) } }
        rule.onNodeWithTag("protocolCopy").performClick()
        rule.waitForIdle()

        val cm = ApplicationProvider.getApplicationContext<Context>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        assertNotNull(clip)
        assertEquals(expected, clip!!.getItemAt(0).text.toString())
        assertEquals("text/plain", clip.description.getMimeType(0))
        assertEquals(1, copied)
    }

    @Test
    fun copy_usesTheCallersPlainTextWhenGiven() {
        rule.setContent { LabToolsTheme { ProtocolCard(steps, plainText = "Custom\n1. Step") } }
        rule.onNodeWithTag("protocolCopy").performClick()
        rule.waitForIdle()
        val cm = ApplicationProvider.getApplicationContext<Context>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("Custom\n1. Step", cm.primaryClip!!.getItemAt(0).text.toString())
    }

    @Test
    fun share_opensAPlainTextChooser() {
        rule.setContent { LabToolsTheme { ProtocolCard(steps, title = "Working dilution") } }
        rule.onNodeWithTag("protocolShare").performClick()
        rule.waitForIdle()

        val started = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>()).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
        @Suppress("DEPRECATION")
        val send = started.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals(expected, send.getStringExtra(Intent.EXTRA_TEXT))
        assertTrue(send.getStringExtra(Intent.EXTRA_SUBJECT)!!.contains("Working dilution"))
    }
}
