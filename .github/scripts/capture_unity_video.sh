#!/usr/bin/env bash
set -euo pipefail

# Captures screenshots, MP4 gameplay video, preview GIF, 2x2 contact sheet,
# and crash/Unity-log summary from the Unity 6 x86_64 emulator APK on CI.

APK_PATH="${APK_PATH:-unity-builds-emulator/Android/SignalTrap-Emulator.apk}"
OUT_DIR="${OUT_DIR:-unity-media-output}"
VIDEO_TIME_LIMIT="${VIDEO_TIME_LIMIT:-25}"
VIDEO_SIZE="${VIDEO_SIZE:-1280x720}"
VIDEO_BITRATE="${VIDEO_BITRATE:-3000000}"
BOOT_TIMEOUT_SEC="${BOOT_TIMEOUT_SEC:-150}"
DEVICE_VIDEO="/sdcard/signal_trap_unity_gameplay.mp4"
PKG="${PKG:-}"

REC_HOST_PID=""
REC_ACTIVE=0
LOGCAT_PID=""
CLEANED_UP=0

log()  { printf '[unity-video] %s\n' "$*"; }
warn() { printf '::warning::%s\n' "$*" >&2; printf '[unity-video][WARN] %s\n' "$*" >&2; }

stop_screenrecord() {
  if [ "$REC_ACTIVE" -eq 1 ]; then
    log "Stopping screenrecord cleanly (SIGINT for MP4 moov finalization)..."
    adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
    if [ -n "$REC_HOST_PID" ]; then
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
  adb shell rm -f "$DEVICE_VIDEO" >/dev/null 2>&1 || true
  if [ -n "$PKG" ]; then
    adb uninstall "$PKG" >/dev/null 2>&1 || true
  fi
}

trap cleanup EXIT INT TERM

wait_for_boot() {
  log "Waiting for emulator boot..."
  adb wait-for-device
  local elapsed=0
  while [ "$elapsed" -lt "$BOOT_TIMEOUT_SEC" ]; do
    local boot_done
    boot_done="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' | xargs || true)"
    if [ "$boot_done" = "1" ]; then
      log "Emulator boot complete (${elapsed}s)."
      return 0
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done
  echo "::error::Emulator failed to boot within ${BOOT_TIMEOUT_SEC}s." >&2
  return 1
}

resolve_apk_package() {
  local apk="$1"
  if [ -n "$PKG" ]; then
    return 0
  fi
  local aapt_bin=""
  if command -v aapt2 >/dev/null 2>&1; then
    aapt_bin="aapt2"
  elif command -v aapt >/dev/null 2>&1; then
    aapt_bin="aapt"
  elif [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/build-tools" ]; then
    aapt_bin="$(find "$ANDROID_HOME/build-tools" -maxdepth 2 -type f \( -name aapt2 -o -name aapt \) | sort | tail -n 1 || true)"
  fi
  if [ -n "$aapt_bin" ]; then
    PKG="$("$aapt_bin" dump badging "$apk" 2>/dev/null | awk -F"'" '/package: name=/{print $2; exit}' || true)"
  fi
  PKG="${PKG:-com.satishkumardhule.signaltrap}"
  log "Target package: ${PKG}"
}

take_screenshot() {
  local name="$1"
  local dest="${OUT_DIR}/${name}"
  if adb exec-out screencap -p > "$dest" && [ -s "$dest" ]; then
    log "Captured ${name} ($(stat -c '%s' "$dest") bytes)"
  else
    warn "Failed to capture ${name}"
    rm -f "$dest"
  fi
}

main() {
  mkdir -p "$OUT_DIR"

  if [ ! -f "$APK_PATH" ]; then
    APK_PATH="$(find "$(dirname "$(dirname "$APK_PATH")")" -name "*.apk" 2>/dev/null | head -n 1 || true)"
  fi
  [ -n "$APK_PATH" ] && [ -f "$APK_PATH" ] || {
    echo "::error::Unity emulator APK not found." >&2
    exit 1
  }

  wait_for_boot
  resolve_apk_package "$APK_PATH"

  adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
  adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1 || true
  adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1 || true
  adb shell svc power stayon true >/dev/null 2>&1 || true
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

  adb uninstall "$PKG" >/dev/null 2>&1 || true
  log "Installing $APK_PATH..."
  adb install -r -g "$APK_PATH"

  adb logcat -c >/dev/null 2>&1 || true
  adb logcat -v time > "${OUT_DIR}/logcat.txt" 2>&1 &
  LOGCAT_PID=$!

  adb shell rm -f "$DEVICE_VIDEO" >/dev/null 2>&1 || true
  log "Starting screenrecord (${VIDEO_SIZE}, ${VIDEO_BITRATE} bps, max ${VIDEO_TIME_LIMIT}s)..."
  adb shell "screenrecord --time-limit ${VIDEO_TIME_LIMIT} --size ${VIDEO_SIZE} --bit-rate ${VIDEO_BITRATE} ${DEVICE_VIDEO}" >/dev/null 2>&1 &
  REC_HOST_PID=$!
  REC_ACTIVE=1
  sleep 1

  log "Launching ${PKG}..."
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
  sleep 5
  take_screenshot "01_boot.png"

  # Send sample play/tap/drag inputs across landscape and portrait centers.
  adb shell input tap 640 520 >/dev/null 2>&1 || true
  sleep 3
  take_screenshot "02_active.png"

  adb shell input swipe 320 500 200 500 1200 >/dev/null 2>&1 || true
  sleep 2
  adb shell input swipe 320 500 460 500 1200 >/dev/null 2>&1 || true
  sleep 2
  take_screenshot "03_steering.png"

  adb shell input swipe 960 500 960 500 1500 >/dev/null 2>&1 || true
  sleep 2
  take_screenshot "04_action.png"

  stop_screenrecord

  adb shell dumpsys meminfo "$PKG" > "${OUT_DIR}/meminfo.txt" 2>&1 || true
  adb shell dumpsys gfxinfo "$PKG" > "${OUT_DIR}/gfxinfo.txt" 2>&1 || true

  local mp4_local="${OUT_DIR}/unity_gameplay.mp4"
  local video_status="missing"
  local video_bytes=0
  if adb pull "$DEVICE_VIDEO" "$mp4_local" >/dev/null 2>&1 && [ -s "$mp4_local" ]; then
    video_bytes="$(stat -c '%s' "$mp4_local")"
    if [ "$video_bytes" -gt 10240 ]; then
      video_status="ok"
      log "Pulled gameplay video (${video_bytes} bytes)"
    else
      video_status="small (${video_bytes} B)"
    fi
  else
    warn "Failed to pull gameplay MP4 from emulator."
  fi

  local gif_status="skipped"
  local sheet_status="skipped"
  if command -v ffmpeg >/dev/null 2>&1; then
    if [ "$video_status" = "ok" ]; then
      if ffmpeg -y -loglevel error -i "$mp4_local" -t 12 \
        -vf "fps=8,scale=640:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=128[p];[s1][p]paletteuse=dither=bayer" \
        "${OUT_DIR}/unity_gameplay_preview.gif"; then
        gif_status="ok ($(stat -c '%s' "${OUT_DIR}/unity_gameplay_preview.gif") B)"
      else
        gif_status="failed"
      fi
    fi

    local imgs=()
    local f
    for f in 01_boot.png 02_active.png 03_steering.png 04_action.png; do
      [ -s "${OUT_DIR}/${f}" ] && imgs+=("${OUT_DIR}/${f}")
    done
    if [ "${#imgs[@]}" -eq 4 ]; then
      if ffmpeg -y -loglevel error \
        -i "${imgs[0]}" -i "${imgs[1]}" -i "${imgs[2]}" -i "${imgs[3]}" \
        -filter_complex "[0:v]scale=640:360:force_original_aspect_ratio=decrease,pad=640:360:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v0];[1:v]scale=640:360:force_original_aspect_ratio=decrease,pad=640:360:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v1];[2:v]scale=640:360:force_original_aspect_ratio=decrease,pad=640:360:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v2];[3:v]scale=640:360:force_original_aspect_ratio=decrease,pad=640:360:(ow-iw)/2:(oh-ih)/2:color=0x0A0E14[v3];[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|w0_0|0_h0|w0_h0[out]" \
        -map "[out]" -frames:v 1 "${OUT_DIR}/unity_contact_sheet.png"; then
        sheet_status="ok ($(stat -c '%s' "${OUT_DIR}/unity_contact_sheet.png") B)"
      else
        sheet_status="failed"
      fi
    fi
  fi

  if [ -n "$LOGCAT_PID" ] && kill -0 "$LOGCAT_PID" 2>/dev/null; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
    LOGCAT_PID=""
  fi

  python3 - "$OUT_DIR" "$PKG" "$video_status" "$video_bytes" "$gif_status" "$sheet_status" <<'PY'
import os
import re
import sys

out_dir, pkg, v_status, v_bytes, gif_status, sheet_status = sys.argv[1:7]
log_path = os.path.join(out_dir, "logcat.txt")
log_txt = open(log_path, "r", encoding="utf-8", errors="replace").read() if os.path.isfile(log_path) else ""
fatal_hits = len(re.findall(r"(FATAL EXCEPTION|Fatal signal|ANR in )", log_txt))
unity_errors = len(re.findall(r"\bE[/\s]+Unity\b", log_txt))
vb = int(v_bytes) if v_bytes.isdigit() else 0

lines = [
    "## Unity 6 Cloud Gameplay Video Report",
    "",
    f"- **Package:** `{pkg}` (x86_64 / OpenGLES3 SwiftShader emulator capture)",
    f"- **`unity_gameplay.mp4`:** `{v_status}` ({vb / 1048576:.2f} MB)",
    f"- **`unity_gameplay_preview.gif`:** `{gif_status}`",
    f"- **`unity_contact_sheet.png`:** `{sheet_status}`",
    f"- **Fatal/ANR markers in logcat:** `{fatal_hits}` | **Unity Error lines:** `{unity_errors}`",
    "",
    "> Note: Software SwiftShader rendering on CI runners verifies boot/flow/video capture, not real-device 60 FPS Vulkan reflections or thermal performance (`EXT-05`).",
    "",
]
summary_md = "\n".join(lines) + "\n"
with open(os.path.join(out_dir, "unity_media_summary.md"), "w", encoding="utf-8") as fh:
    fh.write(summary_md)
print(summary_md)
PY
}

main "$@"
