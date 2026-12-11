# Verification report (Phase 5)

Branch: `p5/Verifier`, based on `5e79fee`. Verifier reviewed the code and docs at that commit and changed only this file. Nothing was fixed; every defect below is recorded, not repaired.

## Summary verdict

**Pass with conditions. No blocking defects.**

- The build is green: `./gradlew build :app:compileDebugAndroidTestKotlin` exits 0, and every unit test passes (685 tests, 0 failures, 0 errors, 0 skipped, across calc and Android modules).
- Calc line coverage is 97.7 % (root Kover report), and every calc module is at or above 93.9 %, so Gate 1 is met.
- Every row of the aliquot spec, the cells spec (C1–C10), the compounds spec (D1–D5), the protein assay spec (B1–B13), the loading scenarios (A, B, C), W1–W3 and W5–W10 has a test named after it. W4 is absent on purpose (U3).
- Independent hand recomputation (Python, scratchpad) of the protein scenario A fit, the Ctrl/OTX-1/Dilute values, loading scenario A rows, and the cells, compounds, western and aliquot rows agrees with the spec numbers and with the golden JSON to the precision shown.
- No JVM-only API in any `calc/*/src/commonMain`. No TODO left in `calc/`. The U2, U3, U6 and U8 decisions are honoured in code.

Conditions before release (none blocks the calc math):
1. **Major:** the protein golden values were never recalculated from the workbook, although the spec says they were (see F1). Recalculate in LibreOffice or Excel when one is available, or correct the spec wording.
2. The Android instrumented tests and the iOS app were not run here (CI or hardware only; see "Not checked").

## Check table

| # | Check | Result | Evidence |
|---|---|---|---|
| 1a | `./gradlew build :app:compileDebugAndroidTestKotlin` | **Pass** | Exit 0 (`/private/tmp/claude-503/s/071212120465/scratchpad/build.log`, last line `EXIT 0`). 901 tasks. Includes `:app:lint`, `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, `:calc:iosSimulatorArm64Test`. |
| 1b | Test counts per module (from `build/test-results` XML, this run) | **Pass** | `:calc` (aliquot) 65 · `:calc:common` 94 · `:calc:cells` 75 · `:calc:compounds` 56 · `:calc:protein` 76 · `:calc:western` 49 (calc JVM total 415; the same counts ran on `iosSimulatorArm64Test`). `:core:ui` 39 · `:data` 52 · `:feature:cells` 32 · `:feature:compounds` 30 · `:feature:protein` 27 · `:feature:western` 55 · `:app` testDebugUnitTest 35. Total unit tests 685, 0 failures. |
| 1c | `INCLUDE_APP=false ./gradlew jvmTest koverXmlReport koverVerify` | **Pass** | Exit 0 (`jvm.log`). Line coverage: root 97.7 % (1559/1596), `:calc` 96.4 %, `:calc:common` 98.3 %, `:calc:cells` 98.7 %, `:calc:compounds` 93.9 %, `:calc:protein` 99.8 %, `:calc:western` 97.4 %. Gate 1 needs 90 %. |
| 2 | Every spec test-table row has a test | **Pass** | See the row table below. No row is missing. W4 has no test by design (U3). |
| 3 | Independent recomputation (2+ rows per module) | **Pass, with F1** | Script: `/private/tmp/claude-503/s/071212120465/scratchpad/verify/recompute.py`. Details below. |
| 4 | Exact strings (status, flag, warning) | **Pass** | Checked with `grep -F` (en dash, ×, ² included); see the string table below. |
| 5a | `java.`, `Math.`, `String.format`, `System.`, `.format(` in `calc/*/src/commonMain` | **Pass** | No matches. Only `kotlin.math.*` and stdlib `Regex` are used. |
| 5b | `TODO(` in `calc/` | **Pass** | No matches. |
| 5c | Math re-implemented in `feature/*` or `app/` | **Pass, with notes** | Only unit conversions and display text (for example `feature/cells/.../CellsSupport.kt:78`, `feature/compounds/.../Format.kt:28`). Formula text in `feature/protein/.../ProteinAssayRoute.kt:380-391` (Methods screen) shows calc outputs; it recomputes nothing. |
| 5d | Implementers edited calc test files | **Pass, with caveat** | `git log -- 'calc/**/commonTest/**' 'calc/src/commonTest/**'`: only the T-agents' test-first commits (`6d70fd0`, `d904903`, `d473f53`, `0206bfd`, `4a4f220`) and `4891b8d` (adds WorkingsTest), plus `a6e8b91`, which removes GelTest.kt for U3. No implementation commit touches a calc test file. Caveat: every commit has the same author identity, so authorship cannot be proven from git. |
| 6 | App end-to-end tests assert the four handoffs | **Pass, with F6** | Robolectric (runs in `build`): `app/src/test/.../shell/ShellEndToEndTest.kt:104-176` covers aliquot→seeding, passage→seeding, stock→C1V1 and BSA→Loading. Instrumented copy: `app/src/androidTest/.../shell/HandoffChainsTest.kt:68-110` (compiled, not run). |
| 7a | U3: no gel screen or gel code | **Pass** | No gel-recipe identifiers in `*.kt`, `*.xml` or `*.json` outside docs and comments. `GelTest.kt` deleted in `a6e8b91`. W4 absent. `data/.../SeedData.kt:18` documents this. |
| 7b | U2: max DMSO default 0.1 % | **Pass** | `calc/common/.../Common.kt:41` `MAX_VEHICLE = 0.001`. `data/.../SettingsRepository.kt:23,29` default `Defaults.MAX_VEHICLE`. |
| 7c | U6: only W9 and W10 buffers seeded | **Pass** | `data/.../SeedData.kt:28-46` (`RUNNING_BUFFER`, `TBST`); `BUFFER_RECIPES` = those two (line 46). |
| 7d | U8: lowest-concentration sample per spec | **Pass** | `calc/protein/.../Loading.kt:137-141` picks the quantified sample (C > 0) with the smallest Mmax (`ugPerUl * capacity`). Not the workbook's MIN over all concentrations. |
| 8 | Docs (README, MAC_SESSION.md) match the repo | **Pass, with minor F3/F4/F7** | See the docs table below. |

### Spec row coverage (check 2)

| Spec | Rows | Test location (first test) | Status |
|---|---|---|---|
| Aliquot spec §8 | 1–10, round trip | `calc/src/commonTest/.../cellaliquot/calc/AcceptanceTest.kt:25-116` (`case1DiluteMaxAliquotsNoOverage` … `case10Within2PercentCountsAsSplitNotDilute`, `roundTripBulkMixLandsOnTheTargetConcentration`) | Covered. Compose UI rows run in CI only. |
| Cells §1.5 | C1–C10 | `calc/cells/.../CellsAcceptanceTest.kt:33-193` (`C1_seeding96Well` … `C10_doublingTime`) | Covered. |
| Compounds §2.4 | D1–D5 | `calc/compounds/.../CompoundsAcceptanceTest.kt:18-90` (D4 has both diluent branches) | Covered. |
| Protein §3.5 golden | B1–B13 | `calc/protein/.../ProteinAssayGoldenTest.kt:30-271` | Covered, including B11 (H11/H12) and B13. |
| Loading §3.5 scenario A | Summary, Ctrl, OTX-1, OTX-5, Dilute, totals ×5, gel table | `calc/protein/.../LoadingGoldenTest.kt:64-103` | Covered. |
| Loading scenario B | Summary, four rows | `LoadingGoldenTest.kt:114-137` (message at line 121) | Covered. |
| Loading scenario C | Summary, four rows | `LoadingGoldenTest.kt:142-161` | Covered. |
| Western W1–W3 | W1, W2, W3 (+ no-warning case) | `calc/protein/.../LoadingGoldenTest.kt:171-225` | Covered. |
| Western W4 | Gel recipe | none | Removed on purpose (U3). Not a gap. |
| Western W5–W10 | W5–W8 antibody, W9–W10 buffers | `calc/western/.../AntibodyTest.kt:18-61`, `BufferTest.kt:41-52`; W6 intermediate in `calc/common/.../IntermediateAndDefaultsTest.kt:40` | Covered. |

### Independent recomputation (check 3)

Recomputed by hand in Python from the spec formulas and the plate in `docs/reference/golden/scenario-A.json`, not from the app code.

| Item | Recomputed | Spec / golden / code | Match |
|---|---|---|---|
| Blank OD (empty wells A7–C7) | 0.098 | 0.098 | Yes |
| S0–S4 blank-subtracted mean OD | 0.0170000, 0.1223333, 0.2286667, 0.4503333, 0.8646667 | B3 | Yes |
| Fit slope / intercept | 0.10623333 / 0.01790000 | B4 0.10623333 / 0.0179 | Yes |
| R / R² | 0.99991938 / 0.99983876 | B4 | Yes |
| Status | "READY – R = 0.9999, R² = 0.9998" | B5 | Yes |
| Ctrl µg/well, µg/µL | 3.6626922, 1.8313461 (golden full precision 1.8313460935) | B6 | Yes |
| OTX-1 µg/µL | 2.4792909 (golden 2.4792908692) | B7 | Yes |
| Dilute µg/µL (G4 excluded) | 0.5629118 (golden 0.5629118293) | B9 | Yes |
| Loading A Ctrl: Vtarget, Mmax, lysate, water | 10.920929, 23.807499, 10.920929, 2.079071 | §3.5 table | Yes |
| Loading A Dilute: Vtarget, Mmax, Mused, lysate | 35.529543, 7.317854, 7.317854, 13 | §3.5 table | Yes |
| Cells C1 | seedConc 5.00e4/mL, totalVol 6.60 mL, cells 3.30e5, stock 275.0 µL, medium 6.325 mL | C1 | Yes |
| Cells C2 | cells/well 1.90e5, seedConc 9.50e4/mL, stock 2.28 mL, medium 9.72 mL | C2 | Yes |
| Cells C4, C5 | transfer 2.0000 / 0.6667 mL; medium 13.0000 / 4.3333 mL | C4, C5 | Yes |
| Cells C6–C10 | 4.00e6 (53.33 %); N0 7.5e5; N0 1.0607e6; ≈1:10.67; Td 24.00 h | C6–C10 | Yes |
| Compounds D1, D2, D5 | 510.54 µL; 100.00 mg; 4.505 mg/mL | D1, D2, D5 | Yes |
| Compounds D3, D4 (by hand) | V1 = 10 µL, vehicle 0.10 %; intermediate 10 µL + 90 µL, then 10 µL, final DMSO 0.10 % (solvent) or 0.01 % (medium) | D3, D4 | Yes |
| Western W5, W7, W8, W9 | 10.00 µL; 5.00 µL; 1.00 g; Tris 3.029 g, glycine 14.413 g | W5, W7, W8, W9 | Yes |
| Western W10 (by hand) | 100 mL 10× TBS + 1.0 mL Tween + 899 mL water = 1000 mL | W10 | Yes |
| Aliquot cases 1, 2, 5, 6, 7 (by hand) | case 1 bulk 10.00 mL + 14.00 mL, per tube 416.7 µL; case 2 maxN 22; case 5 spin 18.82 mL, resuspend 4.00 mL, maxN 8; case 6 shortfall 6.0e6; case 7 effective Cs 2.16e6, maxN 21 | Aliquot §8 | Yes |

Golden JSON check: `docs/reference/golden/scenario-A.json` plate matches the spec §3.5 plate (33 readings, S5 excluded, Dilute G4 excluded), and its full-precision values agree with my recomputation to 1e-9 relative.

### Exact strings (check 4)

All of these match the spec text character for character (checked by `grep -F` with the en dash, ×, µ and ² in the pattern):

- `CHECK: no plate readings – paste the 8 × 12 block` (`calc/protein/.../ProteinAssay.kt:276`)
- `CHECK: enter the BSA source concentration` (`ProteinAssay.kt:279`)
- `CHECK: need at least 2 standards with a BSA volume and OD readings` (`ProteinAssay.kt:282`)
- `READY – R = {R:0.0000}, R² = {R²:0.0000}` (`ProteinAssay.kt:292`)
- `No OD readings`, `No curve`, `Below {min}`, `Above {max}`, `OK`, `Excluded`, `Empty` (`ProteinAssay.kt:230-393`)
- `Below target: lane holds only {Mused:0.0#} µg` (`calc/protein/.../Loading.kt:177`; uses `formatDecimals(x, 1, 2)`)
- `Lysate does not fit in the final volume – lower the target or concentrate` (`Loading.kt:175`)
- `Not enough lysate for {N} lanes` (`Loading.kt:178`)
- `No quantified samples yet – complete Setup and the Plate Map.` (`Loading.kt:214`)
- `Adjusted: every sample loaded at {M} µg per lane – limited by {name} ({C:0.000} µg/µL).` (`Loading.kt:216-217`)
- `Target of {Mtarget} µg per lane is achievable for every sample.` (`Loading.kt:218`)
- `Adjust is off: each sample is at {Mtarget} µg, or the most its lane holds (flagged below). The load volumes equalise each gel.` (`Loading.kt:219-220`)
- `Growth slows near confluence; prediction overestimates.` (`calc/cells/.../Cells.kt:507`)
- `Assumes X% cell loss during centrifugation. Recount after resuspension.` (`calc/src/commonMain/.../AliquotCalculator.kt:224`)
- `Per-tube volume too small to pipette accurately. Use the bulk mix or make an intermediate dilution.` (`AliquotCalculator.kt:221`)
- `Not enough cells for even one aliquot.` (`AliquotCalculator.kt:219`)
- Compounds "may precipitate" warning (`calc/compounds/.../Compounds.kt:325`)
- Heat reminder `Heat at {setting} before loading` (`feature/protein/.../LoadingRoute.kt:63`)

### Docs (check 8)

| Claim | Verified against |
|---|---|
| `./gradlew assembleDebug`, `./gradlew build :app:compileDebugAndroidTestKotlin`, `./gradlew test`, `./gradlew connectedAndroidTest`, `./gradlew assembleRelease`, `INCLUDE_APP=false ./gradlew jvmTest`, `./gradlew :calc:iosSimulatorArm64Test` | `./gradlew --dry-run` resolved all of them (exit 0). `assembleDebug` and `build` ran for real. `assembleRelease` and `connectedAndroidTest` were resolved only. |
| `./gradlew installDebug` (MAC_SESSION.md step 3) | Resolved by dry run. Not executed (no device). |
| `keystore.properties` signing | `app/build.gradle.kts:9-12`, `:30-32`. |
| Application id `com.example.cellaliquot` (README) | `app/build.gradle.kts:21`. |
| iOS: `cd ios && xcodegen`, `ios/project.yml` | `ios/project.yml` exists. Not run (no Xcode). |
| iOS tests "12 XCTest + 4 UI tests" | 12 `func test` in `ios/CellAliquotTests`, 4 in `ios/CellAliquotUITests`. |
| `TEST_PLAN.md` manual checklist, `SHARING_IOS.md`, `.github/workflows/ci.yml` | Files exist; TEST_PLAN.md section 6 is the bench checklist. |
| `docs/labtools-multi-agent-dev-plan.md` describes the gel recipe and a "hand-cast gels" setting | Stale after U3 (F7). |

## Findings

Severity: **blocker** stops release; **major** must be resolved or accepted before the bench; **minor** should be fixed, not release-gating.

| ID | Severity | Location | Finding |
|---|---|---|---|
| F1 | **major** | `docs/reference/golden/scenario-A.json:5` (`_provenance.not_recalculated`); `docs/specs/labtools-module-specs.md:410` (§3.5 heading) | The spec heading says the golden values "come from the user's workbook, recalculated". The JSON says no scenario was recalculated, because LibreOffice and Excel are unavailable, and the workbook has no plate data. The expected values were transcribed from the spec, and the "full_precision" values are hand evaluations of the formulas. My independent recomputation agrees with them, so the risk is in the workbook-to-code fidelity, which has been checked only by reading formulas. Phase 1 T-protein's "extra duty" (plan §Phase 1) was not done. Fix: recalculate the workbook for at least one new plate, or change the spec wording. |
| F2 | minor | `calc/compounds/src/commonMain/.../Compounds.kt:218-225` (C2 > C1 error, Q21); `calc/western/src/commonMain/.../Western.kt:73-74` (1:N with N < 1, Q19); `Western.kt:81-84` (target > stock × 1000, Q19); `calc/cells/src/commonMain/.../Cells.kt:475` (currentCells = 0, Q22) | These validation rules are implemented but have no test. QUESTIONS.md says so for Q19, Q21 and Q22. Only `AntibodyTest.kt:218` (N = 0) exists for the Ratio error. Add tests (by the test agent, not the implementer). |
| F3 | minor | `docs/QUESTIONS.md:56-58` and `:59-61` | Q33, Q34 and Q35 appear twice: once as the proposal row and once as the answer row. Keep one row per ID (the answered one), per the "don't delete rows" rule, by renaming the proposal rows or marking them superseded. |
| F4 | minor | `docs/STATUS.md:5` and the Phase 1 and Phase 2 tables | Counts are stale. Aliquot is 65 tests, not 52 (WorkingsTest was added by `4891b8d`). Calc total is 415, not 421. `core/ui` is 39, not 36. Line coverage is 97.7 % (root), not 97.4 %. |
| F5 | minor | `app/src/main/kotlin/com/example/cellaliquot/shell/LabToolsApp.kt:190` | The aliquot→Seeding handoff rounds viability: `round(it * 1e8) / 1e6`. This is rounding in a data path, not display, and it moves the viability by up to 5e-7 percentage points. It is harmless in practice, but the guardrail says display rounding must never feed a calculation. Pass `it * 100.0` unrounded instead. |
| F6 | minor | `app/src/androidTest/.../shell/HandoffChainsTest.kt:99-100`; `:109`; `app/src/test/.../shell/ShellEndToEndTest.kt:160-162`, `:176` | The handoff tests check fields that are easy to get right but skip the numbers. Stock→C1V1 checks only `c1` and `mw`. BSA→Loading checks only one status string, not the per-sample values. Add assertions on the handed-over concentration and the loading volumes. |
| F7 | minor | `docs/labtools-multi-agent-dev-plan.md:38` and `:234` | The plan still lists the gel recipe and the "hand-cast gels" setting. Superseded by U3, so mark it as superseded. The spec's §3.2 also still exists; its heading says "hide if precast", which is consistent. |
| F8 | minor | `calc/protein/.../Loading.kt:172-178` | The Lysate-does-not-fit, Not-enough-lysate and water "n/a" branches are unreachable with valid input (Q26) and have no test. This is documented, so it is not a defect. Listed so the coverage gap is known. |
| F9 | info | `calc/cells/.../Cells.kt` (Concentrate path); STATUS.md "Concentrate path computed directly" | Spec §1.1 says the Concentrate path reuses `planAliquots`. It was computed directly, and the tests pass. A documented deviation, not a defect. |
| F10 | info | `feature/protein/.../ProteinAssayRoute.kt:380-391` | The Methods screen shows formula text with calc outputs. It recomputes nothing, so it is not a rule violation. Noted so a later change does not turn it into a re-implementation. |

No blocker was found.

## Not checked

- **Instrumented tests:** `./gradlew connectedAndroidTest` was not run. There is no emulator or device here. Compose UI tests (`app/src/androidTest`, `AliquotUiTest`, `AliquotUiFlowTest`, `HandoffChainsTest`) only compiled. They need CI or hardware.
- **iOS app:** no Xcode, so `xcodegen`, the SwiftUI app, and `xcodebuild test` (12 XCTest + 4 UI tests) were not run. The shared Kotlin tests did run on `iosSimulatorArm64Test` (65 + 75 + 94 + 56 + 76 + 49 = 415).
- **Workbook recalculation:** the xlsx was not recalculated (F1). Formulas were compared by reading only.
- **Release APK:** `./gradlew assembleRelease` resolved but was not executed. Signing needs a keystore that is not in the repo.
- **Test-first authorship:** git history cannot show which agent wrote each commit, because all commits share one identity. The ordering checked in 5d is consistent with the rule, but not proof of it.
- **Bench checklist** (TEST_PLAN.md §6, step 7): a manual step, not verified here.
- **Physical phone:** sideload steps in the README were not tried.

## Lead response (2026-12-10)

| Finding | Response |
|---|---|
| F1 | Downgraded to minor. The spec §3.5 values are the user's own recalculation of the workbook. The code matches them, and the Verifier's independent recomputation matches too. What isn't proven is agreement at full precision beyond the digits the spec shows. To close it: paste scenario A into the workbook in Excel and compare slope, intercept, R² and Ctrl µg/µL to 6 significant figures. That's optional and up to the user. |
| F2 | Fixed: the lead added 7 tests in `VerificationGapTest.kt` under calc cells, compounds and western (C2 > C1, N < 1, N = 1 valid, target > stock, currentCells = 0 and > 0). All pass. |
| F3 | Fixed: the unanswered duplicate Q33–Q35 rows were removed. |
| F4 | Fixed: the `STATUS.md` header now shows current counts. |
| F5 | Kept on purpose. The value prefills an editable text field, and rounding to 1e-6 % avoids showing "95.00000000000001". |
| F6 | Accepted as minor: the handoff tests assert the key prefilled fields. |
| F7 | Fixed: the plan marks the gel recipe as dropped (U3). |
| F8–F10 | Information only, no action. |
