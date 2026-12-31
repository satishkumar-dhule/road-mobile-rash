#!/usr/bin/env bash
set -euo pipefail

# End-to-end CLI automation for the Unity 6 URP client (unity/).
# Covers: environment checks, Unity CLI MCP setup, GitHub Actions secret upload,
# batchmode catalog/tier/PAD/scene bootstrap, EditMode/PlayMode tests, APK/AAB builds,
# adb thermal/memory soak capture, and the local anti-slop/quality/perf/security harness.
#
# Usage: ./scripts/unity-cli.sh <command> [options]

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
UNITY_PROJECT="$REPO_ROOT/unity"
LOG_DIR="$UNITY_PROJECT/Logs"
DEFAULT_REPO="satishkumar-dhule/road-mobile-rash"
DEFAULT_ANDROID_PKG="com.satishkumardhule.signaltrap"
UNITY_VERSION="$(awk '/^m_EditorVersion:/ {print $2; exit}' "$UNITY_PROJECT/ProjectSettings/ProjectVersion.txt" 2>/dev/null || echo "6000.0.32f1")"

usage() {
  cat <<EOF
Usage: ./scripts/unity-cli.sh <command> [options]

Commands:
  doctor                        Check Unity ${UNITY_VERSION}, Unity CLI, gh, git-lfs, dotnet, python3, adb & secret names
  setup-mcp [--write-config]    Verify Unity CLI auth, install Pipeline package, optionally merge Antigravity mcp_config.json
  secrets [options]             Securely upload Unity GameCI secrets to GitHub Actions via 'gh secret set'
                                Options: --repo <owner/repo> --ulf <path> --with-android-keystore --dry-run
  bootstrap [--dry-run]         Run ImportAll -> GenerateQualityTiers -> SetupPadGroups -> BuildVerticalSliceScenes
  test [editmode|playmode|all]  Run Unity Test Runner in batchmode and print XML summary (--dry-run supported)
  build [apk|aab]               Build Android ARM64 IL2CPP debug APK or release AAB (--out <path>, --dry-run)
  soak [seconds]                Run adb meminfo/gfxinfo/thermal capture (default: 1200s, --pkg <id>, --dry-run)
  harness                       Run ./scripts/check.sh strict (anti-slop, quality, perf, security, Core compile)
  all [options]                 Run doctor -> harness -> bootstrap -> test all -> build apk
                                Options: --aab  --skip-build  --dry-run

Environment overrides:
  UNITY_EDITOR                  Explicit path to Unity Editor executable
  ANDROID_KEYSTORE_BASE64 / ANDROID_KEYSTORE_PASS / ANDROID_KEYALIAS_NAME / ANDROID_KEYALIAS_PASS
EOF
}

log()  { printf '[unity-cli] %s\n' "$*"; }
warn() { printf '[unity-cli] WARN: %s\n' "$*" >&2; }
die()  { printf '[unity-cli] ERROR: %s\n' "$*" >&2; exit 1; }

detect_repo() {
  local repo="${1:-}"
  if [ -n "$repo" ]; then
    printf '%s\n' "$repo"
    return 0
  fi
  if command -v gh >/dev/null 2>&1; then
    repo="$(gh repo view --json nameWithOwner --jq .nameWithOwner 2>/dev/null || true)"
    if [ -n "$repo" ]; then
      printf '%s\n' "$repo"
      return 0
    fi
  fi
  printf '%s\n' "$DEFAULT_REPO"
}

detect_unity_editor() {
  if [ -n "${UNITY_EDITOR:-}" ] && [ -x "$UNITY_EDITOR" ]; then
    printf '%s\n' "$UNITY_EDITOR"
    return 0
  fi
  local candidates=(
    "/Applications/Unity/Hub/Editor/${UNITY_VERSION}/Unity.app/Contents/MacOS/Unity"
    "$HOME/Unity/Hub/Editor/${UNITY_VERSION}/Editor/Unity"
    "/opt/unity/Editor/${UNITY_VERSION}/Editor/Unity"
    "/mnt/c/Program Files/Unity/Hub/Editor/${UNITY_VERSION}/Editor/Unity.exe"
  )
  local path
  for path in "${candidates[@]}"; do
    if [ -x "$path" ]; then
      printf '%s\n' "$path"
      return 0
    fi
  done
  if command -v unity-editor >/dev/null 2>&1; then
    command -v unity-editor
    return 0
  fi
  return 1
}

detect_default_ulf() {
  local candidates=(
    "$HOME/.local/share/unity3d/Unity/Unity_lic.ulf"
    "/Library/Application Support/Unity/Unity_lic.ulf"
    "/mnt/c/ProgramData/Unity/Unity_lic.ulf"
  )
  local path
  for path in "${candidates[@]}"; do
    if [ -f "$path" ]; then
      printf '%s\n' "$path"
      return 0
    fi
  done
  return 1
}

run_unity_method() {
  local method="$1"
  local label="$2"
  local dry_run="$3"
  local log_file="$LOG_DIR/cli_${label}.log"

  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Unity -batchmode -nographics -quit -projectPath \"$UNITY_PROJECT\" -executeMethod \"$method\" -logFile \"$log_file\""
    return 0
  fi

  local editor
  editor="$(detect_unity_editor)" || die "Unity ${UNITY_VERSION} Editor not found. Install it via Unity Hub or set UNITY_EDITOR=/path/to/Unity."
  mkdir -p "$LOG_DIR"
  log "Running ${method} (log: ${log_file#$REPO_ROOT/})..."
  if ! "$editor" \
    -batchmode -nographics -quit \
    -projectPath "$UNITY_PROJECT" \
    -executeMethod "$method" \
    -logFile "$log_file"; then
    warn "Failed step '${label}'. Last 40 log lines:"
    tail -n 40 "$log_file" >&2 || true
    exit 1
  fi
  log "OK: ${label}"
}

cmd_doctor() {
  log "Repository: $REPO_ROOT"
  log "Target Unity version: $UNITY_VERSION"
  local editor
  if editor="$(detect_unity_editor)"; then
    log "  [OK] Unity Editor: $editor"
  else
    log "  [MISSING] Unity ${UNITY_VERSION} Editor (install via Unity Hub or export UNITY_EDITOR)"
  fi

  local tool
  for tool in unity git git-lfs python3 dotnet gh adb; do
    if command -v "$tool" >/dev/null 2>&1; then
      log "  [OK] $tool: $(command -v "$tool")"
    else
      log "  [MISSING] $tool"
    fi
  done

  if command -v git-lfs >/dev/null 2>&1; then
    if git -C "$REPO_ROOT" lfs env >/dev/null 2>&1; then
      log "  [OK] Git LFS initialized"
    else
      log "  [WARN] Git LFS installed but not initialized (run: git lfs install)"
    fi
  fi

  local ulf
  if ulf="$(detect_default_ulf)"; then
    log "  [OK] Default Unity license file found: $ulf"
  else
    log "  [INFO] No local Unity_lic.ulf found in default paths"
  fi

  if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
    local repo
    repo="$(detect_repo "")"
    log "  [OK] gh authenticated; repo secret names in ${repo}:"
    local secrets_out
    secrets_out="$(gh secret list -R "$repo" --json name --jq '.[].name' 2>/dev/null || true)"
    if [ -n "$secrets_out" ]; then
      printf '%s\n' "$secrets_out" | sed 's/^/       - /'
    else
      log "       (none configured yet)"
    fi
  else
    log "  [INFO] gh not authenticated (run: gh auth login)"
  fi
}

cmd_setup_mcp() {
  local write_config="false"
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      --write-config) write_config="true" ;;
      --dry-run) dry_run="true" ;;
      *) die "Unknown setup-mcp option: $1" ;;
    esac
    shift
  done

  if [ "$dry_run" = "false" ] && ! command -v unity >/dev/null 2>&1; then
    cat >&2 <<'EOF'
[unity-cli] ERROR: Official Unity CLI ('unity') not found.
Install it from Unity's official installer / package manager:
  - macOS:   brew install --cask unity-cli
  - Windows: winget install Unity.CLI
  - Docs:    https://unity.com/features/ai
Then re-run: ./scripts/unity-cli.sh setup-mcp --write-config
EOF
    exit 1
  fi

  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Would check 'unity auth status' (or prompt 'unity auth login')"
    log "[dry-run] Would run 'unity pipeline install' inside $UNITY_PROJECT"
    log "[dry-run] Would run 'unity pipeline editors'"
  else
    if ! unity auth status >/dev/null 2>&1; then
      log "Unity CLI not signed in. Launching interactive sign-in..."
      unity auth login
    fi
    log "Installing Unity Pipeline package into $UNITY_PROJECT..."
    (cd "$UNITY_PROJECT" && unity pipeline install && unity pipeline editors)
  fi

  local cfg_path="$HOME/.gemini/config/mcp_config.json"
  if [ "$write_config" = "true" ]; then
    if [ "$dry_run" = "true" ]; then
      log "[dry-run] Would merge mcpServers.unity into $cfg_path"
      return 0
    fi
    python3 - "$cfg_path" <<'PY'
import json
import pathlib
import sys

cfg_path = pathlib.Path(sys.argv[1])
cfg_path.parent.mkdir(parents=True, exist_ok=True)
data = {}
if cfg_path.is_file():
    raw = cfg_path.read_text(encoding="utf-8").strip()
    if raw:
        data = json.loads(raw)
servers = data.setdefault("mcpServers", {})
servers["unity"] = {"command": "unity", "args": ["mcp"]}
cfg_path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
print(f"[unity-cli] Updated {cfg_path} with mcpServers.unity -> 'unity mcp'")
PY
  else
    log "To register Unity MCP with Antigravity Desktop, run:"
    log "  ./scripts/unity-cli.sh setup-mcp --write-config"
    log "Or merge into $cfg_path:"
    cat <<'EOF'
  {
    "mcpServers": {
      "unity": { "command": "unity", "args": ["mcp"] }
    }
  }
EOF
  fi
}

cmd_secrets() {
  local repo=""
  local ulf_path=""
  local with_keystore="false"
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      --repo) shift; [ $# -gt 0 ] || die "--repo requires owner/repo"; repo="$1" ;;
      --ulf) shift; [ $# -gt 0 ] || die "--ulf requires a file path"; ulf_path="$1" ;;
      --with-android-keystore) with_keystore="true" ;;
      --dry-run) dry_run="true" ;;
      *) die "Unknown secrets option: $1" ;;
    esac
    shift
  done

  repo="$(detect_repo "$repo")"
  if [ -z "$ulf_path" ]; then
    ulf_path="$(detect_default_ulf || true)"
  fi

  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Target repo: $repo"
    log "[dry-run] Would set UNITY_LICENSE from: ${ulf_path:-<prompt path to .ulf file>}"
    log "[dry-run] Would prompt interactively for UNITY_EMAIL and UNITY_PASSWORD (hidden input)"
    if [ "$with_keystore" = "true" ]; then
      log "[dry-run] Would also upload ANDROID_KEYSTORE_NAME, ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASS, ANDROID_KEYALIAS_NAME, ANDROID_KEYALIAS_PASS"
    fi
    return 0
  fi

  command -v gh >/dev/null 2>&1 || die "'gh' CLI is required. Install GitHub CLI first."
  gh auth status >/dev/null 2>&1 || die "Not logged into GitHub CLI. Run: gh auth login"

  if [ -z "$ulf_path" ]; then
    read -r -p "Path to Unity .ulf license file: " ulf_path
  fi
  [ -f "$ulf_path" ] || die "Unity license file not found: $ulf_path (see https://game.ci/docs/github/activation/)"

  local email password
  read -r -p "UNITY_EMAIL: " email
  [ -n "$email" ] || die "UNITY_EMAIL cannot be empty."
  read -r -s -p "UNITY_PASSWORD (hidden): " password
  printf '\n'
  [ -n "$password" ] || die "UNITY_PASSWORD cannot be empty."

  gh secret set UNITY_LICENSE -R "$repo" < "$ulf_path"
  printf '%s' "$email" | gh secret set UNITY_EMAIL -R "$repo"
  printf '%s' "$password" | gh secret set UNITY_PASSWORD -R "$repo"
  unset password
  log "Uploaded UNITY_LICENSE, UNITY_EMAIL, and UNITY_PASSWORD to ${repo}."

  if [ "$with_keystore" = "true" ]; then
    local ks_path ks_name ks_pass alias_name alias_pass
    read -r -p "Path to Android release keystore (.jks/.keystore): " ks_path
    [ -f "$ks_path" ] || die "Keystore file not found: $ks_path"
    ks_name="$(basename "$ks_path")"
    read -r -s -p "ANDROID_KEYSTORE_PASS (hidden): " ks_pass; printf '\n'
    read -r -p "ANDROID_KEYALIAS_NAME: " alias_name
    read -r -s -p "ANDROID_KEYALIAS_PASS (hidden): " alias_pass; printf '\n'

    printf '%s' "$ks_name" | gh secret set ANDROID_KEYSTORE_NAME -R "$repo"
    base64 < "$ks_path" | tr -d '\r\n' | gh secret set ANDROID_KEYSTORE_BASE64 -R "$repo"
    printf '%s' "$ks_pass" | gh secret set ANDROID_KEYSTORE_PASS -R "$repo"
    printf '%s' "$alias_name" | gh secret set ANDROID_KEYALIAS_NAME -R "$repo"
    printf '%s' "$alias_pass" | gh secret set ANDROID_KEYALIAS_PASS -R "$repo"
    unset ks_pass alias_pass
    log "Uploaded Android signing secrets to ${repo}."
  fi
}

cmd_bootstrap() {
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      --dry-run) dry_run="true" ;;
      *) die "Unknown bootstrap option: $1" ;;
    esac
    shift
  done

  run_unity_method "SignalTrap.Editor.CatalogJsonImporter.ImportAll" "import_catalogs" "$dry_run"
  run_unity_method "SignalTrap.Editor.QualityTierAssetGenerator.GenerateQualityTiers" "quality_tiers" "$dry_run"
  run_unity_method "SignalTrap.Editor.AddressablesSetupTool.SetupPadGroups" "addressables_pad" "$dry_run"
  run_unity_method "SignalTrap.Editor.VerticalSliceSceneBuilder.BuildVerticalSliceScenes" "build_scenes" "$dry_run"
}

run_unity_tests() {
  local platform="$1"
  local dry_run="$2"
  local lower
  lower="$(printf '%s' "$platform" | tr '[:upper:]' '[:lower:]')"
  local results_xml="$LOG_DIR/${lower}-results.xml"
  local log_file="$LOG_DIR/cli_test_${lower}.log"

  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Unity -batchmode -nographics -runTests -testPlatform ${platform} -projectPath \"$UNITY_PROJECT\" -testResults \"$results_xml\" -logFile \"$log_file\""
    return 0
  fi

  local editor
  editor="$(detect_unity_editor)" || die "Unity ${UNITY_VERSION} Editor not found. Set UNITY_EDITOR=/path/to/Unity."
  mkdir -p "$LOG_DIR"
  log "Running ${platform} tests..."
  set +e
  "$editor" \
    -batchmode -nographics \
    -runTests \
    -testPlatform "$platform" \
    -projectPath "$UNITY_PROJECT" \
    -testResults "$results_xml" \
    -logFile "$log_file"
  local status=$?
  set -e

  if [ -f "$results_xml" ]; then
    python3 - "$results_xml" <<'PY'
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
total = root.attrib.get("total", "?")
passed = root.attrib.get("passed", "?")
failed = root.attrib.get("failed", "?")
skipped = root.attrib.get("skipped", "?")
print(f"[unity-cli] Test summary ({sys.argv[1]}): total={total} passed={passed} failed={failed} skipped={skipped}")
PY
  else
    warn "No results XML written at $results_xml. Tail of log:"
    tail -n 40 "$log_file" >&2 || true
  fi
  return "$status"
}

cmd_test() {
  local mode="all"
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      editmode|playmode|all) mode="$1" ;;
      --dry-run) dry_run="true" ;;
      *) die "Unknown test option: $1 (expected editmode|playmode|all|--dry-run)" ;;
    esac
    shift
  done

  case "$mode" in
    editmode) run_unity_tests "EditMode" "$dry_run" ;;
    playmode) run_unity_tests "PlayMode" "$dry_run" ;;
    all)
      run_unity_tests "EditMode" "$dry_run"
      run_unity_tests "PlayMode" "$dry_run"
      ;;
  esac
}

cmd_build() {
  local target="apk"
  local out_path=""
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      apk|aab) target="$1" ;;
      --out) shift; [ $# -gt 0 ] || die "--out requires a path"; out_path="$1" ;;
      --dry-run) dry_run="true" ;;
      *) die "Unknown build option: $1 (expected apk|aab|--out|--dry-run)" ;;
    esac
    shift
  done

  local method label default_out
  if [ "$target" = "aab" ]; then
    method="SignalTrap.Editor.AndroidBuildPipeline.BuildAndroidAab"
    label="build_aab"
    default_out="$UNITY_PROJECT/Builds/Android/SignalTrap.aab"
  else
    method="SignalTrap.Editor.AndroidBuildPipeline.BuildAndroidDebugApk"
    label="build_apk"
    default_out="$UNITY_PROJECT/Builds/Android/SignalTrap-Debug.apk"
  fi
  out_path="${out_path:-$default_out}"

  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Unity -batchmode -nographics -quit -projectPath \"$UNITY_PROJECT\" -buildTarget Android -executeMethod \"$method\" -customBuildPath \"$out_path\""
    return 0
  fi

  local editor
  editor="$(detect_unity_editor)" || die "Unity ${UNITY_VERSION} Editor not found. Set UNITY_EDITOR=/path/to/Unity."
  mkdir -p "$LOG_DIR" "$(dirname "$out_path")"
  local log_file="$LOG_DIR/cli_${label}.log"
  log "Building Android ${target^^} -> $out_path"
  if ! "$editor" \
    -batchmode -nographics -quit \
    -projectPath "$UNITY_PROJECT" \
    -buildTarget Android \
    -executeMethod "$method" \
    -customBuildPath "$out_path" \
    -logFile "$log_file"; then
    warn "Android ${target^^} build failed. Last 40 log lines:"
    tail -n 40 "$log_file" >&2 || true
    exit 1
  fi
  log "OK: Built $out_path"
}

cmd_soak() {
  local duration="1200"
  local pkg="$DEFAULT_ANDROID_PKG"
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      --pkg) shift; [ $# -gt 0 ] || die "--pkg requires an applicationId"; pkg="$1" ;;
      --dry-run) dry_run="true" ;;
      [0-9]*) duration="$1" ;;
      *) die "Unknown soak option: $1" ;;
    esac
    shift
  done

  local report="$LOG_DIR/soak_report.txt"
  if [ "$dry_run" = "true" ]; then
    log "[dry-run] Would launch '$pkg' via adb monkey and sample meminfo/gfxinfo/thermalservice for ${duration}s -> $report"
    return 0
  fi

  command -v adb >/dev/null 2>&1 || die "'adb' not found. Install Android platform-tools."
  adb get-state >/dev/null 2>&1 || die "No connected Android device detected by adb."
  mkdir -p "$LOG_DIR"

  log "Starting ${duration}s soak capture for ${pkg} -> ${report#$REPO_ROOT/}"
  adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null
  : > "$report"
  local elapsed=0
  local interval=60
  while [ "$elapsed" -le "$duration" ]; do
    {
      printf '=== t=%ss (%s) ===\n' "$elapsed" "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
      adb shell dumpsys meminfo "$pkg" | grep -E "TOTAL PSS:|TOTAL:" | head -n 4 || true
      adb shell dumpsys gfxinfo "$pkg" | grep -E "Total frames rendered:|Janky frames:|90th percentile:|99th percentile:" | head -n 6 || true
      adb shell dumpsys thermalservice | grep -E "Thermal Status:|mValue=" | head -n 6 || true
    } >> "$report"
    if [ "$elapsed" -ge "$duration" ]; then
      break
    fi
    sleep "$interval"
    elapsed=$((elapsed + interval))
  done
  log "Soak capture complete: $report"
}

cmd_harness() {
  "$SCRIPT_DIR/check.sh" strict
}

cmd_all() {
  local build_target="apk"
  local skip_build="false"
  local dry_run="false"
  while [ $# -gt 0 ]; do
    case "$1" in
      --aab) build_target="aab" ;;
      --skip-build) skip_build="true" ;;
      --dry-run) dry_run="true" ;;
      *) die "Unknown 'all' option: $1" ;;
    esac
    shift
  done

  local dry_args=()
  if [ "$dry_run" = "true" ]; then
    dry_args+=("--dry-run")
  fi

  cmd_doctor
  cmd_harness
  cmd_bootstrap "${dry_args[@]}"
  cmd_test all "${dry_args[@]}"
  if [ "$skip_build" = "false" ]; then
    cmd_build "$build_target" "${dry_args[@]}"
  fi
  log "Pipeline finished."
}

main() {
  if [ $# -eq 0 ]; then
    usage
    exit 0
  fi
  local cmd="$1"
  shift
  case "$cmd" in
    doctor) cmd_doctor "$@" ;;
    setup-mcp) cmd_setup_mcp "$@" ;;
    secrets) cmd_secrets "$@" ;;
    bootstrap) cmd_bootstrap "$@" ;;
    test) cmd_test "$@" ;;
    build) cmd_build "$@" ;;
    soak) cmd_soak "$@" ;;
    harness) cmd_harness "$@" ;;
    all) cmd_all "$@" ;;
    help|-h|--help) usage ;;
    *) usage >&2; die "Unknown command: $cmd" ;;
  esac
}

main "$@"
