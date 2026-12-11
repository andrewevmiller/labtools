# Stock maker

Use the stock maker to work out how much compound to weigh, or how much solvent to add, to make a stock solution of a known molarity. It also gives the mass concentration (mg/mL).

![Stock maker with a worked example filled in](../img/compounds/stock-maker-results.png)

## Worked example
<!-- example: D1 -->
You have 2.3 mg of a compound with a batch MW of 450.5 g/mol, purity 100 %. You want a 10 mM stock. Solve for the volume of solvent.

Inputs:
- Batch MW: 450.5 g/mol
- Purity: 100 %
- Solve for: Volume
- Mass: 2.3 mg
- Stock concentration: 10 mM

| Result | Value |
|---|---|
| Volume (solved) | 510.5 µL |

The result table also shows the mass concentration for the same stock: 4.505 mg/mL (spec row D5). The protocol reads: "Dissolve in 510.5 µL of solvent to make a 10.0 mM stock (4.505 mg/mL)."

## Inputs
| Field | Unit | Notes (range, default, optional?) |
|---|---|---|
| Compound from library | none | Optional. Choosing a compound fills in its batch MW and purity. |
| Batch MW | g/mol | Required. Must be greater than 0. Read it from the certificate of analysis (CoA). |
| Purity | % | Required. Default 100. Must be above 0 % and at most 100 %. |
| Solve for | none | Mass, Volume or Concentration. Default Volume. The field you solve for is left blank. |
| Mass | mg (other mass units offered) | Required unless you solve for it. Must be greater than 0. |
| Volume | µL, mL or L | Required unless you solve for it. Must be greater than 0. |
| Stock concentration | mM (other molar units offered) | Required unless you solve for it. Must be greater than 0. |
| Aliquot size | µL or mL | Optional. Splits the stock into single-use aliquots of this size. |

Under the stock concentration field the app shows the compound's max solubility in its solvent, if the library has one.

## Results
The result table shows each quantity, with the one you solved for marked "(solved)":

- **Mass**: the weighed mass, shown in mg.
- **Volume**: the solvent to add, shown in µL.
- **Concentration**: the stock concentration, in mM.
- **Mass concentration**: the stock in mg/mL. It is the molar concentration times the MW, divided by 1000.
- **Aliquots**: how many whole aliquots of the chosen size fit in the stock. It appears only if you entered an aliquot size. The count rounds down.

Values are rounded for display only. The calculation keeps full precision.

The protocol card under the results gives the steps in plain words. Tap Copy to copy it, or Share to send it.

## Warnings and what to do
| The app says | Meaning | What to do |
|---|---|---|
| Enter a value. | A required field is blank. | Fill in the field, or leave the one you solve for empty. |
| Enter the batch MW (g/mol). | The MW field is blank. | Enter the batch MW from the CoA, or pick the compound from the library. |
| Enter the purity in percent. | The purity field is blank. | Enter the purity, for example 99. |
| Mass must be a number greater than 0. | The mass is zero or negative. | Check the entry. |
| Volume must be a number greater than 0. | The volume is zero or negative. | Check the entry. |
| Concentration must be a number greater than 0. | The concentration is zero or negative. | Check the entry. |
| Aliquot volume must be a number greater than 0. | The aliquot size is zero or negative. | Check the entry. |
| Stock concentration {C} mM is above the compound's max solubility in the solvent ({S} mM). | The stock is more concentrated than the compound dissolves in its solvent. | Make a more dilute stock, or check the solubility in the library. |
| The aliquot size ({A}) is larger than the stock volume ({V}), so no aliquot is made. | The aliquot is bigger than the whole stock. | Use a smaller aliquot size, or make a larger stock. |

`{C}`, `{S}`, `{A}` and `{V}` stand for the numbers the app fills in.

## The math
Mass after purity, in mg:

    effective mass = mass × purity

Volume of solvent, in mL:

    V = effective mass / (MW × C) × 1000

- `mass` is the weighed mass in mg.
- `purity` is the fraction (100 % = 1.0).
- `MW` is the batch MW in g/mol.
- `C` is the stock concentration in mM.

The app also solves the other two forms:

    mass = C × V × MW / 1000 / purity
    C    = effective mass / (MW × V) × 1000

Mass concentration, in mg/mL:

    mg/mL = C × MW / 1000

## Sending results to other tools
- **Use in Working dilution** (shown when a result exists) opens the Working dilution tool with this stock's concentration and compound.
- **Save to log** saves the inputs and the protocol to your log.

## Limits
- The app does not check the stock against the compound's max aqueous concentration. That check is in Working dilution.
- The solubility check uses the max solubility stored in the library. If the compound has none, the app skips the check.
- Purity is used as entered. The app does not correct for water or salt content.

## Dark theme

The app follows the phone's light or dark setting.

![Stock maker in the dark theme](../img/compounds/stock-maker-dark.png)
