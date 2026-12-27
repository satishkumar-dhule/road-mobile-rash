#!/usr/bin/env bash
set -euo pipefail

# Captures real screenshots, gameplay video (.mp4 + preview .gif + 3x2 contact sheet),
# cold-start/frame/memory metrics, and crash-checked logcat from an Android emulator.

PKG="${PKG:-com.satishkumardhule.apexrash}"
ACTIVITY="${ACTIVITY:-.MainActivity}"
COMPONENT="${PKG}/${ACTIVITY}"
APK_PATH="${APK_PATH:-app/build/outputs/apk/debug/app-debug.apk}"
OUT_DIR="${OUT_DIR:-media-output}"
API_LEVEL="${API_LEVEL:-unknown}"
VIDEO_TIME_LIMIT="${VIDEO_TIME_LIMIT:-25}"
VIDEO_SIZE="${VIDEO_SIZE:-720x1280}"
VIDEO_BITRATE="${VIDEO_BITRATE:-3000000}"
BOOT_TIMEOUT_SEC="${BOOT_TIMEOUT_SEC:-120}"
DEVICE_VIDEO="/sdcard/apex_rash_gameplay.mp4"
DEVICE_UI_DUMP="/sdcard/apex_rash_ui.xml"
UI_DUMP_LOCAL=""
PNG_CHECKER_FILE=""

SCREEN_W=1080
SCREEN_H=2400
REC_HOST_PID=""
REC_ACTIVE=0
LOGCAT_PID=""
CLEANED_UP=0

log() {
  printf '[media-capture] %s\n' "$*"
}

warn() {
  printf '::warning::%s\n' "$*" >&2
  printf '[media-capture][WARN] %s\n' "$*" >&2
}

stop_screenrecord() {
  if [ "$REC_ACTIVE" -eq 1 ]; then
    log "Stopping screenrecord cleanly (SIGINT for MP4 moov finalization)..."
    adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
    if [ -n "$REC_HOST_PID" ]; then
      # Wait bounded time for adb shell screenrecord to flush and exit cleanly.
      local waited=0
      while kill -0 "$REC_HOST_PID" 2>/dev/null && [ "$waited" -lt 15 ]; do
        sleep 1
        waited=$((waited + 1))
      done
      if kill -0 "$REC_HOST_PID" 2>/dev/null; then
        kill "$REC_HOST_PID" 2>/dev/null || true
      fi
      wait "$REC_HOST_PID" 2>/dev/null || true
    fi
    sleep 2
    REC_ACTIVE=0
    REC_HOST_PID=""
  fi
}

cleanup() {
  if [ "$CLEANED_UP" -eq 1 ]; then
    return
  fi
  CLEANED_UP=1
  stop_screenrecord
  if [ -n "$LOGCAT_PID" ] && kill -0 "$LOGCAT_PID" 2>/dev/null; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
    LOGCAT_PID=""
  fi
  if [ -n "$UI_DUMP_LOCAL" ] && [ -f "$UI_DUMP_LOCAL" ]; then
    rm -f "$UI_DUMP_LOCAL"
  fi
  if [ -n "$PNG_CHECKER_FILE" ] && [ -f "$PNG_CHECKER_FILE" ]; then
    rm -f "$PNG_CHECKER_FILE"
  fi
  adb shell rm -f "$DEVICE_UI_DUMP" >/dev/null 2>&1 || true
}

trap cleanup EXIT INT TERM

px_x() {
  awk -v w="$SCREEN_W" -v f="$1" 'BEGIN { printf "%d", int(w * f + 0.5) }'
}

px_y() {
  awk -v h="$SCREEN_H" -v f="$1" 'BEGIN { printf "%d", int(h * f + 0.5) }'
}

wait_for_boot() {
  log "Waiting for emulator device and sys.boot_completed..."
  adb wait-for-device
  local elapsed=0
  while [ "$elapsed" -lt "$BOOT_TIMEOUT_SEC" ]; do
    local boot_done=""
    local pm_ready=""
    boot_done="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' | xargs || true)"
    if [ "$boot_done" = "1" ]; then
      pm_ready="$(adb shell pm path android 2>/dev/null | tr -d '\r' || true)"
      if [ -n "$pm_ready" ]; then
        log "Emulator boot complete (${elapsed}s)."
        return 0
      fi
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done
  echo "::error::Emulator did not complete boot within ${BOOT_TIMEOUT_SEC}s." >&2
  return 1
}

prepare_device() {
  log "Configuring emulator settings (animations off, wake/unlock)..."
  adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
  adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1 || true
  adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1 || true
  adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
  adb shell svc power stayon true >/dev/null 2>&1 || true
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
  sleep 1

  local wm_out=""
  wm_out="$(adb shell wm size 2>/dev/null | tr -d '\r' || true)"
  local parsed_size=""
  parsed_size="$(printf '%s\n' "$wm_out" | awk '/Override size:/{s=$3} /Physical size:/{if(!s) s=$3} END{print s}')"
  if [[ "$parsed_size" =~ ^([0-9]+)x([0-9]+)$ ]]; then
    SCREEN_W="${BASH_REMATCH[1]}"
    SCREEN_H="${BASH_REMATCH[2]}"
  fi
  log "Display size: ${SCREEN_W}x${SCREEN_H}"

  # Verify screenrecord uses valid dimensions even on non-portrait or smaller displays.
  if [ "$SCREEN_W" -gt "$SCREEN_H" ]; then
    VIDEO_SIZE="1280x720"
  fi
}

install_apk() {
  if [ ! -f "$APK_PATH" ]; then
    echo "::error::APK not found at $APK_PATH" >&2
    return 1
  fi

  # A cached AVD snapshot can contain an APK signed by a different debug key.
  # Remove an existing install before replacing it, regardless of cold/warm boot.
  local installed_packages=""
  installed_packages="$(adb shell pm path "$PKG" 2>/dev/null | tr -d '\r' || true)"
  if printf '%s\n' "$installed_packages" | grep -q '^package:'; then
    log "Removing existing $PKG install before installing the current debug APK..."
    if ! adb uninstall "$PKG"; then
      echo "::error::Could not uninstall existing $PKG from the emulator." >&2
      return 1
    fi
  else
    log "No existing $PKG install found."
  fi

  # A single retry is enough to recover if the package reappears between the
  # preflight uninstall and install; never loop indefinitely on install errors.
  local attempt=1
  local max_attempts=2
  local install_output=""
  while [ "$attempt" -le "$max_attempts" ]; do
    log "Installing APK (attempt ${attempt}/${max_attempts}): $APK_PATH"
    if install_output="$(adb install -r -g "$APK_PATH" 2>&1)"; then
      printf '%s\n' "$install_output"
      return 0
    else
      local install_status=$?
      printf '%s\n' "$install_output" >&2
      if [[ "$install_output" == *"INSTALL_FAILED_UPDATE_INCOMPATIBLE"* ]] && [ "$attempt" -lt "$max_attempts" ]; then
        warn "Detected a package signature conflict; uninstalling $PKG and retrying once."
        if ! adb uninstall "$PKG"; then
          echo "::error::Could not remove conflicting $PKG install; refusing another install attempt." >&2
          return 1
        fi
        attempt=$((attempt + 1))
        continue
      fi
      return "$install_status"
    fi
  done

  echo "::error::APK installation exhausted its bounded retry limit." >&2
  return 1
}

take_screenshot() {
  local name="$1"
  local dest="${OUT_DIR}/${name}"
  if adb exec-out screencap -p > "$dest" && [ -s "$dest" ]; then
    local bytes
    bytes="$(stat -c '%s' "$dest")"
    log "Captured ${name} (${bytes} bytes)"
  else
    warn "Failed to capture screenshot ${name}"
    rm -f "$dest"
  fi
}

capture_home_screenshot() {
  local attempt=1
  local max_attempts=3
  local dest="${OUT_DIR}/01_home.png"
  while [ "$attempt" -le "$max_attempts" ]; do
    take_screenshot "01_home.png"
    if [ -s "$dest" ] && python3 "$PNG_CHECKER_FILE" --single "$dest"; then
      log "Home screenshot passed visual-content check (attempt ${attempt}/${max_attempts})."
      return 0
    fi
    if [ "$attempt" -lt "$max_attempts" ]; then
      warn "Home screenshot is missing or too uniform; waiting for the home UI and rescreening (${attempt}/${max_attempts})."
      wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' 16 >/dev/null || true
      sleep 1
    fi
    attempt=$((attempt + 1))
  done
  echo "::error::Home screenshot remained missing or visually uniform after ${max_attempts} bounded captures." >&2
  return 1
}

dump_ui_hierarchy() {
  [ -n "$UI_DUMP_LOCAL" ] || return 1
  rm -f "$UI_DUMP_LOCAL"
  if adb shell uiautomator dump "$DEVICE_UI_DUMP" >/dev/null 2>&1; then
    adb shell cat "$DEVICE_UI_DUMP" > "$UI_DUMP_LOCAL" 2>/dev/null || true
  fi
}

# Echoes "X Y" center coordinates for the first matching UI node, or nothing if unavailable.
find_ui_center() {
  local pattern="$1"
  if [ ! -s "$UI_DUMP_LOCAL" ]; then
    return 0
  fi
  python3 - "$UI_DUMP_LOCAL" "$pattern" <<'PY' || true
import re
import sys
import xml.etree.ElementTree as ET

xml_path, pattern = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(xml_path).getroot()
except Exception:
    sys.exit(0)

rx = re.compile(pattern, re.IGNORECASE)
bounds_rx = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")

for node in root.iter("node"):
    candidates = [
        node.attrib.get("text", ""),
        node.attrib.get("content-desc", ""),
        node.attrib.get("resource-id", ""),
    ]
    if any(c and rx.search(c) for c in candidates):
        m = bounds_rx.search(node.attrib.get("bounds", ""))
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        if x2 > x1 and y2 > y1:
            print(f"{(x1 + x2) // 2} {(y1 + y2) // 2}")
            sys.exit(0)
PY
}

# Retry hierarchy dumps briefly after navigation; return the matching node center if exposed.
wait_for_ui() {
  local pattern="$1"
  local attempts="${2:-6}"
  local attempt center
  for ((attempt = 1; attempt <= attempts; attempt++)); do
    dump_ui_hierarchy || true
    center="$(find_ui_center "$pattern")"
    if [ -n "$center" ]; then
      printf '%s\n' "$center"
      return 0
    fi
    sleep 0.5
  done
  return 1
}

parse_launch_metrics() {
  local out="$1"
  local state total wait_t
  state="$(printf '%s\n' "$out" | awk -F': ' '/^LaunchState:/{print $2; exit}' | tr -d '\r')"
  total="$(printf '%s\n' "$out" | awk -F': ' '/^TotalTime:/{print $2; exit}' | tr -d '\r')"
  wait_t="$(printf '%s\n' "$out" | awk -F': ' '/^WaitTime:/{print $2; exit}' | tr -d '\r')"
  printf '%s|%s|%s\n' "${state:-N/A}" "${total:-N/A}" "${wait_t:-N/A}"
}

main() {
  mkdir -p "$OUT_DIR"
  UI_DUMP_LOCAL="$(mktemp /tmp/apex_rash_ui.XXXXXX.xml)"
  PNG_CHECKER_FILE="$(mktemp /tmp/apex_rash_png_checker.XXXXXX.py)"
  cat > "$PNG_CHECKER_FILE" <<'PYPNG'
import os
import struct
import sys
import zlib


def paeth(left, above, upper_left):
    estimate = left + above - upper_left
    distances = (abs(estimate - left), abs(estimate - above), abs(estimate - upper_left))
    return (left, above, upper_left)[distances.index(min(distances))]


def inspect_png(path):
    data = open(path, "rb").read()
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError("bad PNG signature")

    offset = 8
    width = height = color_type = None
    idat_parts = []
    seen_iend = False
    seen_idat = False
    while offset + 12 <= len(data):
        size = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 12 + size
        if end > len(data):
            raise ValueError("truncated PNG chunk")
        chunk = data[offset + 8:offset + 8 + size]
        expected_crc = struct.unpack_from(">I", data, offset + 8 + size)[0]
        if zlib.crc32(kind + chunk) & 0xffffffff != expected_crc:
            raise ValueError(f"{kind.decode('ascii', 'replace')} CRC mismatch")
        if offset == 8 and (kind != b"IHDR" or size != 13):
            raise ValueError("IHDR missing or malformed")
        if kind == b"IHDR":
            if width is not None:
                raise ValueError("duplicate IHDR")
            width, height, depth, color_type, compression, filtering, interlace = struct.unpack(">IIBBBBB", chunk)
            if width == 0 or height == 0 or width * height > 100_000_000:
                raise ValueError("invalid PNG dimensions")
            if depth != 8 or color_type not in (2, 6):
                raise ValueError(f"unsupported PNG format (depth={depth}, color_type={color_type})")
            if compression != 0 or filtering != 0 or interlace != 0:
                raise ValueError("unsupported PNG compression/filter/interlace mode")
        elif kind == b"IDAT":
            if width is None:
                raise ValueError("IDAT precedes IHDR")
            seen_idat = True
            idat_parts.append(chunk)
        elif kind == b"IEND":
            if size != 0 or not seen_idat:
                raise ValueError("malformed or premature IEND")
            seen_iend = True
            offset = end
            break
        offset = end
    if not seen_iend or offset != len(data):
        raise ValueError("missing IEND or trailing data")

    bpp = 4 if color_type == 6 else 3
    stride = width * bpp
    raw = zlib.decompress(b"".join(idat_parts))
    if len(raw) != height * (stride + 1):
        raise ValueError("decoded pixel data has the wrong length")

    # Sample densely enough to catch thin text and UI accents, while excluding
    # Android status/navigation bars so their icons cannot validate a blank app.
    step_x = max(1, width // 120)
    step_y = max(1, height // 120)
    first_y = int(height * 0.03)
    last_y = max(first_y + 1, int(height * 0.96))
    samples = bright = total = total_sq = 0
    min_luma = 255
    max_luma = 0
    previous = bytearray(stride)
    cursor = 0
    for y in range(height):
        filter_type = raw[cursor]
        cursor += 1
        if filter_type > 4:
            raise ValueError(f"invalid PNG row filter {filter_type}")
        row = bytearray(raw[cursor:cursor + stride])
        cursor += stride
        for i in range(stride):
            left = row[i - bpp] if i >= bpp else 0
            above = previous[i]
            upper_left = previous[i - bpp] if i >= bpp else 0
            if filter_type == 1:
                row[i] = (row[i] + left) & 255
            elif filter_type == 2:
                row[i] = (row[i] + above) & 255
            elif filter_type == 3:
                row[i] = (row[i] + ((left + above) // 2)) & 255
            elif filter_type == 4:
                row[i] = (row[i] + paeth(left, above, upper_left)) & 255

        if first_y <= y < last_y and y % step_y == 0:
            for x in range(0, width, step_x):
                pixel = x * bpp
                red, green, blue = row[pixel], row[pixel + 1], row[pixel + 2]
                if bpp == 4:
                    alpha = row[pixel + 3]
                    red = red * alpha // 255
                    green = green * alpha // 255
                    blue = blue * alpha // 255
                luma = (red * 30 + green * 59 + blue * 11) // 100
                samples += 1
                total += luma
                total_sq += luma * luma
                min_luma = min(min_luma, luma)
                max_luma = max(max_luma, luma)
                if luma >= 48:
                    bright += 1
        previous = row

    if samples == 0:
        raise ValueError("no pixels sampled")
    mean = total / samples
    variance = max(0.0, total_sq / samples - mean * mean)
    bright_threshold = max(4, samples // 10_000)
    has_bright_ui = bright >= bright_threshold
    has_frame_variance = variance >= 25 and (max_luma - min_luma) >= 32
    meaningful = has_bright_ui or has_frame_variance
    return meaningful, mean, variance, bright, samples


def check(path):
    meaningful, mean, variance, bright, samples = inspect_png(path)
    print(
        f"PNG_CONTENT={os.path.basename(path)} meaningful={str(meaningful).lower()} "
        f"mean_luma={mean:.1f} variance={variance:.1f} bright_ui_samples={bright}/{samples}"
    )
    return meaningful


mode, target = sys.argv[1:3]
if mode == "--single":
    try:
        sys.exit(0 if check(target) else 1)
    except (OSError, ValueError, struct.error, zlib.error) as exc:
        print(f"INVALID_PNG_SCREENSHOTS={os.path.basename(target)}({exc})")
        sys.exit(1)

if mode != "--all":
    print("usage: png_checker.py --single FILE | --all DIRECTORY", file=sys.stderr)
    sys.exit(2)

required = [
    "01_home.png", "02_garage.png", "03_tracks.png", "04_race_countdown.png",
    "05_race_active.png", "06_race_action.png", "07_settings_or_pause.png",
    "08_gameplay_frame.png",
]
missing = []
tiny = []
invalid = []
uniform = []
for name in required:
    path = os.path.join(target, name)
    if not os.path.isfile(path):
        missing.append(name)
        continue
    if os.path.getsize(path) < 8 * 1024:
        tiny.append(f"{name}({os.path.getsize(path)}B)")
        continue
    try:
        if not check(path):
            uniform.append(name)
    except (OSError, ValueError, struct.error, zlib.error) as exc:
        invalid.append(f"{name}({exc})")

if missing:
    print("MISSING_REQUIRED_SCREENSHOTS=" + ",".join(missing))
if tiny:
    print("TINY_SCREENSHOTS=" + ",".join(tiny))
if invalid:
    print("INVALID_PNG_SCREENSHOTS=" + ";".join(invalid))
if uniform:
    print("BLACKISH_SCREENSHOTS=" + ",".join(uniform))
if missing or tiny or invalid or uniform:
    sys.exit(1)
print("SCREENSHOT_VALIDATION=ok (RGB/RGBA, PNG filters 0-4, visual-content threshold)")
PYPNG

  wait_for_boot
  prepare_device
  install_apk

  local apk_bytes apk_mb
  apk_bytes="$(stat -c '%s' "$APK_PATH")"
  apk_mb="$(awk -v b="$apk_bytes" 'BEGIN { printf "%.2f", b / 1048576.0 }')"

  # Reset logcat and capture continuously for crash detection.
  adb logcat -c >/dev/null 2>&1 || true
  adb logcat -v time > "${OUT_DIR}/logcat.txt" 2>&1 &
  LOGCAT_PID=$!

  # Cold-start launch timing + Home screenshot.
  log "Cold-starting ${COMPONENT}..."
  local launch_out=""
  launch_out="$(adb shell am start -W -S -n "$COMPONENT" 2>&1 || true)"
  printf '%s\n' "$launch_out" > "${OUT_DIR}/am_start.txt"
  local launch_metrics launch_state total_time_ms wait_time_ms
  launch_metrics="$(parse_launch_metrics "$launch_out")"
  IFS='|' read -r launch_state total_time_ms wait_time_ms <<< "$launch_metrics"
  log "LaunchState=${launch_state} TotalTime=${total_time_ms}ms WaitTime=${wait_time_ms}ms"

  # Wait for the first real Home composition before saving the required screenshot.
  # Cold starts can leave a black surface for several seconds after am start returns.
  sleep 3
  if wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' 24 >/dev/null; then
    log "Home UI sentinel is visible; allowing one frame to settle before capture."
    sleep 1
  else
    warn "Home UI sentinel unavailable after the bounded wait; using fallback navigation coordinates and visual screenshot retries."
  fi
  capture_home_screenshot

  # Keep the latest hierarchy for stable, current tap targets.
  wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' 6 >/dev/null || warn "Home UI sentinel unavailable for navigation; using fallback coordinates."
  local home_race_xy home_garage_xy home_tracks_xy home_settings_xy
  home_race_xy="$(find_ui_center '^(RACE|ILLEGAL (RACE|SCRAP))')"
  home_garage_xy="$(find_ui_center '^GARAGE$')"
  home_tracks_xy="$(find_ui_center '^TRACKS$')"
  home_settings_xy="$(find_ui_center '^Settings$')"

  # 02: Garage
  if [ -n "$home_garage_xy" ]; then
    read -r gx gy <<< "$home_garage_xy"
    log "Opening Garage via UI dump at (${gx}, ${gy})"
    sleep 2
    adb shell input tap "$gx" "$gy"
  else
    gx="$(px_x 0.50)"
    gy="$(px_y 0.84)"
    log "Opening Garage via fallback at (${gx}, ${gy})"
    sleep 2
    adb shell input tap "$gx" "$gy"
  fi
  sleep 1.0
  if ! wait_for_ui '^(GARAGE|BIKES|VX-600 STREET)$' >/dev/null; then
    warn "Garage UI sentinel not found after navigation; capturing current screen for diagnostics."
  fi
  take_screenshot "02_garage.png"
  adb shell input keyevent KEYCODE_BACK
  sleep 0.6
  wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' >/dev/null || warn "Home UI sentinel not restored after Garage."

  # 03: Tracks
  if [ -n "$home_tracks_xy" ]; then
    read -r tx ty <<< "$home_tracks_xy"
    log "Opening Tracks via UI dump at (${tx}, ${ty})"
    sleep 2
    adb shell input tap "$tx" "$ty"
  else
    tx="$(px_x 0.20)"
    ty="$(px_y 0.84)"
    log "Opening Tracks via fallback at (${tx}, ${ty})"
    sleep 2
    adb shell input tap "$tx" "$ty"
  fi
  sleep 1.0
  if ! wait_for_ui '^(ALL|USA|INDIA|EUROPE|ASIA|S\.AMER|AFRICA|OCEANIA)$' >/dev/null; then
    warn "Tracks UI sentinel not found after navigation; capturing current screen for diagnostics."
  fi
  take_screenshot "03_tracks.png"
  adb shell input keyevent KEYCODE_BACK
  sleep 0.6
  wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' >/dev/null || warn "Home UI sentinel not restored after Tracks."

  # 07 (captured cleanly before race video): Home Settings overlay (also fallback check with pause later).
  if [ -n "$home_settings_xy" ]; then
    read -r sx sy <<< "$home_settings_xy"
    log "Opening Settings via UI dump at (${sx}, ${sy})"
    sleep 2
    adb shell input tap "$sx" "$sy"
  else
    sx="$(px_x 0.90)"
    sy="$(px_y 0.085)"
    log "Opening Settings via fallback at (${sx}, ${sy})"
    sleep 2
    adb shell input tap "$sx" "$sy"
  fi
  sleep 0.6
  if ! wait_for_ui '^(Settings|MUSIC|SOUND|CONTROLS)$' >/dev/null; then
    warn "Settings UI sentinel not found after navigation; capturing current screen for diagnostics."
  fi
  take_screenshot "07_settings_or_pause.png"
  adb shell input keyevent KEYCODE_BACK
  sleep 0.6
  wait_for_ui '^(RACE|ILLEGAL (RACE|SCRAP))' >/dev/null || warn "Home UI sentinel not restored after Settings."

  # Reset gfxinfo frame stats right before starting recorded gameplay.
  adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true

  # Remove any stale recording before starting fresh video capture.
  adb shell rm -f "$DEVICE_VIDEO" >/dev/null 2>&1 || true
  log "Starting gameplay screenrecord (${VIDEO_SIZE}, ${VIDEO_BITRATE} bps, max ${VIDEO_TIME_LIMIT}s)..."
  adb shell "screenrecord --time-limit ${VIDEO_TIME_LIMIT} --size ${VIDEO_SIZE} --bit-rate ${VIDEO_BITRATE} ${DEVICE_VIDEO}" >/dev/null 2>&1 &
  REC_HOST_PID=$!
  REC_ACTIVE=1
  sleep 1.2

  # Start race from Home inside the recorded video.
  if [ -n "$home_race_xy" ]; then
    read -r rx ry <<< "$home_race_xy"
    log "Launching Race via UI dump at (${rx}, ${ry})"
    sleep 2
    adb shell input tap "$rx" "$ry"
  else
    rx="$(px_x 0.50)"
    ry="$(px_y 0.905)"
    log "Launching Race via fallback at (${rx}, ${ry})"
    sleep 2
    adb shell input tap "$rx" "$ry"
  fi

  # Capture countdown frame (~0.6s into 1.8s countdown).
  sleep 0.6
  take_screenshot "04_race_countdown.png"

  # Wait for countdown to finish and race speed to build.
  sleep 2.8
  take_screenshot "05_race_active.png"

  # Compute proportional gameplay control coordinates (RashRaceScreen, STANDARD handedness, JOYSTICK default).
  local joy_x joy_y joy_left_x joy_right_x kick_x kick_y strike_x strike_y nitro_x nitro_y pause_x pause_y
  joy_x="$(px_x 0.19)"
  joy_y="$(px_y 0.875)"
  joy_left_x="$(px_x 0.08)"
  joy_right_x="$(px_x 0.30)"
  kick_x="$(px_x 0.625)"
  kick_y="$(px_y 0.854)"
  strike_x="$(px_x 0.864)"
  strike_y="$(px_y 0.854)"
  nitro_x="$(px_x 0.74)"
  nitro_y="$(px_y 0.920)"
  pause_x="$(px_x 0.91)"
  pause_y="$(px_y 0.080)"

  # Active gameplay loop (~18s total across steering, nitro holds, and combat strikes).
  log "Driving live gameplay inputs (steering, nitro, kick, strike)..."
  adb shell input swipe "$joy_x" "$joy_y" "$joy_left_x" "$joy_y" 1400 >/dev/null 2>&1 || true
  adb shell input swipe "$nitro_x" "$nitro_y" "$nitro_x" "$nitro_y" 1600 >/dev/null 2>&1 || true
  adb shell input tap "$kick_x" "$kick_y" >/dev/null 2>&1 || true
  sleep 0.3
  adb shell input swipe "$joy_x" "$joy_y" "$joy_right_x" "$joy_y" 1400 >/dev/null 2>&1 || true
  adb shell input tap "$strike_x" "$strike_y" >/dev/null 2>&1 || true
  adb shell input swipe "$nitro_x" "$nitro_y" "$nitro_x" "$nitro_y" 1200 >/dev/null 2>&1 || true
  # Capture action frame right after nitro + combat burst.
  take_screenshot "06_race_action.png"

  adb shell input swipe "$joy_x" "$joy_y" "$joy_left_x" "$joy_y" 1300 >/dev/null 2>&1 || true
  adb shell input tap "$kick_x" "$kick_y" >/dev/null 2>&1 || true
  adb shell input swipe "$joy_x" "$joy_y" "$joy_right_x" "$joy_y" 1300 >/dev/null 2>&1 || true
  adb shell input swipe "$nitro_x" "$nitro_y" "$nitro_x" "$nitro_y" 1500 >/dev/null 2>&1 || true
  adb shell input tap "$strike_x" "$strike_y" >/dev/null 2>&1 || true
  adb shell input swipe "$joy_x" "$joy_y" "$joy_left_x" "$joy_y" 1200 >/dev/null 2>&1 || true
  adb shell input tap "$kick_x" "$kick_y" >/dev/null 2>&1 || true
  sleep 1.0
  # Capture a later required gameplay frame before stopping the live recording.
  take_screenshot "08_gameplay_frame.png"

  # Stop recording cleanly so MP4 moov atom is finalized.
  stop_screenrecord

  # Capture pause screenshot if Settings screenshot failed earlier, plus keep an extra pause frame optional.
  if [ ! -s "${OUT_DIR}/07_settings_or_pause.png" ]; then
    adb shell input tap "$pause_x" "$pause_y" >/dev/null 2>&1 || true
    sleep 1.0
    take_screenshot "07_settings_or_pause.png"
  fi

  # Collect perf metrics while app is still alive in memory.
  log "Collecting gfxinfo framestats and meminfo..."
  adb shell dumpsys gfxinfo "$PKG" framestats > "${OUT_DIR}/gfxinfo_framestats.txt" 2>&1 || true
  adb shell dumpsys meminfo "$PKG" > "${OUT_DIR}/meminfo.txt" 2>&1 || true

  # Pull recorded gameplay MP4.
  local mp4_local="${OUT_DIR}/apex_rash_gameplay.mp4"
  local video_status="missing"
  local video_bytes=0
  local video_meta="N/A"
  if adb pull "$DEVICE_VIDEO" "$mp4_local" >/dev/null 2>&1 && [ -s "$mp4_local" ]; then
    video_bytes="$(stat -c '%s' "$mp4_local")"
    if [ "$video_bytes" -gt 10240 ]; then
      video_status="ok"
      log "Pulled gameplay video (${video_bytes} bytes)"
    else
      warn "Pulled gameplay video is unexpectedly small (${video_bytes} bytes)."
      video_status="small (${video_bytes} B)"
    fi
  else
    warn "Failed to pull gameplay video from ${DEVICE_VIDEO} (screenrecord may be unsupported on this AVD)."
  fi
  adb shell rm -f "$DEVICE_VIDEO" >/dev/null 2>&1 || true

  # Generate compact preview GIF and 3x2 contact sheet if ffmpeg is installed.
  local gif_status="skipped (ffmpeg not installed)"
  local sheet_status="skipped (ffmpeg not installed)"
  if command -v ffmpeg >/dev/null 2>&1; then
    if [ "$video_status" = "ok" ]; then
      if command -v ffprobe >/dev/null 2>&1; then
        video_meta="$(ffprobe -v error -select_streams v:0 -show_entries stream=width,height,codec_name -show_entries format=duration -of default=noprint_wrappers=1:nokey=0 "$mp4_local" 2>/dev/null | tr '\n' ' ' | xargs || echo 'N/A')"
      fi
      log "Generating gameplay_preview.gif (480px, 8fps, ~10s)..."
      if ffmpeg -y -loglevel error -i "$mp4_local" -t 10 \
        -vf "fps=8,scale=480:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=128[p];[s1][p]paletteuse=dither=bayer" \
        "${OUT_DIR}/gameplay_preview.gif"; then
        gif_status="ok ($(stat -c '%s' "${OUT_DIR}/gameplay_preview.gif") B)"
      else
        warn "ffmpeg failed to generate gameplay_preview.gif"
        gif_status="failed"
      fi
    else
      gif_status="skipped (no valid mp4)"
    fi

    local sheet_inputs=()
    local f
    for f in 01_home.png 02_garage.png 03_tracks.png 04_race_countdown.png 05_race_active.png 06_race_action.png; do
      if [ -s "${OUT_DIR}/${f}" ]; then
        sheet_inputs+=("${OUT_DIR}/${f}")
      fi
    done

    if [ "${#sheet_inputs[@]}" -eq 6 ]; then
      log "Generating 3x2 contact_sheet.png..."
      if ffmpeg -y -loglevel error \
        -i "${sheet_inputs[0]}" \
        -i "${sheet_inputs[1]}" \
        -i "${sheet_inputs[2]}" \
        -i "${sheet_inputs[3]}" \
        -i "${sheet_inputs[4]}" \
        -i "${sheet_inputs[5]}" \
        -filter_complex "\
[0:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v0];\
[1:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v1];\
[2:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v2];\
[3:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v3];\
[4:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v4];\
[5:v]scale=360:800:force_original_aspect_ratio=decrease,pad=360:800:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v5];\
[v0][v1][v2][v3][v4][v5]xstack=inputs=6:layout=0_0|w0_0|w0+w1_0|0_h0|w0_h0|w0+w1_h0[out]" \
        -map "[out]" -frames:v 1 "${OUT_DIR}/contact_sheet.png"; then
        sheet_status="ok ($(stat -c '%s' "${OUT_DIR}/contact_sheet.png") B)"
      else
        warn "ffmpeg failed to generate contact_sheet.png"
        sheet_status="failed"
      fi
    else
      sheet_status="skipped (${#sheet_inputs[@]}/6 screenshots present)"
    fi
  fi

  # Stop logcat and inspect for fatal crashes / ANRs belonging to our package.
  if [ -n "$LOGCAT_PID" ] && kill -0 "$LOGCAT_PID" 2>/dev/null; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
    LOGCAT_PID=""
  fi
  adb logcat -d -v time > "${OUT_DIR}/logcat_full.txt" 2>&1 || true

  local crash_found=0
  if python3 - "${OUT_DIR}/logcat_full.txt" "${OUT_DIR}/crash_errors.txt" "$PKG" <<'PY'
import re
import sys

log_path, out_path, pkg = sys.argv[1], sys.argv[2], sys.argv[3]
text = open(log_path, "r", encoding="utf-8", errors="replace").read().splitlines()
hits = []
capture_ctx = 0
fatal_rx = re.compile(r"(FATAL EXCEPTION|Fatal signal|ANR in |AndroidRuntime:.*Process:\s*" + re.escape(pkg) + r")")
pkg_rx = re.compile(re.escape(pkg))

for i, line in enumerate(text):
    if fatal_rx.search(line):
        # Record context if the crash relates to our package (or within the next 6 lines).
        window = "\n".join(text[i : i + 8])
        if pkg_rx.search(window) or "FATAL EXCEPTION" in line:
            if pkg_rx.search(window):
                hits.append(f"--- line {i+1} ---")
                capture_ctx = 25
    if capture_ctx > 0:
        hits.append(line)
        capture_ctx -= 1

with open(out_path, "w", encoding="utf-8") as fh:
    if hits:
        fh.write("\n".join(hits) + "\n")

sys.exit(1 if hits else 0)
PY
  then
    crash_found=0
  else
    crash_found=1
  fi

  # Build media_perf_summary.md with parsed gfxinfo + meminfo + artifact inventory.
  python3 - "$OUT_DIR" "$API_LEVEL" "${SCREEN_W}x${SCREEN_H}" "$apk_mb" "$launch_state" "$total_time_ms" "$wait_time_ms" "$video_status" "$video_bytes" "$video_meta" "$gif_status" "$sheet_status" "$crash_found" <<'PY'
import os
import re
import sys

(
    out_dir,
    api_level,
    screen_res,
    apk_mb,
    launch_state,
    total_ms,
    wait_ms,
    video_status,
    video_bytes,
    video_meta,
    gif_status,
    sheet_status,
    crash_found,
) = sys.argv[1:14]

def read_text(name):
    p = os.path.join(out_dir, name)
    if not os.path.isfile(p):
        return ""
    return open(p, "r", encoding="utf-8", errors="replace").read()

gfx = read_text("gfxinfo_framestats.txt")
mem = read_text("meminfo.txt")

def grab(pattern, text, default="N/A"):
    m = re.search(pattern, text)
    return m.group(1).strip() if m else default

frames_total = grab(r"Total frames rendered:\s*(\d+)", gfx)
frames_janky = grab(r"Janky frames:\s*([^\n]+)", gfx)
p50 = grab(r"50th percentile:\s*(\S+)", gfx)
p90 = grab(r"90th percentile:\s*(\S+)", gfx)
p95 = grab(r"95th percentile:\s*(\S+)", gfx)
p99 = grab(r"99th percentile:\s*(\S+)", gfx)
total_pss = grab(r"TOTAL PSS:\s*(\d+)", mem)
if total_pss == "N/A":
    total_pss = grab(r"TOTAL\s+(\d+)\s+\d+", mem)
pss_str = f"{int(total_pss) / 1024:.1f} MB ({total_pss} KB)" if total_pss.isdigit() else total_pss

shots = [
    "01_home.png",
    "02_garage.png",
    "03_tracks.png",
    "04_race_countdown.png",
    "05_race_active.png",
    "06_race_action.png",
    "07_settings_or_pause.png",
    "08_gameplay_frame.png",
]

lines = [
    f"## Emulator Media & Performance Report (API {api_level})",
    "",
    f"- **Display:** `{screen_res}`",
    f"- **Debug APK size:** `{apk_mb} MB`",
    f"- **Cold start (`am start -W`):** LaunchState=`{launch_state}`, TotalTime=`{total_ms} ms`, WaitTime=`{wait_ms} ms`",
    f"- **Frames rendered / Janky:** `{frames_total}` / `{frames_janky}`",
    f"- **Frame time percentiles:** p50=`{p50}`, p90=`{p90}`, p95=`{p95}`, p99=`{p99}`",
    f"- **Memory (`TOTAL PSS`):** `{pss_str}`",
    f"- **Crash / ANR check:** {'❌ FATAL CRASH / ANR DETECTED (see `crash_errors.txt`)' if crash_found == '1' else '✅ Zero fatal crashes or ANRs detected'}",
    "",
    "### Captured Screenshots",
    "",
    "| File | Status | Size |",
    "| --- | --- | ---: |",
]

for name in shots:
    p = os.path.join(out_dir, name)
    if os.path.isfile(p) and os.path.getsize(p) > 0:
        sz = os.path.getsize(p)
        lines.append(f"| `{name}` | ✅ Captured | {sz / 1024:.1f} KB |")
    else:
        lines.append(f"| `{name}` | ⚠️ Missing | 0 KB |")

vb = int(video_bytes) if video_bytes.isdigit() else 0
lines.extend([
    "",
    "### Gameplay Video & Previews",
    "",
    f"- **`apex_rash_gameplay.mp4`:** `{video_status}` ({vb / 1048576:.2f} MB) — `{video_meta}`",
    f"- **`gameplay_preview.gif`:** `{gif_status}`",
    f"- **`contact_sheet.png`:** `{sheet_status}`",
    "",
])

if crash_found == "1":
    excerpt = read_text("crash_errors.txt").splitlines()[:40]
    lines.extend(["### Crash Excerpt", "", "```text", *excerpt, "```", ""])

summary_file = os.path.join(out_dir, "media_perf_summary.md")
content = "\n".join(lines) + "\n"
with open(summary_file, "w", encoding="utf-8") as fh:
    fh.write(content)
print(content)
PY

  # Validate every required screenshot with the same RGB/RGBA-aware visual checker
  # used for the bounded home-screen rescreens above.
  if ! python3 "$PNG_CHECKER_FILE" --all "$OUT_DIR"; then
    echo "::error::Emulator screenshot validation failed; see validation details above." >&2
    return 1
  fi

  if [ "$crash_found" -eq 1 ]; then
    echo "::error::Fatal crash or ANR detected for ${PKG}; see ${OUT_DIR}/crash_errors.txt" >&2
    return 1
  fi

  log "Media capture completed cleanly into ${OUT_DIR}/"
}

main "$@"
