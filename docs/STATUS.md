# Status board

**Phase:** 4 merged (app shell, Sonnet Integrator), next Phase 5 (Haiku verifier). main merged in (Show the math, PR #2/#3). Gate 2 passed on 2026-12-10. Gate 0 and Gate 1 passed on 2026-12-10.

**Gate 1:** 421/421 calc tests green (aliquot 52, common 94, cells 75, compounds 56, protein 76, western 68; western is now 49 after the gel recipe was removed, U3). Line coverage 97.4 % overall (Kover; every module ≥ 93.9 %). No TODO in calc/. The lead spot-checked at least 3 tests per module against the spec tables when merging. `./gradlew build` is green.

**States:** todo · red (tests written, failing) · green (tests pass) · review · merged

**Integration branch:** `claude/labtools-multi-agent-dev-21bcf1`, the lead's worktree. Agent branches are `p<phase>/<agent>`, merged here by the lead. Nothing is pushed to `main` without the user.

## Phase 0: scaffold and contracts

| Workstream | Owner | State | Notes |
|---|---|---|---|
| Layout, Gradle modules, Kover | Lead | merged | `:calc:common`, `:calc:cells`, `:calc:compounds`, `:calc:protein`, `:calc:western` |
| Contracts (stub APIs) | Lead | merged | Every public function is `TODO()` |
| CLAUDE.md, STATUS, QUESTIONS | Lead | merged | |

## Phase 1: calculation modules

| Workstream | Owner | State | Blockers | Requests |
|---|---|---|---|---|
| calc/aliquot tests | (existing) | merged | | Already done: 52 tests in `calc/src/commonTest` |
| calc/aliquot implementation | (existing) | merged | | |
| calc/common tests | T-common | merged (red: 94 tests) | | |
| calc/common implementation | I-common | merged (green: 94/94, 98.3 % lines) | | |
| calc/cells tests | T-cells | merged (red: 75 tests) | | |
| calc/compounds tests | T-compounds | merged (red: 56 tests) | | |
| calc/protein golden tests | T-protein | merged (red: 76 tests) | | No LibreOffice on this Mac, so no extra recalculated golden cases yet |
| calc/western tests | T-western | merged (red: 68 tests) | | |
| calc/cells implementation | I-cells | merged (green: 75/75, 98.7 % lines) | Concentrate path computed directly; planAliquots API does not fit (±2 % SplitOnly, overage < 1, spin loss in sufficiency) | |
| calc/compounds implementation | I-compounds | merged (green: 56/56, 93.9 % lines) | | |
| calc/protein implementation | I-protein | merged (green: 76/76, 99.8 % lines) | Follows the spec, not the workbook, for the lowest-concentration sample (U8: confirmed by the user) | |
| calc/western implementation | I-western | merged (green: 49/49 after the gel math was removed, U3) | | |

## Phases 2–5

| Workstream | Owner | State |
|---|---|---|
| core/ui kit | UI-kit | merged (36 tests; ComponentGallery demo) |
| data layer | Data | merged (52 tests; schema v1, 8 tables) |
| feature/compounds | F-compounds (Haiku) | merged (30 tests; screenshots in docs/screens/compounds) | |
| feature/cells | F-cells (Haiku) | merged (32 tests; screenshots in docs/screens/cells) | |
| feature/protein | F-protein (Haiku) | merged (27 tests: scenario A, B, W1, W3 via the UI) | |
| feature/western | F-western (Haiku) | merged (55 tests; no gel screen: U3) | |
| aliquot screens | (none) | kept as built in app/ | |
| app shell, handoffs, export | Integrator | todo |
| verification | Verifier | todo |

## Environment notes

- JDK 17: `~/Library/Java/jdk-17` (set `JAVA_HOME`; see CLAUDE.md).
- No Xcode on this Mac: the iOS framework link and iOS test tasks are skipped locally, and CI's macOS job runs them.
- No LibreOffice: the workbook can't be recalculated headless here.
