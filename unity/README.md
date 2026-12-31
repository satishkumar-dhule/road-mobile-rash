# Signal Trap — Unity 6 URP Vertical Slice

Photorealistic **live-view highway racing** client built on **Unity 6 (`6000.0.32f1`)** with **URP Forward+**, **Vulkan**, **ARM64 IL2CPP**, **UI Toolkit**, and decoupled pure C# simulation (`SignalTrap.Core`).

> See [docs/UNITY_6_URP_SPEC.md](../docs/UNITY_6_URP_SPEC.md) for rendering budgets, shaders, and migration architecture.

---

## 5-Minute Open-in-Unity-6 Quickstart

### 1. Prerequisites
- **Unity Hub** + **Unity `6000.0.32f1`** with **Android Build Support** (OpenJDK, Android SDK & NDK, IL2CPP).
- **Git LFS** installed (`git lfs install`).

### 2. Open the Project
1. In **Unity Hub**, click **Add -> Add project from disk**.
2. Select the `unity/` folder inside this repository (`road-mobile-rash/unity`).
3. Wait for Unity to import packages from `Packages/manifest.json` (`URP 17.0.3`, `Input System`, `Splines`, `Addressables`, `Adaptive Performance`, `Test Framework`, `uGUI / TMP`).

> All 3rd-party SDK integrations compile out-of-the-box with safe local fallbacks. No external SDK import is required to run or build the vertical slice.

### 3. Import Data Catalogs & Build Scenes
1. In the Unity menu bar, run **`SignalTrap -> Import JSON Catalogs`**.
   - Reads `Assets/_Project/Data/*.json` and generates typed ScriptableObject `.asset` files under `Assets/_Project/ScriptableObjects/`.
2. Run **`SignalTrap -> Build Vertical Slice Scene`**.
   - Scaffolds `Boot.unity`, `GarageShowroom.unity`, and `Biome_MumbaiWetNight.unity` (URP Volume, directional sun, reflection probe, road spline root, camera rig, HUD `UIDocument`) and registers them in Build Settings.

### 4. Run EditMode Tests
- Open **Window -> General -> Test Runner -> EditMode -> Run All**.
- Verifies pure `SignalTrap.Core` deterministic simulation rules without PlayMode overhead.

### 5. Build Android Debug APK / Release AAB
- Debug APK: `SignalTrap -> Build -> Android Debug APK` (or batchmode `SignalTrap.Editor.AndroidBuildPipeline.BuildAndroidDebugApk`)
- Release AAB (ARM64-only, IL2CPP, `minSdk 28`, Vulkan primary, ASTC, PAD split):
  `SignalTrap.Editor.AndroidBuildPipeline.BuildAndroidAab`

---

## Optional Production SDK Scripting Define Symbols

Add these in **Project Settings -> Player -> Android -> Scripting Define Symbols** once the corresponding SDK package is imported:

| Define Symbol | Adapter | Default Fallback |
| :--- | :--- | :--- |
| `UNITY_IAP_ENABLED` | `PlayBillingAdapter` (`IBillingPort`) | `LocalStorefrontBillingPort` |
| `APPLOVIN_MAX_ENABLED` | `MaxMediationAdapter` (`IRewardedOfferPort`) | `LocalRewardedOfferPort` (with cooldown) |
| `FIREBASE_ENABLED` | `AnalyticsTelemetryAdapter` | Structured debug logger |
| `GPGS_ENABLED` | `CloudLeaderboardAdapter` | Local save-backed leaderboard stub |
| `ADDRESSABLES_ENABLED` | `AddressablesBiomeLoader` | Direct scene / Resources loader |

---

## Repository / CI Setup (GitHub Actions)

`.github/workflows/unity-ci.yml` runs EditMode tests and ARM64 AAB builds via GameCI. Add these repository secrets before enabling CI builds:
- `UNITY_LICENSE` (contents of `.ulf` license file)
- `UNITY_EMAIL`
- `UNITY_PASSWORD`
- Optional signing secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASS`, `ANDROID_KEYALIAS_NAME`, `ANDROID_KEYALIAS_PASS`

> **Production tip:** When scaling with real 3D meshes and scanned Megascans textures, split `unity/` into its own dedicated Git LFS repository so the legacy Gradle Android CI stays fast and lightweight.

---

## End-to-End CLI Automation (`scripts/unity-cli.sh`)

Run the full Unity 6 setup, MCP registration, secret upload, batchmode bootstrap, tests, builds, and `adb` soak checks from the repo root:

```bash
./scripts/unity-cli.sh doctor                                  # check Unity, CLI, gh, git-lfs, dotnet, adb, secret names
./scripts/unity-cli.sh setup-mcp --write-config                # auth + pipeline install + merge Antigravity mcp_config.json
./scripts/unity-cli.sh secrets --with-android-keystore         # interactive gh secret set (hidden password prompts)
./scripts/unity-cli.sh all                                     # doctor -> harness -> bootstrap -> tests -> debug APK
./scripts/unity-cli.sh build aab --out unity/Builds/Signal.aab # ARM64 IL2CPP release AAB
./scripts/unity-cli.sh soak 1200                               # 20-min adb meminfo/gfxinfo/thermal capture
```

Add `--dry-run` to `setup-mcp`, `secrets`, `bootstrap`, `test`, `build`, `soak`, or `all` to preview commands without executing Unity or modifying secrets.

---

## Cloud-Only Build & Gameplay Video (Zero Local Unity Install)

1. Install **only Unity Hub** (~100 MB, no Editor needed), activate a free **Unity Personal** license, copy `Unity_lic.ulf` into GitHub secret `UNITY_LICENSE` (plus `UNITY_EMAIL` & `UNITY_PASSWORD`), and sign out of Hub. *(Pro/Plus users can set `UNITY_SERIAL` instead of `UNITY_LICENSE`.)*
2. Open **Actions → Unity 6 CI → Run workflow** with:
   - `build_mode`: `apk` (downloadable & sideloadable on Android) or `aab`
   - `run_playmode`: `true`
   - `capture_video`: `true` (builds an `x86_64` / OpenGLES3 emulator APK and records `unity_gameplay.mp4`, `unity_gameplay_preview.gif`, `unity_contact_sheet.png`, and screenshots via `.github/scripts/capture_unity_video.sh`)
3. Download `signal-trap-android-apk` and `unity-gameplay-video` from the workflow run's **Artifacts**.

*(For the legacy Kotlin app under `app/`, **Actions → CI Media Capture** already captures gameplay video with no Unity license required.)*

