package com.example.cellaliquot.shell

import com.example.labtools.calc.protein.SampleConcentration

/**
 * A result one tool sends to another (module spec §0.2, §4). The shell
 * delivers it by opening the target tool with the values prefilled.
 */
sealed interface ResultHandoff {
    /** The tool that receives it. */
    val target: Destination

    /**
     * Into Seeding. [stockConc] is Cs in cells/mL. [viabilityPct] is a percent (92 = 92 %),
     * null when unknown. [cellsPerVessel] is N0 from the passage planner (seeded as one vessel).
     */
    data class ToSeeding(
        val stockConc: Double? = null,
        val viabilityPct: Double? = null,
        val cellsPerVessel: Double? = null,
    ) : ResultHandoff {
        override val target: Destination get() = Destination.Seeding
    }

    /** Into Working dilution: the stock concentration in mM, and the compound if one was chosen. */
    data class ToWorkingDilution(val compoundId: Long?, val stockConcMm: Double) : ResultHandoff {
        override val target: Destination get() = Destination.WorkingDilution
    }

    /** Into Loading: the quantified samples from the BSA assay. */
    data class ToLoading(val samples: List<SampleConcentration>) : ResultHandoff {
        override val target: Destination get() = Destination.Loading
    }
}
