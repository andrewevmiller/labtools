# BSA protein assay

Use this to turn a BCA or Bradford plate into a protein concentration for each of your lysates. You paste the 96 readings, the app fits a standard curve through your BSA standards, and it works out µg/µL for each sample. The math is a port of your `BSA_Standard_Curve_Calculator_v4.4.xlsx` workbook, and its results agree with the expected values for a reference plate. Those values have not yet been recalculated in the workbook itself; see [How the results are checked](../accuracy.md). When the results are ready, send them to [Loading](loading.md).

![The Results tab for the worked example, with Ctrl, OTX-1, OTX-5 and Dilute](../img/protein/protein-results.png)

## Worked example

<!-- example: B6 -->
A BSA plate with five standards in triplicate (S0 to S4: 0 to 8 µL of 1 µg/µL BSA). A sixth standard, S5 (12 µL), is on the plate, but its three wells are excluded, so the curve doesn't use it. The plate also has three empty wells for the blank, and four samples in triplicate (Ctrl, OTX-1, OTX-5, Dilute). Water added to each sample is 4 µL, so the dilution factor is 2. Ctrl is one of the samples, on gel 1.

Ctrl, from the Results tab:

| Result | Value |
|---|---|
| Wells used | 3 |
| Mean OD | 0.407 |
| µg per well | 3.6626922 |
| µg/µL | 1.8313461 |
| Flag | OK |
| Wells excluded | 0 |

The app shows fewer decimals (see [Results](#results)). The curve for this plate is `y = 0.10623333 x + 0.01790000`, with R = 0.99991938 and R² = 0.99983876. The status banner reads `READY – R = 0.9999, R² = 0.9998`.

### Worked example: a sample below 1 µg/µL

<!-- example: B9 -->
Dilute, on the same plate. Its third well (G4) is excluded, so only two wells are used.

| Result | Value |
|---|---|
| Wells used | 2 |
| Mean OD | 0.1375 |
| µg per well | 1.1258237 |
| µg/µL | 0.5629118 |
| Flag | Below 1 |
| Wells excluded | 1 |

## Setup

![The Setup tab: settings, sample dilution, standards and samples](../img/protein/protein-setup.png)

The Setup tab holds the settings, the standards, the sample dilution, and the sample list. The status banner at the top of every assay tab shows the current state (see [READY and CHECK](#ready-and-check)).

### Settings

| Field | Unit | Notes |
|---|---|---|
| Experiment name | | Names the run when you save it. |
| Reagent per standard well | mL | Used only to show the in-well concentration. Default 0.2. |
| BSA source Csrc | µg/µL | Concentration of your BSA stock. Required, with no default. If it is blank, the status shows CHECK. |
| Volume loaded per sample well Vload | µL | The volume of diluted lysate in each sample well. Default 4. |
| Flag below | µg/µL | Default 1. |
| Flag above | µg/µL | Default 3. |

### Sample dilution

| Field | Unit | Notes |
|---|---|---|
| Initial sample volume Vinit | µL | The volume of lysate you start with. Default 4. |
| Water added to sample Vsw | µL | Water you add to the lysate before the assay. Blank counts as 0. |

The app shows the dilution factor under these fields: `(Vinit + Vsw) / Vinit`. With Vinit 4 and Vsw 4, it is 2.000.

### Standards

There are eleven standards, S0 to S10. For each one, enter the BSA volume in µL and the water volume in µL. Leave both blank to skip a standard. The defaults are:

| Standard | BSA µL | Water µL |
|---|---|---|
| S0 | 0 | 20 |
| S1 | 1 | 19 |
| S2 | 2 | 18 |
| S3 | 4 | 16 |
| S4 | 8 | 12 |
| S5 | 12 | 8 |
| S6 to S10 | blank | blank |

Under each standard the app shows the mass in the well (Csrc × BSA µL, in µg), the well volume in mL, and the in-well concentration in µg/mL. These are for checking your pipetting. They do not change the curve.

### Samples

Type each sample's name and, if you use gels, its gel number. You can have up to 24 samples. Use the same name as the label on the plate: the names must match, including capitals and spaces (case is ignored, but a typo makes the well count as "not in the sample list").

## Plate

![The Plate tab with the worked example's OD block pasted and labelled](../img/protein/protein-plate.png)

The Plate tab shows the 8 × 12 plate, rows A to H and columns 1 to 12. On a narrow phone the grid is wider than the screen, so swipe sideways to reach columns 8 to 12.

### Pasting the OD block

1. In your spreadsheet or plate reader export, select the 8 rows and 12 columns of readings. Well A1 must be the first cell.
2. Copy it.
3. Tap **Paste OD block from clipboard**.

The app reads tab-, comma- or space-separated numbers. Each cell is trimmed, a number is read as a number, and a blank or non-numeric cell is treated as no reading. The message under the button tells you how many readings it found, for example `Pasted 33 readings.` Pasting replaces the readings but keeps the labels, exclusions and empty wells you have set.

The paste is the only way to enter readings in this version. Type-in per-well entry and CSV file import are not in the app yet (see [Limits](#limits)).

### Labels

Tap a well in **Label** mode to put the brush label on it. The **Label to apply** field sets the brush label: `S0` to `S10` for standards, or a sample name. The default plate has S0 to S5 in rows A to C, columns 1 to 6, all included. Samples are usually in rows E to G.

A labelled well with no reading is flagged with CHECK (see below). A label that is not in the sample list is also flagged.

### Excluding wells

Switch to **Exclude** mode and tap a well to exclude it. An excluded well is struck through, is left out of the standard means and sample means, and shows `Excluded` in the per-well results. The Results table counts the excluded wells for each sample. Tap the well again to include it.

Use this for a bad replicate, such as a bubble, and leave the rest of the sample in.

### Empty wells

Switch to **Empty** mode and tap a well to mark it as a blank. Empty wells are averaged to give the blank OD, which is subtracted from every other reading. With no empty wells, the blank is 0. Empty wells show `Empty` in the per-well results and do not count as samples.

### Templates

Save the current labels, exclusions and empty wells as a named template with **Save template**. Load a template with its **Load** button. Loading a template keeps the readings already on the plate.

### Colour key

The legend under the grid shows what each colour means: standard, sample, excluded (struck through), and empty (blank).

## READY and CHECK

![A CHECK status: a labelled well with no OD reading, and an unknown label](../img/protein/protein-check.png)

The banner at the top of every assay tab shows one of these:

- **READY – R = …, R² = …** means the curve is fitted and the status checks pass. The results are usable.
- **CHECK: …** means something needs fixing first. The results may be missing or wrong until the check clears.

The app checks these in order and shows the first one that applies:

| Banner | What to do |
|---|---|
| CHECK: no plate readings – paste the 8 × 12 block | Paste the OD block on the Plate tab. |
| CHECK: enter the BSA source concentration | Type Csrc in Setup. |
| CHECK: need at least 2 standards with a BSA volume and OD readings | Give at least two standards a BSA volume and make sure their wells have readings. |
| CHECK: {n} labelled well(s) have no OD reading | A well has a label but no number. Paste again, or clear the label, or exclude the well. |
| CHECK: {n} sample well(s) are not in the sample list | A well is labelled with a name that is not on the Setup sample list. Add the sample or fix the label. |
| READY – R = {R}, R² = {R²} | Nothing to do. |

Standards and empty wells are checked as well: a standard with a BSA volume and no readings does not count toward the curve.

## Curve

The Curve tab shows the fitted line:

- the equation, with slope and intercept
- R and R²
- which standards were used (an excluded or unlabelled standard is not used)
- the blank OD and how many empty wells it came from

Below the numbers is a plot of the used standards as points and the fitted line. The line runs from 0 to about 1.05 times the largest standard mass. If the points do not sit on the line, check the standards for a bad replicate and exclude it.

![The Curve tab for the worked example](../img/protein/protein-curve.png)

## Results

The Results tab has three tables and some buttons.

![The Results tab, scrolled to the flag column](../img/protein/protein-results.png)

- **Per-well concentration (µg/µL).** A grid like the plate. Each sample well shows its µg/µL. Standards show their label (for example `S0`), empty wells show `Empty`, excluded wells show `Excluded`, and unlabelled wells are blank. Values outside the flag range are highlighted.
- **Samples.** One row per sample: gel, wells used, mean OD, µg per well, µg/µL, flag, and wells excluded. A row that is not `OK` is highlighted.
- **Export.** The same table as CSV text, with a **Copy** button and a **Share** button.

The app shows values rounded to 4 decimal places for OD and µg per well, and 3 decimal places for µg/µL in the tables. The full values are used for the calculation, so the rounded value can differ in the last digit from the one you would get by typing the displayed numbers into a calculator. Save the CSV if you need the full precision.

### Flags

| Flag | Meaning |
|---|---|
| OK | The µg/µL value is within the flag range. |
| Below 1 | The value is under the flag below. The number is the flag you set (1 by default). |
| Above 3 | The value is over the flag above (3 by default). |
| No OD readings | No usable reading for this sample. |
| No curve | The curve is not fitted, so no µg/µL can be calculated. |

### Send to Loading

**Send to Loading** opens the Loading tab with each sample's µg/µL and gel number. The samples come across as fixed values. You cannot edit them there, but you can change the Loading settings. See [Loading](loading.md). If you change the plate after sending, send again: the Loading tab does not update on its own.

### Saving

**Save run** saves the inputs and results under the run name you type. If you leave the name blank, the run is saved as `BSA run`.

## Methods

The Methods tab shows each formula with a worked example from the first sample in the list. Use it to check the math by hand.

![The Methods tab for the worked example](../img/protein/protein-methods.png)

Each block gives the formula and an example:

- **Blank OD.** Mean OD of the empty wells.
- **Standard mass.** Csrc × BSA volume, in µg per well.
- **Sample mean OD.** Mean OD of the sample's usable wells, minus the blank OD.
- **Curve.** Least squares fit of y = slope × x + intercept, with x the standard mass and y the mean OD.
- **µg per well.** (mean OD − intercept) ÷ slope.
- **µg/µL of lysate.** µg per well ÷ Vload × dilution factor.
- **Flag.** Below the lower flag, above the upper flag, or OK.

The formulas in the app match the workbook:

- usable well = not excluded, not empty, has an OD reading
- slope = Σ(x − x̄)(y − ȳ) ÷ Σ(x − x̄)²
- intercept = ȳ − slope × x̄
- R = Σ(x − x̄)(y − ȳ) ÷ √(Σ(x − x̄)² × Σ(y − ȳ)²), and R² = R × R
- dilution factor = (Vinit + Vsw) ÷ Vinit

The curve is only used when it has at least two standards and a positive slope.

## Limits

- The curve is a straight line through the standards, as in the workbook. The app does not offer a different curve model.
- Only the paste input is available for readings. Type-in per-well entry and CSV file import are not in this version.
- The app does not check that your standards are sensible (for example, a standard with a higher OD than the one above it). Look at the Curve tab.
- Results depend on your Csrc, Vload and dilution settings. Check them before you send results to Loading.

## Dark theme

The app follows the phone's light or dark setting.

![BSA protein assay in the dark theme](../img/protein/protein-dark.png)
