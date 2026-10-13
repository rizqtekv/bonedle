# Bonedle: Play Store release guide (closed testing → production)

Every value below is what this build actually does. Play Console wording moves around between
versions; if a label differs slightly, pick the closest match.

**Files you will upload**

| What | File |
| --- | --- |
| App bundle | `release/Bonedle-1.0.0.aab` (package `com.rizqtek.bonedle`, version 1.0.0 / code 1) |
| App icon 512×512 | `art/store/icon-512.png` |
| Feature graphic 1024×500 | `art/store/feature-graphic.png` |
| Phone screenshots 1080×1920 | `art/store/screenshots/01-play.png` … `08-learn.png` (in this order) |
| Listing text | `art/store/listing.md` |

---

## 0. Before you start (once)

- [ ] **Back up the upload key.** Copy `C:\Users\vajid\.bonedle\bonedle-upload.jks` and
      `C:\Users\vajid\.gradle\gradle.properties` (it holds the passwords and AdMob IDs) to a safe
      place (password manager or a private drive). Never commit them.
- [ ] **Payments profile** (needed to sell Bonedle Plus): Play Console > Settings > Payments profile.
      Fill in tax and bank details; Indian accounts may be asked for PAN/GST.
- [ ] **Developer account contact** verified (Play Console > Developer account).

## 1. Create the app

Play Console > Home > **Create app**

| Field | Value |
| --- | --- |
| App name | `Bonedle: Domino Logic Puzzle` |
| Default language | English (United States) – en-US |
| App or game | **Game** |
| Free or paid | **Free** (Bonedle Plus is an in-app product; a free app can never become paid) |
| Declarations | Tick Developer Program Policies and US export laws |

## 2. Set up your app (Dashboard > "Set up your app")

### 2.1 Privacy policy
`https://rizqtekv.github.io/bonedle/privacy.html`

### 2.2 App access
**All functionality is available without any access restrictions** (no login).

### 2.3 Ads
**Yes, my app contains ads.**

### 2.4 Content rating (IARC questionnaire)
- Email: your support address. Category: **Game** (puzzle).
- Violence, fear, sexuality, language, controlled substances, crude humour: **No** to all.
- Gambling / simulated gambling: **No**.
- Users interact or exchange content with other users in the app: **No** (sharing goes out
  through Android's share sheet; there is no chat or user content inside the app).
- Shares the user's current physical location with other users: **No**.
- Allows users to purchase digital goods: **Yes** (Bonedle Plus).
- Expected result: Everyone / PEGI 3 / IARC 3+, with an "In-App Purchases" notice.

### 2.5 Target audience and content
- Target age groups: **13–15, 16–17, 18 and over**. Do **not** select any group under 13
  (that would put the app under the Families policy, which needs certified ad SDK settings).
- "Could your app unintentionally appeal to children?": **No**: an abstract logic puzzle,
  no characters, no child-directed themes.

### 2.6 News app
**No.**

### 2.7 Data safety
Answer from what the SDKs in this build do. Analytics (Firebase) is **off** in this build
(no Firebase keys), so it is not declared. Re-check against Google's pages
"Google Mobile Ads SDK: data disclosure" and "Play Billing Library: data safety" before
submitting.

**Overview**
- Does your app collect or share any of the required user data types? **Yes**
- Is all user data encrypted in transit? **Yes**
- Do you provide a way for users to request that their data be deleted? **No** (there are no
  accounts; on-device data is removed when the app is uninstalled). You may add the privacy
  policy URL as the explanation.

**Data types** (tick these; leave everything else unticked)

| Category > type | Collected | Shared | Optional? | Purposes |
| --- | --- | --- | --- | --- |
| Location > Approximate location | Yes | Yes (Google, for ads) | Required | Advertising or marketing; Fraud prevention, security and compliance |
| Device or other IDs > Device or other IDs | Yes | Yes (Google, for ads) | Required | Advertising or marketing; Analytics; Fraud prevention, security and compliance |
| App info and performance > Crash logs | Yes | Yes (Google, ads SDK) | Required | Analytics |
| App info and performance > Diagnostics | Yes | Yes (Google, ads SDK) | Required | Analytics; Fraud prevention, security and compliance |
| App activity > App interactions | Yes | Yes (Google, ad interactions) | Required | Advertising or marketing; Analytics |
| Financial info > Purchase history | Yes | No | Optional (only if the player buys Plus) | App functionality |

"Processed ephemerally": **No** for all. Not collected: personal info, messages, photos,
contacts, precise location, health, files, calendar, web history.

### 2.8 Advertising ID
**Yes**, the app uses an advertising ID. Purposes: **Advertising or marketing**, **Analytics**,
**Fraud prevention, security and compliance**. (The Mobile Ads SDK declares the
`com.google.android.gms.permission.AD_ID` permission.)

### 2.9 Government apps
**No.**

### 2.10 Financial features
**My app doesn't provide any financial features.**

### 2.11 Health
**No health features.**

## 3. Store presence

### 3.1 Main store listing (Grow users > Store presence > Main store listing)
- App name, short description, full description: copy from `art/store/listing.md`.
- App icon: `art/store/icon-512.png`.
- Feature graphic: `art/store/feature-graphic.png`.
- Phone screenshots: the eight files in `art/store/screenshots/`, in order 01 → 08.
- Tablet screenshots: optional; skip for now.
- Video: none.

### 3.2 Store settings
- Category: **Game > Puzzle**. Tags: Logic, Puzzle, Brain games (up to five).
- Contact email: your support address (**shown publicly**).
- Website: `https://rizqtekv.github.io` ← the **root** address, so AdMob finds `app-ads.txt`.

## 4. Closed testing release

Personal developer accounts must run a closed test with **at least 12 testers opted in for
14 days in a row** before they can apply for production.

1. Test and release > Testing > **Closed testing** > Create track (or use "Alpha").
2. **Countries/regions**: add every country your testers are in (at least India).
3. **Testers**: create an email list with at least 12 Gmail addresses (aim for 15–20, some drop
   out). Set a **feedback URL or email**.
4. **Create new release**:
   - App integrity: accept **Play App Signing** with a Google-generated key (default).
   - Upload `release/Bonedle-1.0.0.aab`.
   - Release name: `1.0.0 (1)`.
   - Release notes (en-US): from `art/store/listing.md`.
5. **Save** > **Review release** > fix anything flagged > **Start rollout to Closed testing**.
6. The first review can take a few days. Then copy the **opt-in link** (Testers tab) and send
   it to your testers; each must open it, accept, and install from the Play Store link.
7. Keep at least 12 testers opted in for 14 days. Ask them to actually play (Play checks
   engagement), and collect their feedback.

## 5. Right after the first upload

### 5.1 Bonedle Plus product
Monetize with Play > Products > **One-time products** > Create product:

| Field | Value |
| --- | --- |
| Product ID | `bonedle_plus` (exactly; permanent) |
| Name | `Bonedle Plus` |
| Description | `No ads, the full archive and unlimited hints. One-time purchase.` |
| Price | your choice (suggested US$3.99); "Set prices" converts for every country |

Activate it. Testers can buy it with a test card if you add them under
Settings > **License testing** (add your own Gmail there too).

### 5.2 Send me two values
- **App signing key SHA-256**: Test and release > App integrity > App signing > "App signing
  key certificate" > SHA-256. I add it to `assetlinks.json` so challenge links open the app.
- **Licensing key** (optional): Monetize with Play > Monetization setup > Licensing > Base64
  public key. With it, the app verifies purchase signatures.

### 5.3 Pre-launch report
Test and release > Pre-launch report: Google runs the build on real devices automatically.
Check it for crashes, accessibility and security warnings.

## 6. AdMob

- [ ] **Privacy & messaging > GDPR**: create the European regulations message for "Bonedle:
      Domino Logic Puzzle", privacy policy `https://rizqtekv.github.io/bonedle/privacy.html`,
      then **Publish**. (Optional: US state regulations message.)
- [ ] **Settings > Test devices**: add your phone. To find its ID, install
      `Bonedle-1.0.0-debug.apk`, play into a second session, and search Logcat for
      `setTestDeviceIds`. Never tap your own real ads.
- [ ] `app-ads.txt` is live at `https://rizqtekv.github.io/app-ads.txt` (done).
- [ ] After the production launch: Apps > Bonedle > App settings > **Link to Google Play**.
      Until the app is linked and reviewed, AdMob may serve few or no real ads (normal in testing).

## 7. Production (after 14 days)

1. Dashboard > **Apply for production**; answer the questions about your closed test.
2. When approved: Production > Create release > promote the tested build (or upload a newer one
   with a higher version code) > countries (USA first, then UK, Canada, Australia, Germany,
   Nordic countries) > roll out (consider a staged rollout, e.g. 20%).
3. Link AdMob to the store listing (section 6).

## 8. Every later release

- Raise `versionCode` (and `versionName`) in `app/build.gradle.kts`.
- `./gradlew :engine:jvmTest :app:testDebugUnitTest :app:verifyRoborazziDebug :app:lintRelease :app:bundleRelease`
- Upload `app/build/outputs/bundle/release/app-release.aab` to the track you are testing on.
