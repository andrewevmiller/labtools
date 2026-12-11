package com.example.cellaliquot.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cellaliquot.AliquotViewModel
import com.example.cellaliquot.Screen
import com.example.cellaliquot.calc.protocolText

/** Root composable: reads the ViewModel's single state and routes to a screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AliquotApp(
    viewModel: AliquotViewModel,
    /** Stock concentration (cells/mL) and viability (fraction, if given) for the Seeding tool. */
    onUseInSeeding: ((stockConc: Double, viability: Double?) -> Unit)? = null,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val c = LocalSheet.current
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var askPresetName by rememberSaveable { mutableStateOf(false) }
    // The big label hides while the keyboard is up so fields keep the room.
    val showLabel = !WindowInsets.isImeVisible

    BackHandler(enabled = state.screen != Screen.INPUT) {
        viewModel.navigate(Screen.INPUT)
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .imePadding()
    ) {
        when (state.screen) {
            Screen.INPUT -> InputScreen(
                form = state.form,
                errors = state.errors,
                presets = state.presets,
                onChange = viewModel::updateForm,
                onStockUnit = viewModel::setStockUnit,
                onAliquotUnit = viewModel::setAliquotUnit,
                onPreset = viewModel::applyPreset,
                onCalculate = viewModel::calculate,
                onSettings = { viewModel.navigate(Screen.SETTINGS) },
                showLabel = showLabel
            )

            Screen.RESULTS -> state.result?.let { r ->
                val text = protocolText(r.plan, r.input, r.options)
                ResultsScreen(
                    result = r,
                    onEdit = { viewModel.navigate(Screen.INPUT) },
                    onCopy = {
                        copyToClipboard(context, text)
                        // Android 13+ shows its own copy confirmation.
                        if (android.os.Build.VERSION.SDK_INT < 33) viewModel.showMessage("Protocol copied")
                    },
                    onShare = { share(context, text) },
                    onSavePreset = { askPresetName = true },
                    showLabel = showLabel,
                    onUseInSeeding = onUseInSeeding?.let { cb -> { cb(r.input.stockConc, r.input.viability) } },
                    onSaveToLog = onSaveToLog?.let { cb ->
                        {
                            cb(
                                "Cell aliquot",
                                com.example.labtools.data.logInputsJson(
                                    "stockConcCellsPerMl" to r.input.stockConc,
                                    "stockVolMl" to r.input.stockVolMl,
                                    "targetConcCellsPerMl" to r.input.targetConc,
                                    "aliquotVolMl" to r.input.aliquotVolMl,
                                    "nRequested" to r.input.nRequested,
                                    "overage" to r.input.overage,
                                    "viability" to r.input.viability,
                                    "spinLoss" to r.input.spinLoss
                                ),
                                text
                            )
                        }
                    }
                )
            } ?: LaunchedEffect(Unit) { viewModel.navigate(Screen.INPUT) }

            Screen.SETTINGS -> SettingsScreen(
                settings = state.settings,
                presets = state.presets,
                onSave = viewModel::saveSettings,
                onBack = { viewModel.navigate(Screen.INPUT) },
                onDeletePreset = viewModel::deletePreset,
                showLabel = showLabel
            )
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) { data ->
            Snackbar(data, shape = RectangleShape, containerColor = c.ink, contentColor = c.ground)
        }
    }

    if (askPresetName) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askPresetName = false },
            shape = RectangleShape,
            containerColor = c.ground,
            modifier = Modifier.border(Hairline, c.hairline),
            title = { Text("Save preset", style = SheetType.heading.copy(fontSize = SheetType.figure.fontSize), color = c.ink) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("Saves the target concentration and aliquot volume. Name it after the cell line.", style = SheetType.caption, color = c.inkMuted)
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                    SheetField(
                        name, { name = it }, Modifier.fillMaxWidth().testTag("presetName"),
                        keyboardType = KeyboardType.Text, description = "Preset name", placeholder = "e.g. HEK293"
                    )
                }
            },
            confirmButton = {
                TextAction("Save", {
                    viewModel.savePreset(name)
                    askPresetName = false
                    name = ""
                }, Modifier.testTag("confirmPreset"))
            },
            dismissButton = { TextAction("Cancel", { askPresetName = false }) }
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Aliquot protocol", text))
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Cell aliquot protocol")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share protocol"))
}
