# LabTools: conventions for every agent

Read this first, then your section of `docs/specs/`, then `docs/STATUS.md`.

LabTools is a set of lab calculators for Android (Kotlin, Jetpack Compose, Material 3) with an iOS app for the aliquot tool. The aliquot calculator is built and shipping. The build plan for the remaining tools is `docs/labtools-multi-agent-dev-plan.md`.

## Requirements

- `docs/specs/labtools-module-specs.md` (Cells, Compounds, Protein assay, Western) and `docs/specs/cell-aliquot-app-build-spec.md` are the requirements.
- `docs/reference/BSA_Standard_Curve_Calculator_v4.4.xlsx` is the reference implementation for the protein assay and loading math. **Match it exactly. Never "improve" its formulas.** Never edit the original workbook. Work on a copy.
- If a spec is ambiguous, **don't guess**. Add a question to `docs/QUESTIONS.md` and use the most conservative reading until the lead answers it.

## Module ownership

Edit only the paths you own. Shared files (root Gradle files, `settings.gradle.kts`, `gradle/libs.versions.toml`, this file, `docs/STATUS.md`) are changed only by the lead. Request a change to them in `docs/STATUS.md` (Requests column) or `docs/QUESTIONS.md`.

| Path | Gradle | Owner |
|---|---|---|
| `calc/src/**` | `:calc` | the aliquot calculator, done. Lead only. |
| `calc/common/` | `:calc:common` | T-common (`src/commonTest`), I-common (`src/commonMain`) |
| `calc/cells/` | `:calc:cells` | T-cells / I-cells |
| `calc/compounds/` | `:calc:compounds` | T-compounds / I-compounds |
| `calc/protein/` | `:calc:protein` | T-protein (also `docs/reference/golden/`) / I-protein |
| `calc/western/` | `:calc:western` | T-western / I-western |
| `core/ui/` | `:core:ui` | UI-kit (Phase 2) |
| `data/` | `:data` | Data (Phase 2) |
| `feature/<x>/` | `:feature:<x>` | F-x (Phase 3), one each for cells, compounds, protein, western. The aliquot screens stay in `app/`. |
| `app/` | `:app` | Integrator (navigation graph: lead) |

## Calculation modules (`calc/`)

- **No Android in `calc/`.** The calc modules are Kotlin Multiplatform with JVM and iOS targets, so `commonMain` may use only the Kotlin standard library. That means no `java.*`, no `String.format`, no `Math.*`; use `kotlin.math`. The build enforces this.
- **Public APIs are contracts.** Their signatures were set in Phase 0. Only the lead changes them. Propose a change in `docs/QUESTIONS.md`.
- **Doubles at full precision internally. Round for display only.** Display text (`fixed()`, `formatDecimals()`, `formatSci()` in `:calc:common`) must never be parsed back into a calculation.
- Fractions, not percents, unless the contract says otherwise (overage 0.10 = 10 %). A field name's suffix gives its unit: `Ul` = µL, `Ml` = mL, `Ug` = µg, `Mm` = mM, `Cm2` = cm², `H` = hours.
- Validation: `validateX(input): List<FieldError>`, where `field` is the input property's name exactly as written in the data class. Planning functions throw `IllegalArgumentException` on invalid input. The protein assay is the exception: it never throws and reports problems through `AssayStatus`.
- Counts of "how many fit" use `safeFloor()` (the 1e-9 guard).
- Status, flag and warning strings that the spec quotes must match it character for character, including the en dash (–), × and ² characters.

## Test-first rule

- Acceptance tests are written **before** the implementation, and **by a different agent** from the one implementing.
- Tests go in `calc/<x>/src/commonTest/kotlin/com/example/labtools/calc/<x>/`. They use `kotlin.test` (`@Test`, `assertEquals`, `assertFailsWith`), which runs on JUnit 5 on the JVM.
- Every row of the spec's test table gets a test named after it, for example `C1_seeding96Well`. Add validation-error tests and the edge cases the spec names.
- Tolerances: 1e-6 relative for the protein golden values. For other rows, compare at the precision the spec shows (for example "6.325 mL" means within 0.0005 mL). Strings must match exactly.
- **Implementers never edit test files.** If a test looks wrong, write it up in `docs/QUESTIONS.md` and stop. The lead decides.

## Commands

The JDK is at `~/Library/Java/jdk-17`, so set `JAVA_HOME` before running Gradle:

```bash
export JAVA_HOME=~/Library/Java/jdk-17/Contents/Home
```

One module (no Android SDK needed). The second task proves `commonMain` uses no JVM-only API:

```bash
INCLUDE_APP=false ./gradlew :calc:cells:jvmTest :calc:cells:compileCommonMainKotlinMetadata
```

All calc tests, plus coverage (Gate 1 needs ≥ 90 % of lines):

```bash
INCLUDE_APP=false ./gradlew jvmTest koverHtmlReport koverVerify
```

Whole build, including the Android app and lint:

```bash
./gradlew build
```

This Mac has no Xcode, so the root build skips the iOS link and simulator-test tasks here (it prints "No Xcode found"). CI's macOS job runs them.

A `local.properties` with `sdk.dir=/Users/amiller4/Library/Android/sdk` is needed for anything that includes `:app`. Git ignores it, so copy it into a fresh worktree.

## Android modules (`core/ui`, `data`, later `feature/*`)

- Kotlin + Jetpack Compose + Material 3, minSdk 26, compileSdk 36. The existing app's look is the "Contact Sheet" design system in `app/src/main/kotlin/com/example/cellaliquot/ui/ContactSheet.kt`. New UI follows it.
- Unit and UI tests run on the JVM with Robolectric (`./gradlew :core:ui:testDebugUnitTest`, `:data:testDebugUnitTest`). Annotate Robolectric test classes with `@RunWith(RobolectricTestRunner::class)` and `@Config(sdk = [35])`. There's no emulator on this Mac, so instrumented tests (`connectedAndroidTest`) run only in CI.
- Calculation code lives in `calc/`; Android modules call it and never re-implement it. Parse and format numbers with `:calc:common`.

## Status and questions

- `docs/STATUS.md` is the board, and the lead updates it. In your final message, report: files changed, the test command and its result, any spec deviations with the reason, and open questions.
- `docs/QUESTIONS.md` holds open questions. Append yours with your agent name, and never delete someone else's.
- Commit, push or merge only when the lead tells you to.
