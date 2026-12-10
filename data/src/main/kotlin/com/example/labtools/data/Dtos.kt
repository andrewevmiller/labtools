package com.example.labtools.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * Serializable mirrors of the calc types that are stored as JSON inside a
 * Room column (plates, recipe components, assay inputs). The calc modules
 * carry no serialization annotations, so every stored shape is defined here
 * and mapped to and from the calc types in Mappers.kt.
 *
 * These shapes are a storage format: renaming a property or a @SerialName
 * breaks rows already on the device. Add new properties with a default value.
 */

/** The JSON settings every stored column uses. */
internal val StorageJson: Json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
    // An OD or a volume may be NaN or infinite if the user typed one in; keep it.
    allowSpecialFloatingPointValues = true
}

// ---------------------------------------------------------------------------
// Western: buffer recipes and antibodies
// ---------------------------------------------------------------------------

/** One buffer component. The `type` discriminator names the kind. */
@Serializable
sealed class BufferComponentDto {
    abstract val name: String

    @Serializable
    @SerialName("molar")
    data class Molar(override val name: String, val mM: Double, val mwGPerMol: Double) : BufferComponentDto()

    @Serializable
    @SerialName("percent_wv")
    data class PercentWV(override val name: String, val pct: Double) : BufferComponentDto()

    @Serializable
    @SerialName("percent_vv")
    data class PercentVV(override val name: String, val pct: Double) : BufferComponentDto()

    @Serializable
    @SerialName("from_stock")
    data class FromStock(override val name: String, val stockX: Double, val finalX: Double = 1.0) : BufferComponentDto()
}

/** An antibody's saved dilution (spec §3.3 modes). */
@Serializable
sealed class AntibodyDilutionDto {
    /** 1:N. */
    @Serializable
    @SerialName("ratio")
    data class Ratio(val n: Double) : AntibodyDilutionDto()

    /** Stock mg/mL → target µg/mL. */
    @Serializable
    @SerialName("concentration")
    data class Concentration(val stockMgPerMl: Double, val targetUgPerMl: Double) : AntibodyDilutionDto()
}

// ---------------------------------------------------------------------------
// Protein assay
// ---------------------------------------------------------------------------

@Serializable
data class WellDto(
    /** "A"–"H" (a one-letter string, so the JSON stays readable). */
    val row: String,
    val col: Int,
    val label: String? = null,
    val od: Double? = null,
    val excluded: Boolean = false,
    val empty: Boolean = false
)

/** 96 wells, A1 … H12. */
@Serializable
data class PlateDto(val wells: List<WellDto>)

/** A plate template: labels and flags only, no ODs. */
@Serializable
data class WellLayoutDto(
    val row: String,
    val col: Int,
    val label: String? = null,
    val excluded: Boolean = false,
    val empty: Boolean = false
)

@Serializable
data class PlateLayoutDto(val wells: List<WellLayoutDto>)

@Serializable
data class StandardDto(val id: String, val bsaVolUl: Double?, val waterVolUl: Double?)

@Serializable
data class SampleDto(val name: String, val gel: Int? = null)

@Serializable
data class AssaySettingsDto(
    val experimentName: String,
    val reagentVolPerWellMl: Double,
    val bsaSourceConcUgPerUl: Double?,
    val loadVolUl: Double,
    val flagBelowUgPerUl: Double,
    val flagAboveUgPerUl: Double,
    val initialSampleVolUl: Double,
    val waterAddedUl: Double
)

@Serializable
data class AssayInputDto(
    val plate: PlateDto,
    val standards: List<StandardDto>,
    val samples: List<SampleDto>,
    val settings: AssaySettingsDto
)

@Serializable
data class LoadingSettingsDto(
    val targetUg: Double,
    val replicates: Int,
    val finalVolUl: Double,
    val ldsUl: Double,
    val reducingAgentUl: Double,
    val availableLysateUl: Double?,
    val adjustToLowest: Boolean,
    val minPipetteUl: Double
)

/** One sample's line in a saved run's result summary. */
@Serializable
data class SampleSummaryDto(
    val name: String,
    val gel: Int? = null,
    /** Usable wells. */
    val n: Int,
    val ugPerUl: Double? = null,
    /** "OK", "Below 1", … exactly as the assay reported it. */
    val flag: String
)

/**
 * What a saved assay run shows in a list without recalculating. The full
 * result is `analyzeAssay(run.input)`: the input is stored whole, so the
 * calculation can always be rerun.
 */
@Serializable
data class AssayResultSummaryDto(
    /** The status banner text, exactly. */
    val statusText: String,
    val ready: Boolean,
    val r: Double? = null,
    val r2: Double? = null,
    val slope: Double? = null,
    val intercept: Double? = null,
    val standardsUsed: Int,
    val blankOd: Double,
    val dilutionFactor: Double,
    val samples: List<SampleSummaryDto>
)
