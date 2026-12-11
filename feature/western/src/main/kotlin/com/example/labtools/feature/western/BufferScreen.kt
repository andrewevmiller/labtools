package com.example.labtools.feature.western

import com.example.labtools.core.ui.ScreenPlacemat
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.VolumeUnit
import com.example.labtools.core.ui.FieldErrorText
import com.example.labtools.core.ui.FieldLabel
import com.example.labtools.core.ui.Hairline
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.MinTouch
import com.example.labtools.core.ui.OutlineButton
import com.example.labtools.core.ui.PrimaryButton
import com.example.labtools.core.ui.ProtocolCard
import com.example.labtools.core.ui.protocolPlainText
import com.example.labtools.data.logInputsJson
import com.example.labtools.core.ui.QuantityField
import com.example.labtools.core.ui.QuantityUnits
import com.example.labtools.core.ui.ResultTable
import com.example.labtools.core.ui.ScreenPadding
import com.example.labtools.core.ui.SectionGap
import com.example.labtools.core.ui.Segmented
import com.example.labtools.core.ui.SheetField
import com.example.labtools.core.ui.SheetType
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.TableCell
import com.example.labtools.core.ui.WarningCard
import com.example.labtools.data.BufferRecipeDao
import com.example.labtools.data.BufferRecipeEntity

private val MolarUnits = QuantityUnits.concentration(QuantityUnits.MOLAR_UNITS)
private val FinalVolUnits = QuantityUnits.volume(listOf(VolumeUnit.ML, VolumeUnit.L))

/**
 * The buffer and recipe scaler (spec §3.4). Wrap it in
 * [com.example.labtools.core.ui.LabToolsTheme] (the app shell does).
 *
 * Test tags: `recipeName`, `addComponent`, `saveRecipe`, `saveAsNew`, `deleteRecipe`,
 * `newRecipe`, `finalVol`, `concentration`, `message`, `warnings`, `resultTable`,
 * and per component row `i` (from 0): `kind<i>_<label>`, `name<i>`, `molar<i>`,
 * `mw<i>`, `pct<i>`, `stockX<i>`, `finalX<i>`, `remove<i>`. Library rows: `recipe_<name>`.
 */
@Composable
fun BufferRoute(
    recipeDao: BufferRecipeDao,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val vm: BufferViewModel = viewModel(
        factory = viewModelFactory { initializer { BufferViewModel(recipeDao) } },
    )
    val state by vm.uiState.collectAsState()
    BufferContent(state, vm, modifier, onSaveToLog)
}

@Composable
internal fun BufferContent(
    state: BufferUiState,
    vm: BufferViewModel,
    modifier: Modifier = Modifier,
    onSaveToLog: ((tool: String, inputsJson: String, protocolText: String) -> Unit)? = null,
) {
    val c = LocalSheet.current
    val ev = state.evaluation
    val editor = state.editor
    Column(
        modifier.fillMaxSize().background(c.ground).verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        KickerRow("Buffer scaler")
        LibrarySection(state, vm)
        RecipeEditor(state, vm)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldLabel("Scale")
            QuantityField(
                "Final volume", editor.finalVol, { vm.setFinalVol(it) }, FinalVolUnits,
                modifier = Modifier.fillMaxWidth(), tag = "finalVol",
            )
            SheetField(
                editor.concText, { vm.setConcentration(it) },
                description = "Concentration factor n times",
                modifier = Modifier.fillMaxWidth().testTag("concentration"),
                isError = ev.scaleErrors.any { it.contains("concentration", ignoreCase = true) },
                placeholder = "1 = as written",
            )
        }
        val problems = ev.recipeErrors + ev.scaleErrors
        if (problems.isNotEmpty()) WarningCard(problems, title = "Fix before scaling")
        ev.scaled?.let { scaled ->
            WarningCard(scaled.warnings)
            ResultTable(
                header = listOf("Component", "Amount"),
                rows = buildList {
                    scaled.components.forEach { comp ->
                        val amount = comp.grams?.let { grams(it) } ?: recipeMillilitres(comp.ml ?: 0.0)
                        add(listOf(TableCell(comp.name), TableCell(amount)))
                    }
                    add(listOf(TableCell("Water"), TableCell(recipeMillilitres(scaled.waterMl))))
                },
            )
            val steps = bufferProtocol(scaled, ev.concentration ?: 1.0)
            val title = "${editor.name.ifBlank { "Buffer" }}: ${recipeMillilitres(scaled.finalVolMl)}"
            ProtocolCard(steps, title = title)
            if (onSaveToLog != null) {
                OutlineButton(
                    "Save to log", {
                        onSaveToLog(
                            "Buffer scaler",
                            logInputsJson(
                                "recipe" to editor.name,
                                "finalVolume" to "${editor.finalVol.text} ${editor.finalVol.unit}",
                                "concentrationX" to editor.concText,
                            ),
                            protocolPlainText(steps, title),
                        )
                    },
                    Modifier.fillMaxWidth().testTag("saveToLog"),
                )
            }
        }
        editor.message?.let { Text(it, style = SheetType.caption, color = c.ink, modifier = Modifier.testTag("message")) }
        ScreenPlacemat(seed = 97)
    }
}

@Composable
private fun LibrarySection(state: BufferUiState, vm: BufferViewModel) {
    val c = LocalSheet.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Library")
        state.recipes.forEach { r ->
            val on = r.id == state.editor.selectedId
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(min = MinTouch)
                    .border(Hairline, c.hairline)
                    .background(if (on) c.frameEmpty else c.ground)
                    .clickable(role = Role.Button) { vm.select(r) }
                    .padding(12.dp)
                    .testTag("recipe_${r.name}"),
            ) {
                Text(r.name, style = SheetType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), color = c.ink)
                if (r.note.isNotBlank()) Text(r.note, style = SheetType.caption, color = c.inkMuted)
            }
        }
        OutlineButton("New recipe", { vm.newRecipe() }, Modifier.fillMaxWidth().testTag("newRecipe"))
    }
}

@Composable
private fun RecipeEditor(state: BufferUiState, vm: BufferViewModel) {
    val editor = state.editor
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FieldLabel("Recipe")
        SheetField(
            editor.name, { vm.setName(it) },
            description = "Recipe name",
            modifier = Modifier.fillMaxWidth().testTag("recipeName"),
            keyboardType = KeyboardType.Text,
            isError = editor.nameError != null,
            placeholder = "Name, for example 10x TBS",
        )
        FieldErrorText(editor.nameError, "error_recipeName")
        editor.components.forEachIndexed { i, draft ->
            ComponentRow(i, draft, vm)
        }
        OutlineButton("Add component", { vm.addComponent() }, Modifier.fillMaxWidth().testTag("addComponent"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Save", { vm.save() }, Modifier.weight(1f).testTag("saveRecipe"))
            OutlineButton("Save as new", { vm.saveAsNew() }, Modifier.weight(1f).testTag("saveAsNew"))
        }
        if (editor.selectedId != null) {
            OutlineButton("Delete recipe", { vm.deleteSelected() }, Modifier.fillMaxWidth().testTag("deleteRecipe"))
        }
    }
}

@Composable
private fun ComponentRow(i: Int, draft: ComponentDraft, vm: BufferViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Segmented(
            options = ComponentKind.entries,
            selected = draft.kind,
            label = { it.label },
            onSelect = { k -> vm.editComponent(draft.key) { copy(kind = k) } },
            tagPrefix = "kind${i}_",
            modifier = Modifier.fillMaxWidth(),
        )
        SheetField(
            draft.name, { t -> vm.editComponent(draft.key) { copy(name = t) } },
            description = "Component ${i + 1} name",
            modifier = Modifier.fillMaxWidth().testTag("name$i"),
            keyboardType = KeyboardType.Text,
            placeholder = "Component name",
        )
        when (draft.kind) {
            ComponentKind.MOLAR -> {
                QuantityField(
                    "Final concentration", draft.molar, { e -> vm.editComponent(draft.key) { copy(molar = e) } },
                    MolarUnits, modifier = Modifier.fillMaxWidth(), tag = "molar$i",
                )
                FieldLabel("Molecular weight (g/mol)")
                SheetField(
                    draft.mw, { t -> vm.editComponent(draft.key) { copy(mw = t) } },
                    description = "Molecular weight of component ${i + 1}",
                    modifier = Modifier.fillMaxWidth().testTag("mw$i"),
                )
            }
            ComponentKind.PERCENT_WV, ComponentKind.PERCENT_VV -> {
                FieldLabel("Final ${draft.kind.label} (%)")
                SheetField(
                    draft.pct, { t -> vm.editComponent(draft.key) { copy(pct = t) } },
                    description = "Percent of component ${i + 1}",
                    modifier = Modifier.fillMaxWidth().testTag("pct$i"),
                )
            }
            ComponentKind.STOCK -> {
                FieldLabel("Stock concentration (×)")
                SheetField(
                    draft.stockX, { t -> vm.editComponent(draft.key) { copy(stockX = t) } },
                    description = "Stock concentration times of component ${i + 1}",
                    modifier = Modifier.fillMaxWidth().testTag("stockX$i"),
                )
                FieldLabel("Final concentration (×)")
                SheetField(
                    draft.finalX, { t -> vm.editComponent(draft.key) { copy(finalX = t) } },
                    description = "Final concentration times of component ${i + 1}",
                    modifier = Modifier.fillMaxWidth().testTag("finalX$i"),
                )
            }
        }
        OutlineButton("Remove", { vm.removeComponent(draft.key) }, Modifier.fillMaxWidth().testTag("remove$i"))
    }
}
