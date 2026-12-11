# Run a LabTools testing session on your Mac

These steps set up Claude Code on your Mac to:
- run every LabTools test,
- install the Android app on your phone,
- build and test the iPhone app.

All of this needs your Mac: the Android phone plugs into it, and iOS builds need Xcode.

LabTools has two apps:
- **Android:** every tool (cells, compounds, protein assay and loading, western utilities, and the aliquot calculator).
- **iPhone:** the aliquot calculator only.

## 1. One-time setup

1. **Xcode.** Install it from the Mac App Store, open it once, and let it install the iOS platform. Then, in Terminal:

   ```bash
   sudo xcode-select -s /Applications/Xcode.app
   ```

   ```bash
   sudo xcodebuild -license accept
   ```

2. **JDK 17.** Any of these works:
   - Homebrew: `brew install openjdk@17`
   - A JDK unpacked under `~/Library/Java/`, for example `~/Library/Java/jdk-17`. Xcode's build step finds it there.

   In Terminal, point Gradle at it before running it, for example:

   ```bash
   export JAVA_HOME=~/Library/Java/jdk-17/Contents/Home
   ```

3. **XcodeGen.** With Homebrew, run `brew install xcodegen`. Without Homebrew, download `xcodegen.zip` from the latest release at github.com/yonaskolb/XcodeGen/releases, unzip it, and use `xcodegen/bin/xcodegen`.

4. **Android SDK.** If it's missing, the session below installs platform 36 into `~/Library/Android/sdk`, and asks before accepting Google's license. `local.properties` needs `sdk.dir=` pointing there. Git ignores that file, so copy it into every fresh worktree.

5. **Your Android phone.** Turn on USB debugging and plug the phone in. When the phone asks "Allow USB debugging?", tap **Allow**.

## 2. Start Claude in the project

```bash
cd ~/Downloads/labtools && claude
```

## 3. Paste this prompt into Claude

````text
This folder is LabTools: lab calculators for Android (app/, core/ui/, data/,
feature/*) with shared Kotlin Multiplatform math (calc/ and calc/*), plus a
SwiftUI iPhone app (ios/) for the aliquot calculator. Read CLAUDE.md, README.md
and TEST_PLAN.md first. My Android phone is plugged in with USB debugging on.
Run these in order, and stop to tell me if a step is blocked:

1. Toolchain: java 17, xcodebuild, xcodegen, adb, and the Android SDK in
   local.properties. Ask before accepting any license.
2. Everything on the JVM, plus lint and the iOS framework: ./gradlew build
3. Phone: adb devices (if "unauthorized", tell me to tap Allow), then
   ./gradlew connectedAndroidTest, then ./gradlew installDebug
4. iOS app: cd ios && xcodegen, then xcodebuild test -project
   CellAliquot.xcodeproj -scheme CellAliquot -destination
   'platform=iOS Simulator,name=<an installed iPhone simulator>'
5. Report a table of every step with pass/fail counts, any file you changed
   and why, and anything still failing with its error.

Never change the math in calc/ to make a test pass: stop and show me the
failure. Do not commit, push or publish anything unless I ask.
````

## 4. Afterwards

- **iPhone:** open `ios/CellAliquot.xcodeproj` in Xcode. Choose your Apple ID team under **Signing & Capabilities**, plug in the iPhone, and press Run. With a free Apple ID the app expires after 7 days. To share it with others, see `SHARING_IOS.md`.
- **Bench check:** before anyone relies on the numbers at the bench, do the manual checklist at the end of `TEST_PLAN.md`.
