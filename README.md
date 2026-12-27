# Edge IT Vault for Android

Edge IT's branded password manager app for clients. It is a fork of the
[Bitwarden Android app](https://github.com/bitwarden/android) (GPL-3.0) and connects to the
Edge IT vault at **https://vault.edgeitky.com** (Vaultwarden).

What is different from the stock Bitwarden app:

- **Name, icon and colors:** Edge IT Vault, the Edge IT "E" on the `#436BE2` blue tile.
  Package ID `com.edgeitky.vault`, so it installs next to the stock Bitwarden app.
- **Server built in:** the app always uses https://vault.edgeitky.com, and the region picker
  is hidden. A managed configuration (Intune or NetLock, key `baseEnvironmentUrl`) can still
  point it at another server.
- **Single sign-on first:** after typing their email, users tap **Log in with your work account**.
  That goes straight to Microsoft sign-in. **Log in with master password** is the second button.
  After Microsoft sign-in the app still asks for the master password, because that is what
  decrypts the vault. Vaultwarden SSO only replaces the login step.
- **No Google services:** we build the F-Droid flavor, so there is no Firebase, Crashlytics
  or Play billing. Push notifications are off on our vault anyway.

The SSO callback stays `bitwarden://sso-callback`, because Vaultwarden only accepts that redirect
for mobile clients. The app uses Android Auth Tabs, which return the callback to the app that
started sign-in. On older browsers without Auth Tabs, Android may ask which app should open the
link if the stock Bitwarden app is also installed.

## Build

GitHub Actions (`.github/workflows/edge-build.yml`) runs the tests for the Edge IT changes and
builds `app:assembleFdroidRelease` on every pull request. The APK is attached to the run as
`edge-it-vault-apk`.

- Pull request builds (and any build without signing secrets) are signed with the public debug key.
  That is fine for testing, but it is **not** a release build. Such an APK does not install over a
  release-signed one.
- For release builds, add these secrets to the GitHub Environment `signing` (limited to `main` and `v*` tags): `EDGE_UPLOAD_KEYSTORE_B64` (the keystore,
  base64), `EDGE_UPLOAD_KEYSTORE_PASSWORD`, `EDGE_UPLOAD_KEY_ALIAS`, `EDGE_UPLOAD_KEY_PASSWORD`.
  Never commit a keystore or password to the repo.

Local builds need JDK 21, the Android SDK, and a GitHub token with `read:packages` in
`user.properties` (`gitHubToken=...`) to download the Bitwarden SDK. See
[docs/UPSTREAM-README.md](docs/UPSTREAM-README.md).

## Google Play

See [docs/PLAY-STORE.md](docs/PLAY-STORE.md). The **Release build** workflow
(`.github/workflows/edge-release.yml`) makes the signed `.aab` on a `vX.Y.Z` tag. It needs the upload key secrets,
which `scripts/edge/New-UploadKey.ps1` creates. Listing text and graphics are in `fastlane/metadata/android/en-US/`;
the **Store screenshots** workflow takes the phone screenshots on an emulator.

## Branding scripts

- `python3 scripts/edge/rebrand_strings.py` replaces the product name in every UI string.
  Re-run it after merging a new upstream release.
- `python3 scripts/edge/make_icons.py` regenerates the logo, launcher and splash drawables.

## Updating from upstream

Bitwarden releases the app about monthly (tags `vYYYY.MM.P-bwpm`). Merge a tag, re-run both
scripts, and check that Vaultwarden supports that client version before releasing. See the
[Vaultwarden release notes](https://github.com/dani-garcia/vaultwarden/releases).

## Rules

- Every change bumps the version and adds a `CHANGELOG.md` entry. Work happens on a branch with
  a pull request.
- Nothing goes to Google Play or any other store without Jeff's explicit yes.
- No secrets in the repo.

## License

GPL-3.0, same as upstream (see `LICENSE.txt`). Bitwarden is a trademark of Bitwarden Inc.
This app is not made or endorsed by Bitwarden.
