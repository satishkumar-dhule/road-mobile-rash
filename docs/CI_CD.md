# CI/CD Guide

This document describes the automated CI/CD, hygiene, security, asset optimization, and Google Play release pipelines for **Apex Rash** (`com.satishkumardhule.apexrash`).

> **Stack baseline:** Gradle `9.9.4` · AGP `9.1.1` · Kotlin `2.5.0` · `compileSdk 37` · `targetSdk 36` · `minSdk 24` · Robolectric `4.18.1` · Pure Kotlin/Compose Option A 2.5D Canvas (R8 minification and resource shrinking enabled for `release`).

---

## Pipeline Architecture

```mermaid
flowchart TD
  PR["Pull Request to main / sprint-**"] --> PRChecks["pr-checks.yml\n(Title, Secrets, Binary Guard)"]
  PR --> Hygiene["static-hygiene.yml\n(check_repo_hygiene.py, YAML, actionlint)"]
  PR --> AndroidCI["android-ci.yml\n(Unit Tests, Lint, Unsigned AAB/APK)"]
  PR --> Security["security-scan.yml\n(Wrapper Check, gitleaks, Trivy, Audit)"]
  PRApp["PR touching app/src/** or media capture"] --> MediaCI["ci-media-capture.yml\n(API 34 Screenshots, MP4, GIF, Perf)"]

  PushMain["Push to main"] --> Hygiene
  PushMain --> AndroidCI
  PushMain --> Security

  Schedule["Scheduled Cron (UTC)"] --> Nightly["nightly-emulator.yml\n(Mon & Thu 03:00 — API 26 & 34 + Media)"]
  Schedule --> Security
  Schedule --> Dependabot["dependabot.yml\n(Mon — Gradle & GitHub Actions PRs)"]

  Manual["Manual workflow_dispatch"] --> MediaCI
  Manual --> WebP["asset-webp-optimizer.yml\n(cwebp + Resize + Optional PR)"]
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
| [android-ci.yml](../.github/workflows/android-ci.yml) | Parallel `unit-tests-fast` (7 classes, 21 tests), `unit-tests-sim` (3 classes, 3 tests) — both with Robolectric GCS mirror, `~/.m2` cache, and fail-fast JUnit XML guards — plus `lint` and `release-verify` (unsigned `assembleRelease bundleRelease`, merged manifest permission audit, dead-SDK DEX guard including `firebase`, `filament`, `gms`, `okhttp3`, `retrofit2`, `coil`, `moshi`, `room`, strict 16 KB ELF alignment check, tightened artifact size budget). | `push` (`main`), `pull_request` (`main`, `sprint-**`, `perf/**`, `feat/**`), `workflow_dispatch` | ~5–12 min (`unit-tests-fast` ~3–4 min) | Unit test XML/HTML reports (`unit-test-reports-fast`, `unit-test-reports-sim` incl. sim `.txt` reports), Lint XML/HTML reports, unsigned AAB & APK, R8 `mapping.txt` (14–30d retention) | **Blocking** (fails on missing/0/skipped/duplicate/unexpected JUnit suites; AAB size warning > 15 MB; fail > 25 MB) |
| [static-hygiene.yml](../.github/workflows/static-hygiene.yml) | Runs [check_repo_hygiene.py](../.github/scripts/check_repo_hygiene.py), validates all workflow & Dependabot YAML via `yaml.safe_load`, and runs cached `actionlint v1.7.7`. Avoids duplicate `push` runs on PR branches. | `push` (`main`), `pull_request` (`main`, `sprint-**`), `workflow_dispatch` | < 30 sec | `hygiene-report.json` (14d retention) | **Blocking** on hygiene FAIL, invalid YAML, or `actionlint` errors (size > 4 MB / orphan assets warn) |
| [pr-checks.yml](../.github/workflows/pr-checks.yml) | Enforces Conventional PR titles, blocks secret/keystore files from PR diffs, flags large binary additions (> 500 KB warn / > 2 MB fail unless `allow-large-asset`), and posts diff stats. | `pull_request` (`opened`, `edited`, `synchronize`, `reopened`) | < 20 sec | Step summary diff breakdown | **Blocking** on invalid title, blocked secret files, or unlabeled > 2 MB binaries |
| [security-scan.yml](../.github/workflows/security-scan.yml) | Three jobs: Gradle wrapper JAR checksum verification (`wrapper-validation`), pinned & cached `gitleaks v8.21.2` full-history scan (`secret-scan`), and cached Trivy `v0.77.0` binary + daily-keyed DB FS scan + hardened multi-line Gradle/Manifest audit (`dependency-and-manifest-audit`). | `push` (`main`), `pull_request` (`main`, `sprint-**`), `schedule` (`0 4 * * 1` UTC), `workflow_dispatch` | ~1–3 min | `gitleaks-sarif`, `trivy-report` | **Blocking** on wrapper tampering, leaked secrets, or Gradle/Manifest audit errors; **Advisory** for Trivy and GHAS SARIF upload |
| [ci-media-capture.yml](../.github/workflows/ci-media-capture.yml) | Builds debug APK with `--build-cache --parallel`, checks `/dev/kvm`, boots cached API `34` `x86_64` `google_apis` headless SwiftShader emulator (`pixel_6`), runs [capture_emulator_media.sh](../.github/scripts/capture_emulator_media.sh) to capture UI screenshots (`01_home.png`–`07_settings_or_pause.png`), gameplay video (`apex_rash_gameplay.mp4`), optional `gameplay_preview.gif` & 3×2 `contact_sheet.png`, plus `gfxinfo`/`meminfo` metrics in `media_perf_summary.md`. | `pull_request` (`app/src/**`, `.github/scripts/capture_emulator_media.sh`, `.github/workflows/ci-media-capture.yml`, `gradle/libs.versions.toml`), `workflow_dispatch` (`api_level`, `video_seconds`) | ~6–12 min | `ci-screenshots-and-gameplay-video` (14d retention) + `$GITHUB_STEP_SUMMARY` perf report | **Advisory / Media QA** (skips cleanly with warning if `/dev/kvm` is unavailable) |
| [asset-webp-optimizer.yml](../.github/workflows/asset-webp-optimizer.yml) | Converts `drawable-nodpi/` PNG/JPG rasters to WebP with `cwebp`, caps `img_sky_*.jpg` width, reports before/after size savings, and optionally opens a review PR (`create_pr: true`). | `workflow_dispatch` only | ~1–3 min | Optimized WebP ZIP artifact (or review PR) | **On-demand / Advisory** (default dry-run artifact mode does not mutate repo) |
| [nightly-emulator.yml](../.github/workflows/nightly-emulator.yml) | Boots headless SwiftShader Android emulators (API `26` and `34`, `google_apis`, `x86_64`), executes `./gradlew connectedDebugAndroidTest`, and runs [capture_emulator_media.sh](../.github/scripts/capture_emulator_media.sh) for screenshot/video/perf capture. | `schedule` (`0 3 * * 1,4` UTC — Mon & Thu), `workflow_dispatch` | ~12–25 min | Logcat, instrumentation test reports, and captured media per API level | **Advisory / Scheduled** (handles empty `androidTest/` gracefully) |
| [release-cd.yml](../.github/workflows/release-cd.yml) | Validates `v*.*.*` tag against `defaultVersionName`, sets up JDK `21`, decodes upload keystore into `$RUNNER_TEMP`, builds signed AAB + APK with `-PversionCode` / `-PversionName`, verifies signature (`jarsigner`) & strict 16 KB ELF alignment, emits `SHA256SUMS.txt`, creates GitHub Release, and uploads to Google Play when secrets exist and `dry_run` is `false`. | `push.tags` (`v*.*.*`), `workflow_dispatch` (`play_track`, `release_status`, `version_code_override`, `dry_run`) | ~5–10 min | Workflow artifact (30d) + GitHub Release assets: AAB, APK, `mapping.txt`, `SHA256SUMS.txt` | **Gated Release** (uses GitHub Environments; `cancel-in-progress: false`) |
| [dependabot.yml](../.github/dependabot.yml) | Opens weekly Monday UTC dependency update PRs grouped for `gradle` (`androidx-*`, `compose-*`, `kotlinx-*`, `testing`) and `github-actions`. | Weekly cron (Monday UTC) | Automated PRs | Dependency PRs with `dependencies` label | **Advisory PRs** (reviewed through normal CI checks) |

---

## CI/CD & Build Performance Optimizations

- **Concurrency cancellation:** `android-ci.yml`, `security-scan.yml`, `static-hygiene.yml`, `pr-checks.yml`, and `ci-media-capture.yml` all set `cancel-in-progress: true` so superseded PR pushes stop immediately. `release-cd.yml` explicitly keeps `cancel-in-progress: false` so tagged releases are never interrupted.
- **No duplicate hygiene runs:** `static-hygiene.yml` triggers on `push` to `main` plus `pull_request` (`main`, `sprint-**`) and `workflow_dispatch`, avoiding duplicate push + PR executions on feature/sprint branches.
- **Gradle execution & JVM tuning (`gradle.properties`):** Keeps `org.gradle.parallel=true`, `org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `org.gradle.workers.max=4`, `android.nonTransitiveRClass=true`, and `kotlin.compiler.execution.strategy=in-process`, with `org.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g -XX:+UseParallelGC -Dfile.encoding=UTF-8` and explicit `kotlin.incremental=true`. Workflow Gradle commands pass `--build-cache --parallel` explicitly and `android-ci.yml` keeps the Robolectric GCS mirror flags to avoid Maven Central 429s.
- **Shallow checkouts & tight timeouts:** All workflows use `fetch-depth: 1` except `security-scan.yml` `secret-scan` (full history required by `gitleaks`) and `pr-checks.yml` (merge-base resolution for `git diff BASE_SHA...HEAD`). Fast jobs are capped at 5–10 minutes (`wrapper-validation`, `static-hygiene`, `pr-checks`, `dependency-and-manifest-audit`).
- **Tool & database caching:** `actions/cache@v4` caches the pinned `actionlint` binary (`static-hygiene.yml`), pinned `gitleaks` binary (`security-scan.yml`), pinned `trivy` binary plus daily-keyed `~/.cache/trivy` DB (`security-scan.yml`), Robolectric runtime SDKs (`android-ci.yml`), and the API 34 AVD image (`ci-media-capture.yml`).
- **Hardened audits & version wiring:**
  - `app/build.gradle.kts` reads `-PversionCode` / `-PversionName` via configuration-cache-safe `providers.gradleProperty(...)`, defaulting to `defaultVersionCode = 1` and `defaultVersionName = "1.0"`.
  - `release-cd.yml` runs on JDK `21` (matching `android-ci.yml`), passes `-PversionCode` / `-PversionName` (validating positive-integer `version_code_override`), fails fast when an explicit `v*` tag does not match `defaultVersionName`, and fails loudly if `unzip -Z1` / `unzip` / `readelf` errors during the 16 KB alignment check.
  - `security-scan.yml` uses exact `awk` filename matching for Trivy SHA-256 verification (no unescaped regex dots) and strips Kotlin comments before scanning single- and multi-line release dependency calls (including `releaseImplementation`, `releaseApi`, `releaseCompileOnly`, `releaseRuntimeOnly`).
  - `android-ci.yml` dead-SDK DEX guard covers `com/google/firebase`, `com/google/android/filament`, `com/google/android/gms/`, `okhttp3/`, `retrofit2/`, `coil/`, `com/squareup/moshi/`, and `androidx/room/`, and tightens the post-WebP release AAB budget to warn `> 15 MB` / fail `> 25 MB`.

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

# 3. Validate emulator media capture script syntax
bash -n .github/scripts/capture_emulator_media.sh

# 4. Full Android unit tests, lint, and unsigned release App Bundle
./gradlew testDebugUnitTest lintDebug bundleRelease --build-cache --parallel

# Optional: test version property overrides locally
./gradlew bundleRelease -PversionCode=2 -PversionName=1.0.0
```

---

## Release Runbook

### 1. Pre-Release Check

- Confirm `main` is green across `android-ci.yml`, `static-hygiene.yml`, and `security-scan.yml`.
- Update `defaultVersionCode` and `defaultVersionName` in `app/build.gradle.kts` so `defaultVersionName` matches the exact `v*.*.*` tag (without the leading `v`, e.g., `"1.0.0"` for `v1.0.0`), and confirm `release-cd.yml` secrets are populated.
- Check the latest `nightly-emulator.yml` and `ci-media-capture.yml` runs for API 26 / 34 regressions and visual verification.

### 2. Dry-Run Verification (Recommended First)

1. Open **Actions → Release CD → Run workflow**.
2. Keep `dry_run: true`, choose `play_track: internal`, `release_status: draft`, and leave `version_code_override` blank (or supply a positive integer to test `-PversionCode`).
3. Inspect the workflow step summary to verify effective/default version metadata, signature verification (when signing secrets are set), 16 KB ELF alignment, and artifact sizes. No Play upload occurs while `dry_run` is `true`.

### 3. Tag & Automated Internal Release

```bash
git checkout main
git pull --ff-only
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

- Pushing `v1.0.0` triggers `release-cd.yml` in the `play-internal` environment (fails fast if `defaultVersionName` in `app/build.gradle.kts` is not `"1.0.0"`).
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

### KVM emulator failures in `ci-media-capture.yml` and `nightly-emulator.yml`
- Hardware acceleration requires `/dev/kvm` access on `ubuntu-latest` runners (enabled via udev/chmod rules before invoking `reactivecircus/android-emulator-runner@v2`).
- In `ci-media-capture.yml`, if `/dev/kvm` is absent or not writable, the workflow skips emulator steps cleanly with a warning annotation and summary note instead of hanging or failing.
- Headless SwiftShader flags (`-no-window -gpu swiftshader_indirect -noaudio -no-boot-anim`) are configured in both workflows. If an emulator flakes during boot, re-run the job or dispatch manually.
- Note: if `app/src/androidTest/` is empty, `nightly-emulator.yml` exits cleanly rather than failing spuriously.

### `ci-media-capture.yml` artifacts
- Uploaded as `ci-screenshots-and-gameplay-video` (14-day retention) from `media-output/`:
  - Screenshots: `01_home.png`, `02_garage.png`, `03_tracks.png`, `04_race_countdown.png`, `05_race_active.png`, `06_race_action.png`, `07_settings_or_pause.png`
  - Video & previews: `apex_rash_gameplay.mp4`, plus `gameplay_preview.gif` (480px, 8fps) and `contact_sheet.png` (3×2 grid) when `ffmpeg` is available
  - Diagnostics: `gfxinfo_framestats.txt`, `meminfo.txt`, and `media_perf_summary.md` (also appended to `$GITHUB_STEP_SUMMARY`)

### GHAS / SARIF upload errors on private repositories
- GitHub Advanced Security (Code Scanning) requires a paid plan on private repositories.
- In `security-scan.yml`, the `github/codeql-action/upload-sarif@v3` step uses `continue-on-error: true` so the job does **not** fail solely because SARIF upload is unavailable. Always download the `gitleaks-sarif` workflow artifact directly when investigating findings.

### `asset-webp-optimizer.yml` and launcher assets
- The optimizer workflow defaults to `create_pr: false`, producing a downloadable ZIP artifact and a before/after savings table in `$GITHUB_STEP_SUMMARY` without modifying your branch.
- Review visual quality (especially alpha edges on bikes/riders and `img_launcher_apex_rash.jpg` resized for adaptive launcher use) before merging any PR created with `create_pr: true`.
- Remember: converted WebP rasters must stay inside `app/src/main/res/drawable-nodpi/` so `check_repo_hygiene.py` continues to pass.
