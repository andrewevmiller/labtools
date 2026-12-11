package com.example.labtools.calc.protein

import com.example.labtools.calc.common.Defaults
import com.example.labtools.calc.common.fixed
import com.example.labtools.calc.common.formatDecimals
import com.example.labtools.calc.common.plainNumber

/*
 * Western loading calculator (module spec §3.1): a port of the workbook's
 * Loading tab, plus the app additions (min-pipette warning, lane map).
 *
 * CONTRACT (Phase 0). Only the lead changes these signatures. Bodies are
 * implemented by I-protein; golden tests (spec §3.5 Loading A/B/C,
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

fun planLoading(input: LoadingInput): LoadingPlan {
    val s = input.settings
    val target = s.targetUg
    val n = s.replicates
    val vAvail = s.availableLysateUl

    // Loading!B9, B10.
    val room = s.finalVolUl - s.ldsUl - s.reducingAgentUl
    val capacity = if (vAvail != null) minOf(room, vAvail / n) else room

    fun quantified(c: Double): Boolean = c.isFinite() && c > 0
    val quantified = input.samples.filter { quantified(it.ugPerUl) }

    // Loading!B11 (MATCH finds the first of equal minima) and, per Q27, its concentration.
    var lowest: SampleConcentration? = null
    for (q in quantified) {
        if (lowest == null || q.ugPerUl * capacity < lowest.ugPerUl * capacity) lowest = q
    }
    val minMmax = lowest?.let { it.ugPerUl * capacity }
    // Loading!B13 (null with no quantified samples, per the contract).
    val proteinPerLane = when {
        minMmax == null -> null
        s.adjustToLowest -> minOf(target, minMmax)
        else -> target
    }

    // Loading!C17:P40 and K17:K40.
    val base = input.samples.map { sc ->
        val c = sc.ugPerUl
        if (!quantified(c)) {
            return@map LoadingRow(
                name = sc.name, ugPerUl = c, gel = sc.gel,
                volForTargetUl = null, maxLoadableUg = null, usedUg = null, lysateUl = null,
                waterUl = null, ldsUl = s.ldsUl, reducingAgentUl = s.reducingAgentUl,
                finalVolUl = s.finalVolUl, totals = null, status = "No concentration",
                gelMinUg = null, loadVolUl = null, loadedUg = null, warnings = emptyList()
            )
        }
        val vTarget = target / c
        val mMax = c * capacity
        val mUsed = if (s.adjustToLowest) proteinPerLane!! else minOf(target, mMax)
        val lysate = mUsed / c
        val fits = lysate <= room + TOL
        val water = if (fits) s.finalVolUl - lysate - s.ldsUl - s.reducingAgentUl else null
        val totals = water?.let {
            val total = lysate + s.ldsUl + s.reducingAgentUl + it // Loading!J17
            LoadingTotals(lysate * n, it * n, s.ldsUl * n, s.reducingAgentUl * n, total * n)
        }
        // Q26: "does not fit", "Not enough lysate" and water n/a can't be reached
        // (Mused ≤ Mmax = C × L, so Vlysate ≤ L ≤ room and Vlysate × N ≤ Vavail).
        // They are kept defensively, as in the workbook.
        val status = when {
            !fits -> "Lysate does not fit in the final volume – lower the target or concentrate"
            !s.adjustToLowest && mUsed < target - TOL ->
                "Below target: lane holds only ${formatDecimals(mUsed, 1, 2)} µg"
            vAvail != null && lysate * n > vAvail + TOL -> "Not enough lysate for $n lanes"
            else -> "OK"
        }
        val warnings = if (lysate > 0 && lysate < s.minPipetteUl - TOL) {
            listOf(
                "Lysate volume (${formatDecimals(lysate, 1, 3)} µL) is below the minimum pipetting volume " +
                    "(${plainNumber(s.minPipetteUl)} µL). Dilute this lysate first."
            )
        } else {
            emptyList()
        }
        LoadingRow(
            name = sc.name, ugPerUl = c, gel = sc.gel,
            volForTargetUl = vTarget, maxLoadableUg = mMax, usedUg = mUsed, lysateUl = lysate,
            waterUl = water, ldsUl = s.ldsUl, reducingAgentUl = s.reducingAgentUl,
            finalVolUl = s.finalVolUl, totals = totals, status = status,
            gelMinUg = null, loadVolUl = null, loadedUg = null, warnings = warnings
        )
    }

    // Per-gel equalising (Loading!Q17:T40): only rows with an Mused and a gel.
    val onGels = base.filter { it.usedUg != null && it.gel != null }
    val gelMin: Map<Int, Double> = onGels.groupBy { it.gel!! }.mapValues { (_, rows) -> rows.minOf { it.usedUg!! } }
    val rows = base.map { row ->
        val mUsed = row.usedUg ?: return@map row
        val mGel = row.gel?.let { gelMin.getValue(it) } ?: return@map row
        // Loading!S17: N(E17) > 0.
        val loadVol = if (mUsed > 0) s.finalVolUl * mGel / mUsed else null
        row.copy(gelMinUg = mGel, loadVolUl = loadVol, loadedUg = loadVol?.let { it / s.finalVolUl * mUsed })
    }
    val gels = gelMin.keys.sorted().map { g ->
        GelLoad(gel = g, minUg = gelMin.getValue(g), samples = onGels.filter { it.gel == g }.map { it.name })
    }

    // Loading!A14 (spec §3.1 text, Q25; {Mtarget} as plainNumber, Q6).
    val message = when {
        lowest == null -> "No quantified samples yet – complete Setup and the Plate Map."
        s.adjustToLowest && proteinPerLane!! < target - TOL ->
            "Adjusted: every sample loaded at ${formatDecimals(proteinPerLane, 1, 2)} µg per lane – " +
                "limited by ${lowest.name} (${fixed(lowest.ugPerUl, 3)} µg/µL)."
        s.adjustToLowest -> "Target of ${plainNumber(target)} µg per lane is achievable for every sample."
        else -> "Adjust is off: each sample is at ${plainNumber(target)} µg, or the most its lane holds " +
            "(flagged below). The load volumes equalise each gel."
    }

    return LoadingPlan(
        roomUl = room,
        laneCapacityUl = capacity,
        rows = rows,
        gels = gels,
        lowestSample = lowest?.name,
        lowestConcUgPerUl = lowest?.ugPerUl,
        proteinPerLaneUg = proteinPerLane,
        message = message
    )
}

/** The workbook's comparison tolerance (Loading!I17, K17, A14). */
private const val TOL = 0.000001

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
fun laneMaps(plan: LoadingPlan, replicates: Int, ladderLane: Int = 1): Map<Int, List<Lane>> {
    val maps = LinkedHashMap<Int, List<Lane>>()
    for (gel in plan.gels) {
        // Rows rather than names, so two samples with the same name both get lanes.
        val sampleLanes = plan.rows
            .filter { it.gel == gel.gel && it.gelMinUg != null }
            .flatMap { row -> List(replicates.coerceAtLeast(0)) { row } }
        val total = sampleLanes.size + 1
        // Q30: the ladder takes lane ladderLane (kept within 1..total lanes); samples fill the rest in order.
        val ladderAt = ladderLane.coerceIn(1, total)
        val samples = sampleLanes.iterator()
        maps[gel.gel] = (1..total).map { number ->
            if (number == ladderAt) {
                Lane(number, "Ladder", null, null)
            } else {
                val row = samples.next()
                Lane(number, row.name, row.loadedUg, row.loadVolUl)
            }
        }
    }
    return maps
}
