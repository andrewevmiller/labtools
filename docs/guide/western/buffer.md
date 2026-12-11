# Buffer scaler

Use this to weigh and measure the components of a buffer for any final volume, for example 1 L of 1× TBST or 1× running buffer. You can also make an n× stock and scale it down to 1× when you use it. The app builds the recipe from its components and shows how much of each to add, with the water to bring it to volume.

![The buffer scaler with the 1× TBST recipe scaled to 1 L](../img/western/buffer-results.png)

## Worked example
<!-- example: W10 -->
You want 1 L of 1× TBST (0.1 % Tween-20) from your 10× TBS stock. Load **1× TBST** from the library, then set the final volume to 1 L.

Inputs: final volume 1 L, concentration 1 (as written). The recipe is 10× TBS at 1× and Tween-20 at 0.1 % v/v.

| Result | Value |
|---|---|
| 10× TBS | 100 mL |
| Tween-20 | 1.0 mL |
| Water | 899 mL |

## Worked example: running buffer built from components
<!-- example: W9 -->
You want 1 L of 1× Tris-glycine-SDS running buffer. The library has this recipe already, but this example types the components in by hand so you can see how each one is calculated.

Inputs: final volume 1 L. Tris 25 mM (MW 121.14), glycine 192 mM (MW 75.07), SDS 0.1 % w/v.

| Result | Value |
|---|---|
| Tris | 3.029 g |
| Glycine | 14.413 g |
| SDS | 1.000 g |

![The running buffer built from three components, 1 L](../img/western/buffer-running-buffer.png)

## Inputs
| Field | Unit | Notes |
|---|---|---|
| Recipe name | none | Required to save. Used in the result title. |
| Component name | none | Required for each component. |
| Component kind | none | molar, % w/v, % v/v or X stock. See below. |
| Final concentration (molar) | mM (other molar units allowed) | Molar components only. |
| Molecular weight | g/mol | Molar components only. |
| Final % (w/v or v/v) | % | Percent components only. |
| Stock (×) and final (×) | times | X stock components only. For example stock 10 and final 1 for a 10× stock. |
| Final volume | mL or L | Default 1 L. Must be above 0. |
| Concentration (n×) | times | Default 1, which means as written. Use a higher number to make an n× stock. Must be above 0. |

**Component kinds:**
- **molar:** a solid, given as a concentration and a molecular weight. The app weighs it.
- **% w/v:** a solid, given as a percent. The app weighs it.
- **% v/v:** a liquid, given as a percent. The app measures it.
- **X stock:** a liquid from a stock, given as the stock strength and the final strength. The app measures it.

Water fills the rest of the final volume after the liquids.

## Results
The result table lists each component with its amount: grams for solids, mL for liquids. Water is the last row. The protocol lists the steps in order: weigh the solids, measure the liquids, dissolve the solids in part of the water, add the liquids, then bring the volume up with water.

Amounts are shown to three decimals in grams. Millilitres below 100 mL are shown with one to three decimals, without trailing zeros (for example 1.0 mL or 2.25 mL). From 100 mL up they are shown as whole millilitres (899 mL). The protocol title shows the final volume, for example "1× TBST: 1000 mL".

When n is not 1, the protocol adds a line that says the recipe is an n× stock and every amount is multiplied by it.

## Library
The library holds recipes you can load, edit and save. The app ships with two:

- **1× TBST**: 10× TBS (100 mL per litre) and Tween-20 (0.1 % v/v).
- **1× Tris-glycine-SDS running buffer**: Tris 25 mM, glycine 192 mM, SDS 0.1 % w/v.

Each one is marked "Editable — verify against your lab's protocol." Check the values against your protocol before you rely on them.

- Tap a recipe to load it into the editor.
- **Save** overwrites the loaded recipe with your changes.
- **Save as new** keeps the loaded recipe and adds a copy under the name you type.
- **Delete recipe** removes the loaded recipe from the library.
- **New recipe** clears the editor.

Other buffers, such as 10× TBS on its own, transfer buffer, or RIPA, are not in the library. Enter them as recipes and save them.

When a result is shown, **Save to log** adds the recipe name, the final volume, the concentration and the protocol text to your experiment log.

## Warnings and what to do
| The app says | Meaning | What to do |
|---|---|---|
| The liquid components exceed the final volume (water < 0). | The liquids add up to more than the final volume, so no water is left. | Lower a percent or a stock amount, or raise the final volume. |
| Fix before scaling | Card title. The recipe or the scale has errors, so nothing is scaled. | Fix each line listed under the title. |
| Enter the final volume. | The final volume field is empty or unreadable. | Enter a number. |
| Enter the concentration factor (n×). | The n× field is empty or unreadable. | Enter a number. Use 1 for as written. |
| Final volume must be greater than 0. | The final volume is 0 or below. | Enter a volume above 0. |
| Concentration (n×) must be greater than 0. | The n× value is 0 or below. | Enter a number above 0. |
| Add at least one component. | The recipe has no components. | Add a component. |
| Name every component. | A component has no name. | Type a name. |
| {name}: enter the concentration and the molecular weight. | A molar component is missing its concentration or molecular weight, or one can't be read. | Enter both. |
| {name}: enter the percent. | A percent component has no percent, or it can't be read. | Enter the percent. |
| {name}: enter the stock and final concentration (×). | An X stock component is missing a value, or one can't be read. | Enter both. |
| {name}: concentration must be greater than 0. | A molar concentration is 0 or below. | Enter a value above 0. |
| {name}: MW must be greater than 0. | A molecular weight is 0 or below. | Enter a value above 0. |
| {name}: % must be greater than 0. | A percent is 0 or below. | Enter a value above 0. |
| {name}: stock × must be greater than 0. | A stock strength is 0 or below. | Enter a value above 0. |
| {name}: final × must be greater than 0. | A final strength is 0 or below. | Enter a value above 0. |
| Enter a number. | The text in the field can't be read as a number. | Type a plain number. |
| Name the recipe. | You tried to save without a name. | Type a name. |
| Fix the recipe before saving. | The recipe has an error, so it was not saved. | Fix the lines listed under the editor, then save. |
| Saved {name}. / Updated {name}. / Loaded {name}. / Deleted. / That recipe no longer exists. | Confirmation or a list change. | None. The last one means the recipe was removed on another screen. |

## The math
Let V be the final volume in mL, and n the concentration factor (1 for as written).

- **Molar component, grams:** grams = (mM × n / 1000) × MW × (V / 1000). Here mM is the final concentration, and MW is the molecular weight in g/mol.
- **% w/v, grams:** grams = percent × n / 100 × V.
- **% v/v, millilitres:** mL = percent × n / 100 × V.
- **X stock, millilitres:** mL = V × final × n / stock.
- **Water (mL):** V − the sum of all the liquid volumes. Solids don't count toward the liquid total.

## Sending results to other tools
The recipe is not sent to other tools. You can save its protocol text to the experiment log with **Save to log**.

## Limits
- The app does not adjust pH. Check the pH against your protocol and adjust it yourself.
- It assumes each solid dissolves fully and that the liquids mix without a change in volume.
- The molecular weight is used as you enter it. Use the value for the form of the chemical you have, for example the hydrated or anhydrous form.
- The library holds only the two recipes above. The app does not check them against your lab's protocol.

## Dark theme

The app follows the phone's light or dark setting.

![Buffer scaler in the dark theme](../img/western/buffer-dark.png)
