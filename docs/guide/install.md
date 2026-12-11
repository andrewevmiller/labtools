# Install LabTools

LabTools is not on an app store. Your lab's developer gives you the app file to install yourself.

## Android

You need an Android phone running Android 8.0 or newer, and the APK file (`app-debug.apk` or a signed release APK) that your developer sent you.

1. **Allow installs from the app you will open the file with.** Android asks for this the first time. The wording depends on your phone. Look for the option to install unknown apps, for example in **Settings › Apps › Special access › Install unknown apps**, or in the prompt Android shows when you open the file. Turn it on for the app you use to open the file (for example Files, Drive or your email app).
2. **Open the APK file.** Use the Files app, or tap the attachment or the download in your email or Drive.
3. **Tap Install.** When it finishes, tap **Open**, or find **LabTools** in your app list.

Android may warn that the app comes from an unknown developer. That is expected for an app that is not on an app store. Install it only if the file came from your developer.

### Update to a new version
Install the new APK over the old one. Open the new file and tap **Install**. Android keeps your data (the log, your favourites and your settings) as long as the new file is signed with the same key as the old one. If Android says the app conflicts with an existing one or cannot be installed over it, your developer has signed the new file with a different key. Ask them for a file signed with the same key, or uninstall LabTools first. Uninstalling deletes the log and the settings on the phone.

## iPhone

The iPhone app is the **cell aliquot calculator only**. The other tools are on Android for now.

Building the iPhone app needs a Mac with Xcode, and it is installed from the Mac, not from the App Store. The steps, the Apple ID you need, and the seven-day limit on a free account are in the [README](../../README.md#iphone-app-needs-a-mac).

## Check that it works
Open the app and tap **Cell aliquot**. Enter the example in [the cell aliquot page](aliquot.md#worked-example): stock 2.4 × 10⁶ cells/mL, 10 mL, target 1 × 10⁶ cells/mL, 1 mL aliquots, overage 0. You should see **24 aliquots of 1.00 mL**.
