"""Signed-in checks for fingerprint unlock: is "Unlock with Biometrics" in Account security, and does it work?

Runs against test_server.py with a made-up account, on an emulator with a made-up PIN and fingerprint.
"""
import re
import time

from test_server import TestServer

SWITCH = "Unlock with Biometrics"
PIN = "1234"


def main(t):
    """[t] is the emulator_test module: adb helpers, results and screenshots."""

    def nodes():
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

    def labels():
        return [x for n in nodes() for x in (n.get("text"), n.get("content-desc")) if x]

    def tap(*wanted, wait=15):
        end = time.time() + wait
        while True:
            on_screen = nodes()
            for label in wanted:
                for n in on_screen:
                    seen = (n.get("text"), n.get("content-desc"), n.get("resource-id", "").split("/")[-1])
                    if label.lower() in [(x or "").lower() for x in seen]:
                        t.sh(f"input tap {n['at'][0]} {n['at'][1]}")
                        time.sleep(2)
                        return label
            if time.time() > end:
                return None
            time.sleep(1)

    def say(where):
        print(f"screen, {where}:", labels()[:30], flush=True)

    def write(number, text, secret=False):
        """Types [text], and again if a slow emulator dropped characters (as vault_checks does)."""

        def boxes():
            return [n for n in nodes() if n.get("class") == "android.widget.EditText"]

        for _ in range(4):
            found = boxes()
            if len(found) <= number:
                time.sleep(3)
                continue
            t.sh(f"input tap {found[number]['at'][0]} {found[number]['at'][1]}")
            time.sleep(3)
            if found[number].get("text"):
                t.sh("input keyevent 123; input keyevent " + " ".join(["67"] * 45))
                time.sleep(1)
            parts = [text[0], text[1]] + [text[i:i + 3] for i in range(2, len(text), 3)]
            t.sh(f"input text {parts[0]}; sleep 2; input text {parts[1]}; sleep 2; "
                 + "; ".join(f"input text {x}" for x in parts[2:]))
            time.sleep(2)
            found = boxes()
            got = found[number].get("text", "") if len(found) > number else ""
            if (len(got) == len(text)) if secret else (got == text):
                return True
            print(f"field {number}: wrote {len(text)} characters, it shows", len(got), flush=True)
        t.shot(f"typing-field-{number}")
        return False

    def finger():
        t.run("adb", "emu", "finger", "touch", "1")
        time.sleep(2)

    def enrolled():
        out = t.sh("dumpsys fingerprint")
        return bool(re.search(r'"count":\s*[1-9]', out))

    def account_security(name):
        """Opens Settings > Account security and returns everything on it, scrolled to the end."""
        t.launch()
        time.sleep(6)
        unlock_with_password()
        tap("Settings")
        tap("Account security")
        time.sleep(3)
        seen = labels()
        t.shot(f"{name}-top")
        for _ in range(3):
            t.sh("input swipe 500 1700 500 700 600")
            time.sleep(2)
            seen += [x for x in labels() if x not in seen]
        print(f"Account security, {name}:", seen, flush=True)
        for _ in range(3):
            t.sh("input swipe 500 700 500 1700 200")
        time.sleep(2)
        return seen

    def unlock_with_password():
        if "UnlockVaultButton" in str([n.get("resource-id") for n in nodes()]) or "Unlock" in labels():
            if not any(n.get("class") == "android.widget.EditText" for n in nodes()):
                t.sh("input keyevent 4")  # a fingerprint prompt covers the field
                time.sleep(2)
            write(0, server.password, secret=True)
            tap("UnlockVaultButton", "Unlock")
            time.sleep(8)

    server = TestServer()
    server.start()
    t.start_proxy()
    t.install_first("apk/new.apk")
    print("version:", t.sh(f"dumpsys package {t.APP} | grep versionCode").strip())
    t.sh("settings put secure stylus_handwriting_enabled 0; settings put secure show_ime_with_hard_keyboard 0")
    t.no_keyboards()

    t.launch()
    tap("Log in", wait=60)
    time.sleep(4)
    write(0, server.email)
    tap("MasterPasswordLoginButton", "Log in with master password")
    time.sleep(5)
    write(0, server.password, secret=True)
    tap("LogInWithMasterPasswordButton", "Log in with master password")
    for _ in range(8):
        time.sleep(4)
        say("after sign-in")
        if not tap("Turn on later", "Set up later", "Not now", "Skip", "Later", "Confirm", "Continue", wait=2):
            break
    result = t.result
    signed_in = any(x in labels() for x in ("My vault", "Vault", "Search vault"))
    result("signs in", signed_in, str(labels()[:15]))
    if not signed_in:
        return

    seen = account_security("no-fingerprint")
    result("without a fingerprint on the phone the switch is hidden",
           "Unlock with PIN code" in seen and SWITCH not in seen)

    # Add a screen lock and a fingerprint, the way the phone's own settings do.
    print(t.sh(f"locksettings set-pin {PIN}").strip())
    t.sh("am start -a android.settings.FINGERPRINT_ENROLL")
    time.sleep(5)
    for step in range(30):
        if enrolled():
            break
        say(f"enrolling {step}")
        if any(n.get("class") == "android.widget.EditText" for n in nodes()):
            t.sh(f"input text {PIN}; input keyevent 66")
            time.sleep(3)
            continue
        if not tap("I agree", "Agree", "Next", "Start", "More", "Continue", "Got it", wait=1):
            finger()
    result("test fingerprint added", enrolled())
    tap("Done", wait=3)
    t.sh("input keyevent 3")
    if not enrolled():
        t.shot("enroll-failed")
        return

    seen = account_security("with-fingerprint")
    result(f'"{SWITCH}" is in Account security', SWITCH in seen)
    if SWITCH not in seen:
        return
    for _ in range(4):
        if tap(SWITCH, wait=2):
            break
        t.sh("input swipe 500 1500 500 900 600")
    time.sleep(3)
    say("fingerprint prompt")
    finger()
    time.sleep(3)
    checked = [n for n in nodes() if n.get("checkable") == "true" and n.get("checked") == "true"]
    t.shot("switched-on")
    result("the switch turns on with the fingerprint", bool(checked), str(labels()[:20]))

    # Lock by closing the app, then unlock with the fingerprint.
    t.launch()
    time.sleep(8)
    say("after closing the app")
    t.shot("locked")
    for _ in range(3):
        finger()
    time.sleep(6)
    say("after the fingerprint")
    t.shot("after-fingerprint")
    result("the fingerprint unlocks the vault", any(x in labels() for x in ("My vault", "Vault", "Account security")),
           str(labels()[:15]))
