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
        """Types [text] into the field with this number, and again if a slow emulator dropped characters."""
        for _ in range(3):
            boxes = fields()
            if len(boxes) <= number:
                time.sleep(3)
                continue
            press(boxes[number])
            time.sleep(2)
            if boxes[number].get("text"):
                t.sh("input keyevent 123; input keyevent " + " ".join(["67"] * 45))  # end of the text, then delete it
                time.sleep(1)
            t.sh("; ".join(f"input text {text[i:i + 3]}" for i in range(0, len(text), 3)))
            time.sleep(2)
            boxes = fields()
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
    print(t.run("adb", "install", "apk/new.apk", check=True))
    print("version:", t.sh(f"dumpsys package {t.APP} | grep versionCode").strip())
    # The stylus tip of newer versions covers the first field that gets the focus.
    t.sh("settings put secure stylus_handwriting_enabled 0; settings put secure show_ime_with_hard_keyboard 0")
    # Without an on-screen keyboard, typed characters go straight to the field. With one, some were lost.
    for keyboard in t.sh("ime list -s").split():
        t.sh(f"ime disable {keyboard}")

    # 1. Sign in.
    t.launch()
    tap("Log in", wait=60)
    time.sleep(4)
    print("email typed:", write(0, server.email))
    tap("MasterPasswordLoginButton", "Log in with master password")
    time.sleep(5)
    say("master password")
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
        return
    # Older Chrome versions are only filled when Android allows them by name.
    t.sh("settings put global autofill_compat_mode_allowed_packages 'com.android.chrome[url_bar]'")
    t.sh("device_config put autofill compat_mode_allowed_packages 'com.android.chrome[url_bar]'")
    t.sh(f"settings put secure autofill_service {AUTOFILL}")
    print("autofill service:", t.sh("settings get secure autofill_service").strip())

    def saves(name, open_form, submit, user, expected):
        """Fills a new login into a form, takes the save prompt, and checks the name the vault gave it."""
        before = len(server.logins())
        open_form()
        filled = fill(user, "Pass" + user)
        t.shot(f"{name}-form")
        tap(submit)
        time.sleep(3)
        say(f"{name}, after submit")
        t.shot(f"{name}-prompt")
        asked = tap("autofill_save_yes", wait=12)
        time.sleep(5)
        say(f"{name}, vault")
        t.shot(f"{name}-vault")
        tap("SaveButton", "Save", wait=10)
        time.sleep(6)
        logins = server.logins()
        saved = [x for x in logins if x["username"] == user]
        t.result(f"{name}: login saved as \"{expected}\"", len(logins) > before and [x["name"] for x in saved] == [expected],
                 f"filled={filled} prompt={asked} saved={saved}")

    def offers(name, open_form, user):
        open_form()
        boxes = fields()
        if boxes:
            press(boxes[0])
        time.sleep(5)
        t.shot(f"{name}-offer")
        on_screen = [n["text"] for n in nodes() if n.get("text")]
        t.result(f"{name}: the saved login is offered again", any(user in x for x in on_screen), str(on_screen))

    # 2. A website in Chrome.
    t.sh("echo 'chrome --disable-fre --no-default-browser-check --no-first-run' > /data/local/tmp/chrome-command-line")
    t.sh("am set-debug-app --persistent com.android.chrome")
    print("Chrome:", re.findall(r"versionName=\S+", t.sh("dumpsys package com.android.chrome"))[:1])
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
        with open("chrome-preferences.json", "w") as f:
            json.dump(settings, f)
        t.run("adb", "push", "chrome-preferences.json", "/data/local/tmp/prefs.json", check=True)
        t.sh(f"cat /data/local/tmp/prefs.json > {prefs}")
    except ValueError:
        print("Chrome's settings could not be read; its own password prompt stays on")

    def chrome():
        t.sh("am force-stop com.android.chrome")
        t.sh(f"am start -W -a android.intent.action.VIEW -d https://{SITE}/login -p com.android.chrome")
        time.sleep(12)
        tap("No thanks", wait=1)
        say("Chrome")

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
    print("saved in the test vault:", server.logins())
