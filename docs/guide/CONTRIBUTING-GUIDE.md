# Writing the LabTools user guide

Rules for every agent writing a page in `docs/guide/`. The lead owns this file.

## Readers

Bench scientists who have never seen the app. Assume they know the lab work (seeding, C1V1, a BCA/Bradford plate, westerns) but not the app. Write plainly and briefly. Use "you". Define a term the first time it appears, or link to `glossary.md`.

## Files

| Path | Owner |
|---|---|
| `docs/guide/index.md`, `install.md`, `basics.md`, `aliquot.md`, `accuracy.md`, `faq.md`, `glossary.md`, `privacy.md`, `docs/guide/img/app/`, `app/src/test/**` | G-general |
| `docs/guide/cells/`, `docs/guide/img/cells/`, `feature/cells/src/test/**` | G-cells |
| `docs/guide/compounds/`, `docs/guide/img/compounds/`, `feature/compounds/src/test/**` | G-compounds |
| `docs/guide/protein/`, `docs/guide/img/protein/`, `feature/protein/src/test/**` | G-protein |
| `docs/guide/western/`, `docs/guide/img/western/`, `feature/western/src/test/**` | G-western |

Never edit main (non-test) source code, the specs, `docs/screens/`, or another agent's files. If the app looks wrong, or a page needs a change to code, note it under "Problems found" in your final report. Don't fix it yourself.

## Screenshots

- Add a Robolectric test class named `GuideScreenshotsTest` in your module's test folder. Model it on the module's existing screenshot test, which captures `rule.activity.window.decorView` into a Bitmap. It saves PNGs into `docs/guide/img/<area>/`. The working directory is the module, so the path is `../../docs/guide/img/<area>/` (`../docs/...` from `app`).
- Each shot is set up by the test typing the worked example's inputs into the real screen. The test also asserts that the key result text is on screen, so a screenshot can never show numbers the app doesn't produce.
- Use a portrait phone size. Use a height that fits the whole screen when that's practical (`qualifiers = "w400dp-h2400dp"` or similar). For a tall screen, split it into an `-inputs` shot and a `-results` shot instead.
- File names are lowercase with hyphens: `<tool>-<state>.png`, for example `seeding-inputs.png`, `seeding-results.png`, `seeding-insufficient.png`.
- Add one dark-theme shot per tool (`<tool>-dark.png`) if the module's theme wrapper allows it easily. If not, skip it and say so in your report.

## Page template (one page per tool)

```markdown
# <Tool name>

<One or two sentences: what it's for and when you'd use it.>

![<what the shot shows>](../img/<area>/<tool>-results.png)

## Worked example
<!-- example: <spec row id, e.g. C1> -->
<The situation, in a sentence. Then the inputs as a short list.>

| Result | Value |
|---|---|
| <name as the app shows it> | <value exactly as the spec's test table gives it> |

## Inputs
| Field | Unit | Notes (range, default, optional?) |

## Results
<What each output means, and how it's rounded for display.>

## Warnings and what to do
| The app says | Meaning | What to do |
<Every warning or status message this tool can show, copied character for character from the code (en dash –, ×, ²).>

## The math
<Formulas from the spec, in plain notation, with a one-line explanation of each symbol.>

## Sending results to other tools
<Handoffs to and from this tool, if any.>

## Limits
<What it doesn't do; assumptions.>
```

Value cells in a `Worked example` table must be copied exactly from the spec's acceptance-test row named in the `<!-- example: … -->` comment. A check script compares them. Use one worked example per page, plus extra rows in the same table only if they come from the same spec row. For a second scenario (for example the "insufficient" case), add a second `## Worked example: <name>` section with its own `<!-- example: … -->` comment.

## Sources of truth

- `docs/specs/labtools-module-specs.md` and `docs/specs/cell-aliquot-app-build-spec.md`: behaviour, formulas, test rows.
- The code under `calc/` and `feature/`: exact field labels, units, defaults and warning strings. Where the spec and the app differ, describe what the app does and list the difference in your report.
- `docs/QUESTIONS.md`: decisions already made, such as precast gels (no gel recipe tool), max DMSO 0.1 %, aliquot overage 5 %, other tools 10 %.

## Style

- Sentence-case headings. Short paragraphs. Tables for fields and warnings.
- Units as the app shows them (µL, mL, µg/µL, cells/cm²).
- No marketing language, no emoji.
- Relative links only, so the guide works on GitHub.
