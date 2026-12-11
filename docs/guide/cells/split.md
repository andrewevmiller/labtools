# Split

Use the split calculator when you passage cells from one flask to another. It works out how much of your resuspended cells to transfer and how much fresh medium to add to the new vessel. It can also work from a cell count instead of a split ratio.

![Split calculator with the T75 to T75, 1:5 worked example filled in](../img/cells/split-results.png)

## Worked example
<!-- example: C4 -->
You have 10 mL of resuspended cells from a T75 flask. You split 1:5 into a new T75 flask that holds 15 mL.

Inputs: mode split ratio, source area 75 cm², resuspended volume 10 mL, split ratio 1:5, destination T75 (75 cm², 15 mL).

| Result | Value |
|---|---|
| Transfer volume | 2.00 mL |
| Medium to add | 13.00 mL |
| Max vessels | 5 |

The protocol reads: "Transfer 2.00 mL of resuspended cells into T75 with 13.00 mL fresh medium (1:5 split)." It then adds: "Enough suspension for up to 5 vessels at this transfer."

## Inputs

Split ratio mode:

| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Source vessel area | cm² | Must be more than 0. Default 75. You can pick a source vessel to fill it in. |
| Resuspended cell volume | µL or mL | Must be more than 0. Default 10 mL. |
| Split ratio 1:N | none | N must be more than 0. Default 5. |
| Destination vessel | none | Pick from your vessel library. Fills the area and working volume. |
| Destination area | cm² | Must be more than 0. Default 75. |
| Destination working volume | µL or mL | Must be more than 0. Default 15 mL. |

Cell count mode:

| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Cell stock concentration (Cs) | cells/mL (× 10ⁿ) | Must be more than 0. Default 1.2 × 10⁶. |
| Target | cells/vessel or cells/cm² | Pick one, then type the number. Must be more than 0. |
| Resuspended cell volume | µL or mL | Optional. If given, the max vessels row is shown. |
| Destination area | cm² | Must be more than 0. |
| Destination working volume | µL or mL | Must be more than 0. |

## Results

| Row | Meaning |
|---|---|
| Transfer volume | Cell suspension to move into the new vessel. |
| Medium to add | Destination working volume minus the transfer volume. |
| Transfer fraction | Split ratio mode only. The new area ÷ (N × source area). Shown to 3 decimals. |
| Max vessels | How many vessels the suspension can fill at this transfer volume. Shown when the resuspended volume is known. |

Volumes show 2 decimals in mL (3 below 1 mL).

## Warnings and what to do

| The app says | Meaning | What to do |
|---|---|---|
| Transfer volume (X mL) is larger than the destination working volume (Y mL). | The transfer alone would overfill the new vessel. | Use a bigger destination vessel, or split a smaller volume. |

Input errors appear under the field:

| The app says | What to do |
|---|---|
| Enter a number. | Type a number. |
| Enter a volume. | Type a volume. |
| Enter a value. | Fill in the field. |
| Choose a vessel. | Pick a vessel from the list. |
| Enter a number and a whole power of ten from -30 to 30. | Fix the mantissa or exponent. |
| Resuspended volume must be greater than 0. | Type a volume above 0. |
| Source vessel area must be greater than 0. | Check the source area. |
| Split ratio must be greater than 0. | Type a ratio above 0. |
| Destination vessel area must be greater than 0. | Check the destination area. |
| Destination working volume must be greater than 0. | Type a volume above 0. |
| Stock concentration must be greater than 0. | Type a concentration above 0. |
| Target must be greater than 0. | Type a target above 0. |

## The math

Split ratio mode:

`fraction` = Anew ÷ (N × Aold). The share of the suspension that goes into the new vessel. Anew is the destination area, N the split ratio and Aold the source area.

`transferVol` = Vr × fraction. Vr is the resuspended volume.

`mediumVol` = Vnew − transferVol. Vnew is the destination working volume.

`maxVessels` = floor(Vr ÷ transferVol).

Cell count mode:

`transferVol` = targetCells ÷ Cs. The target is cells per vessel, or cells/cm² × destination area.

`mediumVol` = Vnew − transferVol.

`maxVessels` = floor(Vr ÷ transferVol), when Vr is given.

## Sending results to other tools

The split calculator does not send results to other tools. Copy the protocol card or use Share to paste it into your notes.

## Limits

- The app does not check whether the suspension is evenly mixed. Mix well before you take the transfer.
- The app does not track passage numbers.
- Cell count mode assumes the count and the stock concentration are correct.

## Dark theme

The app follows the phone's light or dark setting.

![Split in the dark theme](../img/cells/split-dark.png)
