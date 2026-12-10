# LabTools

An Android app of lab calculators, with an iPhone app for the first one, the cell aliquot calculator.

| Group | Tools |
|---|---|
| Cells | Seeding, Split, Passage planner, Doubling time |
| Compounds | Stock maker, Working dilution (C1V1), Compound library |
| Protein & Western | BSA protein assay, Loading, Antibody dilution, Buffer scaler |
| Utilities | Cell aliquot calculator |

The home screen is a grid of these tools. Star a tool and it moves to the top, in a Favourites section. Results can feed other tools: the aliquot calculator and the passage planner send their numbers to Seeding, the stock maker sends its concentration (and the compound) to Working dilution, and the BSA assay sends its samples to Loading. Every tool has **Save to log**; the log screen lists entries newest first and exports them as CSV or text through the share sheet. **Settings** holds the defaults (minimum pipetting volume, display precision, overage, maximum vehicle, spin-down loss, the heating step).

### Cell aliquot calculator

You enter a cell suspension's concentration and volume, plus a target concentration and an aliquot volume. It tells you how much stock and diluent to mix, how many aliquots you can make, or how to spin the stock down if it is too dilute.

- **Kotlin + Jetpack Compose + Material 3**, single activity. Navigation is a small hand-rolled back stack (`ShellViewModel`), not a library. Each tool has its own `ViewModel` exposing a `StateFlow`.
- **minSdk 26, targetSdk/compileSdk 36.** Gradle Kotlin DSL with a version catalog (`gradle/libs.versions.toml`).
- **Look:** the Contact Sheet design system. Grey ground, ink text, red only as a marker, oxblood index chips, contour placemats inside hairline frames, and a large serif label bleeding off the bottom edge. It follows the phone's dark or light setting.

## Project layout

| Module | What it is |
|---|---|
| `calc/` | Shared Kotlin Multiplatform code used by both apps: all the math (`AliquotCalculator.kt`), parsing and display formatting (`Format.kt`), and protocol text (`Protocol.kt`). It has no Android or iOS dependencies, and its JUnit tests include every acceptance test in the spec. |
| `calc/common`, `calc/cells`, `calc/compounds`, `calc/protein`, `calc/western` | The calculation modules for the other tools. Kotlin Multiplatform, no Android. `calc/protein` is a port of the BSA workbook. |
| `core/ui/` | Shared Compose components and the theme (`LabToolsTheme`). |
| `data/` | Room database (libraries, assay runs, experiment log), DataStore global settings, log export. |
| `feature/cells`, `feature/compounds`, `feature/protein`, `feature/western` | The tool screens and their `ViewModel`s. |
| `app/` | The Android app. `shell/` is the home grid, navigation, handoffs (`ResultHandoff`), settings and log screens. The aliquot calculator's own screens, `AliquotViewModel` and DataStore settings and presets stay in `ui/`, `data/` and the top package. |
| `ios/` | The iPhone app in SwiftUI. It calls the shared `calc` code through the `AliquotCalc` framework. |

## Build

You need JDK 17 or newer and the Android SDK with platform 36. Android Studio installs both.

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The app's name on the phone is "LabTools"; its application id is still `com.example.cellaliquot`, so a new build installs over the old aliquot app and keeps its presets.

Build everything (all modules, lint and unit tests, plus the iOS framework when Xcode is installed) and compile the instrumented tests:

```bash
./gradlew build :app:compileDebugAndroidTestKotlin
```

Run the unit tests. The app and feature tests use Robolectric, so they need no emulator:

```bash
./gradlew test
```

`local.properties` must point at the Android SDK (`sdk.dir=/path/to/Android/sdk`); Android Studio writes it. Git ignores it.

Run the Compose UI tests. You need an emulator running or a phone connected over USB with USB debugging turned on:

```bash
./gradlew connectedAndroidTest
```

To build and test only the calculation modules on a machine without the Android SDK:

```bash
INCLUDE_APP=false ./gradlew jvmTest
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

The iPhone app is the **cell aliquot calculator only**. The cells, compounds, protein assay and western tools are Android-only for now.

You need:
- **Xcode 15 or newer.** Open it once to accept its license.
- **JDK 17.** Xcode's build step looks for it in Homebrew (`brew install openjdk@17`), in a JDK unpacked under `~/Library/Java/` (for example `~/Library/Java/jdk-17`), or wherever `/usr/libexec/java_home -v 17` finds it.
- **[XcodeGen](https://github.com/yonaskolb/XcodeGen).** With Homebrew, run `brew install xcodegen`. Without it, download `xcodegen.zip` from XcodeGen's latest GitHub release, unzip it, and run `xcodegen/bin/xcodegen` in place of `xcodegen` below.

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

Run the iOS tests (12 XCTest + 4 UI tests) on a simulator. Use any iPhone simulator that `xcrun simctl list devices available` shows:

```bash
xcodebuild test -project ios/CellAliquot.xcodeproj -scheme CellAliquot -destination 'platform=iOS Simulator,name=iPhone 18 Pro'
```

TEST_PLAN.md lists every test and what it covers. MAC_SESSION.md sets up a Claude Code session on a Mac to run them all.

## Continuous integration

`.github/workflows/ci.yml` runs on GitHub Actions:

| Job | Runs on | When | What |
|---|---|---|---|
| `android` | Ubuntu | every push and PR | shared tests on the JVM, ViewModel tests, lint, debug APK (uploaded as an artifact) |
| `android-ui` | Ubuntu + emulator (API 34) | after `android` passes | the Compose UI tests |
| `ios` | macOS | pushes to `main`, or run by hand | shared tests on the iOS simulator, then the SwiftUI app's XCTest and XCUITest |

Reports and the APK are under each run's **Artifacts**.

## Where the rules live (aliquot calculator)

- **Cases:** Dilute, Split only (stock within ±2 % of the target), Concentrate, and Insufficient. `planAliquots()` in `calc/.../AliquotCalculator.kt` holds all four, each commented with its formula.
- **Rounding:** nothing is rounded except for display. `floor()` adds a 1e-9 guard so 23.999999999 still counts as 24.
- **Hard errors:** `validate()` returns one `ValidationError` per bad field. The UI shows each one under its field.
- **Warnings:** pipetting volume below the minimum (per tube and bulk, with a suggested 1:10 / 1:100 intermediate dilution), the spin-loss reminder, and not enough cells for even one aliquot.

## Not in v1

Out of scope, per the spec: cloud sync, accounts, counter image analysis and multi-stock pooling. The aliquot calculator keeps its own settings and presets in DataStore, separate from the global LabTools settings. The iPhone app still has the aliquot calculator only.
