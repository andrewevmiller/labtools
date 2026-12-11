# Compound library

The compound library keeps the compounds you work with: each one's batch MW, purity, solvent and solubility limits. The stock maker and working dilution tools read from it, so you enter a compound once and pick it from a list.

![Compound library with two example compounds](../img/compounds/compound-library-list.png)

The compound library in the dark theme, here with one compound:

![Compound library in dark theme](../img/compounds/compound-library-dark.png)

## Inputs
| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Name | none | Required. |
| Batch MW | g/mol | Required. Read it from the batch's certificate of analysis (CoA). Must be greater than 0. |
| Purity | % | Required. Must be above 0 % and at most 100 %. |
| Solvent | none | Required. Default DMSO. |
| Stock concentrations | mM, separated by semicolons | Optional. For example `10; 50`. Each must be above 0. |
| Max solubility in solvent | mM | Optional. The stock maker warns when a stock is above this. |
| Max aqueous concentration | concentration unit as you choose | Optional. The working dilution tool warns when a final concentration is above this. |
| Storage notes | none | Optional. Free text. |

## Using the list
The list shows each compound with its MW, purity, solvent and max solubility, if set. Tap a compound to edit it, or tap **Add compound** to make a new one. Changes take effect straight away in the stock maker and working dilution tools.

To delete a compound, open it and tap **Delete compound**. The app asks you to confirm. Deleting removes it from the library only. Stocks you already made are not changed.

## Results
The library has no results. It only stores the compounds.

## Warnings and what to do
| The app says | Meaning | What to do |
|---|---|---|
| Enter a name. | The name is blank. | Enter a name. |
| Enter the batch MW (g/mol). | The MW is blank. | Enter the batch MW from the CoA. |
| MW must be a number greater than 0. | The MW is zero or negative. | Check the entry. |
| Enter a purity from 0 to 100 %. | The purity is blank or not a number. | Enter the purity, for example 99. |
| Purity must be above 0 % and at most 100 %. | The purity is out of range. | Check the entry. |
| Enter the solvent. | The solvent is blank. | Enter the solvent, for example DMSO. |
| Enter concentrations above 0 in mM, separated by semicolons (for example 10; 50). | A stock concentration is blank, zero, or not a number. | Enter the stock concentrations as numbers, separated by semicolons. |

The delete confirmation reads: "Delete this compound? It is removed from the library. Stocks already made are not changed."

## The math
The library does no calculation. The batch MW and purity you enter are used as they are by the stock maker and working dilution tools. Purity is stored as a fraction (100 % = 1.0).

## Sending results to other tools
- **Stock maker**: pick a compound to fill in its MW and purity.
- **Working dilution**: pick a compound to fill in its MW. Its max aqueous concentration is used for the precipitation warning.

## Limits
- Each entry holds one MW and one purity. For a new batch with a different MW or purity, edit the entry, or add a new one.
- Solubility limits are the values you enter. The app does not look them up.
- Deleting a compound does not change stocks already made.
