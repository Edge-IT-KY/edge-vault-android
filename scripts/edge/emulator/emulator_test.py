"""Installs the release APKs on an emulator and checks opening, offline use and the force-update screen.

Needs adb, emulator and mitmdump on PATH, an AVD called "test", and apk/old.apk + apk/new.apk.
Prints one PASS/FAIL line per check and small base64 screenshots; exits 1 when a check fails.
"""
import base64
import glob
import io
import json
import os
import re
import subprocess
import sys
import tempfile
import time

from PIL import Image

APP = "com.edgeitky.vault"
STORE_URL = f"https://play.google.com/store/apps/details?id={APP}"
WORK = tempfile.mkdtemp()
results = []
pictures = {}


def run(*cmd, check=False, timeout=120):
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    if check and p.returncode:
        raise RuntimeError(f"{cmd}: {p.stdout} {p.stderr}")
    return p.stdout + p.stderr


def sh(cmd, **kw):
    return run("adb", "shell", cmd, **kw)


def system_crashes():
    """What crashed since the log was last cleared. A crash of Android's own screen drawing ends every open app."""
    log = sh("logcat -d -b crash | grep -E 'FATAL|Fatal signal|Process: |Abort message|Exception' | tail -12").strip()
    print("crashes:", log or "none", flush=True)


def result(name, ok, detail=""):
    results.append((name, ok))
    print(f"{'PASS' if ok else 'FAIL'} | {name} | {detail}", flush=True)


def boot():
    # The Play Store image only trusts the adb key that exists when the emulator starts.
    key = os.path.expanduser("~/.android/adbkey")
    if not os.path.exists(key):
        run("adb", "keygen", key, check=True)
    run("adb", "start-server", check=True)
    emulator = subprocess.Popen(
        ["emulator", "-avd", "test", "-no-window", "-no-audio", "-no-boot-anim", "-no-snapshot",
         "-gpu", "swiftshader_indirect", "-memory", os.environ.get("EMULATOR_MB", "3072")],
        stdout=open(f"{WORK}/emulator.log", "w"), stderr=subprocess.STDOUT,
    )
    for _ in range(180):
        if emulator.poll() is not None:
            break
        if "1" == sh("getprop sys.boot_completed").strip():
            break
        time.sleep(2)
    if sh("getprop sys.boot_completed").strip() != "1":
        with open(f"{WORK}/emulator.log") as f:
            print(f.read()[-6000:])
        raise RuntimeError(f"emulator did not boot (exit code {emulator.poll()})")
    if os.environ.get("NAV_BUTTONS"):
        # On newer images the emulator's software graphics crash when Android samples the screen's colors under the
        # gesture bar, and all of Android restarts with it. The three buttons don't sample.
        for _ in range(20):
            if "threebutton" in sh("cmd overlay list | grep '\\[x\\].*navbar'"):
                break
            sh("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton")
            time.sleep(6)
        # The same crash comes when Android saves a picture of an app that leaves the front. A link that leads nowhere
        # in place of the folder makes it skip that.
        run("adb", "root")
        run("adb", "wait-for-device")
        time.sleep(3)
        folder = "/data/system_ce/0/snapshots"
        print("app pictures off:", sh(f"rm -rf {folder}; ln -s /data/no-such-folder/x {folder}; ls -ld {folder}").strip(), flush=True)
        run("adb", "unroot")
        run("adb", "wait-for-device")
        time.sleep(3)
        print("navigation:", sh("cmd overlay list | grep navbar").split(), flush=True)
        time.sleep(30)
    time.sleep(10)
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        sh(f"settings put global {s} 0")
    sh("input keyevent 82")


def install_first(apk):
    """Installs an app right after the start. Android 17 restarts its system once, shortly after that."""
    for _ in range(12):
        out = run("adb", "install", "-r", apk)
        if "Success" in out:
            return
        print("not installed yet:", out.strip()[:160], flush=True)
        time.sleep(15)
    raise RuntimeError(f"{apk} could not be installed")


def no_keyboards():
    """Turns off the on-screen keyboards and returns their names. On newer versions one can come back after a while."""
    found = []
    for _ in range(4):
        on = [x for x in sh("ime list -s").split() if "/" in x]
        found += [x for x in on if x not in found]
        for keyboard in on:
            sh(f"ime disable {keyboard}")
        time.sleep(5)
    if os.environ.get("NAV_BUTTONS"):
        # Here Gboard still opens its clipboard page over the buttons after "ime disable", so switch the whole app off.
        for package in {x.split("/")[0] for x in found if "inputmethod" in x.split("/")[0]}:
            print(sh(f"pm disable-user --user 0 {package}").strip(), flush=True)
    print("keyboards turned off:", found, "still on:", sh("ime list -s").split(), flush=True)
    return found


def keyboards_on(names):
    for name in names:
        sh(f"pm enable {name.split('/')[0]}; ime enable {name}")


def texts():
    for _ in range(4):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        xml = sh("cat /sdcard/ui.xml")
        found = [t for t in re.findall(r' text="([^"]+)"', xml)]
        # A slow emulator can show this for its own home screen, on top of the app. Never dismiss it for our app.
        hung = [t for t in found if t.endswith("responding") and "Edge IT Vault" not in t]
        wait = re.search(r'text="Wait".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if hung and wait:
            print("dismissed:", hung[0], flush=True)
            x1, y1, x2, y2 = map(int, wait.groups())
            sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
            time.sleep(3)
            continue
        if found:
            return found, xml
        time.sleep(1)
    return [], ""


def readable(label, name, xml, dark):
    """Records whether title and message stand out in picture [name], on a page that is really dark or light."""
    im = pictures.get(name)
    ok, seen = im is not None, []
    for start in ("Update needed", "This version of"):
        node = re.search(rf'text="{start}[^"]*".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if not node or im is None:
            ok = False
            seen.append(f"{start}: not found")
            continue
        crop = im.convert("L").crop(tuple(map(int, node.groups())))
        low, high = crop.getextrema()
        page = crop.getpixel((0, 0))
        ok = ok and high - low > 100 and (page < 80 if dark else page > 180)
        seen.append(f"{start}: page {page}, darkest {low}, lightest {high}")
    result(label, ok, "; ".join(seen))


def shot(name):
    out = tempfile.mkdtemp()
    run("adb", "emu", "screenrecord", "screenshot", out)
    time.sleep(1)
    files = glob.glob(f"{out}/*.png")
    if not files:
        print(f"no screenshot for {name}")
        return
    im = Image.open(files[0]).convert("RGB")
    pictures[name] = im.copy()
    im.thumbnail((360, 800))
    buf = io.BytesIO()
    im.save(buf, "JPEG", quality=60)
    print(f"SHOT {name} {base64.b64encode(buf.getvalue()).decode()}", flush=True)


def splash_up():
    # The window can stay listed after it is gone, so only count one that is on screen.
    windows = re.split(r"\n\s*Window #\d+ ", sh("dumpsys window windows"))
    return any("Splash Screen " + APP in w.split("\n")[0] and "isOnScreen=true" in w and "isVisible=true" in w
               for w in windows)


def look():
    found, xml = texts()
    return {
        "update": "Update needed" in found,
        "splash": splash_up(),
        "app": APP in xml,
        "texts": found[:6],
        "xml": xml,
    }


def brief(s):
    return f"update screen={s['update']} splash still up={s['splash']} texts={s['texts']}"


def launch(cold=True):
    if cold:
        sh(f"am force-stop {APP}")
    sh(f"am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "
       f"-n {component()}")


def component():
    out = sh(f"cmd package resolve-activity --brief -c android.intent.category.LAUNCHER {APP}")
    return out.strip().splitlines()[-1]


def home():
    sh("input keyevent KEYCODE_HOME")
    time.sleep(2)


def serve(body=None, delay=0, status=200, real=False):
    with open(f"{WORK}/control.json", "w") as f:
        json.dump({"real": real, "body": body, "delay": delay, "status": status}, f)


def serve_min(code, delay=0):
    serve(json.dumps({"min_code": code, "live_code": code}), delay=delay)


def min_requests():
    try:
        with open(f"{WORK}/requests.log") as f:
            return [line.strip() for line in f if " MIN " in line]
    except FileNotFoundError:
        return []


def opens_normally(name, wait=10, need_fetch=None):
    time.sleep(wait)
    s = look()
    n = len(min_requests())
    ok = s["app"] and bool(s["texts"]) and not s["update"] and not s["splash"]
    if need_fetch is not None:
        ok = ok and n > need_fetch
    result(name, ok, brief(s) + (f" last={min_requests()[-1:]}" if need_fetch is not None else ""))
    return s


def offline(on):
    word = "disable" if on else "enable"
    sh(f"svc wifi {word}; svc data {word}")
    time.sleep(6)


def online():
    return "1 received" in sh("ping -c 1 -W 3 8.8.8.8") or "bytes from" in sh("ping -c 1 -W 3 10.0.2.2")


def install_checks():
    print(run("adb", "install", "apk/old.apk", check=True))
    old = sh(f"dumpsys package {APP} | grep versionCode")
    launch()
    time.sleep(8)
    print("old app:", old.strip(), look()["texts"])
    out = run("adb", "install", "-r", "apk/new.apk")
    new = sh(f"dumpsys package {APP} | grep versionCode")
    result("updates over the old version", "Success" in out, f"{old.strip()} -> {new.strip()}")


def start_proxy():
    run("adb", "root")
    time.sleep(4)
    run("adb", "wait-for-device")
    serve(real=True)
    env = dict(os.environ, WORK=WORK)
    subprocess.Popen(
        ["mitmdump", "-q", "-p", "8080", "--set", "connection_strategy=lazy", "--set", f"confdir={WORK}/ca", "-s",
         os.path.join(os.path.dirname(__file__), "min_json_proxy.py")],
        env=env, stdout=open(f"{WORK}/mitm.log", "w"), stderr=subprocess.STDOUT,
    )
    ca = f"{WORK}/ca/mitmproxy-ca-cert.pem"
    for _ in range(30):
        if os.path.exists(ca):
            break
        time.sleep(1)
    name = run("openssl", "x509", "-subject_hash_old", "-noout", "-in", ca).strip() + ".0"
    d = "/data/misc/user/0/cacerts-added"
    sh(f"mkdir -p {d}")
    run("adb", "push", ca, f"{d}/{name}", check=True)
    sh(f"chown -R system:system {d}; chmod 755 {d}; chmod 644 {d}/{name}; restorecon -R {d}")
    sh("settings put global http_proxy 10.0.2.2:8080")
    time.sleep(2)


def full():
    start_proxy()
    install_checks()
    code = int(re.search(r"versionCode=(\d+)", sh(f"dumpsys package {APP}")).group(1))

    # 1. Opens with the real min.json, also after switching away and back.
    n = len(min_requests())
    launch()
    opens_normally("opens with the real min.json", need_fetch=n)
    shot("normal")
    for i in (1, 2):
        n = len(min_requests())
        home()
        launch(cold=False)
        opens_normally(f"no update screen after switching away and back ({i})", wait=6, need_fetch=n)
    if os.environ.get("CHECK") == "open":
        return

    # 2. Offline.
    offline(True)
    print("still online?", online())
    result("emulator is really offline", not online())
    launch()
    opens_normally("opens offline")
    home()
    launch(cold=False)
    opens_normally("offline, after switching away and back", wait=6)
    offline(False)
    for _ in range(20):
        if online():
            break
        time.sleep(2)

    # 3. Not blocked at the boundary, or when the file is broken.
    for name, kw in (
        ("min_code equal to this version does not block", {"body": json.dumps({"min_code": code})}),
        ("min_code 0 does not block", {"body": '{"min_code": 0}'}),
        ("broken file does not block", {"body": "not json"}),
        ("missing file (404) does not block", {"body": "404", "status": 404}),
    ):
        serve(**kw)
        n = len(min_requests())
        launch()
        opens_normally(name, wait=6, need_fetch=n)

    # 4. The update screen replaces the app while it is open.
    serve_min(400)
    launch()
    time.sleep(6)
    home()
    serve_min(code + 1)
    launch(cold=False)
    time.sleep(6)
    s = look()
    others = [t for t in s["texts"] if t in ("Log in", "Create account", "Continue")]
    result("update screen replaces the open app", s["update"] and not s["splash"] and not others, brief(s))
    shot("update-light")
    readable("title and message readable, light mode", "update-light", s["xml"], dark=False)
    sh("cmd uimode night yes")
    time.sleep(6)
    s = look()
    result("update screen in dark mode", s["update"] and not s["splash"], brief(s))
    shot("update-dark")
    readable("title and message readable, switched to dark mode", "update-dark", s["xml"], dark=True)
    launch()
    time.sleep(8)
    s = look()
    shot("update-dark-cold")
    readable("title and message readable, opened in dark mode", "update-dark-cold", s["xml"], dark=True)
    sh("cmd uimode night no")
    time.sleep(6)

    # 5. "Update now" opens the Play listing, and coming back is still blocked.
    s = look()
    node = re.search(r'text="Update now".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s["xml"])
    if node:
        x1, y1, x2, y2 = map(int, node.groups())
        run("adb", "logcat", "-c")
        sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
        time.sleep(5)
        started = [line for line in run("adb", "logcat", "-d").splitlines()
                   if "START u0" in line and "VIEW" in line]
        intents = [line.strip() for line in sh("dumpsys activity activities").splitlines()
                   if "play.google.com" in line]
        result("Update now opens the Play listing", any("play.google.com" in i for i in started + intents),
               f"{started[:2]} {intents[:2]}")
        shot("after-update-now")
        home()
        launch(cold=False)
        time.sleep(5)
        s = look()
        result("still blocked after coming back", s["update"], brief(s))
    else:
        result("Update now opens the Play listing", False, "button not found")

    # 6. Cold starts of a blocked build. The answer can come before or after the first screen is up.
    for delay in (0, 0.3, 1, 3):
        good = 0
        seen = []
        for _ in range(3):
            serve_min(code + 1, delay=delay)
            launch()
            time.sleep(8 + delay)
            s = look()
            good += s["update"] and not s["splash"]
            seen.append(brief(s))
        result(f"blocked cold start, answer after {delay} s", good == 3, f"{good}/3 {seen}")
        shot(f"cold-{delay}")

    # 7. Unblocks when the minimum goes back down.
    serve_min(400)
    home()
    launch(cold=False)
    opens_normally("opens again when min_code goes back down", wait=8)
    crashes = [line for line in run("adb", "logcat", "-d", "-b", "crash").splitlines() if APP in line]
    result("no crashes", not crashes, str(crashes[:3]))


def play():
    install_checks()
    launch()
    opens_normally("opens on a phone with the Play Store")
    sh(f"am start -W -a android.intent.action.VIEW -f 0x10000000 -d '{STORE_URL}'")
    time.sleep(8)
    top = [line.strip() for line in sh("dumpsys activity activities").splitlines()
           if "ResumedActivity" in line]
    result("the update link opens in the Play Store app", any("com.android.vending" in t for t in top), str(top[:2]))
    shot("play-link")


def vault():
    import vault_checks
    vault_checks.main(sys.modules[__name__])


def passkey():
    import passkey_checks
    passkey_checks.main(sys.modules[__name__])


if __name__ == "__main__":
    boot()
    print("Android", sh("getprop ro.build.version.release").strip())
    {"full": full, "play": play, "vault": vault, "passkey": passkey}[os.environ["MODE"]]()
    failed = [name for name, ok in results if not ok]
    print(f"{len(results) - len(failed)} passed, {len(failed)} failed: {failed}")
    sys.exit(bool(failed))
