#!/usr/bin/env bash
# Edge IT Vault: takes the pre-login screenshots for the Google Play listing on an emulator.
# Called by .github/workflows/edge-screenshots.yml. Usage: edge-screenshots.sh <apk> <out-dir>
# Only screens before sign-in are captured, so no account or real data is involved.
set -euo pipefail
APK="$1"; OUT="$2"; PKG=com.edgeitky.vault
mkdir -p "$OUT"

adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
# Clean status bar: 9:41, full battery and signal, no notifications.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

adb install -r "$APK"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true

shot() { sleep 3; adb exec-out screencap -p > "$OUT/$1.png"; echo "captured $1"; }

# Taps the centre of the first node whose text or content-desc matches $1 (regex).
tap_text() {
  local want="$1" tries=0 xy
  while [ $tries -lt 15 ]; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
    xy=$(python3 - "$want" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = re.compile(sys.argv[1], re.I)
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    sys.exit(0)
for n in root.iter('node'):
    if want.search(n.get('text', '')) or want.search(n.get('content-desc', '')) or want.search(n.get('resource-id', '')):
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; return 0; fi
    tries=$((tries + 1)); sleep 2
  done
  echo "could not find '$want' on screen"; adb exec-out screencap -p > "$OUT/debug-$(echo "$want" | tr -cd 'a-zA-Z').png"; return 1
}

adb shell am start -W -n "$PKG/com.x8bit.bitwarden.MainActivity"
sleep 8
# Dismiss a notification-permission dialog if Android shows one.
tap_text '^Allow$' 2>/dev/null || true
shot 01-welcome

tap_text 'EmailAddressEntry|Email address'
adb shell input text 'demo@edgeitky.com'
adb shell input keyevent 111 # Escape closes the keyboard
shot 02-email-entered

tap_text 'Log in with your work account'
sleep 4
adb shell input keyevent 111
shot 03-single-sign-on

adb shell input keyevent 4 # back to the welcome screen
sleep 2
tap_text 'Log in with master password'
sleep 4
adb shell input keyevent 111
shot 04-master-password

adb shell input keyevent 4
sleep 2
tap_text 'App settings'
shot 05-app-settings

ls -la "$OUT"
