# Status board

**Phase:** 1a (calc tests against the stubs). Gate 0 passed on 2026-12-10.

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
| calc/protein golden tests | T-protein | todo | | No LibreOffice on this Mac, so no extra recalculated golden cases yet |
| calc/western tests | T-western | merged (red: 68 tests) | | |
| calc/cells implementation | I-cells | todo | I-common green | |
| calc/compounds implementation | I-compounds | todo | I-common green | |
| calc/protein implementation | I-protein | todo | I-common green | |
| calc/western implementation | I-western | todo | I-common green | |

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
