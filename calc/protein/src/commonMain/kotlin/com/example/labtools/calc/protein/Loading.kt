package com.example.labtools.calc.protein

import com.example.labtools.calc.common.Defaults

/*
 * Western loading calculator (module spec §3.1): a port of the workbook's
 * Loading tab, plus the app additions (min-pipette warning, lane map).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies marked
 * TODO() are implemented by I-protein; golden tests (spec §3.5 Loading A/B/C,
 * W1–W3) by T-protein. Tolerance 1e-6 relative; status strings exact.
 *
 * Units: µg, µL, µg/µL.
 */

/** Spec §4.1: what the BSA assay hands to the loading calculator. */
data class SampleConcentration(
    val name: String,
    val ugPerUl: Double,
    val gel: Int?,
    val source: String = "BSA assay"
)

/** Loading inputs with the workbook's defaults. */
data class LoadingSettings(
    /** Target protein per lane Mtarget, µg. */
    val targetUg: Double = 20.0,
    /** Replicates (lanes per sample) N. */
    val replicates: Int = 5,
    /** Final volume per lane Vfinal, µL. */
    val finalVolUl: Double = 20.0,
    /** LDS sample buffer per lane VLDS, µL (fixed). */
    val ldsUl: Double = 5.0,
    /** Reducing agent per lane VRA, µL (fixed). */
    val reducingAgentUl: Double = 2.0,
    /** Available lysate per sample Vavail, µL; null = not limiting. */
    val availableLysateUl: Double? = null,
    /** "Adjust to lowest-concentration sample". */
    val adjustToLowest: Boolean = false,
    /** App addition: warn when Vlysate < this. */
    val minPipetteUl: Double = Defaults.MIN_PIPETTE_UL
)

data class LoadingInput(
    val samples: List<SampleConcentration>,
    val settings: LoadingSettings = LoadingSettings()
)

/** Per-lane amounts × N. */
data class LoadingTotals(
    val lysateUl: Double,
    val waterUl: Double,
    val ldsUl: Double,
    val reducingAgentUl: Double,
    val totalUl: Double
)

/**
 * One sample's row. For a sample with no usable concentration (C ≤ 0 or not
 * finite) every computed field is null and status is "No concentration".
 */
data class LoadingRow(
    val name: String,
    val ugPerUl: Double,
    val gel: Int?,
    /** Vtarget = Mtarget / C ("volume for exactly the target"). */
    val volForTargetUl: Double?,
    /** Mmax = C × L ("max loadable per lane"). */
    val maxLoadableUg: Double?,
    /** Mused. */
    val usedUg: Double?,
    /** Vlysate = Mused / C. */
    val lysateUl: Double?,
    /** Vwater = Vfinal − Vlysate − VLDS − VRA; null ("n/a") if Vlysate > room + 1e-6. */
    val waterUl: Double?,
    val ldsUl: Double,
    val reducingAgentUl: Double,
    val finalVolUl: Double,
    /** Null when waterUl is null or there is no concentration. */
    val totals: LoadingTotals?,
    /** Exact status text (spec §3.1, first match). */
    val status: String,
    /** Per-gel equalising; all three null when gel is null or Mused is null. */
    val gelMinUg: Double?,
    /** Vload = Vfinal × Mgel / Mused ("volume of the mix to load"). */
    val loadVolUl: Double?,
    /** Vload / Vfinal × Mused (= Mgel). */
    val loadedUg: Double?,
    /** App additions, e.g. Vlysate < minPipette with a suggestion to dilute the lysate. */
    val warnings: List<String>
)

/** Per-gel load table row. */
data class GelLoad(
    val gel: Int,
    /** Lowest Mused on this gel = Mgel. */
    val minUg: Double,
    /** Sample names on this gel, in input order. */
    val samples: List<String>
)

data class LoadingPlan(
    /** room = Vfinal − VLDS − VRA. */
    val roomUl: Double,
    /** L = room, or min(room, Vavail / N). */
    val laneCapacityUl: Double,
    /** In input order. */
    val rows: List<LoadingRow>,
    /** Sorted by gel number. */
    val gels: List<GelLoad>,
    /** The quantified sample with the smallest Mmax; null with no samples. */
    val lowestSample: String?,
    val lowestConcUgPerUl: Double?,
    /** Mtarget (Adjust No) or min(Mtarget, min Mmax) (Adjust Yes); null with no samples. */
    val proteinPerLaneUg: Double?,
    /** The exact plan-summary message (spec §3.1). */
    val message: String
)

fun planLoading(input: LoadingInput): LoadingPlan = TODO()

/** App addition: one lane of a gel's lane map. */
data class Lane(
    /** 1-based lane number. */
    val number: Int,
    /** Sample name, or "Ladder". */
    val sample: String,
    /** µg loaded; null for the ladder. */
    val loadedUg: Double?,
    /** Volume of mix to load, µL; null for the ladder. */
    val loadVolUl: Double?
)

/**
 * Lane map for each gel: the ladder in lane [ladderLane], then each sample on
 * that gel × N replicates in input order (sample 1 × N, then sample 2 × N, …).
 * Keyed by gel number. See docs/QUESTIONS.md Q8.
 */
fun laneMaps(plan: LoadingPlan, replicates: Int, ladderLane: Int = 1): Map<Int, List<Lane>> = TODO()
