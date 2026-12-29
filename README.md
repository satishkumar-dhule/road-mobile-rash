# Road Slam

High-speed 2.5D motorcycle combat racing for Android, built with Kotlin and Jetpack Compose.

## Overview

Road Slam puts riders on 56 curved global highway circuits featuring coastal cliffs, desert canyons, alpine passes, monsoon avenues, and neon night skylines. Race rivals, trigger nitro afterburners, swing combat gear, evade patrol units, and upgrade bikes in the garage.

## Architecture

- **UI & Navigation:** Jetpack Compose + Material 3 (`app/src/main/java/com/satishkumardhule/apexrash/ui/rash/`).
- **2.5D Rendering (Option A):** Pure Compose `Canvas` pseudo-3D road, sprite, facade, weather, and atmospheric optics pipeline (`ApexRashCanvas` + `ui/rash/canvas2d/`). All legacy OpenGL ES / Filament 3D runtime code has been removed for smaller APK size, zero native `.so` overhead, and predictable frame pacing across devices.
- **Simulation & State:** `RashViewModel` drives deterministic physics, combat, traffic, patrol pursuit, upgrades, and career progression backed by `RashModels`, `RashCatalog`, `RashWorldTracks`, and `RashStoryline`.
- **Audio & Track-Wise Music:**
  - `SoundEffects` handles low-latency procedural SFX (engine, impacts, nitro, sirens, UI cues).
  - `TrackMusicProfiles` + `RashMusicEngine` synthesize biome- and region-aware multi-stem looping soundtracks for all 56 tracks (`SYNTHWAVE_NIGHT`, `OUTRUN_COAST`, `DESERT_ROCK`, `ALPINE_TRANCE`, `MONSOON_PERCUSSION`, `INDUSTRIAL_FINALS`, and `GARAGE_GROOVE`) with dynamic race intensity (`MENU`, `RACE`, `PURSUIT`, `FINAL_STRETCH`), audio focus handling, and independent music toggle/volume controls.

## Project Configuration

- **Application ID:** `com.satishkumardhule.apexrash`
- **Min SDK:** 24 | **Target SDK:** 36 | **Compile SDK:** 37
- **Java / Kotlin:** JDK 17+ toolchain, Java 11 bytecode target, Kotlin Compose plugin, R8 minification & resource shrinking enabled for `release`.
- **Assets:** Raster drawables live in `app/src/main/res/drawable-nodpi/` to prevent unwanted density-scaling bloat. Vector launcher layers and monochrome themed icons live in `app/src/main/res/drawable/` and `app/src/main/res/mipmap-anydpi-v26/`.

## Build & Test

```bash
# Run unit & Robolectric tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build an unsigned release App Bundle (CI verification)
./gradlew bundleRelease
```

### Release Signing

`app/build.gradle.kts` reads upload signing credentials from environment variables or a gitignored `keystore.properties` file at the repo root:

- Environment variables: `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
- `keystore.properties` keys: `storeFile`, `storePassword`, `keyAlias`, `keyPassword`

When credentials are absent, `bundleRelease` produces an unsigned artifact so CI can verify R8 shrinking and bundling without secrets. Never commit `.jks`, `.keystore`, `.p12`, or `keystore.properties` files.

## CI/CD

Automated workflows live under `.github/workflows/` and are documented in full in [docs/CI_CD.md](docs/CI_CD.md):

- **Core Android CI** ([android-ci.yml](.github/workflows/android-ci.yml)): parallel unit tests, Android Lint, unsigned `assembleRelease`/`bundleRelease`, merged manifest permission audit, dead-SDK DEX guard, 16 KB ELF alignment check, and artifact size budget.
- **Static Hygiene** ([static-hygiene.yml](.github/workflows/static-hygiene.yml)): runs [check_repo_hygiene.py](.github/scripts/check_repo_hygiene.py), YAML syntax checks, and `actionlint` in < 30 seconds.
- **PR Checks** ([pr-checks.yml](.github/workflows/pr-checks.yml)): Conventional PR title enforcement, blocked secret/keystore guard, large binary guard, and PR diff summary.
- **Security Scan** ([security-scan.yml](.github/workflows/security-scan.yml)): Gradle wrapper checksum validation, pinned `gitleaks` secret detection, Trivy vulnerability/misconfig scan (advisory), and release dependency/manifest audit.
- **Asset WebP Optimizer** ([asset-webp-optimizer.yml](.github/workflows/asset-webp-optimizer.yml)): manual `workflow_dispatch` tool to convert `drawable-nodpi/` rasters to WebP with savings reporting and optional PR creation.
- **Nightly Emulator** ([nightly-emulator.yml](.github/workflows/nightly-emulator.yml)): scheduled headless API 26 & 34 instrumentation test matrix.
- **Release CD** ([release-cd.yml](.github/workflows/release-cd.yml)): tagged (`v*.*.*`) and manual signed release builds, GitHub Release publishing (AAB, APK, R8 `mapping.txt`, `SHA256SUMS.txt`), and environment-gated Google Play uploads.
- **Dependency & Review Tooling:** [dependabot.yml](.github/dependabot.yml) (weekly grouped Gradle & GitHub Actions updates) and [pull_request_template.md](.github/pull_request_template.md).

## Sprint 1 Highlights

- Removed unused plugins and libraries (`ksp`, `secrets`, `google-services`, Firebase, Room, Retrofit, Moshi, OkHttp, Coil, Filament).
- Hardened `.gitignore`, release signing configuration, R8/ProGuard rules, and backup/data-extraction rules (excluding `apex_rash_v1.xml`).
- Added `androidx.core:core-splashscreen` with `Theme.ApexRash` / `Theme.ApexRash.Starting` and a transparent single-color adaptive monochrome launcher icon (`ic_launcher_monochrome.xml`).
- Purged stray template clutter, unused fonts, dead Option-A drawables, and template test stubs; relocated active raster drawables to `drawable-nodpi/`.
- Re-encoding `drawable-nodpi/` rasters to WebP remains a pending toolchain step (`cwebp` not installed in the Sprint 1 build environment).
