# Open questions

Agents append; the lead answers. Until a question is answered, the **Default** column is what the code does. Agents: add a row with the next number and your agent name. Don't delete rows.

## For the user (from the plan §8 and spec §7)

| # | Question | Default until answered | Raised by |
|---|---|---|---|
| U1 | Which plate and flask formats do you use? Confirm their areas and working volumes. | Ship the spec §0.5 vessel table, editable, marked "check against your vendor's sheet". | spec §7 |
| U2 | Default max DMSO: 0.1 %, or higher for some compounds? | 0.1 % (`Defaults.MAX_VEHICLE`) | spec §7 |
| U3 | Hand-cast or precast gels? | Build §3.2 behind a "Hand-cast gels" setting | spec §7 |
| U4 | Which plate reader, and what does its export look like? | Clipboard paste + CSV import only | spec §7 |
| U5 | Volume per gel for the 0.75 / 1.0 / 1.5 mm mini-gel presets: the spec names the presets but gives no volumes. | No presets; the user types the volume per gel. | lead |
| U6 | Buffer templates (10× TBS, TBST, running buffer, transfer buffer with/without methanol, RIPA): the spec names them but gives only the W9 (running buffer) and W10 (TBST) compositions. | Seed only those two. The others wait for your lab's recipes. | lead |
| U7 | Gel % suggestion from protein MW (spec §3.2, optional): there's no lookup table in the spec. | Not built in v1. | lead |

## Engineering

| # | Question | Default until answered | Raised by |
|---|---|---|---|
| Q1 | `suggestIntermediate`: what if even F = 1000 leaves v1 × F < minPipette? | Return F = 1000. The caller still warns, because `transferUl` < minPipette. | lead |
| Q2 | `suggestIntermediate`: "if the intermediate made is < 1.2 × the transfer volume, scale it up". Scale up to what? | Raise `stockUl` to 1.2 × v1, so `madeUl` = 1.2 × `transferUl`; `diluentUl` = `stockUl` × (F − 1). | lead |
| Q3 | Plan deviation: the plan asks for plain `kotlin("jvm")` calc modules and a `calc/aliquot/` folder. | Calc modules are Kotlin Multiplatform (JVM + iOS), like the existing aliquot module, so the iOS app can use them later. That still keeps Android out. The aliquot module stays at `calc/` (`:calc`), because the iOS project and CI point at it; moving it is a Phase 4 decision. | lead |
| Q4 | Seeding: when Vs is given, does the sufficiency check run before the Concentrate path, and does it include spin loss? | Spec formula as written: Insufficient if totalCells > CsEff × Vs, checked first, with no spin loss. Concentrate: spin = totalCells / CsEff / (1 − spinLoss), resuspend in totalVol. | lead |
| Q5 | Plate paste: how to tell separators apart. | Tab if the text contains any tab; otherwise comma if it contains any comma; otherwise runs of spaces. A decimal comma isn't supported in comma-separated text. | lead |
| Q6 | Loading messages "Target of {Mtarget} µg…" and "each sample is at {Mtarget} µg": the spec gives no number format. | `plainNumber()` (20 → "20", 12.5 → "12.5"). T-protein: check against the workbook's cell format and raise it here if it differs. | lead |
| Q7 | "Send to Loading": what happens to samples with no concentration? `SampleConcentration.ugPerUl` is non-null in spec §4.1. | They are left out of the handoff. Loading still treats C ≤ 0 or non-finite as "No concentration". | lead |
| Q8 | Lane map: where does the ladder go, and what about the per-gel lane limit? | Ladder in lane 1, then each sample × N in input order. No lane-count limit. | lead |
| Q9 | `WellResult.Value.text`: how many decimals? | I-protein uses the workbook's number format for that grid; T-protein doesn't test the text. | lead |
| Q10 | Passage backward with t < lag. | N0 = targetCells (no growth before the lag ends), plus the t < lag warning. | lead |
| Q11 | Doubling time with N2 ≤ N1. | Validation error on `n2`. | lead |
| Q12 | C1V1 max-aqueous check when C2 and the limit are in different kinds (molar vs mass) and there's no MW. | Skip the check; no warning. | lead |
| Q13 | Split mode B (count-based): does viability apply? | No: the spec lists no viability input for mode B. | lead |
| Q14 | `formatSci`: the KDoc covers only positive exponents ≥ 1. What do these print: negative exponents (1e-3, with superscript minus "⁻³"?), exponent 0 (5.0 as "5.00 × 10⁰" or "5.00"?), and negative values? | **Answered (lead):** negative exponents use a superscript minus ("1.00 × 10⁻³"); exponent 0 still prints "× 10⁰"; negative values get a leading "-". | T-common |
| Q15 | `formatDecimals` / `plainNumber`: the "no -0" rule is stated only for `fixed()`. Should -0.001 print "0.0" / "0"? And with `minDecimals` = 0, does an integer print "2" or "2." (Excel "0.##" shows "2.")? | **Answered (lead):** no "-0" anywhere: -0.001 prints "0.0" / "0". With minDecimals = 0, an integer prints "2" (no trailing point). | T-common |
| Q16 | `suggestIntermediate` with `v1Ul` ≤ 0 or non-finite, and `safeFloor` with negative input or a relative-vs-absolute 1e-9 guard for large x: not specified. | **Answered (lead):** `suggestIntermediate` throws IllegalArgumentException for v1 ≤ 0 or non-finite. `safeFloor` is floor(x + 1e-9) for every x (absolute guard, the same as the aliquot module). | T-common |
| Q17 | `parseDecimal`: should JVM-only number forms ("1.5f", "2d", hex "0x1p3") and thousands separators ("1,234.5") be rejected? `parseSci`: is an exponent like "2.5" or "+3" accepted? Note: the tests do require a comma decimal in the `parseSci` mantissa ("1,5", "6" → 1.5e6), as the lead's T-common brief asks, though the `parseSci` KDoc doesn't say so. | **Answered (lead):** reject JVM-only forms ("1.5f", "2d", hex) and thousands separators. A `parseSci` exponent is an integer with an optional leading + or -. | T-common |
| Q18 | Western validation: which `FieldError.field` for a value inside a nested input (`AntibodyMode.Ratio.n`, `AntibodyMode.Concentration.stockMgPerMl` / `targetUgPerMl`, a `BufferComponent`'s `mM`, `mwGPerMol`, `pct`, `stockX`, `finalX`), and for an empty recipe (`validateRecipe` takes `recipe`, a `BufferRecipe` whose list is `components`)? | **Answered (lead):** yes. Use the nested property's own name, and `components` for an empty recipe. | T-western |
| Q19 | Antibody Ratio with 0 < n ≤ 1 (n < 1 makes the antibody volume exceed the total; n = 1 is neat antibody), and Concentration with target > stock × 1000 (same problem): validation error, warning, or allowed? | **Answered (lead):** n < 1 is an error on `n`; n = 1 is allowed. Target > stock × 1000 is an error on `targetUgPerMl`. I-western implements this; the existing tests don't cover it. | T-western |
| Q20 | Compounds validation, "not exactly one unknown" (stock maker: none or 2+ of `massMg`/`volumeMl`/`concMm` null; C1V1: none or 2+ of `c1`/`v1Ul`/`c2`/`v2Ul` null): which `field` does the FieldError name? | **Answered (lead):** put the error on the first candidate field, in declaration order. (The tests accept any of them.) | T-compounds |
| Q21 | C1V1 when C2 > C1 (after unit conversion), so V1 > V2 and the diluent is negative: validation error (on which field?) or a warning? The spec doesn't say. | **Answered (lead):** C2 > C1 (after unit conversion) is a validation error on `c2`, because dilution can't concentrate. I-compounds implements this; the existing tests don't cover it. | T-compounds |
| Q22 | Cells validation, where the spec and contract are silent: (a) the `field` for an error inside a nested value (`SeedingMode`, `SplitTarget`, `CellLine`); (b) whether zero is an error for `hours` (passage), `currentCells` and the optional volumes `stockVolMl` / `resuspendedVolMl`; (c) upper limits on `overage` and `targetConfluence`. | **Answered (lead):** accept (a)–(c) as the tests have them. In cells, a nested value is reported on the top-level property (`mode`, `target`, `cellLine`), because in the UI each of those is one field. In western (Q18) the nested property names are themselves the UI fields. Also, hours = 0 is valid, and currentCells = 0 is an error on `currentCells` (the split ratio would be 0). I-cells implements that; it is untested. | T-cells |
| Q23 | Q15 says "-0.001 prints '0.0' / '0'". For `formatDecimals(-0.001, 1, 2)` that is the value rounding to zero. For `plainNumber`, -0.001 does not round to zero at 6 decimals, so the KDoc ("up to 6 decimals") gives "-0.001". Which one is meant? No test covers it. | **Answered (lead):** keep the current behaviour. A value prints "0" only if it rounds to zero at the shown precision, so plainNumber(-0.001) = "-0.001". The Q15 example meant values that round to zero. | I-common |
