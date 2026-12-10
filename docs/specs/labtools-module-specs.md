# LabTools: Module Build Specs (Cell Culture, Compound Prep, Protein Assay & Western)

These modules extend the **Cell Aliquot Calculator** (see `cell-aliquot-app-build-spec.md`) into a multi-tool app called **LabTools**. Use the same stack and patterns:
- Kotlin + Jetpack Compose + Material 3
- Each tool's math lives in a pure Kotlin module with no Android dependencies, with JUnit acceptance tests
- Build and test the math first, then the UI

**Protein assay:** the BSA standard curve (3.0) and the loading calculator (3.1) are ports of the user's validated workbook, `BSA_Standard_Curve_Calculator_v4.4.xlsx`. Match its outputs exactly (golden tests in 3.5).

---

## 0. Shared infrastructure (build first)

### 0.1 App shell
- Home screen: grid of tools grouped into tabs: **Cells**, **Compounds**, **Western**, **Utilities**; favorites pinned at the top
- Bottom navigation or tabs per group; each tool is its own screen
- Settings screen (global defaults below)

### 0.2 Shared UI components
- `SciNumberField`: mantissa × 10^exponent entry for cell counts
- `QuantityField`: number + unit dropdown (volume: nL/µL/mL/L; molar: pM/nM/µM/mM/M; mass conc: ng/mL/µg/mL/mg/mL; mass: µg/mg/g)
- `ProtocolCard`: numbered plain-language steps + "Copy" / "Share" (plain text for an ELN)
- `WarningCard`: list of warnings
- `ResultHandoff`: "Use this result in…" button to send a value to another tool (for example count → seeding, BCA → western loading)

### 0.3 Global settings (DataStore)
| Setting | Default |
|---|---|
| Min pipetting volume | 2 µL |
| Display precision (µL) | 0.1 |
| Default overage | 10% |
| Default max vehicle (DMSO) in well | 0.1% |
| Default spin-down loss | 15% |

### 0.4 Shared helper: intermediate dilution
Used by C1V1 and antibody dilution.

```
fun suggestIntermediate(v1Ul: Double, minPipetteUl: Double, intermediateStockUl: Double = 10.0): Intermediate?
```
- If `v1 ≥ minPipette`, return null (no intermediate needed).
- Otherwise pick the smallest `F` from {10, 100, 1000} such that `v1 × F ≥ minPipette`.
- Intermediate = `intermediateStockUl` of stock + `intermediateStockUl × (F − 1)` of diluent.
- New transfer volume = `v1 × F` of the intermediate.
- If the intermediate volume made is < 1.2 × the transfer volume needed, scale it up.
- The diluent for the intermediate is selectable (solvent vs aqueous), and the **final vehicle % is recomputed** from that choice.

### 0.5 Libraries (Room)
- **Cell lines:** name, doubling time (h), lag after seeding (h), confluent density (cells/cm²), minimum seeding density (cells/cm²), notes
- **Compounds:** name, batch MW (g/mol, from the CoA, salt/hydrate included), purity (%), solvent, stock concentration(s), max solubility in solvent (optional), max aqueous concentration (optional), storage notes
- **Vessels** (editable defaults; tell the user to check them against their vendor's sheets):

| Vessel | Area (cm²) | Working volume |
|---|---|---|
| 96-well | 0.32 | 100 µL |
| 48-well | 0.95 | 300 µL |
| 24-well | 1.9 | 0.5 mL |
| 12-well | 3.8 | 1 mL |
| 6-well | 9.5 | 2 mL |
| 60 mm dish | 21 | 4 mL |
| 100 mm dish | 55 | 10 mL |
| T25 | 25 | 5 mL |
| T75 | 75 | 15 mL |
| T175 | 175 | 30 mL |

- **Recipes:** buffers and gels (Section 4)

---

## 1. Cells tab: Seeding, Split, Passage planner, Doubling time

### 1.1 Seeding calculator

**Inputs**
- Vessel type (from the library)
- Number of wells/vessels `nW`
- Seeding mode (pick one):
  - cells/well
  - cells/cm²
  - cells/mL in the working volume
- Working volume per well `Vw` (defaults from the vessel)
- Cell stock concentration `Cs` (manual, or from the counter)
- Viability (optional)
- Stock volume available `Vs` (optional; enables the sufficiency check)
- Overage

**Math**
```
cellsPerWell = cellsPerWell | density × area | conc × Vw
seedConc     = cellsPerWell / Vw
totalVol     = nW × Vw × (1 + overage)
totalCells   = seedConc × totalVol
stockVol     = totalCells / CsEff          (CsEff = Cs × viability?)
mediumVol    = totalVol − stockVol
```
- If `CsEff < seedConc`, use the Concentrate path, reusing the logic from the aliquot calculator (`planAliquots`).
- If `Vs` is given and `totalCells > CsEff × Vs`, return Insufficient with `maxWells = floor(CsEff × Vs / (cellsPerWell × (1 + overage)))`.
- Warn if the density is below the cell line's minimum seeding density, or above 100% of its confluent density.

**Optional: density series.** A table of rows (density, nWells). Compute each row separately and show a combined protocol; this is for density titrations.

**Output protocol example**
> Mix **275.0 µL** cell suspension + **6.33 mL** medium (6.60 mL at 5.00 × 10⁴ cells/mL). Dispense **100 µL/well** into 60 wells.

### 1.2 Split calculator

**Mode A: split ratio (area-based)**
- Inputs:
  - Volume of resuspended cells `Vr`
  - Source vessel area `Aold`
  - Split ratio 1:`N`
  - Destination vessel area `Anew` and its working volume `Vnew`
- Math:
  ```
  fraction     = Anew / (N × Aold)
  transferVol  = Vr × fraction
  mediumVol    = Vnew − transferVol
  maxVessels   = floor(Vr / transferVol)
  ```
- Warn if `transferVol > Vnew`.

**Mode B: count-based**
- Inputs: `Cs` (from the counter), target cells per vessel **or** cells/cm², destination vessel
- Math: `transferVol = targetCells / Cs`, `mediumVol = Vnew − transferVol`, plus the max-vessels check

### 1.3 Passage planner

**Growth model** (exponential with lag):
```
N(t) = N0                          for t ≤ lag
N(t) = N0 × 2^((t − lag) / Td)     for t > lag
confluentCells = confluentDensity × area
```

**Forward mode** ("What will I have?")
- Inputs: N0, vessel, cell line, hours or a target date/time
- Outputs: predicted cells and % confluence

**Backward mode** ("Ready at a given time")
- Inputs: vessel, cell line, target confluence %, target date/time (converted to hours from now)
- Math:
  ```
  targetCells = targetConf × confluentCells
  N0 = targetCells / 2^((t − lag) / Td)
  ```
- If the current total cell count is entered, also show the equivalent split ratio for a same-size vessel: `currentCells / N0`, displayed as "≈1:X".

**Warnings**
- Predicted confluence > 90% → "Growth slows near confluence; prediction overestimates."
- N0 below the minimum seeding density
- t < lag

### 1.4 Doubling time
```
Td = Δt × ln(2) / ln(N2 / N1)
```
Offer to save the result to the cell-line profile.

**Optional for v1.1:** passage-number log per flask/cell line, incremented on each split.

### 1.5 Acceptance tests: Cells

| # | Input | Expected |
|---|---|---|
| C1 | Seeding: 96-well, 60 wells, 5,000 cells/well, 100 µL, overage 10%, Cs 1.2e6 | seedConc 5.00e4/mL; totalVol 6.60 mL; totalCells 3.30e5; stock 275.0 µL; medium 6.325 mL |
| C2 | Seeding: 6-well, 6 wells, 2e4 cells/cm², 2 mL, overage 0, Cs 5e5 | cells/well 1.90e5; seedConc 9.50e4/mL; totalVol 12.00 mL; stock 2.28 mL; medium 9.72 mL |
| C3 | Same as C2 but Cs 1e5, Vs 2 mL | Insufficient; maxWells 1 |
| C4 | Split A: Vr 10 mL, T75 → T75 (15 mL), 1:5 | transfer 2.00 mL + 13.00 mL medium; maxVessels 5 |
| C5 | Split A: Vr 10 mL, T75 → T25 (5 mL), 1:5 | transfer 0.667 mL + 4.333 mL medium |
| C6 | Passage forward: N0 1e6, T75, Td 24 h, lag 0, 48 h, confluent 1e5/cm² | 4.00e6 cells; 53.3% confluence |
| C7 | Passage backward: T75, Td 24, lag 0, confluent 1e5/cm², 80% at 72 h | N0 = 7.50e5 |
| C8 | Same as C7 with lag 12 h | N0 = 1.061e6 |
| C9 | Same as C7, current cells 8e6 | equivalent split ≈ 1:10.7 |
| C10 | Doubling time: 1e6 → 4e6 in 48 h | Td = 24.0 h |

---

## 2. Compounds tab: Stock maker, Working dilution (C1V1), Vehicle check

### 2.1 Stock maker (molarity)
Uses the compound library (batch MW, purity).

Three modes; solve for the one unknown:
```
effectiveMass_mg = mass_mg × purity
V_mL   = effectiveMass_mg / (MW × C_mM) × 1000
mass_mg = C_mM × V_mL × MW / 1000 / purity
C_mM   = effectiveMass_mg / (MW × V_mL) × 1000
mg_per_mL = C_mM × MW / 1000
```
- Option: "split stock into single-use aliquots of X µL" → number of aliquots (reuses the aliquot logic)
- Warn if C exceeds the compound's max solubility in the solvent

### 2.2 Working dilution (C1V1)
- Solve any one of C1, V1, C2, V2, with mixed units. Molar ↔ mass conversion needs MW from the library.
- Output: V1 of stock + (V2 − V1) of diluent.
- If V1 < min pipette, call `suggestIntermediate` (0.4) and show both steps.
- Show the final vehicle %: stock solvent volume ÷ V2, including any solvent from the intermediate.

### 2.3 Vehicle and solubility check (built into 2.1–2.2)
- Final solvent % > max → warning; suggest a more concentrated stock, or an intermediate made in aqueous diluent
- Stock above the compound's max solubility in the solvent → warning
- Final concentration above the compound's max aqueous concentration (if entered) → "may precipitate" warning

### 2.4 Acceptance tests: Compounds

| # | Input | Expected |
|---|---|---|
| D1 | Stock maker: MW 450.5, 2.3 mg, purity 100%, target 10 mM | V = 510.5 µL |
| D2 | Stock maker: MW 1000, 50 mM, 2 mL | mass = 100.0 mg |
| D3 | C1V1: 10 mM → 10 µM, V2 10 mL | V1 = 10.0 µL + 9.990 mL; vehicle 0.1% |
| D4 | C1V1: 10 mM → 1 µM, V2 10 mL, minPipette 2 µL | V1 = 1 µL → intermediate F = 10: 10 µL stock + 90 µL diluent (1 mM), then 10 µL intermediate + 9.990 mL. Final DMSO = 0.10% if the intermediate diluent is DMSO, 0.01% if it is medium |
| D5 | mg/mL conversion: 10 mM, MW 450.5 | 4.505 mg/mL |

---

## 3. Western tab: BSA protein assay, Loading calculator, Gel recipe, Antibody dilution, Buffer scaler

### 3.0 Protein assay: BSA standard curve (port of the user's workbook)

**Source of truth:** the user's `BSA_Standard_Curve_Calculator_v4.4.xlsx`. Port its math **exactly**; do not substitute another curve model. The golden tests in 3.5 were produced by recalculating that workbook, so passing them means the app matches it. The numbers in its Excel formulas match the formulas below.

**Data model**
- `Well(row A–H, col 1–12)`: `label: String?`, `od: Double?`, `excluded: Boolean`, `empty: Boolean`
- `Standard(id S0–S10)`: `bsaVolUl: Double?` (null = not used), `waterVolUl: Double?`
- `Sample` (up to 24): `name`, `gel: Int?` (null = skip per-gel equalising)
- Settings (defaults from the workbook):

| Setting | Default | Notes |
|---|---|---|
| Experiment / project name | "Plate 1 – BSA protein assay" | |
| Reagent volume per standard well | 0.2 mL | display only (in-well concentration) |
| BSA source concentration `Csrc` | 1 µg/µL | required |
| Volume loaded per sample well `Vload` | 4 µL | |
| Flag below / above | 1 / 3 µg/µL | |
| Initial sample volume `Vinit` | 4 µL | |
| Water added to sample `Vsw` | 0 µL | blank = 0 |

- Default standards: S0–S5 = 0, 1, 2, 4, 8, 12 µL BSA with 20, 19, 18, 16, 12, 8 µL water; S6–S10 empty
- Default plate template: S0–S5 in rows A–C × columns 1–6, **all included** (curve is 0–12 µg); no wells pre-marked Excluded or Empty. Samples are typically in rows E–G.

**OD entry**
- Paste an 8 × 12 block from the clipboard (tab-, comma- or space-separated; well A1 first, numbers only). Also CSV import and manual per-well entry.
- Trim each cell; a numeric string is converted to a number; a blank or unparseable cell = no reading.
- Label matching is case-insensitive (Excel COUNTIF/AVERAGEIFS behaviour); trim whitespace too.

**Math**
```
usable(w)    = !w.excluded && !w.empty && w.od != null
blankWells   = wells with empty && !excluded && od != null
blankOD      = mean(od of blankWells), or 0 if there are none
nEmpty       = count(blankWells)

Standard i:
  mass_i     = Csrc × bsaVol_i                       (only if bsaVol_i is set)
  n_i        = count(usable wells labelled id_i)
  meanOD_i   = mean(od of those wells) − blankOD     (only if n_i > 0)
  used_i     = mass_i and meanOD_i both defined
Fit over used standards (x = mass µg/well, y = meanOD), same as Excel SLOPE / INTERCEPT / CORREL:
  slope      = Σ(x−x̄)(y−ȳ) / Σ(x−x̄)²
  intercept  = ȳ − slope·x̄
  R          = Σ(x−x̄)(y−ȳ) / sqrt(Σ(x−x̄)² · Σ(y−ȳ)²);  R² = R·R
  curveOK    = nUsed ≥ 2 && slope finite && slope > 0
Display only:
  totalAddedUl = bsaVol + water
  wellVolMl    = totalAddedUl/1000 + reagentVolMl
  concInWell   = mass / wellVolMl   (µg/mL)

DF = (Vinit + Vsw) / Vinit   if Vinit > 0, else 1

Sample s:
  n_s        = count(usable wells labelled s)
  meanOD_s   = mean(od) − blankOD                    (if n_s > 0)
  ugPerWell  = (meanOD_s − intercept) / slope         (if curveOK)
  conc_s     = ugPerWell / Vload × DF                 (µg/µL of original lysate)
  flag       = "No OD readings" if n_s = 0
               else "No curve" if !curveOK
               else "Below {min}" / "Above {max}" / "OK"
  excludedCount = count(wells labelled s with excluded = true)

Per-well concentration grid (first match wins):
  no label → blank; empty → "Empty"; excluded → "Excluded";
  label is a standard ID → show the ID; od null → "No OD"; !curveOK → "No curve";
  else (od − blankOD − intercept) / slope / Vload × DF
  (A label that is not in the sample list is still computed here; it is only counted in the checks.)
```

**Checks and status** (evaluate in this order; show the first that applies)
- `readings` = number of the 96 wells with a numeric OD
- `labelledNoOD` = labelled, not excluded, not empty, no numeric OD
- `unknownLabels` = labelled, not empty, not a standard ID, not in the sample list

| Condition | Status text |
|---|---|
| readings = 0 | "CHECK: no plate readings – paste the 8 × 12 block" |
| Csrc missing | "CHECK: enter the BSA source concentration" |
| !curveOK | "CHECK: need at least 2 standards with a BSA volume and OD readings" |
| labelledNoOD > 0 | "CHECK: {n} labelled well(s) have no OD reading" |
| unknownLabels > 0 | "CHECK: {n} sample well(s) are not in the sample list" |
| otherwise | "READY – R = {R:0.0000}, R² = {R²:0.0000}" |

**Screens**
1. **Setup:** settings, standards table (with computed mass / well volume / in-well concentration), sample dilution, sample list with gel numbers, status banner
2. **Plate:** 8 × 12 grid with three edit modes (**Label**, **Exclude**, **Empty**); paste/import ODs; colour legend (standard / sample / excluded / empty); excluded wells shown struck through
3. **Curve:** fit summary (equation, slope, intercept, R, R², standards used, blank OD, empty wells used) and a scatter of the used standards with the fitted line from 0 to 1.05 × the largest mass
4. **Results:** per-well grid (out-of-range values highlighted) and the per-sample summary table (wells used, mean OD, µg/well, µg/µL, flag, wells excluded)
5. **"Send to Loading"** passes `List<SampleConcentration(name, ugPerUl, gel)>` to 3.1

**Also:** save assay runs and plate templates (Room); export results as CSV; a "Methods" screen showing each formula with a live worked example for the first sample (as on the workbook's Methods tab).

### 3.1 Loading calculator (port of the workbook's Loading tab)

Works on concentrations from 3.0, or entered by hand (name, µg/µL, gel).

**Inputs** (workbook defaults)

| Input | Default |
|---|---|
| Target protein per lane `Mtarget` | 20 µg |
| Replicates (lanes per sample) `N` | 5 |
| Final volume per lane `Vfinal` | 20 µL |
| LDS sample buffer per lane `VLDS` (fixed volume) | 5 µL |
| Reducing agent per lane `VRA` (fixed volume) | 2 µL |
| Available lysate per sample `Vavail` | blank (not limiting) |
| Adjust to lowest-concentration sample | No |

**Math**
```
room     = Vfinal − VLDS − VRA
L        = room                          if Vavail blank
           min(room, Vavail / N)         otherwise
Per sample (conc C > 0):
  Vtarget = Mtarget / C                  ("volume for exactly the target")
  Mmax    = C × L                        ("max loadable per lane")
  Mused   = min(Mtarget, Mmax)                                   if Adjust = No
          = min(Mtarget, min over all quantified samples Mmax)   if Adjust = Yes
  Vlysate = Mused / C
  Vwater  = Vfinal − Vlysate − VLDS − VRA     ("n/a" if Vlysate > room + 1e-6)
  Totals for N lanes: lysate, water, LDS, RA, total mix = per-lane × N
  Status (first match, tolerance 1e-6):
    no concentration                         → "No concentration"
    Vlysate > room                           → "Lysate does not fit in the final volume – lower the target or concentrate"
    Adjust ≠ Yes and Mused < Mtarget         → "Below target: lane holds only {Mused:0.0#} µg"
    Vavail set and Vlysate × N > Vavail      → "Not enough lysate for {N} lanes"
    else                                     → "OK"
Per-gel equalising (samples with a gel number):
  Mgel    = min(Mused) over samples on the same gel
  Vload   = Vfinal × Mgel / Mused            ("volume of the mix to load")
  loaded  = Vload / Vfinal × Mused  (= Mgel)
Plan summary:
  lowest-concentration sample = the sample with the smallest Mmax, and its concentration
  protein per lane used for all = Mtarget (Adjust No) or min(Mtarget, min Mmax) (Adjust Yes)
  message:
    no samples      → "No quantified samples yet – complete Setup and the Plate Map."
    Adjust Yes, reduced → "Adjusted: every sample loaded at {M:0.0#} µg per lane – limited by {name} ({C:0.000} µg/µL)."
    Adjust Yes, not reduced → "Target of {Mtarget} µg per lane is achievable for every sample."
    Adjust No       → "Adjust is off: each sample is at {Mtarget} µg, or the most its lane holds (flagged below). The load volumes equalise each gel."
```

**App additions (not in the workbook)**
- Warn if `Vlysate < minPipette` and suggest diluting that lysate
- Lane map per gel (lane #, sample, µg loaded, volume of mix to load), with a ladder lane
- Reminder line: "Heat at [user setting] before loading"

**Output**
- Per-sample table: conc, Vtarget, Mmax, Mused, lysate, LDS, RA, water, final volume, status
- Totals for N lanes per sample
- Per-gel load table: gel, lowest protein on gel, volume of mix to load, protein loaded

### 3.2 Gel recipe (hand-cast SDS-PAGE; hide if the user uses precast gels)
- Default recipe template (**editable**; the user should confirm against their lab's protocol)
- **Resolving gel, per 10 mL at X%:**
  - 30% acrylamide/bis: `X/30 × 10 mL`
  - 1.5 M Tris pH 8.8: 2.5 mL
  - 10% SDS: 0.1 mL
  - 10% APS: 0.1 mL
  - TEMED: 0.004 mL
  - Water: to 10 mL
- **Stacking gel, per 5 mL at 4–5%:**
  - 30% acrylamide/bis: `X/30 × 5 mL`
  - 1.0 M Tris pH 6.8: 0.63 mL
  - 10% SDS: 0.05 mL
  - 10% APS: 0.05 mL
  - TEMED: 0.005 mL
  - Water: to 5 mL
- Inputs: resolving %, number of gels, volume per gel (presets for mini gels 0.75 / 1.0 / 1.5 mm; editable), overage
- Scale linearly; show APS/TEMED last ("add immediately before pouring")
- Optional: suggest a gel % from the target protein's MW range (editable lookup table)

### 3.3 Antibody dilution
- Modes:
  - **Ratio:** 1:N in total volume V → antibody = V/N
  - **Concentration:** stock mg/mL → target µg/mL
- Diluent options: TBST + X% milk or BSA → grams of milk/BSA = `X/100 × V(mL)` g
- Inputs: number of membranes/strips × volume each
- If the antibody volume < minPipette, use `suggestIntermediate` (pre-dilution) **or** offer to raise the total volume
- Save common antibodies (name, host, dilution, blocking agent, primary/secondary)

### 3.4 Buffer/recipe scaler
- Recipe = list of components, each one of:
  - molar (concentration + MW) → grams
  - % w/v → grams
  - % v/v → mL
  - X stock → volume
- Scale to any final volume; convert an n× stock to 1× working
- Ship editable templates: 10× TBS, TBST, 1× Tris-glycine-SDS running buffer, transfer buffer (with/without methanol), RIPA

### 3.5 Acceptance tests: Western

#### Golden tests for 3.0 and 3.1 (expected values come from the user's workbook, recalculated)
Tolerance: 1e-6 relative on computed values; status strings must match exactly.

**Golden plate (scenario A input)**
- Standards (OD, triplicate in rows A, B, C):

| Std | Col | BSA µL | A | B | C |
|---|---|---|---|---|---|
| S0 | 1 | 0 | 0.112 | 0.118 | 0.115 |
| S1 | 2 | 1 | 0.221 | 0.214 | 0.226 |
| S2 | 3 | 2 | 0.327 | 0.333 | 0.320 |
| S3 | 4 | 4 | 0.548 | 0.541 | 0.556 |
| S4 | 5 | 8 | 0.962 | 0.975 | 0.951 |
| S5 | 6 | 12 | 1.301 (excl.) | 1.322 (excl.) | 1.288 (excl.) |

(The test marks the S5 wells Excluded on purpose, to exercise exclusion. The app's default template leaves S5 included.)

- Empty (blank) wells A7, B7, C7: 0.098, 0.101, 0.095
- Samples (OD in rows E, F, G):

| Sample | Col | Gel | E | F | G |
|---|---|---|---|---|---|
| Ctrl | 1 | 1 | 0.512 | 0.498 | 0.505 |
| OTX-1 | 2 | 1 | 0.640 | 0.655 | 0.633 |
| OTX-5 | 3 | 2 | 0.382 | 0.371 | 0.390 |
| Dilute | 4 | 2 | 0.231 | 0.240 | 0.410 (G4 excluded) |

- Settings: workbook defaults, except water added to sample = 4 µL (DF = 2)

| # | Check | Expected |
|---|---|---|
| B1 | Plate checks | readings 33; standards used 5; labelledNoOD 0; unknownLabels 0 |
| B2 | Blank | blankOD 0.098; nEmpty 3 |
| B3 | Standard mean ODs (blank-subtracted) | S0 0.017000; S1 0.1223333; S2 0.2286667; S3 0.4503333; S4 0.8646667; S5 n = 0, not used |
| B4 | Fit | slope 0.10623333; intercept 0.0179; R 0.99991938; R² 0.99983876 |
| B5 | Status | "READY – R = 0.9999, R² = 0.9998" |
| B6 | Ctrl | n 3; mean OD 0.407; 3.6626922 µg/well; 1.8313461 µg/µL; OK; excluded 0 |
| B7 | OTX-1 | n 3; 0.5446667; 4.9585817 µg/well; 2.4792909 µg/µL; OK |
| B8 | OTX-5 | n 3; 0.283; 2.4954503 µg/well; 1.2477251 µg/µL; OK |
| B9 | Dilute | n 2; 0.1375; 1.1258237 µg/well; 0.5629118 µg/µL; "Below 1"; excluded 1 |
| B10 | Per-well grid | E1 1.8642924; F1 1.7983997; G1 1.8313461; E2 2.4667399; G4 "Excluded"; A6 "Excluded"; A1 "S0" |
| B11 | Error: add label "Ctrl" at H11 (no OD) and "Mystery" at H12 (OD 0.300) | readings 34; labelledNoOD 1; unknownLabels 1; status "CHECK: 1 labelled well(s) have no OD reading"; H11 "No OD"; H12 computes 0.8664889 |
| B12 | Error: clear the BSA volumes of S1–S10 | standards used 1; curve not fitted; status "CHECK: need at least 2 standards with a BSA volume and OD readings" |
| B13 | Error: empty plate | status "CHECK: no plate readings – paste the 8 × 12 block" |

**Loading, scenario A** (Adjust = No, Vavail blank): room 13, L 13; lowest sample Dilute 0.5629118

| Sample | Vtarget | Mmax | Mused | Lysate | Water | Status | Gel | Mgel | Load vol |
|---|---|---|---|---|---|---|---|---|---|
| Ctrl | 10.920929 | 23.807499 | 20 | 10.920929 | 2.079071 | OK | 1 | 20 | 20.000 |
| OTX-1 | 8.066823 | 32.230781 | 20 | 8.066823 | 4.933177 | OK | 1 | 20 | 20.000 |
| OTX-5 | 16.029171 | 16.220427 | 16.220427 | 13 | 0 | "Below target: lane holds only 16.22 µg" | 2 | 7.317854 | 9.023010 |
| Dilute | 35.529543 | 7.317854 | 7.317854 | 13 | 0 | "Below target: lane holds only 7.32 µg" | 2 | 7.317854 | 20.000 |

Totals ×5 for Ctrl: lysate 54.604643, water 10.395357, LDS 25, RA 10, total 100.

**Loading, scenario B** (Adjust = Yes): protein for all = 7.317854; message "Adjusted: every sample loaded at 7.32 µg per lane – limited by Dilute (0.563 µg/µL)."

| Sample | Lysate | Water | Status | Load vol |
|---|---|---|---|---|
| Ctrl | 3.995888 | 9.004112 | OK | 20 |
| OTX-1 | 2.951591 | 10.048409 | OK | 20 |
| OTX-5 | 5.864957 | 7.135043 | OK | 20 |
| Dilute | 13 | 0 | OK | 20 |

**Loading, scenario C** (Adjust = No, Vavail = 40 µL): L = min(13, 40/5) = 8

| Sample | Mused | Lysate | Water | Status | Mgel | Load vol |
|---|---|---|---|---|---|---|
| Ctrl | 14.650769 | 8 | 5 | "Below target: lane holds only 14.65 µg" | 14.650769 | 20.000 |
| OTX-1 | 19.834327 | 8 | 5 | "Below target: lane holds only 19.83 µg" | 14.650769 | 14.773144 |
| OTX-5 | 9.981801 | 8 | 5 | "Below target: lane holds only 9.98 µg" | 4.503295 | 9.023010 |
| Dilute | 4.503295 | 8 | 5 | "Below target: lane holds only 4.5 µg" | 4.503295 | 20.000 |

#### Other Western tests

| # | Input | Expected |
|---|---|---|
| W1 | Loading, manual entry, defaults: A 2.0, B 3.0 µg/µL | A lysate 10.000 + water 3.000; B 6.667 + 6.333; A totals ×5: lysate 50, water 15, total 100 |
| W2 | W1 plus C 1.0 µg/µL, all on gel 1 | C Mmax 13 → lysate 13, water 0, "Below target: lane holds only 13.0 µg"; Mgel 13; load volumes A 13.000, B 13.000, C 20.000 |
| W3 | Loading: sample at 15 µg/µL (app addition) | lysate 1.333 µL < 2 µL → min-pipette warning |
| W4 | Gel: 12% resolving, 10 mL | acrylamide 4.000 mL; Tris 2.500; SDS 0.100; APS 0.100; TEMED 0.004; water 3.296 mL |
| W5 | Antibody: 1:1000 in 10 mL | 10.0 µL + 9.990 mL |
| W6 | Antibody: 1:5000 in 5 mL, minPipette 2 | 1.0 µL → suggest 1:10 pre-dilution (10 µL Ab + 90 µL diluent), then 10 µL of it + 4.990 mL; or raise the volume to 10 mL (2 µL) |
| W7 | Antibody: stock 1 mg/mL → 0.5 µg/mL in 10 mL | 5.0 µL |
| W8 | 5% milk in 20 mL | 1.00 g |
| W9 | 1× running buffer, 1 L: 25 mM Tris (MW 121.14), 192 mM glycine (MW 75.07), 0.1% SDS | Tris 3.029 g; glycine 14.413 g; SDS 1.000 g |
| W10 | 10× TBS → 1 L of 1× TBST (0.1% Tween-20) | 100 mL 10× TBS + 1.0 mL Tween-20 + 899 mL water |

---

## 4. Integration points

### 4.1 Protein assay → Loading
```kotlin
data class SampleConcentration(val name: String, val ugPerUl: Double, val gel: Int?, val source: String = "BSA assay")
```
- "Send to Loading" on the BSA Results screen passes `List<SampleConcentration>` via `ResultHandoff`; the loading calculator also accepts manual entries

### 4.2 Other handoffs
- Cell counter / aliquot → Seeding (Cs, viability)
- Passage planner → Seeding (N0 as cells/vessel)
- Stock maker → C1V1 (Cstock)
- Every tool → experiment log entry (date, tool, inputs, protocol text) → CSV/text export

---

## 5. Build order
1. Shared infrastructure (Section 0) + migrate the aliquot calculator into the shell
2. Cells: Seeding → Split → Doubling time → Passage planner
3. Compounds: Stock maker → C1V1 + intermediate helper → vehicle checks
4. Western: BSA assay (3.0) → Loading (3.1), passing the golden tests → Antibody → Buffer scaler → Gel recipe
5. Libraries (cell lines, compounds, antibodies, recipes) + handoffs
6. v1.1: passage log

## 6. Definition of done
- All acceptance tests in 1.5, 2.4 and 3.5 pass (`./gradlew test`)
- Compose UI tests cover input parsing, unit switching, warnings and each result type
- Every result screen produces a copyable plain-text protocol
- No display rounding feeds back into calculations

## 7. Open questions for the user (confirm before or during the build)
1. Which plate/flask formats do you actually use? Confirm the areas and working volumes.
2. Default max DMSO: 0.1%, or higher for some compounds?
3. Hand-cast or precast gels? (If precast, skip 3.2.)
4. Which plate reader do you use, and what does its export look like? (This decides whether to add a direct file import alongside paste.)
