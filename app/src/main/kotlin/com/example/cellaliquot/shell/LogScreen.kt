package com.example.cellaliquot.shell

import com.example.labtools.core.ui.ScreenPlacemat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.TextAction
import com.example.labtools.data.LogEntryDao
import com.example.labtools.data.LogEntryEntity
import com.example.labtools.data.formatLogDate
import com.example.labtools.data.logToCsv
import com.example.labtools.data.logToText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The experiment log (spec §4.2): newest first, one entry open at a time, delete, export. */
class LogViewModel(private val dao: LogEntryDao) : ViewModel() {
    /** Newest first. */
    val entries: StateFlow<List<LogEntryEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedId = MutableStateFlow<Long?>(null)
    val selectedId: StateFlow<Long?> = _selectedId.asStateFlow()

    fun select(id: Long?) {
        _selectedId.value = id
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
            if (_selectedId.value == id) _selectedId.value = null
        }
    }

    /** The whole log as CSV, oldest first. */
    suspend fun exportCsv(): String = logToCsv(dao.getAllChronological())

    /** The whole log as plain text, oldest first. */
    suspend fun exportText(): String = logToText(dao.getAllChronological())
}

@Composable
fun LogScreen(vm: LogViewModel, modifier: Modifier = Modifier) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val selected = entries.firstOrNull { it.id == selectedId }
    BackHandler(enabled = selected != null) { vm.select(null) }
    if (selected != null) LogDetail(selected, vm, modifier) else LogList(entries, vm, modifier)
}

@Composable
private fun LogList(entries: List<LogEntryEntity>, vm: LogViewModel, modifier: Modifier) {
    val c = LocalSheet.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow("Experiment log")
        if (entries.isEmpty()) {
            Text(
                "Nothing saved yet. Use Save to log on a tool's result.",
                style = SheetType.body, color = c.inkMuted, modifier = Modifier.testTag("logEmpty"),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineButton(
                    "Export CSV",
                    { scope.launch { shareFile(context, "labtools-log.csv", "text/csv", vm.exportCsv(), "LabTools log") } },
                    Modifier.weight(1f).testTag("exportCsv"),
                )
                OutlineButton(
                    "Export text",
                    { scope.launch { shareText(context, vm.exportText(), "LabTools log") } },
                    Modifier.weight(1f).testTag("exportText"),
                )
            }
            entries.forEach { e ->
                Column(
                    Modifier.fillMaxWidth().heightIn(min = MinTouch)
                        .border(Hairline, c.hairline)
                        .clickable(role = Role.Button) { vm.select(e.id) }
                        .padding(12.dp)
                        .testTag("log_${e.id}"),
                ) {
                    Text(e.tool, style = SheetType.body, color = c.ink)
                    Text(formatLogDate(e.dateMillis), style = SheetType.caption, color = c.inkMuted)
                }
            }
        }
        ScreenPlacemat(seed = 29)
    }
}

@Composable
private fun LogDetail(entry: LogEntryEntity, vm: LogViewModel, modifier: Modifier) {
    val c = LocalSheet.current
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow(entry.tool) { TextAction("All entries", { vm.select(null) }, Modifier.testTag("logBack")) }
        Text(formatLogDate(entry.dateMillis), style = SheetType.caption, color = c.inkMuted, modifier = Modifier.testTag("logDate"))
        Text("Inputs", style = SheetType.kicker, color = c.inkMuted)
        Text(entry.inputsJson, style = SheetType.caption, color = c.ink, modifier = Modifier.testTag("logInputs"))
        Text("Protocol", style = SheetType.kicker, color = c.inkMuted)
        Text(entry.protocolText, style = SheetType.body, color = c.ink, modifier = Modifier.testTag("logProtocol"))
        OutlineButton("Delete entry", { confirm = true }, Modifier.fillMaxWidth().testTag("deleteLogEntry"))
        ScreenPlacemat(seed = 31)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this entry?") },
            text = { Text("It is removed from the log and from later exports. This cannot be undone.") },
            confirmButton = {
                TextAction("Delete", { confirm = false; vm.delete(entry.id) }, Modifier.testTag("confirmDeleteLog"))
            },
            dismissButton = { TextAction("Cancel", { confirm = false }) },
        )
    }
}
