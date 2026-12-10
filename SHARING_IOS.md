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

1. **Join the Apple Developer Program** at developer.apple.com/programs. Approval can take a day or two. You don't need this for route C.
2. **Pick a real bundle ID.** `com.example.cellaliquot` is a placeholder, and Apple won't register it. Use something you own, such as `com.yourlab.labtools`. Change it in `ios/project.yml` under `PRODUCT_BUNDLE_IDENTIFIER`.
3. **Add your team and version numbers** to the `CellAliquot` target's settings in `ios/project.yml`:
   ```yaml
   DEVELOPMENT_TEAM: ABCDE12345      # Xcode → Settings → Accounts → your team's ID
   MARKETING_VERSION: "1.0"          # the version testers see
   CURRENT_PROJECT_VERSION: "1"      # build number; raise it for every upload
   ```
   Then add these to its `info.properties`:
   ```yaml
   CFBundleShortVersionString: $(MARKETING_VERSION)
   CFBundleVersion: $(CURRENT_PROJECT_VERSION)
   ITSAppUsesNonExemptEncryption: false   # the app uses no encryption, so this skips the export question
   ```
4. **Add a privacy manifest.** The app saves settings with `UserDefaults`, and Apple requires a declared reason for that API. Create `ios/CellAliquot/PrivacyInfo.xcprivacy` declaring `NSPrivacyAccessedAPICategoryUserDefaults` with reason `CA92.1`. Without it, App Store Connect can reject the upload.
5. **Regenerate the project and check that it builds on a phone:**
   ```bash
   cd ios && xcodegen && open CellAliquot.xcodeproj
   ```
   Plug in your iPhone, choose it as the run destination, and press Run.

Claude can make the changes in steps 2–4 for you. Just give it the bundle ID and your team ID.

---

## 2. Route A: TestFlight

### Create the app record (once)
1. Go to appstoreconnect.apple.com, then **Apps → + → New App**.
2. Fill in the form:
   - **Platform:** iOS.
   - **Name:** "LabTools". If that name is taken on the App Store, use something like "LabTools Aliquot". The name under the icon on the phone stays "LabTools".
   - **Bundle ID:** the one from prep step 2.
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
