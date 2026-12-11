package com.example.cellaliquot.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cellaliquot.AliquotViewModel
import com.example.cellaliquot.ui.AliquotApp
import com.example.cellaliquot.ui.ContactSheetTheme
import com.example.labtools.core.ui.KickerRow
import com.example.labtools.core.ui.LocalSheet
import com.example.labtools.core.ui.TextAction
import com.example.labtools.feature.cells.DoublingTimeRoute
import com.example.labtools.feature.cells.PassageRoute
import com.example.labtools.feature.cells.SeedingRoute
import com.example.labtools.feature.cells.SplitRoute
import com.example.labtools.feature.compounds.CompoundLibraryRoute
import com.example.labtools.feature.compounds.StockMakerRoute
import com.example.labtools.feature.compounds.WorkingDilutionRoute
import com.example.labtools.feature.protein.LoadingRoute
import com.example.labtools.feature.protein.ProteinAssayRoute
import com.example.labtools.feature.protein.ProteinViewModel
import com.example.labtools.feature.western.AntibodyRoute
import com.example.labtools.feature.western.BufferRoute
import kotlin.math.round

/**
 * The whole app: home grid, the tools, settings and the log, on a hand-rolled
 * back stack ([ShellViewModel]). Wrap it in `LabToolsTheme`.
 *
 * Both protein screens share one [ProteinViewModel], held at the activity so
 * the assay's samples are still there when Loading opens.
 */
@Composable
fun LabToolsApp(container: AppContainer) {
    val shell: ShellViewModel = viewModel(factory = viewModelFactory { initializer { ShellViewModel(container) } })
    val protein: ProteinViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProteinViewModel(container.db.assayRunDao(), container.db.plateTemplateDao(), container.settings)
            }
        },
    )
    val stack by shell.stack.collectAsStateWithLifecycle()
    val favourites by shell.favourites.collectAsStateWithLifecycle()
    val message by shell.message.collectAsStateWithLifecycle()
    val entry = stack.last()
    val c = LocalSheet.current
    val snackbar = remember { SnackbarHostState() }

    BackHandler(enabled = stack.size > 1) { shell.pop() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            shell.consumeMessage()
        }
    }

    fun deliver(h: ResultHandoff) {
        // Loading reads the shared ProteinViewModel, so the samples go in now.
        if (h is ResultHandoff.ToLoading) protein.replaceLoadingSamples(h.samples)
        shell.deliver(h)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        // Each entry has its own ViewModel owner, so a tool opened from a handoff starts fresh and prefilled.
        CompositionLocalProvider(LocalViewModelStoreOwner provides shell.ownerFor(entry.id)) {
            if (entry.destination == Destination.Home) {
                HomeScreen(
                    favourites = favourites,
                    onOpen = { shell.push(it.destination) },
                    onToggleFavourite = shell::toggleFavourite,
                    onOpenLog = { shell.push(Destination.Log) },
                    onOpenSettings = { shell.push(Destination.Settings) },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    KickerRow(titleFor(entry.destination), Modifier.padding(horizontal = 20.dp)) {
                        TextAction("Home", { shell.goHome() }, Modifier.testTag("navHome"))
                        TextAction("Back", { shell.pop() }, Modifier.testTag("navBack"))
                    }
                    val bottom = if (entry.destination == Destination.Aliquot) Modifier
                    else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    Box(Modifier.weight(1f).then(bottom)) {
                        Content(entry, container, shell, protein, ::deliver)
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) { data ->
            Snackbar(data, shape = RectangleShape, containerColor = c.ink, contentColor = c.ground)
        }
    }
}

@Composable
private fun Content(
    entry: Entry,
    container: AppContainer,
    shell: ShellViewModel,
    protein: ProteinViewModel,
    deliver: (ResultHandoff) -> Unit,
) {
    val db = container.db
    val save = shell::saveToLog
    when (entry.destination) {
        Destination.Home -> Unit
        Destination.Seeding -> {
            val h = entry.handoff as? ResultHandoff.ToSeeding
            SeedingRoute(
                db.vesselDao(), db.cellLineDao(), container.settings,
                initialStockConc = h?.stockConc,
                initialViabilityPct = h?.viabilityPct,
                initialCellsPerWell = h?.cellsPerVessel,
                onSaveToLog = save,
            )
        }
        Destination.Split -> SplitRoute(db.vesselDao(), onSaveToLog = save)
        Destination.Passage -> PassageRoute(
            db.vesselDao(), db.cellLineDao(),
            onUseInSeeding = { n0 -> deliver(ResultHandoff.ToSeeding(cellsPerVessel = n0)) },
            onSaveToLog = save,
        )
        Destination.DoublingTime -> DoublingTimeRoute(db.cellLineDao(), onSaveToLog = save)
        Destination.StockMaker -> StockMakerRoute(
            db.compoundDao(),
            onUseInWorkingDilution = { id, mm -> deliver(ResultHandoff.ToWorkingDilution(id, mm)) },
            onSaveToLog = save,
        )
        Destination.WorkingDilution -> {
            val h = entry.handoff as? ResultHandoff.ToWorkingDilution
            WorkingDilutionRoute(
                db.compoundDao(), container.settings,
                initialCompoundId = h?.compoundId,
                initialStockConcMm = h?.stockConcMm,
                onSaveToLog = save,
            )
        }
        Destination.CompoundLibrary -> CompoundLibraryRoute(db.compoundDao())
        Destination.ProteinAssay -> ProteinAssayRoute(
            protein,
            onSendToLoading = { samples -> deliver(ResultHandoff.ToLoading(samples)) },
            onSaveToLog = save,
        )
        // The handoff already went into the shared ViewModel; passing it again would overwrite later edits on rotation.
        Destination.Loading -> LoadingRoute(protein, onSaveToLog = save)
        Destination.Antibody -> AntibodyRoute(db.antibodyDao(), container.settings, onSaveToLog = save)
        Destination.Buffer -> BufferRoute(db.bufferRecipeDao(), onSaveToLog = save)
        Destination.Aliquot -> {
            val vm: AliquotViewModel = viewModel(
                factory = viewModelFactory { initializer { AliquotViewModel(container.aliquotStore) } },
            )
            ContactSheetTheme {
                AliquotApp(
                    vm,
                    onUseInSeeding = { cs, viability ->
                        deliver(ResultHandoff.ToSeeding(stockConc = cs, viabilityPct = viability?.let { round(it * 1e8) / 1e6 }))
                    },
                    onSaveToLog = save,
                )
            }
        }
        Destination.Settings -> {
            val vm: GlobalSettingsViewModel = viewModel(
                factory = viewModelFactory { initializer { GlobalSettingsViewModel(container.settings) } },
            )
            GlobalSettingsScreen(vm)
        }
        Destination.Log -> {
            val vm: LogViewModel = viewModel(
                factory = viewModelFactory { initializer { LogViewModel(db.logEntryDao()) } },
            )
            LogScreen(vm)
        }
    }
}
