package com.example.cellaliquot.shell

/** Every screen the shell can show. The back stack is a list of these. */
sealed interface Destination {
    data object Home : Destination

    // Cells
    data object Seeding : Destination
    data object Split : Destination
    data object Passage : Destination
    data object DoublingTime : Destination

    // Compounds
    data object StockMaker : Destination
    data object WorkingDilution : Destination
    data object CompoundLibrary : Destination

    // Protein & Western
    data object ProteinAssay : Destination
    data object Loading : Destination
    data object Antibody : Destination
    data object Buffer : Destination

    // Utilities
    data object Aliquot : Destination

    // App
    data object Settings : Destination
    data object Log : Destination
}

/** The four groups on the home screen, in display order. */
enum class ToolGroup(val title: String) {
    CELLS("Cells"),
    COMPOUNDS("Compounds"),
    PROTEIN_WESTERN("Protein & Western"),
    UTILITIES("Utilities"),
}

/** One tool card. [id] is stable: favourites are stored by id. */
data class Tool(
    val id: String,
    val title: String,
    val blurb: String,
    val group: ToolGroup,
    val destination: Destination,
)

/** All tools, in display order. */
val AllTools: List<Tool> = listOf(
    Tool("seeding", "Seeding", "Cells and medium per well", ToolGroup.CELLS, Destination.Seeding),
    Tool("split", "Split", "Transfer volume for a passage", ToolGroup.CELLS, Destination.Split),
    Tool("passage", "Passage planner", "Cells at a given time", ToolGroup.CELLS, Destination.Passage),
    Tool("doubling", "Doubling time", "From two counts", ToolGroup.CELLS, Destination.DoublingTime),
    Tool("stock", "Stock maker", "Mass, volume, concentration", ToolGroup.COMPOUNDS, Destination.StockMaker),
    Tool("dilution", "Working dilution", "C1V1 with vehicle check", ToolGroup.COMPOUNDS, Destination.WorkingDilution),
    Tool("library", "Compound library", "MW, purity, solubility", ToolGroup.COMPOUNDS, Destination.CompoundLibrary),
    Tool("protein", "BSA protein assay", "Standard curve and samples", ToolGroup.PROTEIN_WESTERN, Destination.ProteinAssay),
    Tool("loading", "Loading", "Lysate, buffer and water per lane", ToolGroup.PROTEIN_WESTERN, Destination.Loading),
    Tool("antibody", "Antibody dilution", "Volumes for blots", ToolGroup.PROTEIN_WESTERN, Destination.Antibody),
    Tool("buffer", "Buffer scaler", "Scale a recipe", ToolGroup.PROTEIN_WESTERN, Destination.Buffer),
    Tool("aliquot", "Cell aliquot", "Freezing aliquots from a stock", ToolGroup.UTILITIES, Destination.Aliquot),
)

/** The tool shown for [destination], or null for Home, Settings and Log. */
fun toolFor(destination: Destination): Tool? = AllTools.firstOrNull { it.destination == destination }

/** The title in the bar above a screen. */
fun titleFor(destination: Destination): String = when (destination) {
    Destination.Home -> "LabTools"
    Destination.Settings -> "Settings"
    Destination.Log -> "Experiment log"
    else -> toolFor(destination)?.title ?: "LabTools"
}

/** Starred tools first, each side keeping its catalogue order. */
fun orderTools(tools: List<Tool>, favourites: Set<String>): List<Tool> =
    tools.filter { it.id in favourites } + tools.filter { it.id !in favourites }
