# Changelog

Every change to Edge IT Vault for Android gets a version number and an entry here.
The Edge IT version is listed first, followed by the upstream Bitwarden release it is based on.
The app's own `versionName` stays at the upstream number, because the server uses it to check
client compatibility.

## 0.5.20 (2027-01-02), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.19 (2027-01-01), based on upstream v2026.11.1-bwpm

- Unlock with the phone’s screen lock.

## 0.5.18 (2027-01-01), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.17 (2026-12-31), based on upstream v2026.11.1-bwpm

- Search shows name matches first.
- Reliability fixes.

## 0.5.16 (2026-12-30), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.15 (2026-12-30), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.14 (2026-12-30), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.13 (2026-12-30), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.12 (2026-12-30), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## 0.5.11 (2026-12-29), based on upstream v2026.11.1-bwpm

- Reliability fixes.
## Test builds only (2026-12-29, demo sign-in)

- Debug builds have a "Use demo account" button for testing (docs/TEST-BUILD.md). Store builds do not contain it, and CI fails if they do.

## 0.5.10 (2026-12-28), based on upstream v2026.11.1-bwpm

- Reliability fixes.

## CI only (2026-12-27, force update check)

- The Force update workflow now fails, and leaves the published minimum unchanged, when it cannot read the live version. No app change.

## CI only (2026-12-27, emulator workflow)

- The emulator test workflow is now manual only; removed an old branch trigger. No app change.

## 0.5.9 (2026-12-27), based on upstream v2026.11.1-bwpm

- Fixed: account recovery enrollment uses a connection tied to the account it is enrolling.
- Fixed: the main screen no longer restarts on an unrelated account update.
- Fixed: the update screen always shows at startup when an update is required.
- Fixed: more precise autofill field detection and card expiry month handling.
- Fixed: small reliability fix when the app is opened again while already open.
- Changed: checks and build workflows (secret scan, signing of builds, store screenshots). No app change from these.

## Unreleased

- Fixed: the update screen now always shows when the app starts. Code: `EdgeForceUpdate.kt`.

## 0.5.8 (2026-12-25), based on upstream v2026.11.1-bwpm

- Fixed: a passkey request that lists the accepted credential IDs with base64 padding or in the standard base64
  alphabet now matches the saved passkey. Not confirmed to be the cause of the "no passkey" report after scanning a
  computer's QR code.
- New: the passkey lookup writes counts (never names, IDs or websites) to the Android log under `EdgePasskey`, so that
  report can be traced on a release build. Code: `BitwardenCredentialManagerImpl.kt`.
- Changed: unit tests get 3 GB of memory instead of 2 GB, because the test run on GitHub ran out. Code: `build.gradle.kts`.
- New: the Emulator test workflow checks fingerprint unlock on Android 15 and 16 against a throwaway server: the switch
  in Account security is hidden until the phone has a fingerprint, then turns on and unlocks the vault. No app changes.

## 0.5.7 (2026-12-23), based on upstream v2026.11.1-bwpm

- New: the Emulator test workflow also runs signed-in checks on a throwaway server with a made-up account: still signed
  in after an update, the names given to saved logins, saving and filling in an app, a web page and Chrome, no save
  prompt for the vault's own master password, no suggestions on the vault's own fields, and the app icon shortcuts.
- New: it also makes and uses passkeys, in an app and on a website in Chrome, including one saved by the older version.
- Changed: versionCode 507. No app changes. No Release build is made for this version.

## 0.5.6 (2026-12-23), based on upstream v2026.11.1-bwpm

- Fixed: with the vault set as the phone's autofill service, unlocking it with the master password made Android ask to
  save that password as a login, and the vault offered suggestions on its own sign-in fields. The list of apps that are
  never autofilled had only the upstream package ids; it now has ours too. Code: `AutofillParserImpl.kt`.
- Fixed: the "Password generator" and "My vault" shortcuts (press and hold the app icon) pointed at the upstream app's
  package id instead of ours. Code: `res/xml/shortcuts.xml`.
- Changed: versionCode 506.

## 0.5.5 (2026-12-22), based on upstream v2026.11.1-bwpm

- Changed: new passkeys identify themselves with Edge IT Vault's own provider ID, the same one the browser extension
  uses, instead of the upstream one, so sites stop calling them by the upstream name. Sites show a generic name until
  the ID is listed with the FIDO Metadata Service. Passkeys already saved still sign in and keep their old label.
  Code: `PublicKeyCredentialAuthenticatorAttestationResponseExtensions.kt`.
- Changed: versionCode 505.

## 0.5.4 (2026-12-22), based on upstream v2026.11.1-bwpm

- Fixed: a new login could be named after an app's package id, such as `com.android.chrome` or `org.something.app`.
  A login saved on a website is now named after the site (`example.com`, without `www.`, like the browser extension),
  also when the browser saves it through Android's own password prompt. A login saved in an app gets the app's name.
  Logins already in the vault keep their names. Code: `DefaultItemNameExtensions.kt`.
- Changed: the manifest declares that the app looks up apps with a launcher icon, which Android 11 and later requires
  to read another app's name. It adds no permission, and no list of apps is made or sent.
- Changed: versionCode 504.

## 0.5.3 (2026-12-22), based on upstream v2026.11.1-bwpm

- New: **Emulator test** workflow (`edge-emulator-test.yml`, `scripts/edge/emulator/`). It installs a Release build
  over an older one on Android 11, 15 and 16 and checks that it opens, works offline, blocks old builds and shows a
  readable update screen in light and dark mode, plus the store link on a phone with the Play Store. No app changes.
- Changed: versionCode 503. No Release build is made for this version.

## 0.5.2 (2026-12-22), based on upstream v2026.11.1-bwpm

- Fixed: the "Update needed" screen was black text on a black background on most Android versions, and stayed white
  in dark mode on Android 15. It now paints the app's own background and text colors in light and dark mode.
  Code: `EdgeForceUpdate.kt` (+ `EdgeForceUpdateScreenTest.kt`).
- Changed: versionCode 502.

## 0.5.1 (2026-12-22), based on upstream v2026.11.1-bwpm

- Fixed: the Google Play description no longer offers the accessibility autofill service, which was removed in 0.2.4.
  The Release build pushes the new text to the Play listing. No app code changes.
- Docs: `docs/PLAY-STORE.md` no longer says accounts can be deleted inside the app (removed in 0.2.7).
- Changed: versionCode 501.

## 0.5.0 (2026-12-22), based on upstream v2026.11.1-bwpm

- New: automatic force update. The new **Force update** workflow (every 30 minutes) asks Google Play which version
  code is fully live on the production track and publishes it as `min_code` in `min.json` on the branch `app-min`.
  The app reads that file each time it comes to the front: a build older than `min_code` shows only an
  "Update now" screen that opens Google Play. Builds in testing or review are newer than the live one, so they are
  never blocked, and any problem reading the file (offline, bad file, Play refusing the read) means no gate.
  It is **off** until the repository variable `EDGE_FORCE_UPDATE` is `on` (min_code stays 0). Phones with an older
  version than this one update once by hand. Code: `EdgeForceUpdate.kt` (+ test), `scripts/edge/play/play-live.mjs`.
- Changed: versionCode 500.

## 0.4.0 (2026-12-20), based on upstream v2026.11.1-bwpm

- New: automatic account recovery enrollment, the same as the browser extension (0.11.0). Right after someone signs
  in with their master password or unlocks with it, the app enrolls them in account recovery in every organization
  whose "Account recovery administration" policy has automatic enrollment on, where they are a confirmed member and
  not enrolled yet. Before this, people who only used the phone app were never enrolled, so Edge IT could not reset
  their master password from the Commander. Nothing is shown; it runs in the background and never blocks sign-in or
  unlock. Code: `EdgeRecoveryAutoEnrollManager` (`data/auth/manager`), called from the login and master password
  unlock paths; tests in `EdgeRecoveryAutoEnrollManagerTest`.
- New: Edge IT `CLAUDE.md` with the working rules for this repo (the upstream `.claude/CLAUDE.md` stays for code
  conventions), **Back up to R2** workflow (source copy in `edge-code-backups`, `tools/backup-r2.mjs`) and
  **Secret scan** workflow (gitleaks on new commits), like the other Edge IT repos.
- Changed: versionCode 400.

## 0.3.1 (2026-12-20), based on upstream v2026.11.1-bwpm

- CI: the Build workflow now runs every unit test of the app and the shared UI module (new "Unit tests" job), not
  only the landing and restriction tests. Upstream tests that still expected Bitwarden's behaviour where Edge IT
  changed it on purpose (locked settings, Send turned off, branding) are updated to expect the Edge IT behaviour.
  Tests for rows Edge IT hides (session timeout, delete account, clipboard, screen capture, accessibility autofill,
  export vault, flight recorder) are replaced by tests that check the row is not shown and the locked-setting text is.
- No change to the app itself.

## 0.3.0 (2026-12-05), based on upstream v2026.11.1-bwpm

- Changed: new Edge IT look across the whole app, matching the vault.edgeitky.com sign-in page and the browser
  extension. Buttons, links, switches and highlights use Edge IT royal blue (#0707A8) and brand blue (#436BE2)
  instead of Bitwarden blue; backgrounds have a light Edge IT blue tint; dark mode uses deep Edge IT navy.
- Changed: softer, rounder cards, menus, info boxes and pop-up messages.
- New: the sign-in, work-account sign-in and unlock screens open with a branded header card: a navy-to-blue
  gradient with soft glows, the padlock logo in a frosted circle, and "Edge IT Vault".
- Changed: the old "E with swoosh" header logo is gone; the padlock is now the only Edge IT logo in the app.
- Unchanged: the locked settings from 0.2.7 (auto-lock 15 minutes, screen capture blocked, clipboard cleared after
  1 minute) and the removed features.
- The Store screenshots workflow now also runs when the theme changes, and draws the rounded card corners
  (Robolectric normally squares them off for click tests).
- Changed: versionCode 300.

## 0.2.10 (2026-12-05), based on upstream v2026.11.1-bwpm

- Changed: the Google Play store icon and feature graphic (fastlane/metadata) now show the padlock logo. The release
  build pushes them to the Play listing, so the store matches the app. No app code changes.
- Changed: versionCode 210.

## 0.2.9 (2026-12-05), based on upstream v2026.11.1-bwpm

- Changed: new Edge IT Vault logo, a padlock carrying the Edge IT "E" on navy (picked by Jeff). It replaces the
  plain "E" tile on the home screen (launcher icon, including themed/monochrome icons), the splash screen, the
  "Edge IT Vault" item in autofill suggestions, notifications and the Quick Settings tiles.
- Changed: launcher and splash background is now Edge IT navy (#06004F).
- Changed: versionCode 209.

## 0.2.8 (2026-12-04), based on upstream v2026.11.1-bwpm

- Changed: the last Bitwarden shield icon is replaced with the Edge IT "E". It showed in notifications (such as
  login approval requests) and on the Autofill and My vault Quick Settings tiles.
- Changed: versionCode 208.

## 0.2.7 (2026-12-04), based on upstream v2026.11.1-bwpm

- Changed: settings Edge IT sets for every user, which can't be changed in the app: the vault auto-locks after
  15 minutes, screen capture is blocked, and copied passwords are cleared from the clipboard after 1 minute. The
  settings screens show a short note instead of the choices.
- Removed: Delete account, Export vault, Send (sharing items by link) and the flight recorder (debug logs).
- Changed: versionCode 207.

## 0.2.6 (2026-12-04), based on upstream v2026.11.1-bwpm

- Changed: every remaining "Bitwarden" in the app's text now says "Edge IT Vault", in English and all 60+ other
  languages (including inflected forms such as Czech "Bitwardenu"). The rebrand script handles these on future merges.
- Changed: About > Help center and Learn about organizations now open edgeitky.com/contact; Privacy policy opens the
  Edge IT Vault Android privacy policy. Messages that said "contact Bitwarden" or "go to bitwarden.com" now point to
  Edge IT and vault.edgeitky.com.
- Changed: the "Bitwarden Bridge" permission label is now "Edge IT Vault Bridge"; the export format reads
  "Edge IT Vault (.json)".
- Kept on purpose: the "Based on Bitwarden" copyright credit (GPL), the name of Bitwarden's separate Authenticator app,
  and in-app "learn more" links to individual Bitwarden help articles.
- Changed: versionCode 206.

## 0.2.5 (2026-12-04), based on upstream v2026.11.1-bwpm

- Changed: signing in with your work account no longer shows the "organization identifier" box. The app gets it from
  the vault server (or uses a fixed one, which Vaultwarden accepts) and goes straight to the Microsoft sign-in. The
  screen now shows the Edge IT Vault logo, a short note and a Continue button in case the sign-in window was closed.
- Changed: the master password unlock screen (shown after work-account sign-in, and when the app is locked) now shows
  the Edge IT Vault logo.
- Changed: "Bitwarden" is replaced with "Edge IT Vault" in the passkey/password provider name in Android settings and in
  the fingerprint prompt title. About shows Edge IT's copyright next to Bitwarden's (GPL).
- New: the Store screenshots workflow also renders the sign-in and unlock screens for review.
- Changed: versionCode 205.

## 0.2.4 (2026-12-04), based on upstream v2026.11.1-bwpm

- Removed: the legacy accessibility autofill service, and its switch in Settings > Auto-fill. Android's own autofill
  framework (which Chrome and most apps support) keeps filling logins. Keeping the service would have needed a Google
  Play Accessibility API declaration with a demo video (Jeff decided 2026-12-04).
- Changed: versionCode 204.

## 0.2.3 (2026-12-04), based on upstream v2026.11.1-bwpm

- New: the **Store screenshots** workflow now renders the phone screenshots for Google Play from the real app screens
  (vault, password generator, sign-in) with sample data, in a Robolectric test instead of an emulator. It runs by hand
  or on pull requests that change the test, and saves the images as an artifact and on the `edge-screenshots` branch.
- Removed: the old emulator screenshot script, which stopped at the sign-in screen.
- New: the three phone screenshots are now in `fastlane/metadata/android/en-US/images/phoneScreenshots/`, so the
  Release build adds them to the store listing.
- Changed: versionCode 203.

## 0.2.2 (2026-12-04), based on upstream v2026.11.1-bwpm

- Fixed: the Release build could not read the Play service-account key from R2, because wrangler did not know which
  Cloudflare account to use. The workflow now sets Edge IT's account ID and prints wrangler's error if the read fails.
- Changed: versionCode 202.

## 0.2.1 (2026-12-04), based on upstream v2026.11.1-bwpm

- New: the **Release build** workflow now publishes straight to Google Play. After building, it uploads the signed AAB
  to the internal testing track and sets the store listing (title, descriptions, icon, feature graphic, and phone
  screenshots once there are at least two in `fastlane/metadata/android/en-US/images/phoneScreenshots/`). It uses the
  shared Edge IT Play service account (testing tracks only, never production), whose key is read from R2 with the
  `CLOUDFLARE_API_TOKEN` repository secret. Without that secret the Play steps are skipped. Production stays a manual
  step in Play Console.
- New: `scripts/edge/play/` holds the Play Developer API scripts (shared with the Commander repo). The upload falls
  back to a draft release while the app has never been published.
- Changed: versionCode 201.

## 0.2.0 (2026-12-03), based on upstream v2026.11.1-bwpm

- New: Google Play setup. `docs/PLAY-STORE.md` covers the D-U-N-S number, the organization developer account,
  signing, the store listing, Data safety answers, the accessibility declaration, GPL source obligations and the
  release steps.
- New: **Release build** workflow (`edge-release.yml`). On a `vX.Y.Z` tag or by hand, it builds a signed Android App
  Bundle and APK with the Edge IT upload key, checks the signature and the version numbers, and attaches the files and
  the R8 mapping as an artifact. It never uploads to Play.
- New: `scripts/edge/New-UploadKey.ps1` creates the upload key on Jeff's PC (password typed with one `*` per character)
  and stores it as GitHub secrets.
- New: **Store screenshots** workflow (`edge-screenshots.yml`) takes the pre-login screenshots on an emulator.
- New: Play listing text, 512 px icon and 1024x500 feature graphic in `fastlane/metadata/android/en-US/`.
- Changed: versionCode is now 200 and follows the Edge IT version (major*10000 + minor*100 + patch), so every Play
  upload has a higher code. The version name stays at the upstream number.
- Not published to any store.

## 0.1.0 (2026-12-03), based on upstream v2026.11.1-bwpm

- New: Edge IT Vault branding. The app name, the launcher, splash and login icons
  (white "E" on `#436BE2`), and the Bitwarden product name in every UI string across 63
  languages. Mentions of Bitwarden Authenticator are left as they are, because that is a
  separate app.
- New: package ID `com.edgeitky.vault`, so the app installs next to the stock Bitwarden app.
- New: the server is preset to https://vault.edgeitky.com and the region picker is hidden.
  A managed config `baseEnvironmentUrl` still overrides it.
- New: **Log in with your work account** (single sign-on) is the main button on the login
  screen. **Log in with master password** is the secondary button.
- New: GitHub Actions build of the F-Droid flavor (no Google services). It produces a
  test-signed APK until Edge IT signing secrets are added.
- Removed: upstream CI and release workflows, issue templates, Crowdin config and store
  listings.
- Not published to any store.
