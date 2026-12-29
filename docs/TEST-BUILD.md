# Test build with a demo sign-in

The debug build type (package `com.edgeitky.vault.dev`, installs beside the store app) shows
**Use demo account** on the sign-in and lock screens. Release and beta builds compile empty functions
instead (`app/src/release`, `app/src/beta`), and CI fails if a release APK or AAB contains the button.

**Get it:** the `edge-it-vault-test-apk` artifact of the Build workflow run.

**Give it the sign-in (once per install).** No sign-in is in the APK or this repo; this one is public.
Take the account from Edge IT Vault, item "Edge IT Vault (Play review)". Use only that account: it
must belong to no organization and hold no real passwords.

Write a `demo-account.json` outside any repo, `{"email": "...", "password": "..."}`, then:

    adb install -r edge-it-vault-test.apk
    adb push demo-account.json /data/local/tmp/demo-account.json
    adb shell "run-as com.edgeitky.vault.dev mkdir -p files"
    adb shell "run-as com.edgeitky.vault.dev cp /data/local/tmp/demo-account.json files/demo-account.json"
    adb shell rm /data/local/tmp/demo-account.json

Delete the local `demo-account.json`. Force-stop and reopen the app. Logging out keeps the file, so
the button signs in again; uninstalling or clearing app data removes it.
