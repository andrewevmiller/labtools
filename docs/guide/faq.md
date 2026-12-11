# FAQ

## Results

**My result is a little different from my own calculation. Why?**
Check the overage and viability first. The cell aliquot tool adds an overage of 5 % to the bulk mix by default, and the other tools use their own default (10 %). Viability is off unless you set it. The display also rounds numbers (for example to 0.1 µL), but the calculation does not. Open **Show the math** on a cell aliquot result to see every step.

**Why does the cell aliquot tool use a different overage from the other tools?**
They are two separate settings, so you can change one without the other. The cell aliquot overage is 5 % by default. The default for the other tools is 10 %. See [Settings](basics.md#settings).

**The app says the volume is below the minimum pipetting volume. What now?**
The volume is smaller than the minimum you set in Settings (2 µL by default), so it may not pipette accurately. Use the bulk mix, or make the intermediate dilution the app suggests and use the volume it gives.

**The app says "Not enough cells for even one aliquot." What does that mean?**
The stock has fewer cells than one aliquot needs, including the overage. Use more stock, or a smaller aliquot or a lower target.

**Can I change how many decimal places the app shows?**
Yes, in Settings under **Display precision (µL)**. It changes the display only, not the calculation.

**Why does the app not give a gel recipe?**
The lab uses precast gels, so there is no gel recipe tool. The loading tool works out the lysate, buffer and water for each lane.

## Using the app

**Can I undo a deleted log entry?**
No. Deleting an entry removes it from the log and from later exports, and it cannot be undone. Export the log first if you want to keep a copy.

**Does it need an internet connection?**
No. Everything runs on the phone. See [Privacy](privacy.md).

**The app follows my phone's dark mode. Can I turn it off?**
The app uses the phone's dark or light setting. Change that setting on the phone.

**Can I send a result to my electronic lab notebook?**
Yes. Use **Copy** to paste the plain-text protocol into a notebook, or **Share** to send it to an app that takes text.

**What happens to my log when I update the app?**
Installing a new version over the old one keeps the log, your favourites and your settings. Uninstalling the app deletes them.

**I cannot find a tool on the home screen.**
Scroll down. The tools are grouped under Cells, Compounds, Protein & Western, and Utilities. Star a tool to move it to the Favourites section at the top.

## iPhone

**Is there an iPhone version of every tool?**
No. The iPhone app is the cell aliquot calculator only. The other tools are on Android. Building the iPhone app needs a Mac with Xcode. See [Install](install.md#iphone).

## Accuracy

**How do I know the results are right?**
Read [How the results are checked](accuracy.md). Then check one worked example from each tool page against your own hand calculation before you rely on the app for a real experiment.

**Where do I report a wrong result?**
Tell the lab's developer, with the inputs you entered and the result you expected. Keep the log entry if you saved one.
