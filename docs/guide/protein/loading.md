# Loading

Use this to work out how much lysate, water, LDS sample buffer and reducing agent to put in each lane of a gel, so that every sample gets the same amount of protein. It takes the concentrations from the [BSA protein assay](protein-assay.md), or values you type in. It is a port of the Loading tab in your workbook.

![The Loading tab for the worked example, with A and B entered](../img/protein/loading-ok.png)

## Worked example

<!-- example: W1 -->
Two samples entered by hand, with the default settings (20 µg target, 5 lanes, 20 µL final volume, 5 µL LDS, 2 µL reducing agent). A is 2.0 µg/µL and B is 3.0 µg/µL. No gel numbers are entered and no lysate limit is set.

| Result | Value |
|---|---|
| A lysate per lane | 10.000 µL |
| A water per lane | 3.000 µL |
| B lysate per lane | 6.667 µL |
| B water per lane | 6.333 µL |
| A totals for 5 lanes: lysate | 50 µL |
| A totals for 5 lanes: water | 15 µL |
| A totals for 5 lanes: total | 100 µL |

The app shows more decimals (see [The math](#the-math)).

### Worked example: a lane that is below target

<!-- example: W2 -->
W1 plus a third sample, C, at 1.0 µg/µL, with all three samples on gel 1.

![The Loading tab with C below target and the per-gel load table](../img/protein/loading-below-target.png)

| Result | Value |
|---|---|
| C lysate per lane | 13 µL |
| C water per lane | 0 µL |
| C status | Below target: lane holds only 13.0 µg |
| Protein loaded per lane, gel 1 | 13.000 µg |
| Volume of mix to load, A and B | 13.000 µL |
| Volume of mix to load, C | 20.000 µL |

C can hold at most 13 µL × 1.0 µg/µL = 13 µg per lane, because the lysate, LDS and reducing agent take up the rest of the 20 µL. So its lane holds 13 µg, not 20. To load the same amount in every lane on gel 1, the app loads A and B at 13 µg as well: 13 µL of their mix each, instead of 20 µL.

## Inputs

| Field | Unit | Default | Notes |
|---|---|---|---|
| Target protein per lane | µg | 20 | The amount you want in each lane. |
| Replicates (lanes per sample) N | | 5 | The number of lanes you will run for each sample. Must be at least 1. |
| Final volume per lane | µL | 20 | The total volume of each lane's mix. |
| LDS sample buffer per lane | µL | 5 | Fixed volume. |
| Reducing agent per lane | µL | 2 | Fixed volume. |
| Available lysate per sample | µL | blank | Leave blank if the lysate is not limiting. If set, the app caps the lysate per lane at this divided by N. |
| Adjust to lowest-concentration sample | | No | See [Adjust](#adjust). |

Each sample has a name, a concentration in µg/µL, and an optional gel number. Samples from the BSA assay already have their concentration filled in, and it shows as fixed text. Add a sample by hand with **Add sample**, or remove one with **Remove**.

Next to the inputs, the app shows a line reminding you to heat the samples before loading, for example `Heat at 70 °C for 10 min before loading`. You set that step in Settings.

## Results

### Plan

The Plan section gives one message for the whole set of samples:

| Message | Meaning |
|---|---|
| No quantified samples yet – complete Setup and the Plate Map. | There are no samples with a concentration. |
| Adjust is off: each sample is at {target} µg, or the most its lane holds (flagged below). The load volumes equalise each gel. | Adjust is No. Each sample gets the target, or the most its lane can hold. |
| Adjusted: every sample loaded at {X} µg per lane – limited by {name} ({C} µg/µL). | Adjust is Yes and one sample limits all of them. |
| Target of {target} µg per lane is achievable for every sample. | Adjust is Yes and nothing needs reducing. |

Under the message, the plan names the lowest-concentration sample and the lane capacity (the most lysate that fits in a lane, in µL).

### Per-sample table

One row per sample: concentration, volume of lysate for exactly the target, the most protein the lane can hold (Mmax), the protein used (Mused), lysate, LDS, reducing agent, water, final volume, status, gel, the lowest protein on that gel, and the volume of mix to load.

### Totals for N lanes

For each sample, the lysate, water, LDS, reducing agent and total volume you need for all N lanes.

### Per-gel load

For each gel, the lowest protein loaded on it and which samples are on it. Every sample on a gel is loaded to that lowest amount, by loading a different volume of its mix.

### Lane map

For each gel, a lane-by-lane list: lane 1 is the ladder, and then each sample's lanes in order. It shows the protein in each lane and the volume of mix to load.

### Loading protocol

A numbered list you can copy: heat the samples, then for each sample add the lysate, water, LDS and reducing agent, then the volume of mix to load on each gel. **Copy** puts it on the clipboard.

## Warnings and what to do

| The app says | Meaning | What to do |
|---|---|---|
| No concentration | The sample has no µg/µL value. | Enter its concentration, or check the BSA assay for that sample. The sample is not loaded. |
| Lysate does not fit in the final volume – lower the target or concentrate | The lysate needed for the target is more than the lane can hold. | Lower the target, or concentrate the sample. |
| Below target: lane holds only {X} µg | The lane holds less than the target, so this sample is loaded at {X} µg. | Accept the lower amount, lower the target, or concentrate the sample. |
| Not enough lysate for {N} lanes | The lysate you have (Available lysate) is not enough for all N lanes. | Reduce N, lower the target, or add lysate. |
| OK | The sample can reach the target. | Nothing to do. |
| Lysate volume ({X} µL) is below the minimum pipetting volume ({min} µL). Dilute this lysate first. | The lysate for this lane is smaller than your pipette can measure accurately. This check is an addition to the workbook, and the minimum comes from Settings. | Dilute the lysate first, then recalculate with the diluted concentration. |

Pipetting warnings are shown in a card above the per-sample table.

## Adjust

- **No** (the default). Each sample is loaded at the target, or at the most its lane holds if that is less. Samples on the same gel are then loaded at the same amount by equalising the load volumes, so the lanes on each gel are comparable.
- **Yes**. Every sample is loaded at the same amount: the target, or less if one sample cannot reach it. That amount is limited by the lowest-concentration sample. Use this when you need every sample at exactly the same protein per lane.

## The math

Symbols:

- C is the concentration in µg/µL. Mtarget is the target per lane. N is the number of lanes.
- room is the final volume minus LDS and reducing agent.
- L is the lane lysate capacity: room, or the available lysate divided by N if that is smaller.

```
room     = Vfinal − VLDS − VRA
L        = room                       if Available lysate is blank
           min(room, Vavail / N)      otherwise

For each sample with C > 0:
  Vtarget = Mtarget / C               volume of lysate for exactly the target
  Mmax    = C × L                     the most protein a lane can hold
  Mused   = min(Mtarget, Mmax)                       if Adjust is No
          = min(Mtarget, lowest Mmax of all samples) if Adjust is Yes
  Vlysate = Mused / C
  Vwater  = Vfinal − Vlysate − VLDS − VRA

For samples on the same gel:
  Mgel    = lowest Mused on that gel
  Vload   = Vfinal × Mgel / Mused     volume of mix to load
```

Totals for N lanes are the per-lane volumes multiplied by N.

The app shows the values to 6 decimal places in the per-sample table and 3 in the totals. The worked example's values are the workbook values; the app shows them with the extra decimals.

## Sending results to other tools

- **From the BSA assay.** The Results tab's **Send to Loading** passes each quantified sample's µg/µL and gel number to this tool. The samples appear with their concentration fixed, and you can still change the target, N, the volumes, and the gel numbers. See [BSA protein assay](protein-assay.md#send-to-loading).
- **Manual entry.** You can also type the name and concentration of any sample here, without the assay.

## Limits

- The protein per lane is what the lane holds, not what the gel will show. Band intensity depends on the antibody and the exposure.
- The volumes are for the defaults in your workbook unless you change them. Check LDS and reducing agent volumes against your protocol.
- The only pipetting check is the lysate volume against the minimum pipetting volume (see the warnings table).
- The heating step is shown as a reminder. The app does not time it.

## Dark theme

The app follows the phone's light or dark setting. This page has no dark-theme screenshot; see the [protein assay](protein-assay.md#dark-theme) for how the dark theme looks.
