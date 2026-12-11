# Antibody dilution

Use this to work out how much antibody and how much diluent (TBST, with milk or BSA if you block) to make for a blot. Enter the dilution and the volume for one membrane and the number of membranes. The app shows the antibody volume and the buffer to add.

![The antibody dilution screen with the 1:1000 result in 10 mL](../img/western/antibody-results.png)

## Worked example
<!-- example: W5 -->
You have a 1:1000 primary antibody and one membrane in 10 mL of TBST.

Inputs: dilution 1:1000, 1 membrane, 10 mL per membrane, no blocking agent.

| Result | Value |
|---|---|
| Antibody | 10.0 µL |
| Diluent (TBST) | 9.990 mL |

## Worked example: pre-dilution needed
<!-- example: W6 -->
You want 1:5000 in 5 mL, but 5 mL of buffer at 1:5000 needs only 1.0 µL of antibody. Your pipette's minimum is 2 µL (set in Settings). The app shows a warning and two options.

Inputs: dilution 1:5000, 1 membrane, 5 mL per membrane, minimum pipetting volume 2 µL.

| Result | Value |
|---|---|
| Antibody, direct | 1.0 µL |
| Option A: pre-dilute (1:10) | 10 µL Ab + 90 µL diluent |
| Option A: then add | 10 µL of it + 4.990 mL |
| Option B: raise the total | 10 mL (2 µL) |

![The 1:5000 example in 5 mL, with the pre-dilution and raised-total options](../img/western/antibody-pre-dilution.png)

## Worked example: from a stock concentration
<!-- example: W7 -->
Your antibody stock is 1 mg/mL and you want 0.5 µg/mL in 10 mL.

Inputs: dilution by concentration, stock 1 mg/mL, target 0.5 µg/mL, 10 mL per membrane.

| Result | Value |
|---|---|
| Antibody | 5.0 µL |

![The concentration mode with 1 mg/mL stock and 0.5 µg/mL target](../img/western/antibody-concentration.png)

## Worked example: milk in the buffer
<!-- example: W8 -->
You block with 5 % milk in TBST, and you need 20 mL of buffer.

Inputs: dilution 1:1000, 20 mL per membrane, blocking agent milk at 5 %.

| Result | Value |
|---|---|
| Milk to weigh | 1.000 g |

The app shows the milk as "1.000 g" (three decimals). The spec test row says "1.00 g". The app is the one that counts on screen. See Limits.

![The 5 % milk example in 20 mL](../img/western/antibody-blocking.png)

## Inputs
| Field | Unit | Notes |
|---|---|---|
| Dilution | none | Ratio (1 : N) or Concentration. Default Ratio. |
| Dilution 1 : N | none | N, the dilution factor. Default 1000. Must be 1 or more. Shown only in Ratio mode. |
| Stock concentration | mg/mL (other mass units allowed) | Concentration mode only. Default 1 mg/mL. |
| Target concentration | µg/mL (other mass units allowed) | Concentration mode only. Default 1 µg/mL. Can't be higher than the stock. |
| Number of membranes | whole number | Default 1. Must be 1 or more. |
| Volume per membrane | µL, mL or L | Default 10 mL. Must be above 0. |
| Blocking agent | none | Milk or BSA. Default milk, with no percent, so no blocking agent is added. |
| Blocking agent percent | % | Blank for none. Default blank. |
| Antibody name, host, primary or secondary | none | Only for saving. The name is required to save. Host is optional. |

## Results
- **Total volume:** the number of membranes times the volume per membrane, in mL, three decimals.
- **Antibody:** in µL, one decimal.
- **Diluent (TBST):** the total minus the antibody volume, in mL, three decimals. With a pre-dilution, the protocol shows the diluent for each step instead, so this row is hidden.
- **Milk or BSA to weigh:** in grams, three decimals. This row appears only when you enter a blocking percent.

When the antibody volume is below the minimum pipetting volume, the antibody row is highlighted.

The protocol steps show the same amounts. Make the TBST first, with the milk or BSA weighed in, then add the antibody.

## Warnings and what to do
| The app says | Meaning | What to do |
|---|---|---|
| Antibody volume is below the minimum pipette volume: pre-dilute it or raise the total volume. | The antibody volume is less than the minimum pipetting volume from Settings (2 µL by default). | Use Option A (pre-dilute first) or Option B (make a bigger total). |
| Even a 1:{F} pre-dilution leaves the transfer below the minimum pipette volume. ({F} is the suggested pre-dilution factor.) | Even after the suggested pre-dilution, the volume you transfer is still too small. | Make the pre-dilution more dilute, or use Option B. |
| The pre-diluted transfer is larger than the total volume. | The pre-dilution would need more liquid than the total. | Use Option B, or lower the antibody amount. |
| The dilution 1:N needs N of at least 1. | N is below 1. | Enter N of 1 or more. |
| Stock concentration must be greater than 0. | The stock is 0 or below. | Enter the stock concentration. |
| Target concentration must be greater than 0. | The target is 0 or below. | Enter the target concentration. |
| Target concentration can't be higher than the stock. | The target is above the stock. | Lower the target, or raise the stock. |
| Number of membranes must be at least 1. | The membrane count is 0 or below. | Enter 1 or more. |
| Volume per membrane must be greater than 0. | The volume is 0 or below. | Enter a volume above 0. |
| Blocking agent % must be greater than 0. | The percent is 0 or below. | Enter a percent above 0, or leave the field blank for none. |
| Minimum pipette volume must be greater than 0. | The Settings value is 0 or below. | Fix the value in Settings. |
| Enter a number. | The text in the field can't be read as a number. | Type a plain number. Use a dot for the decimal point. |
| Enter a whole number, 1 or more. | The membrane count is not a whole number, or it is below 1. | Enter a whole number, 1 or more. |
| Enter a name for the antibody. | You tried to save without a name. | Type a name, for example anti-GAPDH. |
| Fix the dilution before saving. | The dilution has an error, so there is nothing valid to save. | Fix the field with the error, then save. |
| Saved {name}. / Updated {name}. / Loaded {name}. / Deleted. / That antibody no longer exists. | Confirmation or a list change. | None. The last one means the saved antibody was removed on another screen. |

## The math
- V = membranes × volume per membrane (mL).
- Ratio mode: antibody (µL) = V × 1000 / N. Here N is the dilution factor.
- Concentration mode: antibody (µL) = target (µg/mL) × V / stock (mg/mL). One mg/mL is one µg/µL, so the units cancel.
- Diluent (mL) = V − antibody (µL) / 1000.
- Blocking agent (g) = percent / 100 × V (mL).
- Option B total (mL) = V × minimum pipetting volume / antibody (µL). Example: 5 mL × 2 µL / 1 µL = 10 mL.

## Saving antibodies and the log
Enter a name and press **Save as new** to keep the current dilution, host and primary or secondary setting for next time. Tap a saved antibody to load it. **Update selected** overwrites the loaded one, and **Delete saved antibody** removes it. Saved antibodies are kept only on this device.

When a result is shown, **Save to log** adds the inputs and the protocol text to your experiment log.

## Limits
- The app does the arithmetic. It does not know your antibody's datasheet, storage, or how long it lasts once diluted.
- Pre-dilution is suggested only when the antibody volume is below the minimum pipetting volume. You choose the option.
- The app adds no extra volume for dead volume or pipetting loss. The amounts are exactly what the formulas give.
- Blocking agents are milk or BSA in TBST only.
- The spec test row for W8 says "1.00 g". The app shows "1.000 g". This page follows the app.

## Dark theme

The app follows the phone's light or dark setting.

![Antibody dilution in the dark theme](../img/western/antibody-dark.png)
