# Road Slam

High-speed 4-lane sedan highway combat & Signal Trap blinker-baiting racing for Android, built with Kotlin, Jetpack Compose, and OpenGL ES 3.0.

## Overview

Road Slam puts you behind the wheel of tuned highway sedans across 56 curved global circuits featuring coastal cliffs, desert canyons, alpine passes, monsoon avenues, and neon night skylines. Trigger left or right turn signals to bait stubborn Petty-Blocker AI drivers into surging into the wrong lane, thread multi-path exit ramps, slam through rivals and police interceptor squads, export 9:16 Director's Cut replays, and upgrade your garage.

## Architecture

- **UI & Navigation:** Jetpack Compose + Material 3 (`app/src/main/java/com/satishkumardhule/apexrash/ui/rash/`).
- **3D Rendering Pipeline:** Hardware-accelerated OpenGL ES 3.0 3D highway, PBR sedan meshes, multi-pass directional shadows, procedural weather/shatter particles, and multi-angle Director's Cut camera (`ui/rash/gl3d/` via `SignalTrap3dView` + `SignalTrapGlRenderer`) paired with `AdaptiveFrameMonitor` auto-scaling for smooth 60 fps pacing.
- **Simulation & State:** `RashViewModel` coordinates deterministic Newtonian crest/dip physics (`NewtonianPhysics`), zero-allocation Signal Trap Petty-Blocker AI (`SignalTrapEngine`), pooled traffic/police interception (`TrafficAI`, `PoliceAI`), zero-menu playable FTUE (`FtueController`), daily seeded circuits (`DailyChallengeEngine`), and 9:16 MP4 replay export (`DirectorCutReplay`, `ViralReplayExporter`).
- **Growth & Monetization Gateways:** Modular Play Billing, Rewarded Ad mediation, Play Games Services v2, Play In-App Review (`ReviewVelocityManager`), and funnel analytics (`AnalyticsGateway`) cleanly feature-flagged behind `BuildConfig.ENABLE_LIVE_MONETIZATION`.
- **Audio & Track-Wise Music:** Procedural SFX + priority haptics (`SoundEffects`) and biome-aware multi-stem looping soundtracks (`TrackMusicProfiles` + `RashMusicEngine`) for all 56 tracks.

## Project Configuration

- **Application ID:** `com.satishkumardhule.apexrash`
- **Min SDK:** 24 | **Target SDK:** 36 | **Compile SDK:** 37
- **Java / Kotlin:** JDK 17+ toolchain, Java 11 bytecode target, Kotlin Compose plugin, R8 minification & resource shrinking enabled for `release`.
- **Release ASO & Checklist:** See [docs/PLAY_STORE_ASO.md](docs/PLAY_STORE_ASO.md).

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
