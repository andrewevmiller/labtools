package com.example.labtools.data

import com.example.labtools.calc.cells.CellLine
import com.example.labtools.calc.cells.Vessel
import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.protein.AssayInput
import com.example.labtools.calc.protein.AssayResult
import com.example.labtools.calc.protein.AssaySettings
import com.example.labtools.calc.protein.AssayStatus
import com.example.labtools.calc.protein.LoadingSettings
import com.example.labtools.calc.protein.Plate
import com.example.labtools.calc.protein.Sample
import com.example.labtools.calc.protein.Standard
import com.example.labtools.calc.protein.Well
import com.example.labtools.calc.western.AntibodyMode
import com.example.labtools.calc.western.BufferComponent
import com.example.labtools.calc.western.BufferRecipe

/*
 * Mappers between the stored shapes (entities and DTOs) and the calc types.
 * Every pair round-trips: x.toDto().toCalc() == x. Entity → calc drops the
 * storage-only fields (id, notes, isDefault, …); calc → entity takes them as
 * parameters.
 */

// ---------------------------------------------------------------------------
// Cells
// ---------------------------------------------------------------------------

fun CellLineEntity.toCellLine(): CellLine = CellLine(
    name = name,
    doublingTimeH = doublingTimeH,
    lagH = lagH,
    confluentDensityPerCm2 = confluentDensityPerCm2,
    minSeedingDensityPerCm2 = minSeedingDensityPerCm2
)

fun CellLine.toEntity(id: Long = 0, notes: String = ""): CellLineEntity = CellLineEntity(
    id = id,
    name = name,
    doublingTimeH = doublingTimeH,
    lagH = lagH,
    confluentDensityPerCm2 = confluentDensityPerCm2,
    minSeedingDensityPerCm2 = minSeedingDensityPerCm2,
    notes = notes
)

fun VesselEntity.toVessel(): Vessel = Vessel(name = name, areaCm2 = areaCm2, workingVolMl = workingVolMl)

fun Vessel.toEntity(id: Long = 0, sortOrder: Int = 0, note: String = ""): VesselEntity = VesselEntity(
    id = id,
    name = name,
    areaCm2 = areaCm2,
    workingVolMl = workingVolMl,
    isDefault = false,
    note = note,
    sortOrder = sortOrder,
    seedKey = null
)

// ---------------------------------------------------------------------------
// Compounds
// ---------------------------------------------------------------------------

fun Conc.toStored(): StoredConc = StoredConc(value, unit.name)

/** Null if the stored unit name is not a [ConcUnit] (a corrupt or future row). */
fun StoredConc.toConc(): Conc? = ConcUnit.entries.firstOrNull { it.name == unit }?.let { Conc(value, it) }

/** The compound's max aqueous concentration as the C1V1 input takes it. */
fun CompoundEntity.maxAqueousConcOrNull(): Conc? = maxAqueousConc?.toConc()

// ---------------------------------------------------------------------------
// Western
// ---------------------------------------------------------------------------

fun BufferComponent.toDto(): BufferComponentDto = when (this) {
    is BufferComponent.Molar -> BufferComponentDto.Molar(name, mM, mwGPerMol)
    is BufferComponent.PercentWV -> BufferComponentDto.PercentWV(name, pct)
    is BufferComponent.PercentVV -> BufferComponentDto.PercentVV(name, pct)
    is BufferComponent.FromStock -> BufferComponentDto.FromStock(name, stockX, finalX)
}

fun BufferComponentDto.toBufferComponent(): BufferComponent = when (this) {
    is BufferComponentDto.Molar -> BufferComponent.Molar(name, mM, mwGPerMol)
    is BufferComponentDto.PercentWV -> BufferComponent.PercentWV(name, pct)
    is BufferComponentDto.PercentVV -> BufferComponent.PercentVV(name, pct)
    is BufferComponentDto.FromStock -> BufferComponent.FromStock(name, stockX, finalX)
}

fun BufferRecipeEntity.toBufferRecipe(): BufferRecipe = BufferRecipe(name, components.map { it.toBufferComponent() })

fun BufferRecipe.toEntity(id: Long = 0, note: String = ""): BufferRecipeEntity = BufferRecipeEntity(
    id = id,
    name = name,
    components = components.map { it.toDto() },
    note = note
)

fun AntibodyMode.toDto(): AntibodyDilutionDto = when (this) {
    is AntibodyMode.Ratio -> AntibodyDilutionDto.Ratio(n)
    is AntibodyMode.Concentration -> AntibodyDilutionDto.Concentration(stockMgPerMl, targetUgPerMl)
}

fun AntibodyDilutionDto.toAntibodyMode(): AntibodyMode = when (this) {
    is AntibodyDilutionDto.Ratio -> AntibodyMode.Ratio(n)
    is AntibodyDilutionDto.Concentration -> AntibodyMode.Concentration(stockMgPerMl, targetUgPerMl)
}

// ---------------------------------------------------------------------------
// Protein assay
// ---------------------------------------------------------------------------

fun Well.toDto(): WellDto = WellDto(row.toString(), col, label, od, excluded, empty)

fun WellDto.toWell(): Well = Well(rowChar(row), col, label, od, excluded, empty)

fun Plate.toDto(): PlateDto = PlateDto(wells.map { it.toDto() })

/** Throws IllegalArgumentException if the stored plate does not have 96 wells. */
fun PlateDto.toPlate(): Plate = Plate(wells.map { it.toWell() })

/** The template part of a plate: labels and flags, ODs dropped. */
fun Plate.toLayoutDto(): PlateLayoutDto =
    PlateLayoutDto(wells.map { WellLayoutDto(it.row.toString(), it.col, it.label, it.excluded, it.empty) })

/** A plate with this layout and no ODs. */
fun PlateLayoutDto.toPlate(): Plate =
    Plate(wells.map { Well(rowChar(it.row), it.col, it.label, od = null, excluded = it.excluded, empty = it.empty) })

fun PlateTemplateEntity.toPlate(): Plate = layout.toPlate()

fun Plate.toTemplateEntity(name: String, id: Long = 0, note: String = ""): PlateTemplateEntity =
    PlateTemplateEntity(id = id, name = name, layout = toLayoutDto(), note = note)

fun Standard.toDto(): StandardDto = StandardDto(id, bsaVolUl, waterVolUl)

fun StandardDto.toStandard(): Standard = Standard(id, bsaVolUl, waterVolUl)

fun Sample.toDto(): SampleDto = SampleDto(name, gel)

fun SampleDto.toSample(): Sample = Sample(name, gel)

fun AssaySettings.toDto(): AssaySettingsDto = AssaySettingsDto(
    experimentName = experimentName,
    reagentVolPerWellMl = reagentVolPerWellMl,
    bsaSourceConcUgPerUl = bsaSourceConcUgPerUl,
    loadVolUl = loadVolUl,
    flagBelowUgPerUl = flagBelowUgPerUl,
    flagAboveUgPerUl = flagAboveUgPerUl,
    initialSampleVolUl = initialSampleVolUl,
    waterAddedUl = waterAddedUl
)

fun AssaySettingsDto.toAssaySettings(): AssaySettings = AssaySettings(
    experimentName = experimentName,
    reagentVolPerWellMl = reagentVolPerWellMl,
    bsaSourceConcUgPerUl = bsaSourceConcUgPerUl,
    loadVolUl = loadVolUl,
    flagBelowUgPerUl = flagBelowUgPerUl,
    flagAboveUgPerUl = flagAboveUgPerUl,
    initialSampleVolUl = initialSampleVolUl,
    waterAddedUl = waterAddedUl
)

fun AssayInput.toDto(): AssayInputDto = AssayInputDto(
    plate = plate.toDto(),
    standards = standards.map { it.toDto() },
    samples = samples.map { it.toDto() },
    settings = settings.toDto()
)

fun AssayInputDto.toAssayInput(): AssayInput = AssayInput(
    plate = plate.toPlate(),
    standards = standards.map { it.toStandard() },
    samples = samples.map { it.toSample() },
    settings = settings.toAssaySettings()
)

fun LoadingSettings.toDto(): LoadingSettingsDto = LoadingSettingsDto(
    targetUg = targetUg,
    replicates = replicates,
    finalVolUl = finalVolUl,
    ldsUl = ldsUl,
    reducingAgentUl = reducingAgentUl,
    availableLysateUl = availableLysateUl,
    adjustToLowest = adjustToLowest,
    minPipetteUl = minPipetteUl
)

fun LoadingSettingsDto.toLoadingSettings(): LoadingSettings = LoadingSettings(
    targetUg = targetUg,
    replicates = replicates,
    finalVolUl = finalVolUl,
    ldsUl = ldsUl,
    reducingAgentUl = reducingAgentUl,
    availableLysateUl = availableLysateUl,
    adjustToLowest = adjustToLowest,
    minPipetteUl = minPipetteUl
)

/** The list-view summary of a result. Values are copied, not rounded. */
fun AssayResult.toSummaryDto(): AssayResultSummaryDto = AssayResultSummaryDto(
    statusText = status.text,
    ready = status is AssayStatus.Ready,
    r = fit.r,
    r2 = fit.r2,
    slope = fit.slope,
    intercept = fit.intercept,
    standardsUsed = fit.nUsed,
    blankOd = blankOd,
    dilutionFactor = dilutionFactor,
    samples = samples.map { SampleSummaryDto(it.name, it.gel, it.n, it.ugPerUl, it.flag) }
)

/** A run ready to insert. [result] should be analyzeAssay([input]). */
fun assayRunEntity(
    name: String,
    dateMillis: Long,
    input: AssayInput,
    result: AssayResult,
    loadingSettings: LoadingSettings? = null,
    id: Long = 0
): AssayRunEntity = AssayRunEntity(
    id = id,
    name = name,
    dateMillis = dateMillis,
    input = input.toDto(),
    summary = result.toSummaryDto(),
    loadingSettings = loadingSettings?.toDto()
)

fun AssayRunEntity.toAssayInput(): AssayInput = input.toAssayInput()

private fun rowChar(row: String): Char {
    require(row.length == 1) { "A well row is one letter A–H, got \"$row\"" }
    return row[0]
}
