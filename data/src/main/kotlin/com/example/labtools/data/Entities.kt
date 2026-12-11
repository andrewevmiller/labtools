package com.example.labtools.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.labtools.calc.western.BlockingAgent
import kotlinx.serialization.Serializable

/*
 * Room entities (module spec §0.5 libraries, §3.0 saved runs and plate
 * templates, §3.3 saved antibodies, §3.4 recipes, §4.2 experiment log).
 *
 * Units follow the calc modules: a property's suffix gives its unit, and
 * fractions are fractions (purity 1.0 = 100 %). Dates are epoch milliseconds.
 *
 * Seeded rows (vessels, buffer recipes, the default plate template) have isDefault = true, a [SEED_NOTE_VENDOR] or [SEED_NOTE_PROTOCOL]
 * note, and a unique seedKey, so seeding twice inserts nothing new. Rows the
 * user adds have seedKey = null. Every row is editable.
 */

/** Note on every seeded vessel (spec §0.5, U1). */
const val SEED_NOTE_VENDOR = "Editable — verify against your vendor's sheet."

/** Note on every seeded buffer recipe and plate template. */
const val SEED_NOTE_PROTOCOL = "Editable — verify against your lab's protocol."

/** Spec §0.5 and §1.3–1.4 cell-line profile. */
@Entity(tableName = "cell_lines")
data class CellLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val doublingTimeH: Double,
    val lagH: Double = 0.0,
    val confluentDensityPerCm2: Double,
    val minSeedingDensityPerCm2: Double? = null,
    val notes: String = ""
)

/** Spec §0.5 and §2.1 compound. */
@Entity(tableName = "compounds")
data class CompoundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Batch MW from the CoA, salt/hydrate included. */
    val mwGPerMol: Double,
    /** Fraction: 1.0 = 100 %. */
    val purity: Double = 1.0,
    val solvent: String = "DMSO",
    /** Stock concentrations kept for this compound, mM. */
    val stockConcsMm: List<Double> = emptyList(),
    /** Max solubility in [solvent], mM; null = not checked. */
    val maxSolubilityMm: Double? = null,
    /** Max aqueous concentration (value + unit); null = not checked. */
    val maxAqueousConc: StoredConc? = null,
    val storageNotes: String = ""
)

/**
 * A concentration as stored: value + unit name ([com.example.labtools.calc.common.ConcUnit]).
 * Mapped to [com.example.labtools.calc.common.Conc] in Mappers.kt.
 */
@Serializable
data class StoredConc(val value: Double, val unit: String)

/** Spec §0.5 vessel. */
@Entity(tableName = "vessels", indices = [Index(value = ["seedKey"], unique = true)])
data class VesselEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val areaCm2: Double,
    val workingVolMl: Double,
    /** True for the rows seeded from DEFAULT_VESSELS. */
    val isDefault: Boolean = false,
    val note: String = "",
    /** List order; seeded rows keep the spec table's order. */
    val sortOrder: Int = 0,
    val seedKey: String? = null
)

enum class AntibodyKind { PRIMARY, SECONDARY }

/** Spec §3.3 saved antibody. */
@Entity(tableName = "antibodies")
data class AntibodyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Host species, e.g. "rabbit". */
    val host: String = "",
    val dilution: AntibodyDilutionDto,
    /** Null = no blocking agent in the diluent. */
    val blockingAgent: BlockingAgent? = null,
    /** Percent (5.0 = 5 %), as the western module takes it. */
    val blockingPct: Double? = null,
    val kind: AntibodyKind = AntibodyKind.PRIMARY,
    val notes: String = ""
)

/** Spec §3.4 buffer recipe. Components at their 1× concentration. */
@Entity(tableName = "buffer_recipes", indices = [Index(value = ["seedKey"], unique = true)])
data class BufferRecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val components: List<BufferComponentDto>,
    val isDefault: Boolean = false,
    val note: String = "",
    val seedKey: String? = null
)

/** Spec §3.0 saved assay run: the whole input plus a result summary. */
@Entity(tableName = "assay_runs")
data class AssayRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dateMillis: Long,
    val input: AssayInputDto,
    val summary: AssayResultSummaryDto,
    /** The loading settings used with this run, if it was sent to Loading. */
    val loadingSettings: LoadingSettingsDto? = null
)

/** Spec §3.0 plate template: a named 96-well label / Excluded / Empty layout. */
@Entity(tableName = "plate_templates", indices = [Index(value = ["seedKey"], unique = true)])
data class PlateTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val layout: PlateLayoutDto,
    val isDefault: Boolean = false,
    val note: String = "",
    val seedKey: String? = null
)

/** Spec §4.2 experiment log entry. */
@Entity(tableName = "log_entries", indices = [Index(value = ["dateMillis"])])
data class LogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateMillis: Long,
    /** The tool's display name, e.g. "Seeding". */
    val tool: String,
    /** The tool's inputs as a JSON object, written by the tool. */
    val inputsJson: String,
    /** The copyable plain-text protocol. */
    val protocolText: String
)
