"""Signed-in checks: what a login is called when it is saved from a website or an app, and that it is offered again.

Runs against test_server.py, never the live server. What was saved is read back from that server and decrypted, so the
result doesn't depend on reading the vault's screens.
"""
import json
import re
import time

from test_server import TestServer

AUTOFILL = "com.edgeitky.vault/com.x8bit.bitwarden.Autofill.AutofillService"
SITE = "www.example.com"
SHOP = "com.edgeitky.testshop"


def main(t):
    """[t] is the emulator_test module: adb helpers, results and screenshots."""

    def nodes():
        # All windows: with one window, a small autofill popup hides the page under it.
        xml = t.sh("rm -f /sdcard/all.xml; uiautomator dump --windows /sdcard/all.xml > /dev/null; cat /sdcard/all.xml")
        if "<node" not in xml or "responding" in xml:
            _, xml = t.texts()
        found = []
        for tag in re.findall(r"<node [^>]*>", xml):
            a = dict(re.findall(r'([\w-]+)="([^"]*)"', tag))
            box = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", a.get("bounds", ""))
            if box:
                x1, y1, x2, y2 = map(int, box.groups())
                a["at"] = ((x1 + x2) // 2, (y1 + y2) // 2)
                found.append(a)
        return found

    def press(node):
        t.sh(f"input tap {node['at'][0]} {node['at'][1]}")
        time.sleep(2)

    def tap(*labels, wait=20):
        """Taps the first thing on screen whose text, description or id is one of [labels]."""
        end = time.time() + wait
        while True:
            on_screen = nodes()
            if any(n.get("package") == "com.google.android.inputmethod.latin" for n in on_screen):
                # A keyboard that could not be turned off covers the lower buttons.
                t.sh("input keyevent 111")
                time.sleep(2)
                on_screen = nodes()
            for label in labels:
                for n in on_screen:
                    if label in (n.get("text"), n.get("content-desc"), n.get("resource-id", "").split("/")[-1]):
                        press(n)
                        return label
            if time.time() > end:
                return None
            time.sleep(1)

    def fields():
        return [n for n in nodes() if n.get("class") == "android.widget.EditText"]

    def say(where):
        print(f"screen, {where}:", [n["text"] for n in nodes() if n.get("text")][:16], flush=True)

    def write(number, text, secret=False):
        """Types [text] into the field with this number or id, and again if a slow emulator dropped characters."""
        find = fields
        if isinstance(number, str):
            wanted, number = number, 0

            def find():
                return [n for n in nodes() if n.get("resource-id", "").split("/")[-1] == wanted]

        for _ in range(3):
            boxes = find()
            if len(boxes) <= number:
                time.sleep(3)
                continue
            press(boxes[number])
            time.sleep(3)
            if boxes[number].get("text"):
                t.sh("input keyevent 123; input keyevent " + " ".join(["67"] * 45))  # end of the text, then delete it
                time.sleep(1)
            # The autofill popup opens and closes on the first characters, and keys pressed meanwhile are lost.
            parts = [text[0], text[1]] + [text[i:i + 3] for i in range(2, len(text), 3)]
            t.sh(f"input text {parts[0]}; sleep 2; input text {parts[1]}; sleep 2; "
                 + "; ".join(f"input text {x}" for x in parts[2:]))
            time.sleep(2)
            boxes = find()
            got = boxes[number].get("text", "") if len(boxes) > number else ""
            if (len(got) == len(text)) if secret else (got == text):
                return True
            print(f"field {number}: wrote {len(text)} characters, it shows", len(got) if secret else repr(got), flush=True)
        t.shot(f"typing-field-{number}")
        return False

    def fill(user, password):
        return write(0, user) and write(1, password, secret=True)

    server = TestServer()
    server.start()
    t.start_proxy()
    t.install_first("apk/old.apk")
    print("version:", t.sh(f"dumpsys package {t.APP} | grep versionCode").strip())
    # The stylus tip of newer versions covers the first field that gets the focus.
    t.sh("settings put secure stylus_handwriting_enabled 0; settings put secure show_ime_with_hard_keyboard 0")
    # Without an on-screen keyboard, typed characters go straight to the field. With one, some were lost.
    keyboards = t.no_keyboards()

    # 1. Sign in.
    t.launch()
    tap("Log in", wait=60)
    time.sleep(4)
    print("email typed:", write(0, server.email))
    tap("MasterPasswordLoginButton", "Log in with master password")
    time.sleep(5)
    say("master password")
    t.shot("master-password")
    print("password typed:", write(0, server.password, secret=True))
    tap("LogInWithMasterPasswordButton", "Log in with master password")
    for _ in range(8):
        time.sleep(4)
        say("after sign-in")
        if not tap("Turn on later", "Set up later", "Not now", "Skip", "Later", "Confirm", "Continue", wait=2):
            break
    labels = [x for n in nodes() for x in (n.get("text"), n.get("content-desc")) if x]
    seen = " ".join(labels)
    signed_in = "Master password" not in seen and any(x in labels for x in ("My vault", "Vault", "Search vault"))
    t.result("signs in with email and master password", signed_in, seen[:200])
    t.shot("signed-in")
    if not signed_in:
        print("crashes:", t.sh("logcat -d -b crash | tail -40"))
        print("screen on:", t.sh("dumpsys window | grep -E 'mCurrentFocus|mAwake|isKeyguardShowing' | head -5"))
        return
    # Older Chrome versions are only filled when Android allows them by name. Without the first line, Android can put
    # its own list back later in the test.
    t.sh("device_config set_sync_disabled_for_tests persistent")

    def allow_old_chrome():
        t.sh("settings put global autofill_compat_mode_allowed_packages 'com.android.chrome[url_bar]'")
        t.sh("device_config put autofill compat_mode_allowed_packages 'com.android.chrome[url_bar]'")

    allow_old_chrome()
    t.sh(f"settings put secure autofill_service {AUTOFILL}")
    t.sh("cmd autofill set log_level debug")
    print("autofill service:", t.sh("settings get secure autofill_service").strip())

    def saved_as(name, user, expected, detail):
        """Presses Save in the vault, then reads the new login back from the server."""
        say(f"{name}, vault")
        t.shot(f"{name}-vault")
        tap("Okay", "OK", "Ok", wait=2)  # a one-time tip about autofill, shown over the new login
        tap("SaveButton", "Save", wait=10)
        time.sleep(6)
        saved = [x for x in server.logins() if x["username"] == user]
        names = [x["name"] for x in saved]
        if expected is None:
            print(f"{name}: {detail} saved={saved}")
        else:
            t.result(f"{name}: login saved as \"{expected}\"", names == [expected], f"{detail} saved={saved}")
        return names

    def saves(name, open_form, submit, user, expected):
        """Fills a new login into a form, takes the save prompt, and checks the name the vault gave it."""
        open_form()
        filled = fill(user, "Pass" + user)
        t.shot(f"{name}-form")
        tap(submit)
        time.sleep(3)
        say(f"{name}, after submit")
        t.shot(f"{name}-prompt")
        asked = tap("autofill_save_yes", wait=12)
        if not asked:
            # Why Android showed no save prompt. The only account and logins here are made up by this test.
            log = t.sh("logcat -d -t 3000 | grep -iE 'autofill|SaveUi' | tail -60")
            print("\n".join("autofill log: " + x[:260] for x in log.splitlines()), flush=True)
        time.sleep(5)
        saved_as(name, user, expected, f"filled={filled} prompt={asked}")

    def adds(name, open_form, user, expected):
        """Goes from the autofill suggestion on an empty form to the vault, and adds a login there."""
        # A slow emulator can miss the first tap on a page that just opened. The result says how many tries it took.
        for attempt in (1, 2, 3):
            open_form()
            boxes = fields()
            if boxes:
                press(boxes[0])
            time.sleep(4)
            went = tap("Go to my vault")
            if went:
                break
            print(f"{name}, try {attempt}: no suggestion, {len(boxes)} fields", flush=True)
        time.sleep(5)
        say(f"{name}, from the suggestion")
        t.shot(f"{name}-list")
        added = tap("AddItemButton", "Add login", "Add an item", "Save login")
        time.sleep(4)
        typed = write("LoginUsernameEntry", user)
        return saved_as(name, user, expected, f"suggestion={went} on try {attempt} add={added} typed={typed}")

    def offered_by_log():
        """Newer web pages close the suggestions as soon as the screen is read, so also look at what Android showed:
        "onShown(): 1, 2" is a list with two entries, a login and the vault's own "Go to my vault"."""
        shown = re.findall(r"AutofillSession: onShown\(\): \d+, (\d+)", t.sh("logcat -d -s AutofillSession"))
        return any(int(count) >= 2 for count in shown)

    def offers(name, open_form, user):
        for attempt in (1, 2):
            if attempt == 2:
                # With a keyboard, as on a phone. Newer versions can then show the suggestions on it.
                t.keyboards_on(keyboards)
                t.sh(f"settings put secure show_ime_with_hard_keyboard 1; ime set {keyboards[0]}" if keyboards else "true")
                t.sh("cmd autofill set log_level verbose")
            open_form()
            # A web page's fields can take a while to be listed after the page itself.
            for _ in range(10):
                boxes = fields()
                if boxes:
                    break
                time.sleep(3)
            t.run("adb", "logcat", "-c")
            if boxes:
                press(boxes[0])
            time.sleep(6)
            t.shot(f"{name}-offer")
            on_screen = nodes()
            say(f"{name}, offer, try {attempt}")
            # A slow emulator can miss the tap and then show no suggestions at all, so that gets a second try.
            if any(n.get("package") == t.APP for n in on_screen):
                break
            print(f"{name}, windows:", sorted({n.get("package") for n in on_screen}),
                  [n.get("text") or n.get("content-desc") for n in on_screen if n.get("package") not in ("com.android.systemui", SHOP)][:20])
            print(f"{name}, no suggestions: {len(boxes)} fields, in use:",
                  [n.get("bounds") for n in on_screen if n.get("focused") == "true"], flush=True)
            log = t.sh("logcat -d -t 2000 | grep -iE 'autofill' | tail -70")
            print("\n".join("autofill log: " + x[:260] for x in log.splitlines()), flush=True)
            if offered_by_log():
                break
            # Leaving the field and coming back asks for suggestions again, as a person would.
            if len(boxes) > 1:
                press(boxes[1])
                time.sleep(3)
                press(boxes[0])
                time.sleep(4)
                t.shot(f"{name}-offer-second-tap")
                on_screen = nodes()
                say(f"{name}, offer, try {attempt}, second tap")
                if any(n.get("package") == t.APP for n in on_screen) or offered_by_log():
                    break
        for keyboard in keyboards:
            t.sh(f"ime disable {keyboard}")
        t.sh("settings put secure show_ime_with_hard_keyboard 0; cmd autofill set log_level debug")
        # The suggestion must be the vault's: browsers remember what was typed before as well.
        seen = [(n["text"], n.get("package")) for n in on_screen if user in n.get("text", "")]
        by_log = not seen and offered_by_log()
        t.result(f"{name}: the saved login is offered again", any(p == t.APP for _, p in seen) or by_log,
                 f"try {attempt}: {seen}" + (" (from Android's log; see the screenshot)" if by_log else ""))

    # 2. A website in Chrome.
    t.sh("echo 'chrome --disable-fre --no-default-browser-check --no-first-run' > /data/local/tmp/chrome-command-line")
    t.sh("am set-debug-app --persistent com.android.chrome")
    chrome_version = int((re.findall(r"versionName=(\d+)", t.sh("dumpsys package com.android.chrome")) or [0])[0])
    print("Chrome:", chrome_version)
    t.sh("pm grant com.android.chrome android.permission.POST_NOTIFICATIONS")
    # Chrome's own "Save password?" would cover the vault's prompt, so turn it off as a person would in its settings.
    t.sh(f"am start -W -a android.intent.action.VIEW -d https://{SITE}/ -p com.android.chrome")
    time.sleep(15)
    tap("No thanks", wait=3)
    t.sh("am force-stop com.android.chrome")
    prefs = "/data/data/com.android.chrome/app_chrome/Default/Preferences"
    try:
        settings = json.loads(t.sh(f"cat {prefs}"))
        settings.update(credentials_enable_service=False, credentials_enable_autosignin=False)
        # Chrome 135 and newer: "Autofill using another service", in Chrome's settings.
        settings.setdefault("autofill", {})["using_virtual_view_structure"] = True
        with open("chrome-preferences.json", "w") as f:
            json.dump(settings, f)
        t.run("adb", "push", "chrome-preferences.json", "/data/local/tmp/prefs.json", check=True)
        t.sh(f"cat /data/local/tmp/prefs.json > {prefs}")
    except ValueError:
        print("Chrome's settings could not be read; its own password prompt stays on")

    def chrome():
        print("allowed browsers before:", t.sh("device_config get autofill compat_mode_allowed_packages").strip()[:200])
        allow_old_chrome()
        t.sh("am force-stop com.android.chrome")
        t.sh(f"am start -W -a android.intent.action.VIEW -d https://{SITE}/login -p com.android.chrome")
        time.sleep(12)
        tap("No thanks", wait=1)
        say("Chrome")

    # The older version saves a login, then the new one is installed over it, still signed in.
    before = adds("before-update", chrome, "olduser", None)
    t.run("adb", "install", "-r", "apk/new.apk", check=True)
    print("version:", t.sh(f"dumpsys package {t.APP} | grep versionCode").strip())
    t.launch()
    time.sleep(12)
    say("after the update")
    if fields():
        # Android can open the suggestions by itself, and a tap can close them again, so look before and after it.
        suggestions = ("Vault is locked", "Go to my vault")
        own = [n["text"] for n in nodes() if n.get("text") in suggestions]
        press(fields()[0])
        time.sleep(4)
        own += [n["text"] for n in nodes() if n.get("text") in suggestions]
        t.shot("own-field")
        t.result("the vault offers no suggestions on its own unlock screen", not own, own)
        write(0, server.password, secret=True)
        tap("UnlockVaultButton", "Unlock")
        time.sleep(10)
    say("after unlocking")
    t.result("the vault doesn't offer to save its own master password", not tap("autofill_save_no", wait=1))
    t.shot("after-update")
    t.result("still signed in after the update", any(n.get("text") in ("My vault", "Vault") for n in nodes()))
    after = [x["name"] for x in server.logins() if x["username"] == "olduser"]
    t.result("a login saved before the update keeps its name", len(before) == 1 and after == before, f"{before} -> {after}")

    # The shortcuts shown by pressing and holding the app icon, started the way the home screen does.
    listed = t.sh(f"dumpsys shortcut {t.APP}")
    for shortcut, target, expected in (
        ("bitwarden_password_generator", "bitwarden://password_generator", "Generator"),
        ("bitwarden_my_vault", "bitwarden://my_vault", "My vault"),
    ):
        part = listed.split(f"id={shortcut}", 1)[-1][:1500] if shortcut in listed else ""
        t.result(f"the shortcut {shortcut} points at this app", f"cmp={t.APP}/" in part and target in part,
                 re.findall(r"cmp=\S+", part)[:1])
        t.sh("input keyevent 3")
        out = t.sh(f"am start -W -a android.intent.action.VIEW -d {target} -n {t.APP}/com.x8bit.bitwarden.MainActivity")
        time.sleep(6)
        shown = [n for n in nodes() if n.get("package") == t.APP]
        on = [n.get("text") or n.get("content-desc") for n in shown if n.get("text") or n.get("content-desc")]
        t.shot(f"shortcut-{expected.replace(' ', '-')}")
        # The generator screen has a length setting; the vault's own list shows its item types.
        proof = "Length" if expected == "Generator" else "TYPES"
        t.result(f"the shortcut {shortcut} opens its screen", any(proof in x for x in on), f"{on[:12]} {out[-80:]!r}")

    # Before Chrome 135 the vault can't see the website, and never offers to save: Android masks the password.
    # So there the best name is the browser's own.
    if chrome_version < 135:
        print("NOT TESTED | the save prompt in Chrome, which needs Chrome 135 or newer")
        adds("chrome", chrome, "chromeuser", "Chrome")
    else:
        saves("chrome", chrome, "Sign in now", "chromeuser", "example.com")
    offers("chrome", chrome, "chromeuser")

    # 3. An ordinary app.
    print(t.run("adb", "install", "apk/shop.apk", check=True))

    def shop():
        t.sh(f"am force-stop {SHOP}")
        t.sh(f"am start -W -n {SHOP}/.MainActivity")
        time.sleep(4)

    saves("app", shop, "Sign in now", "shopuser", "Edge Test Shop")
    offers("app", shop, "shopuser")

    # The same website form in a web page inside an app. The vault gets the address as it does from newer browsers.
    def web():
        t.sh(f"am force-stop {SHOP}")
        t.sh(f"am start -W -n {SHOP}/.MainActivity --es page https://{SITE}/login")
        time.sleep(8)

    saves("web-page", web, "Sign in now", "webuser", "example.com")
    offers("web-page", web, "webuser")

    # 4. Android's own password prompt, from Android 14.
    if int(t.sh("getprop ro.build.version.sdk")) >= 34:
        provider = f"{t.APP}/com.x8bit.bitwarden.Autofill.CredentialProviderService"
        t.sh(f"settings put secure credential_service {provider}; settings put secure credential_service_primary {provider}")
        time.sleep(3)
        shop()
        typed = fill("systemuser", "Passsystemuser")
        tap("Save with Android")
        time.sleep(6)
        say("Android's prompt")
        t.shot("android-prompt")
        asked = tap("Continue", "Create", "Save password", "Save", "Edge IT Vault")
        time.sleep(6)
        saved_as("android-prompt", "systemuser", "Edge Test Shop", f"typed={typed} prompt={asked}")
    else:
        print("NOT TESTED | Android's own password prompt, which needs Android 14 or newer")

    # Firefox asks for its terms of use to be accepted first, and this test accepts nothing for anyone.
    print("NOT TESTED | Firefox")
    print("saved in the test vault:", server.logins())
