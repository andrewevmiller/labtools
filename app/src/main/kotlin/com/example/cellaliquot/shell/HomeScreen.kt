package com.example.cellaliquot.shell

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TextAction

/**
 * The home grid: a Favourites section (when any tool is starred), then the four
 * groups. Within a group, starred tools come first. Test tags: `tool_<id>`,
 * `fav_<id>` and `favstar_<id>` (the Favourites section), `star_<id>`, `openLog`, `openSettings`.
 */
@Composable
fun HomeScreen(
    favourites: Set<String>,
    onOpen: (Tool) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onOpenLog: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalSheet.current
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow("LabTools") {
            TextAction("Log", onOpenLog, Modifier.testTag("openLog"))
            TextAction("Settings", onOpenSettings, Modifier.testTag("openSettings"))
        }
        val starred = orderTools(AllTools, favourites).filter { it.id in favourites }
        if (starred.isNotEmpty()) {
            Section("Favourites", starred, favourites, "fav_", onOpen, onToggleFavourite, Modifier.testTag("favourites"), starPrefix = "favstar_")
        }
        ToolGroup.entries.forEach { group ->
            val tools = orderTools(AllTools.filter { it.group == group }, favourites)
            if (tools.isNotEmpty()) {
                Section(group.title, tools, favourites, "tool_", onOpen, onToggleFavourite)
            }
        }
        ScreenPlacemat(seed = 21)
    }
}

@Composable
private fun Section(
    title: String,
    tools: List<Tool>,
    favourites: Set<String>,
    tagPrefix: String,
    onOpen: (Tool) -> Unit,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier,
    starPrefix: String = "star_",
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KickerRow(title)
        tools.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { t ->
                    ToolCard(t, t.id in favourites, tagPrefix, starPrefix, onOpen, onToggleFavourite, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ToolCard(
    tool: Tool,
    starred: Boolean,
    tagPrefix: String,
    starPrefix: String,
    onOpen: (Tool) -> Unit,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalSheet.current
    Column(
        modifier
            .heightIn(min = 96.dp)
            .border(Hairline, c.hairline)
            .clickable(role = Role.Button) { onOpen(tool) }
            .padding(start = 12.dp, top = 4.dp, bottom = 10.dp)
            .testTag(tagPrefix + tool.id),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                tool.title, style = SheetType.body.copy(fontFamily = com.example.labtools.core.ui.HeadingFamily, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                color = c.ink, modifier = Modifier.weight(1f).padding(top = 10.dp),
            )
            Box(
                Modifier.size(MinTouch)
                    .clickable(role = Role.Button) { onToggleFavourite(tool.id) }
                    .semantics {
                        contentDescription = if (starred) "Remove ${tool.title} from favourites" else "Add ${tool.title} to favourites"
                    }
                    .testTag(starPrefix + tool.id),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (starred) "★" else "☆", style = SheetType.heading, color = c.ink)
            }
        }
        Text(tool.blurb, style = SheetType.caption, color = c.inkMuted, modifier = Modifier.padding(end = 12.dp))
    }
}
