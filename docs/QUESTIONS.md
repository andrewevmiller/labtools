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
| Q14 | Spec vs workbook: the "no readings" status. The workbook (Setup!B30) says "CHECK: no plate readings – paste the 8 × 12 block at C6 on 'Plate 1 - Sheet1'"; spec §3.0 and the `AssayStatus.NoReadings` contract stop after "block" (the app has no such tab). | The spec/contract text. Tests assert it. | T-protein |
| Q15 | Spec vs workbook: the "Adjust is off" message. The workbook (Loading!A14) ends "…(flagged below). Columns Q–T equalise each gel."; spec §3.1 ends "…(flagged below). The load volumes equalise each gel." | The spec text. Tests assert it. | T-protein |
| Q16 | Loading statuses "Lysate does not fit in the final volume – lower the target or concentrate" and "Not enough lysate for {N} lanes", and water "n/a", can never occur under §3.1 (or the workbook's Loading!E17:K17): Mused ≤ Mmax = C × L, so Vlysate ≤ L = min(room, Vavail / N), so Vlysate ≤ room and Vlysate × N ≤ Vavail. No planLoading input reaches them. Is that intended, or should one of the checks use different quantities (for example Vtarget)? (The workbook also keeps lysate/LDS/RA totals when water is "n/a"; the contract makes totals null.) | Keep the branches exactly as written. No golden test for them, because none can be built. | T-protein |
| Q17 | Spec vs workbook: lowest concentration. The workbook (Loading!B12) is MIN of every numeric concentration, including ≤ 0 (a sample that reads below the blank); spec §3.1 is the concentration of the sample with the smallest Mmax, which leaves out C ≤ 0. They differ only when a sample's concentration is ≤ 0. | The spec reading. Not tested. | T-protein |
| Q18 | Spec vs workbook: label trimming. Spec §3.0 says label matching is case-insensitive "and trim whitespace too". The workbook's matching ('Plate Map'!B6:M13=A26, COUNTIF, AVERAGEIFS) ignores case but does not trim, so " Ctrl" is an unknown label there. | Tests check case-insensitivity only. Trimming is untested until the lead decides. | T-protein |
| Q19 | W3 min-pipette warning: the spec gives no text, only "warn … and suggest diluting that lysate". | Tests require exactly one warning in `LoadingRow.warnings` that contains "dilut" (case-insensitive), and none when Vlysate ≥ minPipette. The lead sets the exact text. | T-protein |
| Q20 | `laneMaps(…, ladderLane = k)` with k ≠ 1: do samples fill lanes 1…k−1 before the ladder, or are those lanes blank? | Only ladderLane = 1 is tested (Q8). | T-protein |
