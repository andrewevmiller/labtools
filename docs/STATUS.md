# Status board

**Phase:** 1b (implementations). Gate 0 passed on 2026-12-10; calc/common is green.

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
| calc/protein implementation | I-protein | in progress | | |
| calc/western implementation | I-western | merged (green: 68/68, 97.2 % lines) | | |

## Phases 2–5

| Workstream | Owner | State |
|---|---|---|
| core/ui kit | UI-kit | todo |
| data layer | Data | todo |
| feature screens (×5) | F-x | todo |
| app shell, handoffs, export | Integrator | todo |
| verification | Verifier | todo |

## Environment notes

- JDK 17: `~/Library/Java/jdk-17` (set `JAVA_HOME`; see CLAUDE.md).
- No Xcode on this Mac: the iOS framework link and iOS test tasks are skipped locally, and CI's macOS job runs them.
- No LibreOffice: the workbook can't be recalculated headless here.
