# Working dilution

Use the working dilution tool to work out how much stock to add to how much diluent to get a final concentration in a final volume (C1V1). It also checks how much solvent (DMSO, for example) ends up in the well, and it plans an intermediate dilution when the stock volume is too small to pipette accurately.

![Working dilution with a worked example filled in](../img/compounds/working-dilution-results.png)

## Worked example
<!-- example: D3 -->
You have a 10 mM stock and want 10 µM in a final volume of 10 mL. Solve for the stock volume.

Inputs:
- C1 (stock): 10 mM
- C2 (final): 10 µM
- V2 (final volume): 10 mL
- Solve for: V1

| Result | Value |
|---|---|
| V1 (solved) | 10.0 µL |
| Diluent (V2 − V1) | 9.990 mL |
| Final vehicle | 0.10 % |

The app displays the final vehicle as 0.10 %. The protocol reads: "Add 10.0 µL of the 10.0 mM stock to 9.990 mL of diluent, to a final volume of 10.000 mL (10.0 µM)."

## Worked example: intermediate dilution
<!-- example: D4 -->
The same stock, but now the final concentration is 1 µM in 10 mL. The stock volume would be 1 µL, which is below the 2 µL minimum pipetting volume. The app plans a 1:10 intermediate step first.

Inputs:
- C1 (stock): 10 mM
- C2 (final): 1 µM
- V2 (final volume): 10 mL
- Intermediate diluent: Solvent (then Aqueous, for the second case below)

| Result | Value |
|---|---|
| V1 (nominal) | 1 µL |
| Intermediate | 10 µL stock + 90 µL diluent (1 mM) |
| Transfer of intermediate | 10 µL |
| Diluent to final volume | 9.990 mL |
| Final vehicle (intermediate in solvent) | 0.10% |
| Final vehicle (intermediate in aqueous diluent) | 0.01 % |

The app displays the vehicle as 0.10 % and 0.01 %. With the solvent intermediate, the intermediate is all solvent, so the 10 µL transfer carries 10 µL of solvent into 10 mL. With the aqueous intermediate, the 10 µL transfer holds only 1 µL of stock, so only 1 µL of DMSO reaches the 10 mL (0.01 %).

![Intermediate dilution with the solvent diluent](../img/compounds/working-dilution-intermediate.png)

![Intermediate dilution with the aqueous diluent](../img/compounds/working-dilution-intermediate-aqueous.png)

## Inputs
| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Compound from library | none | Optional. Choosing a compound fills in its MW, and shows its max aqueous concentration. |
| Batch MW | g/mol | Needed only for molar and mass units. Must be greater than 0. |
| Solve for | none | C1, V1, C2 or V2. The field you solve for is left blank. Default V1. |
| C1 (stock) | molar or mass units | Required unless you solve for it. Must be greater than 0. |
| V1 (stock volume) | nL, µL, mL or L | Required unless you solve for it. Must be greater than 0. |
| C2 (final) | molar or mass units | Required unless you solve for it. Must be greater than 0 and no higher than C1. |
| V2 (final volume) | nL, µL, mL or L | Required unless you solve for it. Must be greater than 0 and at least V1. |
| Stock is in | Vehicle or Aqueous | Vehicle means the stock is dissolved in a solvent such as DMSO, so that solvent counts toward the final vehicle. Default Vehicle. |
| Intermediate diluent | Solvent or Aqueous | Only used when an intermediate is made. Solvent means the intermediate is made in the stock's solvent. Aqueous means it is made in medium or buffer. Default Solvent. |

Two settings come from the app's Settings screen, and the screen shows them under the inputs:

- **Min pipetting volume**, default 2 µL.
- **Max vehicle**, the default maximum solvent in the well, default 0.1 %.

## Results
The result table shows each quantity, with the one you solved for marked "(solved)":

- **C1, V1, C2, V2**: the four values of the dilution.
- **Diluent (V2 − V1)**: the diluent to add to the stock. When an intermediate is needed, this row is labelled **Diluent (V2 − transfer)** and gives the diluent for the final step: V2 minus the volume of intermediate you transfer.
- **Final vehicle**: the solvent in the final volume, as a percent of V2. It includes any solvent carried by an intermediate.

When an intermediate is needed, the Intermediate table gives each step: what to pipette, how much diluent, and what concentration the step gives. The protocol card then gives the steps in plain words.

Values are rounded for display only. The calculation keeps full precision.

## Warnings and what to do
Warnings appear in a card under the result. Each one is copied from the app.

| The app says | Meaning | What to do |
|---|---|---|
| C2 can't be higher than C1: a dilution can't concentrate the stock. | The final concentration is more than the stock. | Check C1 and C2. |
| V1 can't be more than V2: a dilution can't concentrate the stock. | The stock volume is more than the final volume. | Check V1 and V2. |
| Leave exactly one of C1, V1, C2 and V2 empty to solve for it. | Either no field is empty, or more than one is. | Empty exactly one field. |
| Converting between molar and mass concentrations needs the MW. | C1 and C2 use different kinds of unit (molar and mass), and there is no batch MW. | Enter the batch MW. |
| Even after a 1:{F} intermediate dilution, the transfer volume ({T} µL) is below the min pipette volume ({M} µL). Make a further dilution or a larger final volume. | Even the intermediate cannot be pipetted accurately. | Make a further dilution step, or use a larger final volume. |
| The intermediate transfer ({T} µL) is more than the final volume ({V2} µL). Use a larger final volume or a less concentrated stock. | The transfer does not fit in the final volume. | Use a larger final volume, or a less concentrated stock. |
| Final vehicle {X} is above the max {M}. Use a more concentrated stock, or make the intermediate in aqueous diluent. | The solvent in the final volume is above the limit. This suggestion appears when the intermediate is made in solvent. | Make the intermediate in aqueous diluent, or use a more concentrated stock. |
| Final vehicle {X} is above the max {M}. Use a more concentrated stock. | The solvent in the final volume is above the limit. | Use a more concentrated stock. |
| Final concentration {C2} {unit} is above the compound's max aqueous concentration ({M} {unit}): it may precipitate. | The compound may fall out of solution in the medium. | Lower the final concentration, or check the compound's solubility. |

`{F}`, `{T}`, `{M}`, `{X}`, `{V2}`, `{C2}` and `{unit}` stand for the numbers and units the app fills in.

## The math
The dilution:

    V1 = C2 × V2 / C1
    diluent = V2 − V1

- `C1` is the stock concentration, `C2` the final concentration.
- `V1` is the stock volume, `V2` the final volume.

When V1 is below the min pipetting volume, the app makes an intermediate of factor F = 10, 100 or 1000 (the smallest one that brings the transfer to the minimum volume). Step 1 is:

    intermediate stock volume = 10 µL of stock + 10 µL × (F − 1) of diluent
    intermediate concentration = C1 / F

Step 2 transfers `V1 × F` of the intermediate into the final volume, and the rest of the final volume is diluent.

The final vehicle, as a fraction of the final volume:

    final vehicle = solvent volume / V2

The solvent volume includes the solvent in the stock (when stock is in Vehicle) and, if the intermediate is made in solvent, the solvent in the intermediate.

## Vehicle check
Solvents such as DMSO can harm cells even at small amounts, so the app adds up the solvent that reaches the final volume. If the total is above the max vehicle (default 0.1 %), the app shows the "Final vehicle … is above the max" warning. To fix it, make a more concentrated stock so less volume is added, or make the intermediate in aqueous diluent so the intermediate carries no extra solvent. The max vehicle is set in Settings.

## Sending results to other tools
- **Stock maker** can send a stock to this tool with **Use in Working dilution**. The stock's concentration and compound come across.
- **Save to log** saves the inputs and the protocol to your log.

## Limits
- The app assumes the volumes add: the diluent is the final volume minus the stock (or minus the intermediate transfer), with no volume change on mixing.
- The max vehicle default is 0.1 %. Your Settings value applies.

## Dark theme

The app follows the phone's light or dark setting.

![Working dilution in the dark theme](../img/compounds/working-dilution-dark.png)
