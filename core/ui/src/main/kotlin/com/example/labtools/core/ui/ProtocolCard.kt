package com.example.labtools.core.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** A run of step text. [bold] marks the amounts the eye should land on; it never reaches the plain text. */
@Immutable
data class StepPart(val text: String, val bold: Boolean = false)

/** One numbered protocol step, made of plain and bold parts. */
@Immutable
data class ProtocolStep(val parts: List<StepPart>) {
    constructor(vararg parts: StepPart) : this(parts.toList())

    /** The step as plain text, without any markup. */
    val text: String get() = parts.joinToString("") { it.text }

    companion object {
        /** A step with no bold parts. */
        fun plain(text: String): ProtocolStep = ProtocolStep(StepPart(text))
    }
}

/** Shorthand for a plain [StepPart]. */
fun plain(text: String): StepPart = StepPart(text)

/** Shorthand for a bold [StepPart]. */
fun bold(text: String): StepPart = StepPart(text, bold = true)

/** The step's parts as styled text, with bold parts in bold. */
fun ProtocolStep.toAnnotated(): AnnotatedString = buildAnnotatedString {
    for (p in parts) {
        if (p.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.text) } else append(p.text)
    }
}

/**
 * The protocol as plain text for an ELN: the title (if any), a blank line,
 * then "1. …", "2. …" one per line. No markup of any kind.
 */
fun protocolPlainText(steps: List<ProtocolStep>, title: String? = null): String = buildString {
    if (!title.isNullOrBlank()) {
        append(title)
        append("\n\n")
    }
    steps.forEachIndexed { i, s ->
        if (i > 0) append('\n')
        append(i + 1)
        append(". ")
        append(s.text)
    }
}

/** Puts [text] on the system clipboard as plain text. */
fun copyPlainText(context: Context, text: String, label: String = "Protocol") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/** Opens the system share sheet with [text] as plain text. */
fun sharePlainText(context: Context, text: String, subject: String? = null, chooserTitle: String = "Share protocol") {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, chooserTitle)
    // Outside an Activity (e.g. an application context) a new task is required.
    if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        // No app can receive text; nothing to do.
    }
}

/**
 * Numbered plain-language steps with Copy and Share (spec §0.2).
 *
 * Copy puts [plainText] on the clipboard; Share opens a plain-text chooser.
 * By default [plainText] is [protocolPlainText] of [steps] and [title], so
 * what is pasted into an ELN is plain text with no markup. Pass your own
 * [plainText] to add inputs or a summary above the steps.
 *
 * [onCopied] runs after a copy (e.g. to show a snackbar below Android 13,
 * which shows its own confirmation from 13 on).
 *
 * Test tags: `protocol`, `protocolStep_<n>` (from 1), `protocolCopy`, `protocolShare`.
 */
@Composable
fun ProtocolCard(
    steps: List<ProtocolStep>,
    modifier: Modifier = Modifier,
    title: String = "Protocol",
    plainText: String = protocolPlainText(steps, title),
    onCopied: () -> Unit = {}
) {
    val c = LocalSheet.current
    val context = LocalContext.current
    Column(modifier.testTag("protocol"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldLabel(title)
        steps.forEachIndexed { i, step ->
            Row(Modifier.testTag("protocolStep_${i + 1}"), verticalAlignment = Alignment.Top) {
                IndexChip(i + 1, Modifier.padding(top = 1.dp))
                Spacer(Modifier.width(12.dp))
                Text(step.toAnnotated(), style = SheetType.body, color = c.ink)
            }
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                "Copy", {
                    copyPlainText(context, plainText, title)
                    onCopied()
                },
                Modifier.weight(1f).testTag("protocolCopy")
            )
            OutlineButton(
                "Share", { sharePlainText(context, plainText, subject = title) },
                Modifier.weight(1f).testTag("protocolShare")
            )
        }
    }
}

internal val SampleSteps = listOf(
    ProtocolStep(plain("Thaw the stock and mix by pipetting.")),
    ProtocolStep(plain("Add "), bold("37.5 µL"), plain(" of stock to "), bold("962.5 µL"), plain(" of medium.")),
    ProtocolStep(plain("Dispense "), bold("100 µL"), plain(" per well into "), bold("8 wells"), plain("."))
)

@Preview(name = "ProtocolCard", widthDp = 360)
@Composable
private fun ProtocolCardPreview() {
    PreviewSheet { ProtocolCard(SampleSteps, title = "Working dilution") }
}

@Preview(name = "ProtocolCard dark", widthDp = 360)
@Composable
private fun ProtocolCardDarkPreview() {
    PreviewSheet(dark = true) { ProtocolCard(SampleSteps) }
}
