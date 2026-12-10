# Build Spec: Cell Aliquot Calculator (Android)

## Goal
Build a native Android app for lab use. The user enters a cell suspension's **concentration (cells/mL)** and **total volume**, plus a **target concentration** and **aliquot volume**. The app tells them exactly how to make the aliquots: how much stock, how much diluent, and how many aliquots are possible. If the stock is too dilute, it gives spin-down/resuspension instructions instead.

Build in this order. Get the calculation code and its unit tests passing before starting the UI.

---

## 1. Tech stack
- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Architecture:** Single activity, one `ViewModel`, unidirectional state (`StateFlow`)
- **minSdk:** 26, **targetSdk:** latest stable
- **Calculation code:** a pure Kotlin file/module with **no Android dependencies**, unit-tested with JUnit
- **Optional persistence:** DataStore (presets/settings), Room (history)
- **Build:** Gradle Kotlin DSL, version catalog

---

## 2. Inputs

| Field | Units | Required | Default | Notes |
|---|---|---|---|---|
| Stock concentration `Cs` | cells/mL | yes | — | Enter as mantissa + exponent (e.g. `2.4` × 10^`6`) |
| Stock volume `Vs` | µL or mL (toggle) | yes | — | Store internally in mL |
| Target concentration `Ct` | cells/mL | yes | — | Mantissa + exponent |
| Aliquot volume `Va` | µL or mL (toggle) | yes | — | Store internally in mL |
| Number of aliquots `N` | count | no | max possible | If blank, compute the maximum |
| Overage | % | no | 5% | Extra volume for pipetting loss (bulk mix only) |
| Viability | % | no | off | If set, available cells = `Cs × Vs × viability` |
| Spin-down cell loss | % | no | 15% | Used only in the Concentrate case |
| Min pipetting volume | µL | settings | 2 µL | Triggers a warning below this |
| Display precision | µL | settings | 0.1 µL | Rounding for display only |

---

## 3. Math

Do all math in mL and cells, using `Double`. Round **only for display**.

```
cellsPerAliquot = Ct × Va
availableCells  = Cs × Vs × (viability ?: 1.0)
effectiveCs     = Cs × (viability ?: 1.0)
```

Decide the case using a relative tolerance of ±2%:

### Case A: Dilute (`effectiveCs > Ct`)
- `dilutionFactor = effectiveCs / Ct`
- `maxN = floor(availableCells / (cellsPerAliquot × (1 + overage)))`
- `N = requested ?: maxN`
- **Bulk mix (primary instruction):**
  - `Vfinal = N × Va × (1 + overage)`
  - `stockVol = Vfinal × Ct / effectiveCs`
  - `diluentVol = Vfinal − stockVol`
- **Per tube (secondary instruction):**
  - `perTubeStock = Va × Ct / effectiveCs`
  - `perTubeDiluent = Va − perTubeStock`

### Case B: Split only (`effectiveCs ≈ Ct`, within ±2%)
- `maxN = floor(Vs / (Va × (1 + overage)))`
- Instruction: "Dispense N × Va directly from the stock."

### Case C: Concentrate (`effectiveCs < Ct`)
- `recoverableCells = availableCells × (1 − spinLoss)`
- `maxN = floor(recoverableCells / (cellsPerAliquot × (1 + overage)))`
- `cellsNeeded = N × cellsPerAliquot × (1 + overage)`
- `volToSpin = cellsNeeded / effectiveCs / (1 − spinLoss)`
- `resuspendVol = cellsNeeded / Ct`
- Instruction: "Spin down X mL of stock, aspirate the supernatant, resuspend the pellet in Y mL, then dispense N × Va."

### Case D: Insufficient
If `N` was requested and `N > maxN`, return `Insufficient` with:
- `maxN`
- `shortfallCells = N × cellsPerAliquot × (1 + overage) − usableCells`, where `usableCells` is `availableCells` (A/B) or `recoverableCells` (C)

---

## 4. Calculation API

```kotlin
data class AliquotInput(
    val stockConc: Double,          // cells/mL
    val stockVolMl: Double,
    val targetConc: Double,         // cells/mL
    val aliquotVolMl: Double,
    val nRequested: Int? = null,
    val overage: Double = 0.05,     // fraction
    val viability: Double? = null,  // fraction, null = not applied
    val spinLoss: Double = 0.15,    // fraction
    val minPipetteUl: Double = 2.0
)

sealed class AliquotPlan {
    abstract val warnings: List<String>

    data class Dilute(
        val n: Int, val maxN: Int, val dilutionFactor: Double,
        val bulkStockMl: Double, val bulkDiluentMl: Double, val bulkTotalMl: Double,
        val perTubeStockUl: Double, val perTubeDiluentUl: Double,
        override val warnings: List<String>
    ) : AliquotPlan()

    data class SplitOnly(
        val n: Int, val maxN: Int,
        override val warnings: List<String>
    ) : AliquotPlan()

    data class Concentrate(
        val n: Int, val maxN: Int,
        val spinStockMl: Double, val resuspendMl: Double,
        override val warnings: List<String>
    ) : AliquotPlan()

    data class Insufficient(
        val requestedN: Int, val maxN: Int, val shortfallCells: Double,
        override val warnings: List<String>
    ) : AliquotPlan()
}

sealed class ValidationError { /* one subtype per bad field */ }

fun validate(input: AliquotInput): List<ValidationError>
fun planAliquots(input: AliquotInput): AliquotPlan
```

---

## 5. Validation and warnings

**Hard errors (block calculation):**
- Any concentration or volume ≤ 0, NaN or blank
- `N` ≤ 0
- Viability not in (0, 100]%
- Overage or spin loss not in [0, 100)%
- Aliquot volume larger than the total stock volume in the Split case

**Warnings (show with the result):**
- Per-tube stock volume < min pipetting volume → "Per-tube volume too small to pipette accurately. Use the bulk mix or make an intermediate dilution."
- Bulk stock volume < min pipetting volume → suggest an intermediate dilution with a specific factor (for example 1:10)
- Concentrate case → "Assumes X% cell loss during centrifugation. Recount after resuspension."
- `maxN == 0` → "Not enough cells for even one aliquot."

---

## 6. Screens (Compose)

### Input screen
- Concentration fields as **mantissa + "× 10^" + exponent** (numeric keyboards)
- Volume fields with **µL/mL segmented toggle**
- Radio: "Max aliquots" / "Specific number" (shows the N field)
- Expandable "Advanced" section: overage, viability, spin loss
- Calculate button; inline field errors

### Results screen
- **Headline:** case label + N aliquots (and max possible)
- **Protocol card** in plain language, for example:
  > Combine **10.00 mL** cell stock + **14.00 mL** medium (24.00 mL total). Mix gently. Dispense **24 × 1.00 mL**.
- **Per-tube card** (Dilute case only): stock µL + diluent µL
- **Summary:** total cells available, cells per aliquot, dilution factor, final concentration
- **Warnings** in a highlighted card
- **Actions:** Copy protocol / Share (plain text for an ELN), Save preset

### Settings
- Min pipetting volume, display precision, default overage, default spin loss

### Optional
- Presets (named: cell line + target conc + aliquot vol), stored in DataStore
- History of past calculations, stored in Room

---

## 7. Formatting rules
- Volumes ≥ 1 mL show in mL (2 decimals); < 1 mL show in µL (1 decimal), unless the user forces units.
- Cell numbers in scientific notation with 2–3 significant figures (for example `2.40 × 10⁶`).
- Never round intermediate values.

---

## 8. Acceptance tests (must pass)

Tolerances: volumes ±0.01 mL / ±0.1 µL; counts exact.

| # | Input | Expected |
|---|---|---|
| 1 | Cs=2.4e6, Vs=10 mL, Ct=1e6, Va=1 mL, overage=0 | **Dilute**, maxN=24, N=24; bulk stock 10.00 mL + diluent 14.00 mL (24.00 total); per tube 416.7 µL stock + 583.3 µL diluent; dilution factor 2.4 |
| 2 | Same as #1, overage=5% | maxN=22 (floor of 22.857) |
| 3 | Same as #1, N=20, overage=5% | Vfinal=21.00 mL; stock 8.75 mL; diluent 12.25 mL |
| 4 | Cs=1e6, Vs=5 mL, Ct=1e6, Va=1 mL, overage=0 | **SplitOnly**, maxN=5 |
| 5 | Cs=5e5, Vs=20 mL, Ct=2e6, Va=0.5 mL, overage=0, spinLoss=15% | **Concentrate**, maxN=8; for N=8: spin 18.82 mL, resuspend in 4.00 mL |
| 6 | Same as #1, N=30 | **Insufficient**, maxN=24, shortfall=6.0e6 cells |
| 7 | Cs=2.4e6, Vs=10 mL, viability=90%, Ct=1e6, Va=1 mL, overage=0 | effective Cs=2.16e6, maxN=21 |
| 8 | Cs=1e8, Vs=1 mL, Ct=1e5, Va=1 mL, N=10, overage=0 | Dilute; per-tube stock 1.0 µL → **min-pipette warning** |
| 9 | Any concentration = 0 or negative | Validation error, no plan |
| 10 | Cs=1.01e6, Ct=1e6 (within 2%) | SplitOnly, not Dilute |

Also add:
- **Compose UI tests:** mantissa/exponent parsing, µL↔mL toggle conversion, error display, the results screen rendering each case
- A **round-trip check** in tests: for Dilute, `(bulkStockMl × Cs) / bulkTotalMl == Ct`

---

## 9. Deliverables
1. Android Studio project that builds with `./gradlew assembleDebug`
2. Passing `./gradlew test` (all acceptance tests) and `connectedAndroidTest` (UI tests)
3. README: build steps, how to sideload a debug APK, and how to make a signed release APK
4. Clean, commented calculation code, kept separate from the UI

## 10. Out of scope (for v1)
- Cloud sync, accounts
- Hemocytometer/counter image analysis
- Multi-stock pooling
