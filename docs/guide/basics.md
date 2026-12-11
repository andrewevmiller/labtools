# The basics

These things work the same way in every tool. Read this once, then read the page for the tool you use.

## The home screen

![The home screen: favourites, then the tools grouped by area](img/app/home.png)
The home screen lists every tool in four groups: Cells, Compounds, Protein & Western, and Utilities. Each tool is a card with its name and a short description.

**Favourites.** Tap the star on a card to favourite the tool. Favourites move to a Favourites section at the top of the home screen, and they keep their order within the list. Tap the star again to remove it.

Tap a card to open the tool. Use **Back** at the top of the screen to go back one screen, or **Home** to go straight to the home screen.

## Units
Volumes come in several units. Most fields have a unit control next to them.

- In the cell aliquot tool, a volume has a **µL / mL** toggle. Switching the unit converts the number you typed, so 1 mL becomes 1000 µL. Values are stored internally in mL.
- In the other tools, a quantity field has a unit menu. Volumes can be nL, µL, mL or L. Concentrations can be molar (pM, nM, µM, mM, M) or by mass (ng/mL, µg/mL, mg/mL). Masses can be µg, mg or g.
- If you switch a concentration between molar and mass units and the compound's molecular weight is not known, the app keeps the number you typed and changes only the unit. Check the value after you switch.

## Scientific numbers (×10ⁿ fields)
Cell counts and concentrations have two boxes: the number (for example `2.4`) and the power of ten (for example `6`). The app shows them as `× 10` with the exponent in a small box. Enter `2.4` and `6` for 2.4 × 10⁶.

Results use the same notation, for example `2.40 × 10⁶`.

## Warnings
A warning appears in a highlighted card under the result. A warning does not stop the calculation. It tells you something about the result that you should check, such as a volume too small to pipette accurately. Read each warning before you use the result, and see the warnings table on the page for the tool.

A **hard error** is different. The app does not calculate and shows a message under the field. Fix the field, then calculate again.

## Settings

![The Settings screen](img/app/settings.png)
Open **Settings** from the home screen. Change a value, then tap **Save**. **Reset to defaults** puts every value back. The app says **Settings saved.** when it has stored them.

| Setting | Default | What it does |
|---|---|---|
| Minimum pipetting volume (µL) | 2 | Volumes below this get a warning. Used by the cell aliquot tool and the dilution tools. |
| Display precision (µL) | 0.1 | How many decimal places a volume in µL shows. Display only. It does not change the calculation. |
| Default overage, other tools (%) | 10 | Extra volume added for pipetting loss, in the tools that use it. |
| Cell aliquot overage (%) | 5 | Extra volume for the bulk mix in the cell aliquot tool. It is separate from the default above. |
| Default maximum vehicle (DMSO) in the well (%) | 0.1 | The highest DMSO percentage the vehicle check allows in a well. |
| Default spin-down loss (%) | 15 | Cells lost when a stock is spun down. Used by the cell aliquot tool and the seeding concentrate case. |
| Heating step before loading | 70 °C for 10 min | The heating step the loading tool tells you to do before you load the gel. |

Each tool also has its own overage and spin-down fields under **Advanced**. They start from these defaults.

## The experiment log

![The experiment log, newest first](img/app/log-list.png)
Use **Save to log** on a result to add it to the log. The log is a list of your saved results, newest first. Open **Log** from the home screen.

- Tap an entry to see its date, its inputs, and its protocol text.
- **Delete entry** removes the entry from the log and from later exports. You are asked to confirm first. It cannot be undone.
- **Export CSV** and **Export text** open the share sheet with the whole log. CSV opens in a spreadsheet. The text version is for reading or pasting.

The inputs are stored as text (JSON) and shown as they are stored.

![One log entry, with its inputs, results and protocol](img/app/log-entry.png)

## Copy and Share
A protocol is the numbered list of steps the app writes for you. Under the protocol:

- **Copy** puts the plain text on the clipboard.
- **Share** opens the share sheet with the same plain text, so you can send it to an electronic lab notebook or a message.

The plain text has no formatting, so it pastes cleanly.

## Sending results between tools
Some results can go straight into another tool, with the values already filled in. Look for a button such as **Use in Seeding**, **Use in Working dilution** or **Send to Loading**.

| From | To | What is sent |
|---|---|---|
| [Cell aliquot](aliquot.md) | [Seeding](cells/seeding.md) | The stock concentration and viability. |
| [Passage planner](cells/passage.md) | [Seeding](cells/seeding.md) | The number of cells to seed in one vessel (N0). |
| [Stock maker](compounds/stock-maker.md) | [Working dilution](compounds/working-dilution.md) | The stock concentration in mM, and the compound if you chose one. |
| [BSA protein assay](protein/protein-assay.md) | [Loading](protein/loading.md) | The quantified samples. Samples with no concentration are left out. |

The receiving tool opens with the values filled in. Check them before you calculate.
