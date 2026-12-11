# Glossary

Terms as the app uses them. Units are shown as the app shows them.

**Aliquot.** One small, equal portion of a cell stock, frozen for later use.

**Bulk mix.** A larger volume of cell stock and medium mixed together, from which you dispense every aliquot. Compare **per tube**.

**Aliquot volume (Va).** The volume of each aliquot, in µL or mL.

**Blot.** A membrane with proteins transferred from a gel, probed with antibodies. See [Antibody dilution](western/antibody.md).

**C1V1.** The dilution equation C1 × V1 = C2 × V2. C1 is the stock concentration, V1 the volume of stock, C2 the working concentration and V2 the final volume. See [Working dilution](compounds/working-dilution.md).

**Cell stock (Cs).** The concentration of cells in the suspension you start from, in cells/mL. See [Cell aliquot](aliquot.md).

**Concentrate (case).** The stock is less concentrated than the target, so you spin the cells down and resuspend them in less medium.

**Confluence.** The point at which the cells cover the whole surface of the vessel. The seeding tool warns when a density is above it.

**Doubling time.** The time for a cell population to double in number, in hours.

**Dilute (case).** The stock is more concentrated than the target, so you mix it with medium.

**Dilution factor.** How many times the stock is diluted: the stock concentration divided by the target concentration.

**Display precision.** How many decimal places a value shows. It changes what you see, not the calculation.

**DMSO, vehicle.** The solvent a compound is dissolved in, which is also added to the well. The working dilution tool checks the percentage of vehicle in the well against the maximum in Settings (0.1 % by default).

**Favourite.** A tool you have starred. Favourites are listed at the top of the home screen.

**Insufficient (case).** You asked for more aliquots than the stock's cells allow.

**Intermediate dilution.** A first, more dilute step, made so that the volume you pipette is large enough to measure accurately.

**Lane.** One well of a gel. The loading tool works out what goes into each lane.

**Lysate.** Cells broken open to release their proteins, in the buffer you lysed them in.

**Maximum vehicle.** The highest percentage of vehicle (for example DMSO) you allow in the well. Set in Settings.

**Max possible.** The largest number of aliquots the stock can make, given the overage. Shown under the headline.

**Mantissa and exponent.** A number written as mantissa × 10^exponent. For 2.4 × 10⁶ the mantissa is 2.4 and the exponent is 6. The app uses two boxes for this.

**Minimum pipetting volume.** The smallest volume you can measure accurately with your pipette. Set in Settings (2 µL by default).

**MW (molecular weight).** The mass of one mole of a compound, in g/mol. Use the value on the certificate of analysis, including any salt or hydrate.

**N0.** The number of cells to seed in one vessel, as the passage planner calculates it.

**Overage.** Extra volume added to a mix to allow for pipetting loss. The aliquot overage is 5 % by default.

**Passage.** Moving cells from one vessel to a new one, usually at a split ratio.

**Per tube.** The amount of cell stock and medium for one aliquot, when each tube is made separately. Compare **bulk mix**.

**Pellet.** The cells left at the bottom of the tube after spinning down.

**Precast gel.** A gel bought ready made. The lab uses these, so the app has no gel recipe.

**Protocol.** The numbered, plain-language steps the app writes for a result. You can copy or share it.

**R and R².** Measures of how well the standard curve fits the points. R² close to 1 means a good fit. See [BSA protein assay](protein/protein-assay.md).

**Spin-down loss.** The share of cells lost when a cell stock is spun down and resuspended. Set in Settings (15 % by default).

**Split only (case).** The stock is within 2 % of the target, so you dispense the aliquots directly from it.

**Standard curve.** A set of known protein concentrations measured on a plate, used to work out the concentration of your samples.

**Stock.** A concentrated solution (of a compound or of cells) that you dilute to make a working solution or a working suspension.

**Supernatant.** The liquid left above the pellet after spinning down. You remove it before you resuspend the cells.

**Viability.** The share of cells that are alive, as a percentage. If you set it, the calculation uses only the live cells.

## Protein and western terms

**BCA and Bradford.** Two colour assays for total protein. Both give an OD that rises with the amount of protein, which the [protein assay](protein/protein-assay.md) turns into µg/µL using a BSA standard curve.

**Csrc.** The concentration of your BSA stock, in µg/µL. Each standard's mass is Csrc × its BSA volume.

**DF (dilution factor).** How much the sample was diluted before it went on the plate: (Vinit + Vsw) / Vinit.

**Vinit.** The volume of lysate you put into the dilution, in µL.

**Vsw.** The water added to the lysate before plating, in µL. Blank means 0.

**Vload.** The volume of diluted sample loaded in each plate well, in µL.

**LDS sample buffer.** The loading buffer added to each lane's lysate before it goes on the gel. The [Loading](protein/loading.md) tool treats it as a fixed volume per lane.

**Ladder.** A lane of proteins of known sizes, run beside your samples to read off band sizes.

**Mmax.** The most protein a lane can hold for a sample: its concentration × the lysate volume that fits in the lane.

**Mused.** The protein actually loaded per lane: the target, or less if the lane can't hold it (and, with "Adjust to lowest-concentration sample", the same for every sample on the gel).

**TBST.** Tris-buffered saline with Tween-20, the usual wash and antibody buffer for westerns. See [Buffer scaler](western/buffer.md).
