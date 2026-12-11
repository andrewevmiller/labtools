# How the results are checked

LabTools is checked in several ways. Each one catches a different kind of mistake, and none of them replaces checking a result against your own calculation before a real experiment.

## The requirements come first
Each tool is built from a written spec: [the cell aliquot spec](../specs/cell-aliquot-app-build-spec.md) and [the module specs](../specs/labtools-module-specs.md). The spec gives the formulas, the rules for each case, the warnings, and a table of test cases with the expected answers. The protein assay and the loading calculator also match a spreadsheet the lab already uses, [BSA_Standard_Curve_Calculator_v4.4.xlsx](../reference/BSA_Standard_Curve_Calculator_v4.4.xlsx). Where the spec was unclear, the question went to the lab's owner before the code was written, not guessed.

## Tests written before the code
For each part of the calculation, the tests were written first, by a different agent from the one that wrote the code. The person writing the code was not allowed to change the tests. If a test looked wrong, the question was written down for the owner to decide.

Every row in the spec's test table has a test with a name that points back to that row. For example, the first row of the cell aliquot spec is `case1DiluteMaxAliquotsNoOverage`, and the cell seeding row C1 is `C1_seeding96Well`. The tests check that numbers match to the precision the spec shows, and that warning and status text matches the spec character for character, including the en dash, the × sign and the superscript ².

## The protein assay matched to the workbook
The BSA standard curve and the loading calculation were checked against golden values: a full plate run, with the results the workbook gives, to a relative tolerance of 1 × 10⁻⁶. The plate and its expected results are in [the golden file](../reference/golden/scenario-A.json).

**Open point.** When the last verification was done, the workbook itself was not recalculated in a spreadsheet program. The expected values were checked by hand and by a separate script, and they agree with the code. Before you rely on the protein numbers for a result you will publish, compare one plate with the workbook yourself.

## Coverage
Coverage measures how much of the calculation code the tests run. The calculation code had about 98 % line coverage in the last report, and the build needs at least 90 %.

## The independent verification report
After the code was written, a separate agent reviewed the code and the documents and recalculated several rows by hand. The full report, with every check and finding, is [VERIFICATION.md](../VERIFICATION.md). In the last report:

- The full build ran with no failures across all unit tests.
- Every row in the spec's test tables had a test.
- The calculation code used no Android-only functions, so the same code runs on both phones.
- Several findings were fixed, and the rest were recorded as minor. The one major finding, that the workbook itself has not been recalculated, was downgraded to minor and is still open (see the open point above).

## What was not checked on the bench
- The screens were not tested on a real phone. The Android screen tests that run on an emulator were compiled but not run in the verification. The project's continuous-integration run executes them.
- The iPhone app's tests were not run in the verification, because that machine had no Xcode. The continuous-integration run on macOS executes them.
- The bench checklist in [TEST_PLAN.md](../../TEST_PLAN.md) is for you to run on your own bench.

## What you should check
- The numbers you type. A wrong concentration or volume gives a correct calculation of the wrong thing.
- The units. Check µL against mL before you calculate.
- The warnings. A warning means the app thinks the result needs your attention.
- A worked example. Each tool page has one, with the answer from the spec. If the app gives a different answer for the same inputs, stop and report it.
