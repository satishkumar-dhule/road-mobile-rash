#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(git rev-parse --show-toplevel)"
command -v python3 >/dev/null 2>&1 || {
  echo "ERROR: python3 is required for repository harness hooks." >&2
  exit 1
}

chmod +x \
  "$REPO_ROOT/.githooks/pre-commit" \
  "$REPO_ROOT/.githooks/pre-push" \
  "$REPO_ROOT/.github/scripts/verify_harness.py" \
  "$REPO_ROOT/scripts/check.sh"

git -C "$REPO_ROOT" config core.hooksPath .githooks
echo "Installed git hooks from .githooks/ (core.hooksPath=.githooks)."
