# Sharing LabTools (iOS) with a collaborator

The iPhone app that CI builds is an unsigned **simulator** build, and nobody can install it on a phone. To share the app, you make a signed build on your Mac and send it through Apple. There are three ways to do this:

| Route | You need | Collaborator needs | Best for |
|---|---|---|---|
| **A. TestFlight** (recommended) | Apple Developer Program ($99/yr) | iPhone + the free TestFlight app | Anyone, anywhere, with automatic updates |
| B. Ad hoc build | Apple Developer Program | Their iPhone's UDID, and a Mac or Finder to install | A few fixed devices, with no Apple review |
| C. They build it themselves | Nothing | A Mac with Xcode, and access to the GitHub repo | A collaborator who develops too |

Start only when the `ios` job in GitHub Actions is green: the app builds and its tests pass.

---

## 1. One-time prep (all routes)

Already done in `ios/project.yml`:

- **Bundle ID:** `com.andrewevmiller.labtools`. Test targets use the `com.andrewevmiller` prefix.
- **Version numbers:** `MARKETING_VERSION` 1.0 (shown to testers) and `CURRENT_PROJECT_VERSION` 1 (the build number). Raise the build number for every upload.
- **Export compliance:** `ITSAppUsesNonExemptEncryption: false`, so App Store Connect won't ask about encryption.
- **iPhone only:** `TARGETED_DEVICE_FAMILY` is 1. The layout is portrait-only, and iPad uploads would have to support every orientation.
- **Privacy manifest:** `ios/CellAliquot/PrivacyInfo.xcprivacy` declares the app's `UserDefaults` use (reason `CA92.1`). It collects no data and does no tracking.
- **Xcode can build the shared module by itself.** The Gradle build step finds JDK 17 even when Xcode is opened from the Dock, and skips the Android app.

What's left for you:

1. **Join the Apple Developer Program** at developer.apple.com/programs. Approval can take a day or two. You don't need this for route C.
2. **Set your team ID.** Once you've joined, put your 10-character team ID in `DEVELOPMENT_TEAM` at the top of `ios/project.yml`. You'll find it in Xcode → Settings → Accounts, or under Membership details on developer.apple.com.
3. **Regenerate the project and check that it builds on a phone:**
   ```bash
   cd ios && xcodegen && open CellAliquot.xcodeproj
   ```
   Plug in your iPhone, choose it as the run destination, and press Run.

If an upload email mentions *ITMS-91053* for another API category, add that category to `PrivacyInfo.xcprivacy` with the reason the email gives.

---

## 2. Route A: TestFlight

### Create the app record (once)
1. Go to appstoreconnect.apple.com, then **Apps → + → New App**.
2. Fill in the form:
   - **Platform:** iOS.
   - **Name:** "LabTools". If that name is taken on the App Store, use something like "LabTools Aliquot". The name under the icon on the phone stays "LabTools".
   - **Bundle ID:** `com.andrewevmiller.labtools` (registered automatically when Xcode first signs with your team, or add it under Certificates, IDs & Profiles → Identifiers).
   - **SKU:** any text, for example `labtools-ios`.

### Upload a build
1. In Xcode, set the run destination to **Any iOS Device (arm64)**.
2. Choose **Product → Archive**.
3. When the Organizer opens, choose **Distribute App → App Store Connect → Upload**. You can pick *TestFlight Internal Only* if you never plan a public release.
4. Wait for the "has completed processing" email. This usually takes 5–30 minutes.

### Invite the collaborator
Pick one way:

- **Internal tester** (no Apple review, up to 100 people)
  1. In **Users and Access**, add the collaborator to your App Store Connect team. They have to accept the email invite.
  2. In **TestFlight → Internal Testing**, create a group and add them.
- **External tester** (anyone with an email address or a link)
  1. Under **TestFlight → External Testing**, create a group.
  2. Fill in **Test Information**: what to test, a feedback email and your contact details.
  3. Add the collaborator's email, or turn on a **public link**.
  4. The first build goes through *Beta App Review*, which usually takes about a day. Later builds are often approved automatically.

### What the collaborator does
1. Installs **TestFlight** from the App Store.
2. Opens your invite email or link and taps **Accept**, then **Install**.
3. Sends feedback from TestFlight: take a screenshot in the app, then tap **Share Beta Feedback**.

Builds expire after 90 days.

### Shipping an update
1. Raise `CURRENT_PROJECT_VERSION` in `ios/project.yml`, then run `xcodegen`.
2. Archive and upload again.
3. Testers get the new build automatically if the group has automatic distribution on. Otherwise add the build to the group by hand.

---

## 3. Route B: Ad hoc build (no review)

1. **Get the collaborator's UDID.** They plug their iPhone into a Mac, select it in Finder, and click the line under the phone's name until the UDID appears. Then they copy it and send it to you.
2. **Register the device.** At developer.apple.com, go to **Certificates, IDs & Profiles → Devices → +** and paste the UDID.
3. **Export the app.** In Xcode, choose **Product → Archive → Distribute App → Release Testing**. This exports an `.ipa` file signed for the registered devices.
4. **Send the `.ipa`** through any file share.
5. **The collaborator installs it.** They drag the `.ipa` onto their phone in Finder, or use Apple Configurator.

Adding a new device means repeating steps 1–3 and exporting again.

---

## 4. Route C: The collaborator builds it themselves

1. On GitHub, open **andrewevmiller/labtools → Settings → Collaborators → Add people** and invite them.
2. They follow `MAC_SESSION.md`. They need Xcode, JDK 17 and XcodeGen.
3. In `ios/project.yml` they set a bundle ID of their own, such as `com.theirname.labtools`, then run `xcodegen`.
4. In Xcode → **Signing & Capabilities** they pick their free *Personal Team* and run the app on their iPhone.
5. On the phone they go to **Settings → General → VPN & Device Management** and trust their developer certificate.

With a free Apple ID the app stops opening after 7 days. They then run it from Xcode again.

---

## 5. Android collaborators

For collaborators on Android:

1. Every green CI run uploads **LabTools-debug-apk**. Go to **Actions**, open the run, and download it from **Artifacts**.
2. Unzip it and send them the `.apk`. The README's "Sideload the debug APK" section covers installing it.
