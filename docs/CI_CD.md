# CI/CD Guide

This document describes the automated CI/CD, hygiene, security, asset optimization, and Google Play release pipelines for **Apex Rash** (`com.satishkumardhule.apexrash`).

> **Stack baseline:** Gradle `9.3.1` · AGP `9.1.1` · Kotlin `2.4.21` · `compileSdk 37` · `targetSdk 36` · `minSdk 24` · Robolectric `4.16.1` · Pure Kotlin/Compose Option A 2.5D Canvas (R8 minification and resource shrinking enabled for `release`).

---

## Pipeline Architecture

```mermaid
flowchart TD
  PR["Pull Request to main"] --> PRChecks["pr-checks.yml\n(Title, Secrets, Binary Guard)"]
  PR --> Hygiene["static-hygiene.yml\n(check_repo_hygiene.py, YAML, actionlint)"]
  PR --> AndroidCI["android-ci.yml\n(Unit Tests, Lint, Unsigned AAB/APK)"]
  PR --> Security["security-scan.yml\n(Wrapper Check, gitleaks, Trivy, Audit)"]

  Push["Push to main / feature / fix branches"] --> Hygiene
  Push --> AndroidCI
  PushMain["Push to main"] --> Security

  Schedule["Scheduled Cron (UTC)"] --> Nightly["nightly-emulator.yml\n(Mon & Thu 03:00 — API 26 & 34)"]
  Schedule --> Security
  Schedule --> Dependabot["dependabot.yml\n(Mon — Gradle & GitHub Actions PRs)"]

  Manual["Manual workflow_dispatch"] --> WebP["asset-webp-optimizer.yml\n(cwebp + Resize + Optional PR)"]
  Manual --> ReleaseCD["release-cd.yml\n(Signed Build, Play Promotion)"]
  Tag["Git Tag v*.*.*"] --> ReleaseCD

  ReleaseCD --> GHRel["GitHub Release\n(AAB, APK, mapping.txt, SHA256SUMS.txt)"]
  ReleaseCD --> PlayEnv["GitHub Environment Gate\n(play-internal / alpha / beta / production)"]
  PlayEnv --> PlayStore["Google Play Console Upload"]
```

---

## Workflow Reference

| Workflow / Config | Purpose | Triggers | Typical Runtime | Key Artifacts | Blocking vs Advisory |
| :--- | :--- | :--- | :--- | :--- | :--- |
| [android-ci.yml](../.github/workflows/android-ci.yml) | Parallel `unit-tests`, `lint`, and `release-verify` (unsigned `assembleRelease bundleRelease`, merged manifest permission audit, dead-SDK DEX guard, 16 KB ELF alignment check, artifact size budget). | `push` (`main`, `sprint-**`, `feat/**`, `fix/**`), `pull_request` (`main`), `workflow_dispatch` | ~6–12 min | Unit test XML/HTML reports, Lint XML/HTML reports, unsigned AAB & APK, R8 `mapping.txt` | **Blocking** (size warning > 25 MB; fail > 40 MB) |
| [static-hygiene.yml](../.github/workflows/static-hygiene.yml) | Runs [check_repo_hygiene.py](../.github/scripts/check_repo_hygiene.py), validates all workflow & Dependabot YAML via `yaml.safe_load`, and runs `actionlint`. | `push` (`main`, `sprint-**`, `feat/**`, `fix/**`), `pull_request` (`main`), `workflow_dispatch` | < 30 sec | `hygiene-report.json` | **Blocking** on hygiene FAIL, invalid YAML, or `actionlint` errors (size > 4 MB / orphan assets warn) |
| [pr-checks.yml](../.github/workflows/pr-checks.yml) | Enforces Conventional PR titles, blocks secret/keystore files from PR diffs, flags large binary additions (> 500 KB warn / > 2 MB fail unless `allow-large-asset`), and posts diff stats. | `pull_request` (`opened`, `edited`, `synchronize`, `reopened`) | < 20 sec | Step summary diff breakdown | **Blocking** on invalid title, blocked secret files, or unlabeled > 2 MB binaries |
| [security-scan.yml](../.github/workflows/security-scan.yml) | Three jobs: Gradle wrapper JAR checksum verification (`wrapper-validation`), pinned `gitleaks v8.21.2` history scan (`secret-scan`), and Trivy FS scan + Gradle/Manifest audit (`dependency-and-manifest-audit`). | `push` (`main`), `pull_request` (`main`), `schedule` (`0 4 * * 1` UTC), `workflow_dispatch` | ~2–4 min | `gitleaks-sarif`, `trivy-report` | **Blocking** on wrapper tampering, leaked secrets, or Gradle/Manifest audit errors; **Advisory** for Trivy and GHAS SARIF upload |
| [asset-webp-optimizer.yml](../.github/workflows/asset-webp-optimizer.yml) | Converts `drawable-nodpi/` PNG/JPG rasters to WebP with `cwebp`, caps `img_sky_*.jpg` width, reports before/after size savings, and optionally opens a review PR (`create_pr: true`). | `workflow_dispatch` only | ~1–3 min | Optimized WebP ZIP artifact (or review PR) | **On-demand / Advisory** (default dry-run artifact mode does not mutate repo) |
| [nightly-emulator.yml](../.github/workflows/nightly-emulator.yml) | Boots headless SwiftShader Android emulators (API `26` and `34`, `google_apis`, `x86_64`) and executes `./gradlew connectedDebugAndroidTest`. | `schedule` (`0 3 * * 1,4` UTC — Mon & Thu), `workflow_dispatch` | ~12–25 min | Logcat & instrumentation test reports on failure | **Advisory / Scheduled** (handles empty `androidTest/` gracefully) |
| [release-cd.yml](../.github/workflows/release-cd.yml) | Decodes upload keystore into `$RUNNER_TEMP`, builds signed AAB + APK, verifies signature (`jarsigner`) & 16 KB ELF alignment, emits `SHA256SUMS.txt`, creates GitHub Release, and uploads to Google Play when secrets exist and `dry_run` is `false`. | `push.tags` (`v*.*.*`), `workflow_dispatch` (`play_track`, `release_status`, `version_code_override`, `dry_run`) | ~6–12 min | GitHub Release assets: AAB, APK, `mapping.txt`, `SHA256SUMS.txt` | **Gated Release** (uses GitHub Environments; `cancel-in-progress: false`) |
| [dependabot.yml](../.github/dependabot.yml) | Opens weekly Monday UTC dependency update PRs grouped for `gradle` (`androidx-*`, `compose-*`, `kotlinx-*`, `testing`) and `github-actions`. | Weekly cron (Monday UTC) | Automated PRs | Dependency PRs with `dependencies` label | **Advisory PRs** (reviewed through normal CI checks) |

---

## GitHub Secrets & Environments

Configure secrets under **Settings → Secrets and variables → Actions** and environments under **Settings → Environments**.

### Required Secrets

| Secret Name | Purpose | Used By | Required For |
| :--- | :--- | :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Single-line Base64-encoded upload keystore (`.jks` / `.keystore`). Decoded to `$RUNNER_TEMP/upload.jks` and shredded/deleted in an `if: always()` step. | `release-cd.yml` | Signed release builds & Play uploads |
| `STORE_PASSWORD` | Password for the upload keystore archive. | `release-cd.yml` | Signed release builds & Play uploads |
| `KEY_ALIAS` | Alias of the upload key inside the keystore. | `release-cd.yml` | Signed release builds & Play uploads |
| `KEY_PASSWORD` | Password for the upload key alias. | `release-cd.yml` | Signed release builds & Play uploads |
| `PLAY_SERVICE_ACCOUNT_JSON` | Google Play Developer API service account JSON key granted release permissions for `com.satishkumardhule.apexrash`. | `release-cd.yml` | Automated Google Play upload (skipped on `dry_run: true`) |

### Encoding the Upload Keystore (Without Printing Secrets)

Run this locally to write the single-line Base64 string to a temporary file or clipboard without echoing it into shell history/logs:

```bash
# Linux (GNU coreutils) — writes directly to file; never prints to stdout
base64 -w0 /path/to/upload.jks > /tmp/upload.jks.b64

# Upload with GitHub CLI directly from stdin, then securely delete the temp file
gh secret set RELEASE_KEYSTORE_BASE64 < /tmp/upload.jks.b64
shred -u /tmp/upload.jks.b64 2>/dev/null || rm -f /tmp/upload.jks.b64
```

> **Never** commit `.jks`, `.keystore`, `.p12`, `keystore.properties`, `.env`, or service account JSON files to git. Both `.gitignore` and `pr-checks.yml` block them.

### GitHub Environments

| Environment | When Selected | Recommended Protection Rule |
| :--- | :--- | :--- |
| `play-internal` | Tag push `v*.*.*` or manual `play_track: internal` | Optional reviewer gate; great for smoke tests |
| `play-alpha` | Manual `play_track: alpha` | Required reviewers |
| `play-beta` | Manual `play_track: beta` | Required reviewers |
| `play-production` | Manual `play_track: production` | Required reviewers + restrict deployment branches/tags to `main` and `v*.*.*` |

---

## Local Reproduction

Run the same checks CI executes before opening a PR:

```bash
# 1. Fast static repo hygiene audit (no Android SDK needed; stdlib Python 3)
python3 .github/scripts/check_repo_hygiene.py

# Optional strict mode (fails on warnings too) or JSON output
python3 .github/scripts/check_repo_hygiene.py --strict --json /tmp/hygiene.json

# 2. Validate workflow and Dependabot YAML syntax
python3 -c "import glob, yaml; [yaml.safe_load(open(p)) for p in sorted(glob.glob('.github/workflows/*.yml') + ['.github/dependabot.yml'])]; print('YAML OK')"

# 3. Full Android unit tests, lint, and unsigned release App Bundle
./gradlew testDebugUnitTest lintDebug bundleRelease
```

---

## Release Runbook

### 1. Pre-Release Check

- Confirm `main` is green across `android-ci.yml`, `static-hygiene.yml`, and `security-scan.yml`.
- Verify `app/build.gradle.kts` has the expected `versionCode` / `versionName` and `release-cd.yml` secrets are populated.
- Check the latest `nightly-emulator.yml` run for API 26 / 34 regressions.

### 2. Dry-Run Verification (Recommended First)

1. Open **Actions → Release CD → Run workflow**.
2. Keep `dry_run: true`, choose `play_track: internal`, `release_status: draft`, and leave `version_code_override` blank (or test a bump).
3. Inspect the workflow step summary to verify derived version metadata, signature verification (when signing secrets are set), 16 KB ELF alignment, and artifact sizes. No Play upload occurs while `dry_run` is `true`.

### 3. Tag & Automated Internal Release

```bash
git checkout main
git pull --ff-only
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

- Pushing `v1.0.0` triggers `release-cd.yml` in the `play-internal` environment.
- It attaches the signed `.aab`, `.apk`, R8 `mapping.txt`, and `SHA256SUMS.txt` to the GitHub Release (`generate_release_notes: true`).
- If `PLAY_SERVICE_ACCOUNT_JSON` is configured, it uploads the bundle and R8 `mapping.txt` to the Play `internal` track.

### 4. Manual Play Track Promotion

1. Open **Actions → Release CD → Run workflow**.
2. Select target `play_track` (`alpha`, `beta`, or `production`), desired `release_status` (`draft`, `inProgress`, `completed`, or `halted`), and set `dry_run: false`.
3. Approve the corresponding GitHub Environment gate (`play-alpha` / `play-beta` / `play-production`) when prompted.

### 5. R8 Mapping & Crashlytics / Play Deobfuscation

- Because `isMinifyEnabled = true` and `isShrinkResources = true` are active in `release`, **always retain `app/build/outputs/mapping/release/mapping.txt`** for each shipped `versionCode`.
- `release-cd.yml` automatically passes `mapping.txt` to `r0adkll/upload-google-play@v1` (Play Console Android Vitals deobfuscation) and attaches it to the GitHub Release.
- If Crashlytics or another crash reporter is added in a future sprint, upload the exact `mapping.txt` asset archived on the corresponding GitHub Release tag so stack traces deobfuscate accurately.

---

## Troubleshooting

### Unsigned release builds
- When signing environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or `keystore.properties` are absent, `app/build.gradle.kts` logs a lifecycle message and produces an **unsigned** `app-release-unsigned.aab` / `.apk`. This is intentional so PR CI can verify R8 shrinking and bundling without secrets.
- For `release-cd.yml` real tag releases, ensure all four signing secrets are set in repository or environment secrets.

### API 37 SDK availability on runners
- `app/build.gradle.kts` targets `compileSdk = release(37) { minorApiLevel = 0 }` and `targetSdk = 36`.
- If a GitHub-hosted runner lacks the API 37 platform image, verify AGP automatic SDK download permissions (`ANDROID_HOME` license acceptance) or ensure `setup-android` / `gradle/actions/setup-gradle@v4` installs the required platform package.

### KVM emulator failures in `nightly-emulator.yml`
- Hardware acceleration requires `/dev/kvm` access on `ubuntu-latest` runners (enabled by granting group access before invoking `reactivecircus/android-emulator-runner@v2`).
- Headless SwiftShader flags (`-no-window -gpu swiftshader_indirect -noaudio -no-boot-anim`) are already configured. If a runner lacks KVM or flakes during boot, re-run the matrix job or dispatch `nightly-emulator.yml` manually.
- Note: if `app/src/androidTest/` is empty, the workflow exits cleanly rather than failing spuriously.

### GHAS / SARIF upload errors on private repositories
- GitHub Advanced Security (Code Scanning) requires a paid plan on private repositories.
- In `security-scan.yml`, the `github/codeql-action/upload-sarif@v3` step uses `continue-on-error: true` so the job does **not** fail solely because SARIF upload is unavailable. Always download the `gitleaks-sarif` workflow artifact directly when investigating findings.

### `asset-webp-optimizer.yml` and launcher assets
- The optimizer workflow defaults to `create_pr: false`, producing a downloadable ZIP artifact and a before/after savings table in `$GITHUB_STEP_SUMMARY` without modifying your branch.
- Review visual quality (especially alpha edges on bikes/riders and `img_launcher_apex_rash.jpg` resized for adaptive launcher use) before merging any PR created with `create_pr: true`.
- Remember: converted WebP rasters must stay inside `app/src/main/res/drawable-nodpi/` so `check_repo_hygiene.py` continues to pass.
