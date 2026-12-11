# Cell aliquot

Use this to plan freezing aliquots from a cell stock. Enter the stock's concentration and volume, the concentration you want in each aliquot, and the aliquot volume. It tells you how much stock and medium to mix, and how many aliquots you can make. If the stock is too dilute, it tells you to spin the cells down and resuspend them instead.

![Cell aliquot results for the worked example](img/app/aliquot-results.png)

## Worked example
<!-- example: aliquot-1 -->
A stock of 2.4 × 10⁶ cells/mL, 10 mL in total. You want 1 × 10⁶ cells/mL in aliquots of 1 mL. Overage is 0 %, and you want the maximum number of aliquots.

| Result | Value |
|---|---|
| Max aliquots | 24 |
| Bulk cell stock | 10.00 mL |
| Bulk medium | 14.00 mL |
| Bulk total | 24.00 mL |
| Per tube, cell stock | 416.7 µL |
| Per tube, medium | 583.3 µL |
| Dilution factor | 2.4 |

## Worked example: stock too dilute (concentrate)
<!-- example: aliquot-5 -->
A stock of 5 × 10⁵ cells/mL, 20 mL in total. You want 2 × 10⁶ cells/mL in aliquots of 0.5 mL. Overage is 0 %, spin-down loss is 15 %, and you want 8 aliquots.

| Result | Value |
|---|---|
| Aliquots | 8 |
| Max aliquots | 8 |
| Spin down | 18.82 mL |
| Resuspend the pellet in | 4.00 mL |

## Inputs

![The cell aliquot input screen with the worked example filled in](img/app/aliquot-inputs.png)

| Field | Unit | Notes |
|---|---|---|
| Stock concentration | cells/mL | Two boxes: the number (mantissa) and the power of ten (exponent). The app shows it as `× 10` with a small box for the exponent. Enter `2.4` and `6` for 2.4 × 10⁶. |
| Stock volume | µL or mL | Switch the unit with the µL / mL toggle. The app converts what you typed when you switch. |
| Target concentration | cells/mL | Same two boxes as the stock concentration. |
| Aliquot volume | µL or mL | Same toggle as the stock volume. |
| Number of aliquots | count | Choose **Max aliquots** (the default) or **Specific number**. A specific number shows a box for N. |
| Overage | % | Under **Advanced**. Extra volume for pipetting loss, added to the bulk mix only. The default is 5 %, set in Settings (Cell aliquot overage). |
| Viability | % | Under **Advanced**. Leave it blank (off) unless the cells are not all alive. If set, the calculation uses only the live fraction. |
| Spin-down loss | % | Under **Advanced**. Cells lost when you spin down a dilute stock. The default is 15 %, set in Settings. Used only when the stock is too dilute. |

Tap **Calculate**. If a field is wrong, the app shows a message under it and does not calculate. The messages are:

- Stock concentration must be greater than 0.
- Stock volume must be greater than 0.
- Target concentration must be greater than 0.
- Aliquot volume must be greater than 0.
- Number of aliquots must be 1 or more.
- Viability must be above 0 % and at most 100 %.
- Overage must be from 0 % to below 100 %.
- Spin loss must be from 0 % to below 100 %.
- Aliquot volume is larger than the whole stock volume.

## Results
The top of the result shows the headline, for example **24 aliquots of 1.00 mL**, and a line below it with the case (Dilute, Split only, Concentrate or Insufficient), the max possible number, and the dilution factor when there is one.

- **Protocol.** Numbered steps in plain language. For a dilute stock these are: combine the cell stock and medium, mix gently, and dispense the aliquots.
- **Per tube.** Only for a dilute stock. The cell stock and medium for one tube, in µL.
- **Summary.** Cells available, cells per aliquot, the dilution factor or concentration factor, and the final concentration. Numbers are shown in scientific notation with two or three significant figures.
- **Show the math.** The working behind the result, hidden until you tap it.
- **Copy** and **Share** put the protocol on the clipboard or in the share sheet as plain text, ready to paste into a lab notebook.
- **Preset** saves the inputs under a name, so you can load them again from the top of the input screen.
- **Use in Seeding** sends the stock concentration and viability to Seeding.
- **Save to log** adds the result to the experiment log.
- **Edit inputs** goes back to the input screen with your values still there.

## The four cases
The app picks one case by comparing the stock concentration (with viability applied) to the target. A difference of up to 2 % counts as equal.

| Case | When | What you do |
|---|---|---|
| Dilute | The stock is more concentrated than the target. | Mix the bulk stock with medium, or dispense per tube. |
| Split only | The stock is within 2 % of the target. | Mix the stock gently, then dispense the aliquots straight from it. |
| Concentrate | The stock is less concentrated than the target. | Spin down the stock, pour off the supernatant, and resuspend the pellet in the smaller volume. |
| Insufficient | You asked for more aliquots than the cells allow. | Make fewer aliquots, or start from more stock. The headline reads, for example, **Only 24 of 30 aliquots possible**. |

## Warnings and what to do
Warnings appear under the result in a highlighted card. Where the text has a number in braces, the app fills it in.

| The app says | Meaning | What to do |
|---|---|---|
| Not enough cells for even one aliquot. | The stock has too few cells for one aliquot with the overage. | Use more stock, or a smaller aliquot or target. |
| Per-tube volume too small to pipette accurately. Use the bulk mix or make an intermediate dilution. | One tube needs less than the minimum pipetting volume (2 µL by default). | Use the bulk mix, or make an intermediate dilution first. |
| Bulk stock volume ({volume}) is below the minimum pipetting volume. Make a 1:{F} intermediate dilution of the stock first, then use {volume} of it (and {volume} less diluent). | The bulk stock volume is below the minimum pipetting volume. | Make the intermediate dilution the app names, then use the volume it gives. |
| Assumes {X}% cell loss during centrifugation. Recount after resuspension. | Shown in the Concentrate case. | Count the cells again after you resuspend them. |

## The math
Volumes are in mL and cell numbers are cells, with full precision inside the calculation. Only the display is rounded.

- `cellsPerAliquot = Ct × Va`: cells in one aliquot. `Ct` is the target concentration and `Va` the aliquot volume.
- `availableCells = Cs × Vs × viability`: cells in the stock. `Cs` is the stock concentration and `Vs` the stock volume. Viability is 1 if it is off.
- `effectiveCs = Cs × viability`: the stock concentration of live cells.
- `Dilute` (`effectiveCs > Ct`): `dilutionFactor = effectiveCs / Ct`, `maxN = floor(availableCells / (cellsPerAliquot × (1 + overage)))`, `Vfinal = N × Va × (1 + overage)`, `stockVol = Vfinal × Ct / effectiveCs`, `diluentVol = Vfinal − stockVol`. Per tube: `Va × Ct / effectiveCs` of stock, and the rest of `Va` as medium.
- `Split only`: `maxN = floor(Vs / (Va × (1 + overage)))`.
- `Concentrate` (`effectiveCs < Ct`): `recoverableCells = availableCells × (1 − spinLoss)`, `maxN = floor(recoverableCells / (cellsPerAliquot × (1 + overage)))`, `cellsNeeded = N × cellsPerAliquot × (1 + overage)`, `volToSpin = cellsNeeded / effectiveCs / (1 − spinLoss)`, `resuspendVol = cellsNeeded / Ct`.
- `floor` counts whole aliquots. It treats 23.999999999 as 24.

## Sending results to other tools
- **Out:** Use in Seeding sends the stock concentration (Cs) and the viability to Seeding.
- **In:** None. You type the inputs here.

## Limits
- Overage applies to the bulk mix only, not to the per-tube amounts.
- The Insufficient case gives a headline such as **Only 24 of 30 aliquots possible**, not a warning. The protocol says how many cells are short.
- It does not count cells. Enter the count you measured, and recount after a spin-down.
- It does not plan pools from more than one stock.
- It does not read a hemocytometer or counter image.
- The Concentrate case assumes the spin-down loss you set. The real loss varies, so recount.
- Settings (minimum pipetting volume, display precision, spin-down loss and the cell aliquot overage) apply to this tool. See [Basics](basics.md#settings).

## Dark theme

The app follows the phone's light or dark setting. This page has no dark-theme screenshot; see the [protein assay](protein/protein-assay.md#dark-theme) for how the dark theme looks.
