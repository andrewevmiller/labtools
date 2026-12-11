# Seeding

Use the seeding calculator to work out how many cells to put into each well or flask, how much cell suspension to pipette, and how much medium to add. It works from a cell count (cells/well, cells/cm², or cells/mL) and tells you whether your stock is enough.

![Seeding calculator with the 96-well worked example filled in](../img/cells/seeding-results.png)

## Worked example
<!-- example: C1 -->
You want to seed 60 wells of a 96-well plate with 5,000 cells per well, 100 µL per well. Your stock is 1.2 × 10⁶ cells/mL. Add 10 % overage.

Inputs: vessel 96-well, 60 wells, cells/well 5.0 × 10³, working volume 100 µL, Cs 1.2 × 10⁶ cells/mL, overage 10 %.

| Result | Value |
|---|---|
| Seed concentration | 5.00e4/mL |
| Total volume | 6.60 mL |
| Total cells | 3.30e5 |
| Cell suspension | 275.0 µL |
| Medium | 6.325 mL |

The app shows the same numbers rounded for display: 5.00 × 10⁴ cells/mL, 6.60 mL, 3.30 × 10⁵ cells, 275.0 µL and 6.33 mL. The medium volume is 6.325 mL before rounding. The protocol reads: "Mix 275.0 µL cell suspension + 6.33 mL medium (6.60 mL at 5.00 × 10⁴ cells/mL). Dispense 100 µL/well into 60 wells."

## Worked example: stock too small
<!-- example: C3 -->
Same idea in a 6-well plate: 6 wells, 2 × 10⁴ cells/cm², 2 mL per well, no overage, stock 1 × 10⁵ cells/mL. You have only 2 mL of stock.

| Result | Value |
|---|---|
| Result | Insufficient |
| Max wells | 1 |

With 2 mL of stock you can seed one well, not six. The screen does not print the word "Insufficient". Instead it shows the insufficient table: cells per well, cells needed (1.14 × 10⁶), cells available (2.00 × 10⁵) and max wells (1). The protocol says there is not enough stock for the wells you entered.

![Seeding with too little stock (the C3 example): cells needed, cells available and the maximum wells](../img/cells/seeding-insufficient.png)

## Inputs

| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Vessel | none | Pick from your vessel library. Fills the working volume. Required. |
| Number of wells | wells | Whole number, 1 or more. Default 60. |
| Seeding amount | cells/well, cells/cm², or cells/mL | Pick one. Default cells/well. |
| Amount | cells (× 10ⁿ) | Mantissa and exponent. Must be more than 0. Default 5 × 10³. |
| Working volume per well | µL or mL | Starts from the vessel's working volume. Must be more than 0. |
| Cell stock concentration (Cs) | cells/mL (× 10ⁿ) | Required. Default 1.2 × 10⁶. Must be more than 0. |
| Viability | % | Optional. Blank means 100 %. Above 0 % and at most 100 %. |
| Stock volume available | µL or mL | Optional. Blank means no sufficiency check. |
| Overage | % | Default 10 %, from your settings. 0 % or more. |
| Cell line | none | Optional. Turns on the density warnings. |
| Single or Series | none | Series lets you enter several amounts and well counts. Each row is worked out separately. |

## Results

| Row | Meaning |
|---|---|
| Cells per well | Cells in each well (cells/cm² × area, or cells/mL × working volume). |
| Seed concentration | Cells per mL in the working suspension. |
| Total volume | Working volume × wells × (1 + overage). |
| Total cells | Seed concentration × total volume. |
| Cell suspension | Volume of your stock to pipette. Shown in µL. |
| Medium | Total volume minus the cell suspension. Shown in mL. |

Volumes show 2 decimals in mL (3 below 1 mL) and 1 decimal in µL. Cell numbers show 3 significant figures.

When the stock is too dilute to reach the seeding concentration, the app switches to a concentrate method. It shows spin down (the volume of stock to spin) and resuspend in (the volume of medium to resuspend the pellet in).

When the stock is not enough for all the wells, the result shows the insufficient table: cells per well, cells needed, cells available and max wells.

## Warnings and what to do

| The app says | Meaning | What to do |
|---|---|---|
| Seeding density (X cells/cm²) is below the minimum seeding density of NAME (Y cells/cm²). | The density is under the minimum your cell line needs to grow. | Seed more cells per well, or check the cell line's minimum in your library. |
| Seeding density (X cells/cm²) is above the confluent density of NAME (Y cells/cm²). | You are seeding above full confluence. | Seed fewer cells per well. |
| Stock volume (X µL) is below the minimum pipetting volume (Y µL). Dilute the cell suspension first. | The stock volume is too small to pipette accurately. | Dilute the cell suspension, then seed from the diluted stock. |
| Not enough cells for even one well. | The stock cannot seed a single well at this amount. | Add more stock. |
| This stock cannot seed even one well at this amount. Add more stock. | Same as above, shown in the insufficient protocol. | Add more stock. |
| Not enough stock for N wells. The stock seeds M wells at this amount. | The stock covers only M of your N wells. | Seed M wells, or get more stock. |
| Assumes X % cell loss during centrifugation. Recount after resuspension. | Shown with the concentrate method. | Recount the cells after resuspension. |

In a series, each warning starts with the row name, for example "Row 2: Seeding density …".

Input errors appear under the field:

| The app says | What to do |
|---|---|
| Choose a vessel. | Pick a vessel from the list. |
| Enter a whole number of wells (1 or more). | Type a whole number, 1 or more. |
| Enter a number and a whole power of ten from -30 to 30. | Fix the mantissa or exponent. |
| Enter a number. | Type a number. |
| Enter a value. | Fill in the field. |
| Enter a volume. | Type a volume. |
| Enter a percentage, 0 or more. | Type the overage as a percentage. |
| Enter a percentage. | Type viability as a percentage. |
| Seeding amount must be greater than 0. | Type an amount above 0. |
| Working volume must be greater than 0. | Type a volume above 0. |
| Stock concentration must be greater than 0. | Type a concentration above 0. |
| Viability must be above 0 % and at most 100 %. | Check the viability. |
| Stock volume must be greater than 0. | Type a stock volume above 0, or clear the field. |
| Overage must be 0 % or more. | Type an overage of 0 % or more. |
| Vessel area must be greater than 0. | Check the vessel in your library. |
| Number of wells must be 1 or more. | Type a whole number of wells, 1 or more. |

## The math

Cells per well `cellsPerWell` = density × area (cells/cm² mode), or concentration × working volume (cells/mL mode). For cells/well, it is the amount you typed.

`seedConc` = cellsPerWell ÷ working volume. The concentration in cells/mL.

`totalVol` = wells × working volume × (1 + overage). The total you need to make.

`totalCells` = seedConc × totalVol.

`CsEff` = Cs × viability. Viability is 100 % if you leave it blank.

`stockVol` = totalCells ÷ CsEff. The cell suspension to pipette.

`mediumVol` = totalVol − stockVol.

The stock is not enough when totalCells > CsEff × Vs, where `Vs` is the stock volume. The maximum wells are the floor of CsEff × Vs ÷ (cellsPerWell × (1 + overage)).

The concentrate method is used when CsEff is below seedConc. Spin down = totalCells ÷ CsEff ÷ (1 − spin loss). Resuspend in = totalVol.

## Sending results to other tools

- The passage planner's "Use N0 in Seeding" button opens this calculator with N0 as cells per well and 1 well.
- The protocol card has Copy and Share. Save to log, when shown, saves the inputs and protocol to your log.

## Limits

- The app does not recount your cells. Cs and viability are what you typed.
- Overage comes from your settings unless you type a value.
- The sufficiency check runs only if you enter a stock volume.
- The density warnings run only if you pick a cell line.
- The app does not track passage numbers.

## Dark theme

The app follows the phone's light or dark setting.

![Seeding in the dark theme](../img/cells/seeding-dark.png)
