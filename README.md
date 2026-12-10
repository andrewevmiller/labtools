# LabTools: Cell Aliquot Calculator

A lab calculator. You enter a cell suspension's concentration and volume, plus a target concentration and an aliquot volume. It tells you how much stock and diluent to mix, how many aliquots you can make, or how to spin the stock down if it is too dilute.

- **Kotlin + Jetpack Compose + Material 3**, single activity, one `ViewModel` exposing a `StateFlow`.
- **minSdk 26, targetSdk/compileSdk 36.** Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`).
- **Look:** the Contact Sheet design system. Grey ground, ink text, red only as a marker, oxblood index chips, contour placemats inside hairline frames, and a large serif label bleeding off the bottom edge. It follows the phone's dark or light setting.

## Project layout

| Module | What it is |
|---|---|
| `calc/` | Shared Kotlin Multiplatform code used by both apps: all the math (`AliquotCalculator.kt`), parsing and display formatting (`Format.kt`), and protocol text (`Protocol.kt`). It has no Android or iOS dependencies, and its JUnit tests include every acceptance test in the spec. |
| `app/` | The Android app: `AliquotViewModel`, the Compose screens (`ui/`), and DataStore settings and presets (`data/`). |
| `ios/` | The iPhone app in SwiftUI. It calls the shared `calc` code through the `AliquotCalc` framework. |

## Build

You need JDK 17 or newer and the Android SDK with platform 36. Android Studio installs both.

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Run the unit tests (calculation plus preset storage):

```bash
./gradlew test
```

Run the Compose UI tests. You need an emulator running or a phone connected over USB with USB debugging turned on:

```bash
./gradlew connectedAndroidTest
```

To build and test only the calculation module on a machine without the Android SDK:

```bash
INCLUDE_APP=false ./gradlew :calc:jvmTest
```

## Sideload the debug APK onto a phone

1. On the phone, open **Settings › About phone** and tap **Build number** seven times to turn on Developer options.
2. In **Settings › System › Developer options**, turn on **USB debugging**.
3. Connect the phone by USB and accept the "Allow USB debugging?" prompt.
4. Install:

   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

There is a way to do this without a cable. Copy `app-debug.apk` to the phone (by email, Drive or a USB file transfer) and open it in the Files app. Android asks you to allow installs from that app the first time.

## Signed release APK

1. Create a keystore once and keep it safe. Losing it means you can't update the app.

   ```bash
   keytool -genkeypair -v -keystore release.jks -alias aliquot -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Create `keystore.properties` in the project root. Git ignores this file and `*.jks`, so neither gets committed.

   ```properties
   storeFile=release.jks
   storePassword=…
   keyAlias=aliquot
   keyPassword=…
   ```

3. Build:

   ```bash
   ./gradlew assembleRelease
   ```

   The signed, minified APK is `app/build/outputs/apk/release/app-release.apk`. Without `keystore.properties`, the release build comes out unsigned.

## iPhone app (needs a Mac)

You need Xcode 15 or newer, JDK 17 or newer, and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```bash
brew install xcodegen
```

```bash
cd ios && xcodegen
```

```bash
open CellAliquot.xcodeproj
```

In Xcode, open the **CellAliquot** target › **Signing & Capabilities** and choose your Apple ID team. A free Apple ID works for your own phone, but the app expires after 7 days and has to be reinstalled. Plug in the iPhone, pick it as the run destination, and press **Run**. The first build runs Gradle to compile the shared Kotlin into `AliquotCalc.framework`, which takes a few minutes. On the phone, approve the developer certificate the first time under **Settings › General › VPN & Device Management**.

Run the shared math tests on the iOS simulator:

```bash
./gradlew :calc:iosSimulatorArm64Test
```

Run the iOS tests (12 XCTest + 3 UI tests) on a simulator:

```bash
xcodebuild test -project ios/CellAliquot.xcodeproj -scheme CellAliquot -destination 'platform=iOS Simulator,name=iPhone 16'
```

TEST_PLAN.md lists every test and what it covers. MAC_SESSION.md sets up a Claude Code session on a Mac to run them all.

## Continuous integration

`.github/workflows/ci.yml` runs on GitHub Actions:

| Job | Runs on | When | What |
|---|---|---|---|
| `android` | Ubuntu | every push and PR | shared tests on the JVM, ViewModel tests, lint, debug APK (uploaded as an artifact) |
| `android-ui` | Ubuntu + emulator (API 34) | after `android` passes | the Compose UI tests |
| `ios` | macOS | pushes to `main`, or run by hand | shared tests on the iOS simulator, then the SwiftUI app's XCTest and XCUITest |

The iOS app step is marked `continue-on-error` until the Swift code has passed once; remove that line after its first green run. Reports and the APK are under each run's **Artifacts**.

## Where the rules live

- **Cases:** Dilute, Split only (stock within ±2 % of the target), Concentrate, and Insufficient. `planAliquots()` in `calc/.../AliquotCalculator.kt` holds all four, each commented with its formula.
- **Rounding:** nothing is rounded except for display. `floor()` adds a 1e-9 guard so 23.999999999 still counts as 24.
- **Hard errors:** `validate()` returns one `ValidationError` per bad field. The UI shows each one under its field.
- **Warnings:** pipetting volume below the minimum (per tube and bulk, with a suggested 1:10 / 1:100 intermediate dilution), the spin-loss reminder, and not enough cells for even one aliquot.

## Not in v1

Out of scope, per the spec: cloud sync, accounts, counter image analysis and multi-stock pooling. The optional Room history is not built either; presets and settings are stored in DataStore.
