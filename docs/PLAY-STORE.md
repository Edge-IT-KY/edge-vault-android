# Edge IT Vault for Android: Google Play setup and submission

Paste-ready steps for Jeff. Nothing in this repo uploads to Google Play by itself; every Play Console click is yours,
and nothing gets submitted until you decide to.

| What | Value |
| --- | --- |
| App name | Edge IT Vault |
| Package name (permanent, cannot change after the first upload) | `com.edgeitky.vault` |
| Target SDK | 37 (Android 17). Play requires 36 or higher for new apps and updates since Aug 31, 2026. |
| Min SDK | 29 (Android 10) |
| Version | Edge IT 0.2.0, versionCode 200 (Play shows the version name 2026.11.1, the upstream number the server checks) |
| Build | F-Droid flavor: no Firebase, Crashlytics or Google Play services |
| Privacy policy URL | https://github.com/Edge-IT-KY/edge-vault-extension/blob/main/PRIVACY-ANDROID.md |
| Listing text and graphics | `fastlane/metadata/android/en-US/` |

## Order of work

1. D-U-N-S number (free, can take up to 30 days if you don't have one)
2. Google Play developer account, organization type ($25 one-time)
3. Upload key and signed build (10 minutes)
4. Make the source public (GPL)
5. Create the app, fill in the listing and the App content forms
6. Internal testing track, test on a phone
7. Production release (only when you say go)

## 1. D-U-N-S number

An organization developer account needs the D-U-N-S number of Edge IT, LLC. Getting one is free; ignore any service that
charges for it.

1. Look up whether Edge IT, LLC already has one: https://www.dnb.com/duns/duns-lookup.html (or call D&B).
   Many businesses already have one from credit applications or vendor setups.
2. If not, request one free at https://www.dnb.com/duns/get-a-duns.html. It can take up to 30 days.
3. Note the legal name and address exactly as D&B has them. The Google payments profile in step 2 must match them
   character for character (for example "Edge IT, LLC" and "108 Daventry Lane, Suite 101"), or Google flags the
   account later.

## 2. Google Play developer account (organization)

Costs **$25 once**. Use a Google account Edge IT owns long term, ideally a shared admin address rather than a personal
Gmail (for example a Google account created on an @edgeitky.com address).

1. Go to https://play.google.com/console/signup and choose **An organization or business**.
2. Create or pick the Google payments profile for the organization, with the D-U-N-S number. Name and address must
   match D&B.
3. Fill in: developer name **Edge IT**, organization phone (502) 473-5500, website https://edgeitky.com, contact
   name and email, developer email (shown publicly, for example Support@EdgeITKY.com) and developer phone (shown
   publicly).
4. Verify the emails and phone numbers with the one-time codes Google sends.
5. Pay the $25 fee.
6. Google verifies the organization. This can take a few days. You can prepare the app in the meantime but can't
   publish until it is done.

Organization accounts do not need the 14-day, 12-tester closed test that new personal accounts must run, so you can go
straight from internal testing to production.

## 3. Upload key and signed build

Play App Signing: Google keeps the key that signs the app on users' phones. We only hold an *upload* key. If the upload
key is ever lost, Play support can reset it, so it is not a single point of failure.

1. On your PC, from the repo folder:

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\edge\New-UploadKey.ps1
   ```

   It asks for a new password (one `*` per character), creates
   `%USERPROFILE%\EdgeIT-Keys\edge-vault-upload.jks`, exports the public certificate next to it and sets the four
   GitHub secrets. It needs a JDK (`winget install Microsoft.OpenJDK.21`) and the GitHub CLI signed in
   (`winget install GitHub.cli`, then `gh auth login`).
2. Save the `.jks` file and its password as an item in the Edge IT vault (attach the file), and keep one offline copy.
3. GitHub > edge-vault-android > **Actions** > **Release build** > **Run workflow** (or push a tag `v0.2.0`).
4. When it finishes, download the `edge-it-vault-0.2.0-release` artifact. It holds the `.aab` for Play, the same build
   as an `.apk`, `mapping.txt` and checksums.

## 4. Make the source public (GPL-3.0)

The app is a fork of GPL-3.0 code. Anyone who gets the app from Google Play is entitled to the complete source code of
that version. The simplest way to comply is to make `Edge-IT-KY/edge-vault-android` public before the first production
release, and tag each release (`v0.2.0`, ...). The listing already links to it. The repo holds no secrets (the signing
key lives only in GitHub secrets and your vault), so this is safe.

Other GPL points we already meet: the app keeps the GPL license text (`LICENSE.txt`) and the upstream copyright
notices, our changes are listed in `CHANGELOG.md`, and the app and listing say it is based on Bitwarden and not
affiliated with Bitwarden, Inc. Never use the Bitwarden name or shield logo as our branding.

## 5. Create the app in Play Console

**Home > Create app**

- App name: `Edge IT Vault`
- Default language: English (United States)
- App or game: **App**
- Free or paid: **Free**
- Accept the declarations.

### Main store listing (Grow users > Store presence > Main store listing)

- App name: from `fastlane/metadata/android/en-US/title.txt`
- Short description: `short_description.txt`
- Full description: `full_description.txt`
- App icon: `images/icon.png` (512x512)
- Feature graphic: `images/featureGraphic.png` (1024x500)
- Phone screenshots: `images/phoneScreenshots/` (at least 2)
- Category: **Productivity**. Tags: Password manager, Security.
- Contact: email Support@EdgeITKY.com, phone (502) 473-5500, website https://edgeitky.com

### App content (Policy > App content)

Answer each section:

- **Privacy policy:** the URL in the table above.
- **App access:** "All or some functionality is restricted". Add instructions:
  `Sign in on the welcome screen with the email and master password below by tapping "Log in with master password". The server is preset.`
  Give a throwaway test account on vault.edgeitky.com with no real data. You create it and type its credentials into
  Play Console yourself; don't send them to Claude.
- **Ads:** No.
- **Content rating:** start the questionnaire, category **Utility, Productivity, Communication or Other**, answer No to
  everything. Expected rating: Everyone / PEGI 3.
- **Target audience:** 18 and over only. Not designed for children.
- **News app:** No. **Health apps:** none. **Financial features:** none. **Government app:** No.
- **Data safety:** see the next section.
- **Advertising ID:** No (the app does not use it).
- **Sensitive permissions and APIs > Accessibility API:** the app includes an optional accessibility service for
  autofill in apps that don't support Android Autofill. Play requires a declaration:
  - Purpose: "Autofill: fill usernames and passwords into login fields of other apps when the user asks."
  - The app shows a prominent disclosure and asks for consent before the user turns it on (Settings > Autofill >
    Use accessibility).
  - Play asks for a short video (YouTube link, can be unlisted) showing the disclosure, the consent and the feature.
    Record it on a test phone with the test account: Settings > Autofill > Use accessibility > disclosure > Accept >
    Android accessibility settings > turn on Edge IT Vault > fill a login in another app.
  - If you would rather skip this, we can remove the accessibility fallback in a later version; Android Autofill and
    the inline keyboard suggestions still work without it.
- **Account deletion:** Yes, users can delete their account. In-app: Settings > Account security > Delete account.
  Web link: https://github.com/Edge-IT-KY/edge-vault-extension/blob/main/PRIVACY-ANDROID.md#keeping-and-deleting-data

### Data safety answers

- Does your app collect or share any of the required user data types? **Yes**
- Is all of the user data collected by your app encrypted in transit? **Yes**
- Which account creation methods does your app support? **Username and password** and **OAuth** (single sign-on),
  accounts created by an organization invitation.
- Do you provide a way for users to request that their data is deleted? **Yes**

Data types (all: **Collected**, **not shared**, **not processed ephemerally**, **required**):

| Data type | Purposes |
| --- | --- |
| Personal info > Email address | App functionality, Account management |
| Personal info > Name | App functionality, Account management |
| Device or other IDs | App functionality, Account management, Fraud prevention, security and compliance |

Not declared, and why:

- Vault contents (passwords, notes, cards, passkeys): end-to-end encrypted on the device; Edge IT cannot read them.
  Play's rules exclude end-to-end encrypted data from the form.
- Autofill and accessibility data, camera, biometrics: processed only on the phone, never sent off it.
- Crash logs, diagnostics, analytics, location, contacts, messages, photos, financial info: not collected. The F-Droid
  flavor has no Crashlytics or Firebase.

## 6. Internal testing

1. **Test and release > Testing > Internal testing > Create new release.**
2. Play App Signing: accept **Use Google-generated key** (the default).
3. Upload `edge-it-vault-0.2.0.aab`. Release name: `0.2.0`. Release notes: from `CHANGELOG.md`.
4. Upload `mapping.txt` under App bundle explorer > Downloads > ReTrace mapping file (optional, makes crash reports
   readable).
5. Testers: add your own Google account and anyone helping with the pilot. Save, review, roll out to internal testing.
6. Open the opt-in link on your phone, install, and test: welcome screen, "Log in with your work account" (Microsoft
   sign-in), master password unlock, autofill in Chrome and in an app, passkeys if you use them.

Internal testing does not go through full review and is visible only to the testers.

## 7. Production release (needs your go)

1. Store presence: countries **United States** only, at least for the pilot.
2. **Test and release > Production > Create new release** > add from library the same 0.2.0 bundle.
3. Send for review. The first review of a new app usually takes a few days and can take up to a week or more.
   Accessibility declarations get extra scrutiny.

Play has no unlisted mode for apps. Once in production, anyone can find it, but it is useless without an Edge IT
account. For a client-only rollout instead, managed Google Play private apps (Intune) are an alternative.

## Every later release

1. Bump `edgeVersion` and `appVersionCode` in `gradle/libs.versions.toml` (versionCode = major*10000 + minor*100 + patch,
   it must always go up), add a `CHANGELOG.md` entry, open a PR.
2. After merge, push a tag `vX.Y.Z` on main. The Release build workflow refuses to run if the numbers don't match.
3. The Release build uploads the new `.aab` to internal testing and refreshes the store listing by itself (see
   "Automatic publishing" below). Test it, then promote to production in Play Console.
4. Bitwarden ships about monthly. Merge upstream every month or two, and only to versions Vaultwarden supports.

## Automatic publishing to Google Play

The Release build workflow publishes to Play by itself, the same way the Commander and Client Portal apps do:

- It uploads the signed AAB to the **internal testing** track (release name = the Edge IT version).
- It sets the store listing from `fastlane/metadata/android/en-US/`: title, short and full description, `icon.png`,
  `featureGraphic.png`, and the phone screenshots in `images/phoneScreenshots/` once there are 2 to 8 of them.
- It signs in as the shared service account `play-publisher@direct-album-514414-j6.iam.gserviceaccount.com`. In Play
  Console (Users and permissions) it has Edge IT Vault in its app permissions and can release to testing tracks only.
  Production is always a manual step.
- The service account's key lives only in R2 at `edge-app-keys/android/play-service-account.json`. The workflow reads it
  with the `CLOUDFLARE_API_TOKEN` repository secret (the same token the edge-crm repo uses). Without that secret both Play
  steps print a notice and pass.
- While the app has never been published, Play only takes draft releases through the API. The upload then saves a draft
  release, and it is rolled out once by hand in Play Console. Listing changes through the API can also be refused on a
  draft app; that step never fails the build, and the listing can be finished by hand.

Run it by hand from Actions > Release build > Run workflow (the "Upload to Google Play" box is ticked by default), or push
a `vX.Y.Z` tag.
