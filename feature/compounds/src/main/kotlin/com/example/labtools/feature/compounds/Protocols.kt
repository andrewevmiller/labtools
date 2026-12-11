package com.example.labtools.feature.compounds

import com.example.labtools.calc.common.Conc
import com.example.labtools.calc.common.ConcUnit
import com.example.labtools.calc.common.plainNumber
import com.example.labtools.calc.compounds.C1V1Result
import com.example.labtools.calc.compounds.StockResult
import com.example.labtools.core.ui.ProtocolStep
import com.example.labtools.core.ui.bold
import com.example.labtools.core.ui.plain

/*
 * Plain-language protocol steps (spec §0.2 ProtocolCard). The numbers come
 * from the calc results; the wording is built here.
 */

internal fun stockProtocol(
    result: StockResult,
    mwGPerMol: Double,
    purity: Double,
    compoundName: String?,
    solvent: String,
    aliquotUl: Double?
): List<ProtocolStep> = buildList {
    val who = compoundName?.takeIf { it.isNotBlank() } ?: "the compound"
    add(
        ProtocolStep(
            plain("Weigh "), bold(fmtMg(result.massMg)),
            plain(" of $who (MW ${plainNumber(mwGPerMol)} g/mol, purity ${fmtPercent(purity, 1)})."),
        )
    )
    add(
        ProtocolStep(
            plain("Dissolve in "), bold(fmtVolumeUl(result.volumeMl * 1000.0)),
            plain(" of $solvent to make a "), bold(fmtConc(Conc(result.concMm, ConcUnit.MM))),
            plain(" stock (${fmtMgPerMl(result.mgPerMl)})."),
        )
    )
    val n = result.nAliquots
    if (aliquotUl != null && n != null) {
        add(
            ProtocolStep(
                plain("Mix, then split into "), bold("$n"),
                plain(" single-use aliquots of "), bold(fmtUl(aliquotUl)), plain("."),
            )
        )
    }
}

/** [intermediateDiluent] names what the intermediate is made in, e.g. "the stock solvent" or "aqueous diluent". */
internal fun c1v1Protocol(result: C1V1Result, intermediateDiluent: String): List<ProtocolStep> = buildList {
    val inter = result.intermediate
    val interConc = result.intermediateConc
    if (inter == null || interConc == null) {
        add(
            ProtocolStep(
                plain("Add "), bold(fmtUl(result.v1Ul)), plain(" of the "), bold(fmtConc(result.c1)),
                plain(" stock to "), bold(fmtVolumeUl(result.diluentUl)), plain(" of diluent, to a final volume of "),
                bold(fmtVolumeUl(result.v2Ul)), plain(" ("), bold(fmtConc(result.c2)), plain(")."),
            )
        )
    } else {
        add(
            ProtocolStep(
                plain("Make the 1:${inter.factor} intermediate: mix "), bold(fmtUl(inter.stockUl)),
                plain(" of the "), bold(fmtConc(result.c1)), plain(" stock with "), bold(fmtUl(inter.diluentUl)),
                plain(" of $intermediateDiluent, giving "), bold(fmtConc(interConc)), plain("."),
            )
        )
        add(
            ProtocolStep(
                plain("Add "), bold(fmtUl(result.finalTransferUl)), plain(" of the intermediate to "),
                bold(fmtVolumeUl(result.finalDiluentUl)), plain(" of diluent, to a final volume of "),
                bold(fmtVolumeUl(result.v2Ul)), plain(" ("), bold(fmtConc(result.c2)), plain(")."),
            )
        )
    }
    add(ProtocolStep(plain("Final vehicle: "), bold(fmtPercent(result.vehicleFraction, 2)), plain(".")))
}
