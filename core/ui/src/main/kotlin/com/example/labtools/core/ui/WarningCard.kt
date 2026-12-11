package com.example.labtools.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Highlighted warnings (spec §0.2): frame-empty plate, hairline frame, a red
 * marker before the [title] kicker, then one line per warning. Renders nothing
 * at all when [warnings] is empty.
 *
 * Test tags: `warnings` (the card), `warning_<n>` (each line, from 0).
 */
@Composable
fun WarningCard(warnings: List<String>, modifier: Modifier = Modifier, title: String = "Check") {
    if (warnings.isEmpty()) return
    val c = LocalSheet.current
    Column(
        modifier.fillMaxWidth().background(c.frameEmpty).border(Hairline, c.hairline).padding(14.dp).testTag("warnings"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.5.dp).background(c.red))
            Spacer(Modifier.width(12.dp))
            Text(title.kickerCase(), style = SheetType.section, color = c.ink, modifier = Modifier.semantics { heading() })
        }
        warnings.forEachIndexed { i, w ->
            Text(
                w, style = SheetType.caption.copy(fontSize = 15.sp, lineHeight = 20.sp), color = c.ink,
                modifier = Modifier.testTag("warning_$i")
            )
        }
    }
}

@Preview(name = "WarningCard", widthDp = 360)
@Composable
private fun WarningCardPreview() {
    PreviewSheet {
        WarningCard(
            listOf(
                "V1 (0.8 µL) is below the minimum pipetting volume (2 µL). Use an intermediate dilution.",
                "DMSO in the well is 0.25 %, above the 0.1 % limit."
            )
        )
    }
}

@Preview(name = "WarningCard dark", widthDp = 360)
@Composable
private fun WarningCardDarkPreview() {
    PreviewSheet(dark = true) { WarningCard(listOf("Only 1 standard has OD readings.")) }
}
