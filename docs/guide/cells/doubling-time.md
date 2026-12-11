# Doubling time

Use the doubling-time calculator to work out how long your cells take to double, from two cell counts taken a known time apart. You can save the result to a cell line in your library, where the passage planner will pick it up.

![Doubling time calculator with the 1 × 10⁶ to 4 × 10⁶ worked example filled in](../img/cells/doubling-time-results.png)

## Worked example
<!-- example: C10 -->
You counted 1 × 10⁶ cells, and 48 h later you count 4 × 10⁶ cells.

Inputs: first count (N1) 1 × 10⁶ cells, second count (N2) 4 × 10⁶ cells, time between counts 48 h.

| Result | Value |
|---|---|
| Doubling time | 24.0 h |

The protocol reads: "Doubling time: 24.0 h (from 1.00 × 10⁶ to 4.00 × 10⁶ cells in 48 h)."

## Inputs

| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| First count (N1) | cells (× 10ⁿ) | Must be more than 0. Default 1 × 10⁶. |
| Second count (N2) | cells (× 10ⁿ) | Must be more than N1. Default 4 × 10⁶. |
| Time between counts | h | Must be more than 0. Default 48 h. |
| Cell line to save to | none | Optional. Needed only for saving. |

## Results

| Row | Meaning |
|---|---|
| Doubling time | Time for the cell number to double, in hours, shown to 1 decimal. |

## Warnings and what to do

| The app says | Meaning | What to do |
|---|---|---|
| Choose a cell line to save to. | You pressed Save to cell line with no cell line picked. | Pick a cell line, then save again. |
| Enter valid counts and a time first. | You pressed Save to cell line while the inputs are not valid. | Fix the counts and time, then save again. |
| Saved X h to NAME. | The doubling time was saved to the cell line. | Nothing. The cell line now holds the new doubling time. |

Input errors appear under the field:

| The app says | What to do |
|---|---|
| First cell count must be greater than 0. | Type an N1 above 0. |
| Second cell count must be greater than 0. | Type an N2 above 0. |
| Second cell count must be greater than the first. | Type an N2 larger than N1. Cells must grow between the counts. |
| Time between counts must be greater than 0. | Type a time above 0. |
| Enter a number. | Type a number. |
| Enter a value. | Fill in the field. |
| Enter a number and a whole power of ten from -30 to 30. | Fix the mantissa or exponent. |
| Enter a number of hours. | Type the time in hours. |

## The math

`Td` = Δt × ln(2) ÷ ln(N2 ÷ N1)

- `Td` is the doubling time in hours.
- `Δt` is the time between the counts, in hours.
- `N1` and `N2` are the first and second counts.
- `ln` is the natural logarithm.

With the worked example, Td = 48 × 0.693 ÷ ln(4) = 24.0 h.

## Sending results to other tools

- Save to cell line writes the doubling time to the cell line you pick. The passage planner uses that value when you pick the same cell line.
- The protocol card has Copy and Share. Save to log, when shown, saves the inputs and the result.

## Limits

- The formula assumes exponential growth between the two counts. Count during the log phase. A count taken in lag or at confluence gives a wrong number.
- The app does not subtract a lag, so the result is the average over the whole interval.
- The app does not check your counting method. A bad count gives a bad doubling time.

## Dark theme

The app follows the phone's light or dark setting.

![Doubling time in the dark theme](../img/cells/doubling-time-dark.png)
