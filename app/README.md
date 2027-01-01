# Road Slam

High-speed 3D 4-lane sedan highway chase & **Signal Trap** blinker-baiting racing for Android, built with Kotlin, Jetpack Compose, and OpenGL ES 3.0.

## Overview

Road Slam puts drivers behind the wheel of 1,480 kg highway sedans across 56 unlocked global circuits spanning 6 radically distinct terrain archetypes (coastal cliffs, desert canyons, alpine snow passes, rally dirt runs, salt speedways, and neon city highways). Flip your turn signal to bait Petty-Blocker traffic AI into blocking your lane, pull off aggressive exit cuts, evade police interceptor formations, and experience Hollywood-style gradual car wrecking, shattering 3D spare parts, Newtonian crest jumps, and multi-angle **Director's Cut** slow-motion replays.

## Architecture

- **UI & Navigation:** Jetpack Compose + Material 3 (`app/src/main/java/com/satishkumardhule/apexrash/ui/rash/`).
- **Live 3D Rendering Pipeline:** Full-bleed OpenGL ES 3.0 engine (`ui/rash/gl3d/SignalTrap3dView.kt` + `SignalTrapGlRenderer.kt`) featuring PBR automotive clearcoat shaders, real-time procedural 4-stage vehicle wrecking damage, dynamic billowing smoke/fire/spark billboards, 3D landmark silhouettes per biome, shadow mapping, and camera-space shattering spare-part lens debris.
- **Physics & AI Simulation:** Zero-allocation simulation loop driven by `RashViewModel` with `NewtonianPhysics` (`g = 9.81 m/s²`, slope gravity, aero downforce, ballistic crest lift-off, landing impulses), `TrafficAI`, `PoliceAI`, `VehicleSeparation` (4-pass Gauss-Seidel cross-pool overlap solver), `SignalTrapEngine`, and `TerrainArchetype`.
- **Viral Replay & Growth:** `DirectorCutReplay` captures high-drama rolling windows for post-race multi-angle slow-motion playback and offscreen 9:16 (720×1280) MP4 export (`ViralReplayExporter` via `MediaCodec` + `MediaMuxer` + `FileProvider`). Analytics, Play Games v2, In-App Review, Play Billing, and Rewarded Ads sit behind clean feature-flagged gateways (`BuildConfig.ENABLE_LIVE_MONETIZATION`).
- **Audio & Track-Wise Music:** `SoundEffects` handles low-latency procedural SFX; `TrackMusicProfiles` + `RashMusicEngine` synthesize biome-aware multi-stem looping soundtracks with dynamic race intensity and audio focus handling.

## Project Configuration

- **Application ID:** `com.satishkumardhule.apexrash`
- **Min SDK:** 24 | **Target SDK:** 36 | **Compile SDK:** 37
- **Java / Kotlin:** JDK 17+ toolchain, Java 11 bytecode target, Kotlin Compose plugin, R8 minification & resource shrinking enabled for `release`.
- **Assets:** Raster drawables live in `app/src/main/res/drawable-nodpi/`. Adaptive vector and monochrome launcher icons live in `app/src/main/res/drawable/` and `app/src/main/res/mipmap-anydpi-v26/`.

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

## Note on Preserved Renderer Modules

The active game viewport in `RashRaceScreen.kt` renders directly through `ui/rash/gl3d/SignalTrap3dView`. Those OpenGL ES 3.0 modules are intentionally retained as the production renderer powering all 3D biome landmarks, Director's Cut camera angles, gradual car wrecking, and shattering spare-part effects.
