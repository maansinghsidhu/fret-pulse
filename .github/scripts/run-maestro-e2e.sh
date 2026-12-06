#!/usr/bin/env bash
set -euo pipefail

export PATH="$HOME/.maestro/bin:$PATH"
APP_ID="io.appfactory.fretpulse"

mkdir -p maestro-artifacts/buttons maestro-artifacts/i18n

if ! command -v maestro >/dev/null 2>&1; then
  echo "Installing Maestro CLI..."
  curl -Ls "https://get.maestro.mobile.dev" | bash
fi
maestro --version

APK=$(find app/build/outputs/apk/foss/debug -name "*.apk" | head -n 1)
echo "Installing $APK..."
adb install -r "$APK"

if ! adb shell pm list packages | grep -q "$APP_ID"; then
  echo "::error::Expected package $APP_ID not found on emulator!"
  exit 1
fi

# Clear any stalled background launcher/Maps ANRs on headless CI emulator
adb shell am force-stop com.google.android.apps.nexuslauncher com.google.android.apps.maps || true

# Clear logcat buffer before E2E run for strict 0-crash assertion
adb logcat -c

# Start background screen recording (max 180s) for PR visual review
adb shell screenrecord --time-limit 180 /sdcard/maestro-run.mp4 &
REC_PID=$!

MAESTRO_EXIT=0
if [ -d ".maestro" ] && [ -n "$(find .maestro -maxdepth 1 \( -name '*.yaml' -o -name '*.yml' \))" ]; then
  maestro test .maestro/ \
    --test-output-dir maestro-artifacts/maestro-raw \
    --format junit \
    --output maestro-artifacts/maestro-report.xml \
    --debug-output maestro-artifacts/debug || MAESTRO_EXIT=$?
else
  echo "::error::No .maestro/*.yaml flows found!"
  MAESTRO_EXIT=1
fi

# Collect any screenshots written by takeScreenshot in current dir, maestro-raw, or ~/.maestro
find . "$HOME/.maestro" -name '[0-9][0-9]_*.png' -exec cp -f {} maestro-artifacts/buttons/ \; 2>/dev/null || true
rm -rf maestro-artifacts/maestro-raw maestro-artifacts/debug 2>/dev/null || true
echo "Collected button screenshots: $(find maestro-artifacts/buttons -name '*.png' | wc -l)"
adb exec-out screencap -p > maestro-artifacts/final-screen.png || true
adb shell pkill -2 screenrecord || true
wait "$REC_PID" || true
sleep 2
adb pull /sdcard/maestro-run.mp4 maestro-artifacts/maestro-run.mp4 || true

# Capture logcat from Maestro E2E flows and assert zero fatal crashes
adb logcat -d > maestro-artifacts/logcat.txt || true
CRASH_HITS=$(grep -E "FATAL EXCEPTION|Process: ${APP_ID}|ANR in ${APP_ID}" maestro-artifacts/logcat.txt || true)
if echo "$CRASH_HITS" | grep -q "$APP_ID"; then
  echo "::error::Logcat 0-crash assertion FAILED during Maestro flows for ${APP_ID}!"
  grep -A 25 -E "FATAL EXCEPTION|ANR in ${APP_ID}" maestro-artifacts/logcat.txt | head -n 80
  exit 1
fi
echo "PASS: Logcat 0-crash assertion verified for Maestro flows."

if [ "$MAESTRO_EXIT" -ne 0 ]; then
  echo "::error::Maestro E2E flows failed with exit code $MAESTRO_EXIT"
  exit $MAESTRO_EXIT
fi

# 13-Language Real Emulator Screenshot Sweep
WM_SIZE=$(adb shell wm size | tr -d '\r' | grep -Eo '[0-9]+x[0-9]+' | tail -n 1 || echo "1080x2400")
SCREEN_W=${WM_SIZE%x*}
SCREEN_H=${WM_SIZE#*x}
echo "Running 13-locale screenshot sweep on ${SCREEN_W}x${SCREEN_H}..."

LOCALES=(en es pt-BR fr de it ja ko zh-CN hi id tr ar)
for LOCALE in "${LOCALES[@]}"; do
  echo "=== Capturing locale: $LOCALE ==="
  adb logcat -c
  adb shell am force-stop "$APP_ID"
  adb shell cmd locale set-app-locales "$APP_ID" --locales "$LOCALE"

  # Screen 1: Luthier Tuner (Home)
  adb shell am start -W -n "${APP_ID}/.MainActivity" >/dev/null
  sleep 3
  adb exec-out screencap -p > "maestro-artifacts/i18n/${LOCALE}_01_home.png"

  # Screen 2: A-B Practice Looper (via Shortcut Action Intent)
  adb shell am start -W -a "${APP_ID}.action.OPEN_LOOPER" -n "${APP_ID}/.MainActivity" >/dev/null
  sleep 3
  adb exec-out screencap -p > "maestro-artifacts/i18n/${LOCALE}_02_looper.png"

  # Screen 3: Bench Settings (tap 4th navigation tab; left-most in RTL Arabic)
  if [ "$LOCALE" = "ar" ]; then
    TAB_X=$((SCREEN_W / 8))
  else
    TAB_X=$((SCREEN_W * 7 / 8))
  fi
  TAB_Y=$((SCREEN_H - 210))
  adb shell input tap "$TAB_X" "$TAB_Y"
  sleep 2
  adb exec-out screencap -p > "maestro-artifacts/i18n/${LOCALE}_03_settings.png"

  # Per-locale 0-crash check
  LOCALE_LOG="maestro-artifacts/i18n/${LOCALE}_logcat.txt"
  adb logcat -d > "$LOCALE_LOG" || true
  if grep -q "FATAL EXCEPTION" "$LOCALE_LOG" && grep -q "$APP_ID" "$LOCALE_LOG"; then
    echo "::error::FATAL EXCEPTION detected in locale $LOCALE!"
    grep -A 25 "FATAL EXCEPTION" "$LOCALE_LOG" | head -n 60
    exit 1
  fi
  rm -f "$LOCALE_LOG"
done

# Reset app locale
adb shell cmd locale set-app-locales "$APP_ID" --locales "" || true
echo "PASS: 13-locale screenshot sweep completed with zero crashes."

# Generate Contact Sheets using Pillow
python3 -c "import PIL" 2>/dev/null || python3 -m pip install --quiet pillow
python3 - <<'PYEOF'
import glob, math, os
from PIL import Image, ImageDraw

def make_sheet(pattern, out_path, cols=5, thumb_w=360):
    files = sorted(glob.glob(pattern))
    if not files:
        print(f"No screenshots found for {pattern}")
        return
    imgs = []
    for f in files:
        im = Image.open(f).convert("RGB")
        ratio = thumb_w / im.width
        thumb_h = int(im.height * ratio)
        imgs.append((os.path.basename(f), im.resize((thumb_w, thumb_h), Image.Resampling.LANCZOS)))
    cell_w = thumb_w + 16
    cell_h = max(im.height for _, im in imgs) + 34
    rows = math.ceil(len(imgs) / cols)
    sheet = Image.new("RGB", (cols * cell_w + 16, rows * cell_h + 16), (24, 24, 27))
    draw = ImageDraw.Draw(sheet)
    for idx, (name, im) in enumerate(imgs):
        r, c = divmod(idx, cols)
        x = 16 + c * cell_w
        y = 16 + r * cell_h
        sheet.paste(im, (x, y))
        draw.text((x + 4, y + im.height + 6), name[:44], fill=(240, 240, 240))
    sheet.save(out_path, optimize=True)
    print(f"Generated {out_path} ({len(imgs)} tiles, {sheet.size[0]}x{sheet.size[1]})")

make_sheet("maestro-artifacts/buttons/*.png", "maestro-artifacts/buttons_contact_sheet.png", cols=6, thumb_w=300)
make_sheet("maestro-artifacts/i18n/*.png", "maestro-artifacts/i18n_contact_sheet.png", cols=6, thumb_w=300)
PYEOF

echo "All Maestro button & 13-language artifacts ready."
