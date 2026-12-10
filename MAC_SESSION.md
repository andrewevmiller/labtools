# Start a LabTools testing session on your MacBook

This sets up Claude Code on your Mac to run every LabTools test, install the app on your Android phone, and build and test the iPhone version. Those steps need your Mac: the Android phone is plugged into it, and iOS builds need Xcode.

## 1. One-time setup (about 20 minutes, mostly downloads)

1. **Xcode:** install it from the Mac App Store, open it once to accept its license, and let it install the iOS platform. Then, in Terminal:

   ```bash
   sudo xcode-select -s /Applications/Xcode.app
   ```

2. **Homebrew:** install it if you don't have it (see brew.sh), then the build tools:

   ```bash
   brew install openjdk@17 xcodegen
   ```

   ```bash
   brew install --cask android-commandlinetools android-platform-tools
   ```

3. **Claude Code:**

   ```bash
   curl -fsSL https://claude.ai/install.sh | bash
   ```

4. **Your Android phone:** keep it plugged in with USB debugging on. When the phone asks "Allow USB debugging?", tap **Allow**.

You don't need to install the Android SDK platform yourself. The session below sets it up, and it will ask before accepting Google's Android SDK license for you.

## 2. Unzip the project and start Claude

```bash
cd ~/Downloads && unzip LabTools-source.zip
```

```bash
cd ~/Downloads/cell-aliquot-calculator && claude
```

## 3. Paste this prompt into Claude

````text
This folder is LabTools, a cell aliquot calculator for Android (Kotlin/Compose,
app/) and iOS (SwiftUI, ios/), sharing a Kotlin Multiplatform math module
(calc/). Read README.md and TEST_PLAN.md first. My Android phone is plugged
into this Mac with USB debugging on. Run the test plan and install the app,
in this order, and stop to tell me if any step is blocked:

1. Toolchain. Check java 17+, xcodebuild, xcodegen, adb and sdkmanager. If the
   Android SDK is missing, install "platform-tools", "platforms;android-36"
   and "build-tools;36.0.0" with sdkmanager into ~/Library/Android/sdk. Ask me
   before accepting the Android SDK licenses. Write sdk.dir into
   local.properties.

2. JVM tests and lint: ./gradlew :calc:jvmTest :app:testDebugUnitTest :app:lintDebug
   Expected: 52 calc tests and 20 app tests pass, and lint finds no issues.

3. Phone. Run `adb devices` and confirm the phone shows as "device" (if it
   shows "unauthorized", tell me to tap Allow on the phone). Then:
   ./gradlew connectedAndroidTest   (21 UI tests)
   then install the app: ./gradlew installDebug

4. Shared math on iOS: ./gradlew :calc:iosSimulatorArm64Test
   (or :calc:iosX64Test on an Intel Mac). Expected: the same 52 tests pass.

5. iOS app. cd ios && xcodegen, then run
   xcodebuild test -project CellAliquot.xcodeproj -scheme CellAliquot
   -destination 'platform=iOS Simulator,name=<an installed iPhone simulator>'
   The Swift code has never been compiled, so expect some first-build errors,
   most likely in the names under which the Kotlin types appear in Swift
   (check the generated AliquotCalc.framework headers). Fix the Swift side
   only. Do not change the math in calc/ to make a test pass: if a math test
   fails, stop and show me the failure.

6. Report: a table of every step with passed/failed counts, every file you
   changed and why, and anything still failing with its error.

Do not commit, push or publish anything unless I ask.
````

## 4. Afterwards

- **iPhone:** to install on your iPhone too, open `ios/CellAliquot.xcodeproj` in Xcode. Choose your Apple ID team under **Signing & Capabilities**, plug in the iPhone, and press Run. With a free Apple ID the app expires after 7 days.
- **Manual bench check:** do the checklist at the end of TEST_PLAN.md (step 7) before anyone relies on the numbers at the bench.

## Or: connect the Mac to the cloud session instead

To keep working in the existing cloud session rather than a new one on the Mac, add the unzipped folder in the Claude desktop app under **Settings › Claude Code › Remote Control**. Then ask in that session to continue. This may not be available for every folder or setup. If it isn't, use the steps above.
