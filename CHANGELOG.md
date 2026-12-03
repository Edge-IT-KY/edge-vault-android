# Changelog

Every change to Edge IT Vault for Android gets a version number and an entry here.
The Edge IT version is listed first, followed by the upstream Bitwarden release it is based on.
The app's own `versionName` stays at the upstream number, because the server uses it to check
client compatibility.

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
