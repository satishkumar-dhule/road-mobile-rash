#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="${1:-all}"

case "$MODE" in
  fast)
    python3 "$REPO_ROOT/.github/scripts/verify_harness.py" --root "$REPO_ROOT" --changed-only --strict
    ;;
  self-test)
    python3 -m unittest discover -s "$REPO_ROOT/.github/scripts" -p "test_*.py" -v
    ;;
  core)
    python3 "$REPO_ROOT/.github/scripts/verify_harness.py" --root "$REPO_ROOT" --scope unity --with-dotnet
    ;;
  all)
    python3 -m unittest discover -s "$REPO_ROOT/.github/scripts" -p "test_*.py" -v
    EXTRA_ARGS=()
    if command -v dotnet >/dev/null 2>&1; then
      EXTRA_ARGS+=("--with-dotnet")
    fi
    python3 "$REPO_ROOT/.github/scripts/verify_harness.py" --root "$REPO_ROOT" "${EXTRA_ARGS[@]}"
    ;;
  strict)
    python3 -m unittest discover -s "$REPO_ROOT/.github/scripts" -p "test_*.py" -v
    EXTRA_ARGS=()
    if command -v dotnet >/dev/null 2>&1; then
      EXTRA_ARGS+=("--with-dotnet")
    fi
    python3 "$REPO_ROOT/.github/scripts/verify_harness.py" --root "$REPO_ROOT" --strict "${EXTRA_ARGS[@]}"
    ;;
  *)
    echo "Usage: $0 [all|strict|fast|core|self-test]" >&2
    exit 2
    ;;
esac
