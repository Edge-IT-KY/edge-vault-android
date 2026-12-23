"""Passkeys: saved with the old build, updated, saved with the new build, and both used to sign in.

The answers are checked with the "webauthn" package, as a website would.
"""
import base64
import json
import os
import re
import time

import webauthn

from test_server import TestServer

RP = "example.com"
CHALLENGE = "dGVzdC1jaGFsbGVuZ2UtdGVzdC1jaGFsbGVuZ2U"
OLD_ID = "d548826e-79b4-db40-a3d8-11116f7e8349"
NEW_ID = "07ede726-39a8-4708-8f6a-35631c3c697d"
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
    t.no_keyboards()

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
        print("crashes:", t.sh("logcat -d -b crash | tail -40"))
        print("screen on:", t.sh("dumpsys window | grep -E 'mCurrentFocus|mAwake|isKeyguardShowing' | head -5"))
        return
    provider = f"{t.APP}/com.x8bit.bitwarden.Autofill.CredentialProviderService"

    def provide():
        t.sh(f"settings put secure credential_service {provider}; settings put secure credential_service_primary {provider}")
        time.sleep(3)

    def answer(kind, wait=25):
        """The JSON the app handed to the shop, from the shop's log."""
        end = time.time() + wait
        while time.time() < end:
            log = t.run("adb", "logcat", "-d", "-v", "raw", "-s", "PASSKEY")
            parts = dict((int(n), text) for n, text in re.findall(rf"^{kind} (\d+) (.*)$", log, re.M))
            if f"{kind} END" in log:
                return json.loads("".join(parts[i] for i in sorted(parts)))
            if f"{kind} ERROR" in log:
                print(log[-1500:])
                return None
            time.sleep(1)
        print("no answer:", t.run("adb", "logcat", "-d", "-v", "raw", "-s", "PASSKEY")[-800:])
        t.system_crashes()
        return None

    def shop(user):
        t.run("adb", "logcat", "-c")
        t.sh(f"am force-stop {SHOP}; am start -W -n {SHOP}/.MainActivity --es user {user}")
        time.sleep(4)

    def unlock():
        """The vault locks when its process ends."""
        if any("UnlockVaultButton" in n.get("resource-id", "") for n in nodes()):
            write(0, server.password, secret=True)
            tap("UnlockVaultButton")
            time.sleep(6)

    def website(user, allow=""):
        for kind in ("MAKE", "USE"):
            if os.path.exists(f"{t.WORK}/web-{kind}.json"):
                os.remove(f"{t.WORK}/web-{kind}.json")
        t.sh("am force-stop com.android.chrome")
        t.sh(f"am start -W -a android.intent.action.VIEW -d 'https://www.example.com/passkey?user={user}&allow={allow}' "
             "-p com.android.chrome")
        time.sleep(12)
        tap("No thanks", wait=1)

    def finished(kind, web):
        if web:
            return os.path.exists(f"{t.WORK}/web-{kind}.json")
        return f"{kind} END" in t.run("adb", "logcat", "-d", "-v", "raw", "-s", "PASSKEY")

    def web_answer(kind):
        if not finished(kind, True):
            return None
        with open(f"{t.WORK}/web-{kind}.json") as f:
            got = json.load(f)
        if "error" in got:
            print("the website got:", got["error"])
            return None
        return got

    def registers(name, user, aaguid, web=False):
        (website if web else shop)(user)
        tap("Make passkey")
        got = None
        for step in range(8):
            time.sleep(4)
            say(f"{name}, make passkey, step {step}")
            t.shot(f"{name}-make-{step}")
            unlock()
            if finished("MAKE", web):
                break
            tap("Save passkey as new login", "SaveButton", "Save", "AddItemButton", "Add item", "Continue", "Create", "Okay", "Yes", wait=3)
        got = web_answer("MAKE") if web else answer("MAKE", 5)
        if not got:
            t.result(f"{name}: a new passkey is saved", False)
            return None
        body = got["response"]
        try:
            client = json.loads(webauthn.base64url_to_bytes(body["clientDataJSON"]))
            checked = webauthn.verify_registration_response(
                credential=got, expected_challenge=webauthn.base64url_to_bytes(CHALLENGE), expected_rp_id=RP,
                expected_origin=client["origin"])
        except Exception as e:
            t.result(f"{name}: a website accepts the new passkey", False, repr(e))
            return None
        t.result(f"{name}: a website accepts the new passkey", True, f"origin {client['origin'][:24]}... fmt {checked.fmt}")
        t.result(f"{name}: provider ID is {aaguid}", checked.aaguid == aaguid, checked.aaguid)
        if web:
            t.result(f"{name}: made for the website", client["origin"] == "https://www.example.com", client["origin"])
        else:
            loose = webauthn.base64url_to_bytes(body["authenticatorData"])[37:53].hex()
            t.result(f"{name}: same ID in the separate authenticator data", loose == aaguid.replace("-", ""), loose)
        return {"id": got["id"], "key": checked.credential_public_key, "user": user, "origin": client["origin"]}

    def signs_in(name, made, web=False):
        """Asks for exactly this passkey, and checks the signature with the key from its registration."""
        if not made:
            t.result(f"{name}: signs in", False, "there is no passkey")
            return
        t.run("adb", "logcat", "-c")
        if web:
            website(made["user"], made["id"])
        else:
            t.sh(f"am force-stop {SHOP}; am start -W -n {SHOP}/.MainActivity --es user {made['user']} --es allow {made['id']}")
            time.sleep(4)
        tap("Use passkey")
        for step in range(6):
            time.sleep(4)
            say(f"{name}, step {step}")
            t.shot(f"{name.replace(' ', '-')}-{step}")
            unlock()
            if finished("USE", web):
                break
            tap("Continue", "Sign in", "Unlock", made["user"], wait=3)
        got = web_answer("USE") if web else answer("USE", 5)
        try:
            client = json.loads(webauthn.base64url_to_bytes(got["response"]["clientDataJSON"]))
            webauthn.verify_authentication_response(
                credential=got, expected_challenge=webauthn.base64url_to_bytes(CHALLENGE), expected_rp_id=RP,
                expected_origin=client["origin"], credential_public_key=made["key"], credential_current_sign_count=0)
            t.result(f"{name}: signs in", got["id"] == made["id"], "signature is valid")
        except Exception as e:
            t.result(f"{name}: signs in", False, repr(e))

    print(t.run("adb", "install", "apk/shop.apk", check=True))
    provide()
    old = registers("old build", "olduser", OLD_ID)
    signs_in("old build, own passkey", old)
    before = t.sh(f"dumpsys package {t.APP} | grep versionCode").strip()
    out = t.run("adb", "install", "-r", "apk/new.apk")
    after = t.sh(f"dumpsys package {t.APP} | grep versionCode").strip()
    t.result("updates over the old version", "Success" in out, f"{before} -> {after}")
    provide()
    t.launch()
    time.sleep(8)
    unlock()
    new = registers("new build", "newuser", os.environ.get("EXPECT_ID") or NEW_ID)
    signs_in("new build, new passkey", new)
    signs_in("new build, passkey from the old build", old)
    with open(f"{t.WORK}/requests.log") as f:
        print("asset link checks:", sum(" LINKS " in line for line in f))

    # The same on a website in Chrome. The passkeys belong to example.com, so each side can also use the other's.
    t.sh("echo 'chrome --disable-fre --no-default-browser-check --no-first-run "
         "--enable-features=WebAuthenticationAndroidCredentialManagement' > /data/local/tmp/chrome-command-line")
    t.sh("am set-debug-app --persistent com.android.chrome")
    t.sh("pm grant com.android.chrome android.permission.POST_NOTIFICATIONS")
    chrome = (re.findall(r"versionName=(\S+)", t.sh("dumpsys package com.android.chrome")) or ["0"])[0]
    print("Chrome:", chrome)
    if int(chrome.split(".")[0]) < 130:
        # Older Chrome versions only use Google's own passkeys here, and never ask Android for another app.
        print("NOT TESTED | passkeys on a website, which need a newer Chrome")
        return
    site = registers("website in Chrome", "webuser", os.environ.get("EXPECT_ID") or NEW_ID, web=True)
    signs_in("website in Chrome, new passkey", site, web=True)
    signs_in("website in Chrome, passkey from the old build", old, web=True)
