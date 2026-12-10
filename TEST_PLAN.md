# Test plan: LabTools (Cell Aliquot Calculator)

Goal: before anything goes onto a phone, prove that the numbers are right and that the screens show them correctly. Lead with the math, since a wrong volume at the bench is the costly failure.

**Status key:** ✅ passes · 🟡 written, not yet run (needs a device or a Mac) · ⬜ not written

## Run before every push

| Step | Command | Needs | Status |
|---|---|---|---|
| 1. Shared math tests (JVM) | `./gradlew :calc:jvmTest` | any machine | ✅ 65 pass |
| 2. Android unit tests | `./gradlew :app:testDebugUnitTest` | Android SDK | ✅ 20 pass |
| 3. Lint | `./gradlew :app:lintDebug` | Android SDK | ✅ no issues |
| 4. UI tests on the phone | `./gradlew connectedAndroidTest` | Android phone over USB | ✅ 22 pass |
| 5. Shared math on iOS | `./gradlew :calc:iosSimulatorArm64Test` | Mac | 🟡 same 65 tests |
| 6. iOS tests | `xcodebuild test` (see MAC_SESSION.md) | Mac + Xcode | 🟡 16 written |
| 7. Manual bench check | checklist at the end | phones | ⬜ |

Steps 1–6 also run on GitHub Actions (`.github/workflows/ci.yml`): 1–4 on every push, 5–6 on pushes to `main`. Push only when steps 1–6 are green. Step 7 is required before the first install that anyone uses at the bench.

## 1. Shared calculation (`calc/src/commonTest`)

These tests are written with `kotlin.test`, so the same files run on the JVM (step 1) and on the iOS simulator (step 5).

| File | What it covers |
|---|---|
| `AcceptanceTest` | All 10 acceptance cases from spec §8 at the spec's tolerances, plus the round trip `bulkStock × Cs / bulkTotal == Ct` |
| `ValidationAndFormatTest` | Every hard error, each warning (minimum pipetting volume, intermediate dilution, maxN = 0), parsing, µL↔mL conversion, scientific notation, protocol and share text |
| `EdgeCaseAndInvariantTest` › `BoundaryTest` | Exactly ±2 % from the target counts as Split; just past it is Dilute or Concentrate. Viability can tip the case. The `floor` guard (0.3 / 0.1 mL gives 3, not 2). Requesting maxN versus maxN + 1. 0 % overage and spin loss. 100 % viability behaves like no viability. |
| `CombinationTest` | Viability with Concentrate, overage with Split and with Concentrate, Insufficient arising from Split and from Concentrate (the shortfall uses recoverable cells) |
| `InvariantTest` | 5,000 seeded random inputs: stock + diluent = total, volumes never negative, never uses more stock than exists, Dilute's round trip, Concentrate's resuspend × Ct = cells needed, `n ≤ maxN`, maxN is the largest count that fits, more stock never lowers maxN, any `n ≤ maxN` is never Insufficient |
| `WorkingsTest` | "Show the math": the step-by-step working for every case. Each answer is the protocol's own figure, steps come in order, viability comes first when set, the ±2 % test for Split, spin loss for Concentrate, where an Insufficient shortfall comes from, a quotient is cut (not rounded) before rounding down, forced units and the diluent name carry through, and 5,000 seeded random inputs always give a complete working |
| `DisplayEdgeTest` | Halves round away from zero and there is no "-0.0"; the 9.995 → 10ⁿ⁺¹ carry; negative exponents; very large and very small volumes; parsing limits (±30 exponent, "NaN", "Infinity", "1.2.3"); intermediate-dilution factor choice |

## 2. Android ViewModel (`app/src/test`)

`AliquotViewModelTest` (18 tests) runs on the JVM with `InMemorySettingsStore` and `kotlinx-coroutines-test`:
- Parsing the form into an input.
- A separate error for each blank field, and Kotlin validation messages reaching their field.
- A whole-number N in Specific mode; Max mode ignoring the N field.
- Blank overage and spin loss falling back to the defaults, blank viability meaning off, and percent fields stored as fractions.
- An error in an Advanced field opening that section, and editing clearing errors.
- Defaults seeding the form only once.
- The minimum-pipetting and display settings reaching the result.
- The unit toggle converting the typed value and storing mL.
- Navigation, and saving settings.
- Presets: save, apply, replace by name, delete, and ignoring a blank name.

`PresetCodecTest` covers preset storage round trips and skips corrupt lines.

## 3. Android UI (`app/src/androidTest`, on the phone)

**`AliquotUiTest` (9 tests):**
- Mantissa/exponent parsing.
- µL entry stored as mL, and toggle conversion.
- Inline errors for zero and blank fields.
- The results screen for all four cases.

**`AliquotUiFlowTest` (13 tests):**
- Specific number shows the N field, and Max hides it.
- A specific N is used; too many shows Insufficient.
- The Settings screen rejects bad values and saves good ones; forcing µL changes how results read.
- Saving a preset, then loading it from its chip.
- Copy puts the protocol on the clipboard.
- Share sends plain text through the chooser (Espresso Intents).
- Back returns to Input with the form kept.
- The light theme renders.
- At 200 % font size the protocol is still reachable.
- "Show the math" opens the working scrolled into view, with the protocol's figures, and closes it again.
- Every action, including "Show the math", is clickable and at least 48 dp tall.

## 4. iOS (`ios/`)

**`CellAliquotTests/AppModelTests` (12 XCTest tests):**
- Each Kotlin result type maps to the right case.
- A separate error for each blank field, and the Kotlin validation message reaching its field.
- An error in an Advanced field opening that section, and editing clearing errors.
- The unit toggle stores mL; percent fields become fractions, and blanks use the defaults.
- Settings and presets persist across launches.
- The shared formatting reads the same as on Android.

**`CellAliquotUITests/LabToolsUITests` (4 XCUITest tests):**
- Acceptance case 1 shows "24 aliquots of 1.00 mL" and the DILUTE label.
- A zero concentration shows its inline error.
- The µL toggle converts the typed value.
- "Show the math" opens the working scrolled into view, with case 1's figures, and closes it again.

## 5. Not automated

- **Rotation:** the app is portrait-only on iOS. On Android its state lives in the ViewModel, so it survives rotation. A rotation test needs a device and is worth adding to the manual check.
- **TalkBack and VoiceOver:** reading order is checked by hand (below).

## 6. Manual bench check (before first real use) ⬜

On each phone:
- **Acceptance table:** enter each row of the spec's table and compare the screen with the expected values.
- **Warnings:** each appears where expected (cases 5, 6 and 8).
- **Share:** works into the ELN or email app you actually use, and the text reads well there.
- **Persistence:** settings and presets survive closing and reopening the app.
- **Keyboard:** never hides the field you're typing in.
- **Themes:** dark and light both look right.
- **Screen reader:** TalkBack or VoiceOver reads each field label and the warning card.
- **Rotation (Android):** the form and result are kept.
- **Icon:** the LabTools icon looks right on the home screen (Android masks it to its own shape).
