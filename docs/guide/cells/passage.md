# Passage planner

Use the passage planner to plan a culture in one of two directions. "What will I have?" predicts how many cells you will have, and what confluence, after a given time. "Ready at a given time" works backward: it tells you how many cells to seed now so that the culture reaches a target confluence at a given time.

![Passage planner, forward mode, with the T75 worked example filled in](../img/cells/passage-forward-results.png)

## Worked example: what will I have?
<!-- example: C6 -->
You seed 1 × 10⁶ cells into a T75 flask (75 cm²). The cell line doubles every 24 h with no lag. The confluent density is 1 × 10⁵ cells/cm². You want to know the state after 48 h.

Inputs: mode "What will I have?", vessel T75 (75 cm²), doubling time 24 h, lag 0 h, confluent density 1 × 10⁵ cells/cm², time 48 h, starting cells (N0) 1 × 10⁶.

| Result | Value |
|---|---|
| Predicted cells | 4.00e6 cells |
| Confluence | 53.3% |

The app shows 4.00 × 10⁶ cells and 53.3 %. The protocol reads: "After 48 h: about 4.00 × 10⁶ cells, 53.3 % confluence in a 75 cm² vessel."

## Worked example: ready at a given time
<!-- example: C7 -->
Same flask and cell line. You want the culture at 80 % confluence in 72 h. How many cells should you seed now?

Inputs: mode "Ready at a given time", vessel T75 (75 cm²), doubling time 24 h, lag 0 h, confluent density 1 × 10⁵ cells/cm², time 72 h, target confluence 80 %.

| Result | Value |
|---|---|
| Seed now (N0) | 7.50e5 |

The app shows 7.500 × 10⁵ cells. The target cell count is 6.00 × 10⁶ cells (80 % of 7.5 × 10⁶). The protocol reads: "Seed 7.500 × 10⁵ cells into a 75 cm² vessel. At 72 h the culture should reach 80 % confluence (6.00 × 10⁶ cells)."

![Passage planner, backward mode: the cells to seed now to be 80 % confluent at 72 h](../img/cells/passage-backward-results.png)

## Inputs

| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Mode | none | "What will I have?" or "Ready at a given time". |
| Vessel | none | Pick from your vessel library. Fills the area. |
| Vessel area | cm² | Must be more than 0. Default 0.32 (96-well). |
| Cell line | none | Pick from your cell-line library. Fills the doubling time, lag, confluent density and minimum seeding density. |
| Doubling time | h | Must be more than 0. |
| Lag | h | 0 h or more. Time before growth starts after seeding. |
| Confluent density | cells/cm² (× 10ⁿ) | Must be more than 0. Default 1 × 10⁵. |
| Minimum seeding density | cells/cm² | Optional. Blank means no minimum check. |
| Time (h from now) | h | 0 h or more. |
| Starting cells (N0) | cells (× 10ⁿ) | Forward mode only. Must be more than 0. Default 1 × 10⁶. |
| Target confluence | % | Backward mode only. Must be more than 0 %. Default 80 %. |
| Current total cells | cells (× 10ⁿ) | Backward mode only, optional. Adds the equivalent split. |

## Results

Forward mode:

| Row | Meaning |
|---|---|
| Predicted cells | Cells after the time you entered. |
| Confluent cells | Confluent density × vessel area. The number of cells that fills the vessel. |
| Confluence | Predicted cells ÷ confluent cells. |

Backward mode:

| Row | Meaning |
|---|---|
| Target cells | Target confluence × confluent cells. |
| Seed now (N0) | Cells to seed now. Shown in the form 7.500 × 10⁵. |
| Equivalent split | Shown only if you entered current total cells. The split ratio that gives you N0 from your current count, shown as ≈1:X. |

The growth model has a lag, then doubles every doubling time. Before the lag ends, the cell count stays at N0.

## Warnings and what to do

| The app says | Meaning | What to do |
|---|---|---|
| Growth slows near confluence; prediction overestimates. | The predicted confluence is above 90 %. Real growth slows, so the prediction is high. | Treat the number as an upper limit. Plan an earlier split or a shorter time. |
| Seeding density (X cells/cm²) is below the minimum seeding density of NAME (Y cells/cm²). | The starting density (N0 ÷ area) is under the cell line's minimum. | Seed more cells, or check the minimum in your library. |
| Time (X h) is shorter than the lag after seeding (Y h): no growth is predicted. | The time is before the lag ends. | Use a time after the lag. |

Input errors appear under the field:

| The app says | What to do |
|---|---|
| Enter a number. | Type a number. |
| Enter a value. | Fill in the field. |
| Enter a number and a whole power of ten from -30 to 30. | Fix the mantissa or exponent. |
| Vessel area must be greater than 0. | Check the vessel area. |
| Starting cell number must be greater than 0. | Type an N0 above 0. |
| Time must be 0 h or more. | Type a time of 0 h or more. |
| Target confluence must be greater than 0 %. | Type a target above 0 %. |
| Current cell number must be greater than 0. | Type a count above 0, or clear the field. |
| Cell line doubling time must be greater than 0. | Check the doubling time. |
| Cell line lag must be 0 h or more. | Check the lag. |
| Cell line confluent density must be greater than 0. | Check the confluent density. |
| Cell line minimum seeding density must be 0 or more. | Check the minimum seeding density. |

## The math

`N(t)` = N0 for t ≤ lag. `N(t)` = N0 × 2^((t − lag) ÷ Td) for t > lag.

- `N0` is the starting cell number, `t` the time from now, `Td` the doubling time and `lag` the lag.

`confluentCells` = confluent density × area.

Forward mode: `confluence` = N(t) ÷ confluentCells.

Backward mode:

`targetCells` = targetConf × confluentCells, where targetConf is the target as a fraction (80 % = 0.80).

`N0` = targetCells ÷ 2^((t − lag) ÷ Td).

Equivalent split = current cells ÷ N0, shown as ≈1:X.

## Sending results to other tools

- In backward mode, the "Use N0 in Seeding" button opens the seeding calculator with N0 as cells per well and 1 well.
- The protocol card has Copy and Share. Save to log, when shown, saves the inputs and protocol.

## Limits

- The model is exponential growth with one lag and one doubling time. It does not model the plateau, medium exhaustion or cell death. Above about 90 % confluence it overestimates, as the warning says.
- Doubling time comes from your cell line or what you type. Check it for your line, since it changes with passage and conditions.
- The app does not track passage numbers.

## Dark theme

The app follows the phone's light or dark setting.

![Passage planner in the dark theme](../img/cells/passage-dark.png)
