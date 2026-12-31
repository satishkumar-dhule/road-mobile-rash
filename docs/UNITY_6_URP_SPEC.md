# Unity 6 URP — Photorealistic "Live View" Architecture & Migration Spec

> **Source Repo:** `satishkumar-dhule/road-mobile-rash` (Signal Trap core)  
> **Target Engine:** Unity 6 LTS (`6000.0.x` or latest 6.x LTS) · Universal Render Pipeline (URP, **Forward+**) · C# · Vulkan  
> **Goal:** Shift from procedural OpenGL ES 3.0 graphics to **photorealistic, dashcam/cockpit "real live view"** highway racing with scalable Android reach (mid-range to flagship) and realistic solo/small-team execution.

---

## 1. Product, Brand & Hardware Baseline

Before opening Unity, lock the strategic guardrails so engineering and art budgets do not drift:

| Decision | Locked Target | Rationale |
| :--- | :--- | :--- |
| **Brand & Package ID** | Finalize **one** brand (e.g. `SIGNAL TRAP: Road Rage`, permanent new `applicationId` such as `com.satishkumardhule.signaltrap`) | Eliminates current `Road Slam` / `Apex Rash` / `Signal Trap` split noted in [TOP_10_BREAKOUT_PLAN.md](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/docs/TOP_10_BREAKOUT_PLAN.md#L12). |
| **IP / Car Naming** | **100% fictionalized silhouettes & names** | Replaces trademarked strings (`CIVIC R`, `M3 GT`, `STINGRAY`, `HELLCAT`, `RAPTOR`, `G-WAGON`, `RX-7`, `GT3`, `PLAID`, `HURACAN`) in [RashCatalog.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/RashCatalog.kt#L48-L99) and [TOP_10_BREAKOUT_PLAN.md](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/docs/TOP_10_BREAKOUT_PLAN.md#L13). |
| **Core Hook** | Turn-signal baiting, 5th-lane exits, petty-blocker chaos, police pursuit | Pure car-highway identity; **cut melee weapons** (`FISTS / CHAIN / PIPE`) and legacy 2D motorcycle assets. |
| **Orientation** | Dual-ready UI; decide **Landscape (cockpit/dashcam realism)** vs **Portrait (one-thumb viral)** in Phase 0 | Wide landscape maximizes side mirrors, windshield wipers, and cockpit peripheral speed; portrait fits 9:16 Reels/Shorts natively. |
| **Platform Floor** | Android **API 28+** (`minSdk 28`), **ARM64-v8a only**, **Vulkan 1.1+** (GLES 3.2 fallback only for Low tier), **4 GB RAM min / 6–8 GB+ recommended** | Keeps IL2CPP build lean while unlocking ASTC, SRP Batcher, GPU Resident Drawer, and HDR post-processing. |
| **Scope Cut** | **3–5 hand-crafted photoreal biome corridors** instead of 56 procedural tracks | 5 scanned corridors with time-of-day + weather variants look 10× more real than 56 procedural roads. |

### Initial Target Biomes (Phase 1 -> Phase 3)
1. **Mumbai Coastal Expressway (Wet Blue Hour / Monsoon)** — Phase 1 vertical slice hero track (LHT, wet asphalt reflections, sea wall, sodium vapor lamps, concrete viaducts).
2. **Pacific Coast Highway (Golden Hour Haze)** — RHT, low sun glare, cliffside guardrails, ocean horizon.
3. **Alpine Tunnel & Fog Pass (Overcast / Rain)** — Dramatic auto-exposure tunnel exits, wet limestone, dense height fog.
4. **Desert Interstate (Harsh Noon Heat)** — Heat shimmer, asphalt tar snakes, mirage horizon, blinding clearcoat specular.
5. **Neon Downtown Viaduct (Midnight Wet)** — Multi-light urban bounce, reflective glass facades, intense red taillight streaks.

---

## 2. Target System Architecture

```mermaid
flowchart TD
    subgraph Client["Unity 6 Runtime (ARM64 · Vulkan · URP Forward+)"]
        UI["UI Toolkit / uGUI HUD<br/>+ Diegetic Dash Cluster"]
        CAM["Live-View Camera Rig<br/>(Cockpit / Hood / Dashcam / Chase)"]
        RENDER["URP Forward+ Pipeline<br/>CSM · Probe Blending · SSR/Planar · Post-FX"]
        SIM["Pure C# Simulation Core<br/>(SignalTrapSim · TrafficPool · PolicePool)"]
        PHYS["Vehicle Physics Adapter<br/>(Raycast Suspension + Pacejka Slip)"]
        AUDIO["FMOD Studio Runtime<br/>(Dyno RPM · Cabin Filter · Doppler)"]
        STREAM["Addressables + Play Asset Delivery<br/>(Base + Biome Asset Packs)"]
    end

    subgraph Services["Production Services Layer"]
        BILL["Unity IAP / Play Billing v7<br/>(IBillingPort)"]
        ADS["AppLovin MAX / AdMob<br/>(IRewardedOfferPort)"]
        FB["Firebase Crashlytics, Analytics,<br/>Remote Config & FCM"]
        GPGS["Play Games Services<br/>(Cloud Save + Leaderboards)"]
    end

    SIM -->|Events & State| CAM
    SIM -->|Events & State| UI
    SIM -->|RPM / Bait / Impact| AUDIO
    PHYS <-->|Transforms & Impulse| SIM
    STREAM --> RENDER
    STREAM --> AUDIO
    UI <--> BILL
    UI <--> ADS
    SIM --> FB
    SIM --> GPGS
```

**Design Rule:** Keep `SignalTrap.Core` as a **pure C# assembly (`.asmdef`) with zero `UnityEngine` references**. That mirrors the clean purity of [SignalTrapEngine.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/SignalTrapEngine.kt) and lets you run deterministic NUnit EditMode tests in CI in under 5 seconds.

---

## 3. Unity 6 URP Rendering Pipeline ("Real Live View" Spec)

### 3.1 Core Pipeline Configuration
- **Pipeline Asset:** Unity 6 **URP** using **Forward+ Rendering Path** (breaks the per-object additional-light limit so headlights, brake lights, turn signals, streetlamps, and police strobes illuminate wet roads cleanly without deferred G-buffer bandwidth blowup on mobile TBDR GPUs).
- **Color Space:** **Linear** + **HDR** (`R11G11B10` / `ARGBHalf` where supported; fallback clamped HDR on Low tier).
- **Tone Mapping:** **ACES Filmic** with per-biome Color Adjustments + subtle Split Toning (warm streetlamps / cool overcast shadows).
- **GPU Performance Core:**
  - **SRP Batcher:** Enabled (single master automotive clearcoat shader + single master highway shader keeps material variants tiny).
  - **GPU Resident Drawer / Instanced Indirect:** For guardrails, light poles, lane reflectors, cones, trees, and building modules.
  - **Anti-Aliasing:** **TAA** on High/Ultra (paired with **STP** / **Snapdragon GSR 2** / **FSR** dynamic resolution), **FXAA** or **2× MSAA** on Low/Balanced.
  - **Shader Pre-Warming:** Explicit `GraphicsStateCollection` (Unity 6) warmup on loading screen to prevent first-race PSO hitching on Vulkan.

### 3.2 Lighting, Shadows & Reflections
- **Primary Key Light:** Single directional sun/moon with **3-cascade CSM** (Ultra: 2048×2048 up to 90 m; Balanced: 2 cascades 1024×1024 up to 60 m; Low: 1 cascade 1024×1024). Shadowmask / baked directional lightmaps for static road viaducts and tunnel walls.
- **Global Illumination:** **Adaptive Probe Volumes (APV)** (Unity 6) baked per biome corridor for smooth sky-to-tunnel lighting transitions on dynamic cars.
- **Wet Road & Car Reflections (critical for photorealism):**
  - **Hero car paint/glass:** Real-time **box-projected / blended HDR reflection probes** updated on a staggered budget (Low: static HDR cubemap; High/Ultra: low-res `256×256` faces amortized 1 face/frame).
  - **Wet asphalt puddles:** Dual-layer system — roughness-masked **planar reflection render texture** (half/quarter-res, masked to road plane `y = 0`) on **Ultra** flagship tier, falling back to **parallax-corrected sky + specular light-streak proxy** on **Low/Balanced**. Never run full-screen heavy SSR raymarching on mid-range Adreno/Mali GPUs.
- **Volumetrics & Atmosphere:** Physically based gradient skybox + **layered cloud cards** + **exponential height fog** tinted by sun scattering (`Mie` horizon lobe) + volumetric fake light-cone meshes for streetlamps and oncoming headlights (far cheaper than raymarched fog on mobile).

### 3.3 Master Shaders (Shader Graph / HLSL)
1. **`SG_CarClearcoat`** (SRP-Batcher compatible):
   - Base albedo + **metallic flake sparkle** normal map (fades cleanly by distance to avoid aliasing).
   - **Clearcoat = 1.0**, configurable `ClearcoatSmoothness` (matte vinyl vs liquid gloss vs pearl).
   - Detail micro-scratches, grime/mud bottom-up mask, brake-disc glow driven by braking heat, recessed emissive LED DRL / brake / amber turn-signal lenses.
   - Dynamic **scuff/damage blend mask** (no expensive vertex deformation required in Phase 1; add blendshapes/decals in Phase 3).
2. **`SG_RoadAsphaltWet`**:
   - 3-texture **macro-variation breakup** (kills visible tiling at 140 mph).
   - Albedo + Normal + **ORD packed mask** (`R`=Occlusion, `G`=Roughness, `B`=Dirt/Wetness, `A`=Puddle Height).
   - Tire-rut wear tracks, tar crack decals, raindrop **concentric ripple normal** animation inside puddle masks, and **Fresnel grazing specular** along the sun/lamp corridor.
3. **`SG_WindshieldRain`** (Cockpit & Hood View):
   - Animated vertical + velocity-sheared raindrop rivulets using flow-vector refraction.
   - **Animated wiper arc mask** clearing drops cleanly in real time behind the wiper blades.
   - Subtle interior dashboard reflection overlay + sun visor glare scatter.

### 3.4 Quality Tier Scaling Matrix (Android Targets)

| Setting | `LOW` (4 GB, SD 778G / Dimensity 7050 class) | `BALANCED` (6 GB, SD 8 Gen 1 / 7+ Gen 2 class) | `ULTRA LIVE` (8–12 GB+, SD 8 Gen 2/3/Elite · Dimensity 9200+) |
| :--- | :--- | :--- | :--- |
| **Target FPS** | 30–45 FPS locked | 60 FPS target | 60 FPS locked (optional 90 FPS flagship) |
| **Internal Render Scale** | 0.65× – 0.75× + FXAA | 0.80× + STP/GSR Upscale | 0.90× – 1.0× + TAA/STP |
| **Shadow Cascades** | 1 × 1024 (40 m) | 2 × 1024 (65 m) | 3 × 2048 (95 m) |
| **Wet Road Reflections** | Specular proxy + env cubemap | Quarter-res road reflection map | Half-res planar reflection + dynamic ripples |
| **Hero Car LOD / Traffic** | LOD1 exterior / simplified traffic | LOD0 exterior + interior | LOD0 + working mirrors + dynamic brake discs |
| **Motion Blur / DoF** | Off | Subtle camera motion blur | Per-pixel / radial velocity blur + auto-exposure |
| **Traffic Draw Distance** | 180 m | 260 m | 360 m + volumetric lamp shafts |
| **Thermal Governor** | Unity **Adaptive Performance** drops scale by 5–10% automatically before OS throttling hits | Same | Same + hard frame pacing via Swappy (`FrameTimingManager`) |

---

## 4. "Absolute Real Live View" Camera & Feel Stack

Photorealism breaks instantly if the camera moves like a floating game gimbal. Build **4 camera presets** sharing a unified **Optical Rig**:

1. **Dashcam (`LIVE_CAM`, signature viral mode):** Mounted behind windshield centerline — subtle 155°→105° slight barrel distortion, timestamp/GPS overlay *toggleable*, raw auto-exposure blowout on tunnel exits, realistic hood/A-pillar framing.
2. **Cockpit (`DRIVER_POV`):** Seated driver eye point with IK steering hands, functioning 3D speedometer/RPM/blinker dashboard cluster, **rearview + left/right mirror render targets** (low-res 256×128, updated alternating frames), **cabin-muffled FMOD audio**.
3. **Hood / Bumper (`SPEED_CAM`):** Maximum sense of speed at 140 mph, vivid clearcoat reflections of passing streetlamps and rain spray.
4. **Chase (`ARCADE_CHASE`):** Spring-damped cinematic chase camera with roll/yaw lag, FOV widening (`58°` → `72°`), and micro-shake on near misses & lane changes.

### Optical Post-Processing Stack (URP Volume)
- **Auto-Exposure (Eye Adaptation):** Slow adapt down (bright-to-dark tunnel entry), fast adapt up (blinding tunnel exit flare).
- **Camera Shake & Vibration:** Dual-frequency procedural rig driven by physics suspension compression + asphalt expansion-joint cadence (`GameConstants.LAP_LENGTH_M` seams) + lateral G-force head lag + near-miss pressure buffeting.
- **Physical Motion Blur:** Shutter angle `120°–180°` tuned strictly to linear speed & lateral sweep (keep center vanishing point sharp for readability).
- **Subtle Lens Imperfections:** Very light chromatic aberration strictly at screen corners (≤ 0.12), soft lens flare/halation on brake lights & police strobes, gentle vignette, micro film grain (`0.08–0.12`) to hide 8-bit sky banding.
- **Clean Toggle:** Expose a `COMFORT / CALM MODE` switch (mirrors your existing accessibility flag in [SPEC.md](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/docs/SPEC.md#L196)) that disables strobe flicker, heavy camera shake, and chromatic split.

---

## 5. PBR Asset, Texture & Memory Budgets

| Asset Class | Triangle Budget (LOD0 / LOD1 / LOD2) | Texture Resolution (ASTC) | Notes |
| :--- | :--- | :--- | :--- |
| **Hero Player Car (Exterior)** | 45k–65k / 20k / 7k | 2× 2048² (Paint/Trim/Lights), ASTC 4×4 normals / 6×6 albedo | Separate brake calipers, spinning wheel hubs, glass, doors |
| **Hero Player Car (Cockpit)** | 20k–30k (culled outside cockpit) | 2048² trim + 1024² live dash UI RT | Only loaded for active equipped car |
| **Traffic Vehicles (7 pooled)** | 12k–18k / 6k / 2.5k | Shared 2048² atlas per archetype, ASTC 6×6 | Tinted via `MaterialPropertyBlock` / per-instance buffer |
| **Police Interceptor (3 pooled)** | 22k–30k / 10k / 4k | 2048² livery + emissive strobe bar | Shares chassis family where possible |
| **Road Spline Segment (50 m)** | ~2k–4k tris | 2048² tiling asphalt + ORD + normal (ASTC 4×4) | Modular pieces: straight, curve, exit gore, viaduct |
| **Props / Guardrails / Foliage** | 200–2,500 tris (GPU instanced) | Shared 2048² biome trim sheets | Zero unique textures per prop |

### Hard Device Memory & Size Targets
- **Runtime RAM / VRAM Ceiling:** **< 1.8 GB total PSS** on 4 GB devices; **< 3.2 GB PSS** on 8 GB flagships.
- **APK / Base Install (Play Store):** **~55–90 MB** (`base.aab` + IL2CPP + Hero Car #1 + Core Audio + Tutorial slice of Biome #1).
- **Play Asset Delivery (PAD via Unity Addressables):**
  - `install-time` pack: Core shared materials, Traffic fleet, Mumbai Expressway slice (~250–350 MB).
  - `fast-follow` packs: Additional hero cars & Biome #2 (~300–500 MB downloaded immediately post-install).
  - `on-demand` packs: Biomes #3–#5 & seasonal car/livery bundles (downloaded smoothly over Wi-Fi/5G before selection).

### Fastest Legit Asset Sourcing (Avoid Building From Scratch)
- **Vehicles:** Purchase/commission **game-ready CAD-cleaned fictionalized packs** (exterior + cockpit rigged) — budget 3–5× faster than hand-modeling.
- **Roads & Props:** **Quixel Megascans / AmbientCG / Poliigon** scanned asphalt, Jersey barriers, concrete pillars, road signage, curbs, vegetation.
- **Road Builder:** **Unity Splines + Dreamteck Splines** (or **RoadArchitect** / custom modular mesh generator matching `GameConstants` widths) to extrude curved 4-lane + 5th deceleration exit ramps effortlessly.
- **Physics:** Start with custom **raycast 4-wheel suspension + Pacejka lateral slip curve** (or license **NWH Vehicle Physics 2 / Edy's Vehicle Physics**) so you keep tight, deterministic control over high-speed highway lane snaps and Signal Trap fake-outs.

---

## 6. Kotlin-to-C# Porting Map (Exact Repo Mapping)

Keep the proven simulation invariants intact — only rewrite rendering, physics integration, audio, and UI.

| Existing Kotlin File | Target Unity C# Module | What Transfers Directly vs Changes |
| :--- | :--- | :--- |
| [GameConstants.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/GameConstants.kt) | `SignalTrap.Core/HighwayConstants.cs` | **1:1 transfer.** Real-world meters already match Unity units (`1 unit = 1 m`): `LaneWidth = 3.55f`, `RoadHalfWidth = 7.10f`, `ShoulderWidth = 0.65f`, `BarrierInnerX = ±7.75f`, `ExitLaneWidth = 4.20f`, `LapLengthM = 2400f`, `TrafficPoolCapacity = 7`, `PolicePoolCapacity = 3`. |
| [SignalTrapEngine.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/SignalTrapEngine.kt) | `SignalTrap.Core/SignalTrapAiEngine.cs` + `SignalTrapEventBus.cs` | **1:1 transfer** of `SignalDirection`, `PettyAiState`, `MergeQuality`, `SignalTrapConfig`, `ExitObjective`, `SignalTrapEvent` sealed hierarchy -> C# `readonly struct` events / interfaces (zero GC alloc!). Replace Compose `Color` with `uint rgbaHex` or `Color32`. |
| [TrafficAI.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/TrafficAI.kt) | `SignalTrap.Core/TrafficCarPool.cs` | **Direct port** of fixed-capacity pool (`capacity = 7`), speed bands per vehicle class, overtaking logic, LHT/RHT lane ordering. Add `GameObject` view-binding pool (`TrafficViewPool.cs`) driven purely by simulation IDs. |
| [PoliceAI.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/PoliceAI.kt) | `SignalTrap.Core/PoliceInterceptorPool.cs` | **Direct port** (`capacity = 3`), Heat 1–3 escalation, `INTERCEPT -> FLANK_AND_BOX -> WRECKED / EVADED`, `< 7m` capture check, `2.5s` bust fill. Hook strobe light patterns and siren Doppler audio into `PoliceView`. |
| [RashCatalog.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/RashCatalog.kt) + `RashWorldTracks.kt` | Unity **ScriptableObjects** (`VehicleDef.asset`, `BiomeTrackDef.asset`) | Export stats, mass, torque/RPM curves, LHT/RHT rules, speed unit, weather/exit metadata via a one-time JSON export script — **scrub trademarked car names first**. |
| [RashMonetization.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/RashMonetization.kt#L198-L220) | `SignalTrap.Services/IBillingPort.cs` + `IRewardedOfferPort.cs` | **1:1 interface port** — swap `LocalStorefrontBillingPort` for **Unity IAP / Google Play Billing v7** and `LocalRewardedOfferPort` for **AppLovin MAX / AdMob**. |
| [RashViewModel.kt](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/app/src/main/java/com/satishkumardhule/apexrash/rash/RashViewModel.kt) (4,488 lines) | Split cleanly: `RaceSessionController.cs`, `VehicleController.cs`, `EconomyService.cs`, `ProgressionStore.cs`, `SaveRepository.cs` | **Break up the monolith.** Simulation ticks in `FixedUpdate` (60 Hz fixed timestep, interpolated visuals in `Update`). |
| `ui/rash/gl3d/` (~7,700 lines) + `canvas2d/` + `ApexRashCanvas.kt` | **Retired** (replaced by URP scenes & prefabs) | Do **not** port procedural Kotlin meshes or GLSL shaders. |
| `game/SfxDsp.kt`, `SoundEffects.kt`, `RashMusicEngine.kt` | **Retired** (replaced by **FMOD Studio**) | Replace procedural synth DSP with recorded real-world audio banks. |

> **Important Coordinate Note:** Current `SignalTrapGlRenderer` uses OpenGL right-handed `-Z forward`. Unity is **left-handed `+Z forward`**. In `HighwayConstants` and `SignalTrapAiEngine`, invert `dz` sign conventions once in the adapter layer so core simulation logic remains crystal clear and bug-free.

---

## 7. Real-World Audio Pipeline (FMOD Studio)

Audio sells 40% of "real live view":
- **Engine Banks:** Multi-RPM **on-load / off-load dyno loop recordings** (Inline-4, V6 Twin-Turbo, V8 Crossplane, Flat-6, Electric WHINE) driven smoothly by `VehicleController.Rpm` and `ThrottleLoad`.
- **Exhaust & Turbo:** Randomized one-shot turbo flutter (*stututu*), shift bangs, and tunnel slap-back convolution reverb (`ReverbZone` toggled by spline tunnel tag).
- **Interior vs Exterior Snapshot:** Automatic FMOD snapshot when switching camera to `Cockpit`/`Dashcam` — low-pass filter (`~1.2–2.2 kHz` cut) on wind/traffic, crisp dry **turn-signal relay tick-tock**, louder chassis thuds over expansion joints.
- **Road & Environment:** Velocity-scaled tire scrub (dry vs wet asphalt hiss), high-speed wind shear, **Doppler pass-by whoosh** on traffic/oncoming rigs, pneumatic air-brake hiss from trucks, realistic police siren bounce, and crisp metallic scrape/crunch impacts.

---

## 8. Recommended Unity Project Layout

```text
signal-trap-unity/
├── Assets/
│   ├── _Project/
│   │   ├── Scripts/
│   │   │   ├── Core/                  # Pure C# .asmdef (no UnityEngine!) — constants, AI, events
│   │   │   ├── Gameplay/              # VehicleController, RaceSessionController, CameraRig
│   │   │   ├── Rendering/             # PlanarReflection, WeatherController, GraphicsTierManager
│   │   │   ├── Audio/                 # FmodVehicleAudio, FmodAmbienceBridge
│   │   │   ├── UI/                    # UI Toolkit HUD, DashClusterRT, GarageShowroom
│   │   │   └── Services/              # Billing, Ads, Firebase, PlayGames, PAD Loader
│   │   ├── Shaders/                   # SG_CarClearcoat, SG_RoadAsphaltWet, SG_WindshieldRain
│   │   ├── ScriptableObjects/         # Vehicles/, Biomes/, QualityTiers/, Economy/
│   │   ├── Prefabs/                   # HeroCars/, Traffic/, Police/, RoadSegments/
│   │   ├── Scenes/                    # Boot.unity, GarageShowroom.unity, Biome_*.unity
│   │   └── Addressables/              # Base, FastFollow, OnDemand group configs
│   └── Tests/
│       ├── EditMode/                  # Pure SignalTrap.Core deterministic NUnit suites
│       └── PlayMode/                  # Soak/FPS, barrier clamping, exit-ramp integration tests
├── FMODProject/                       # Real recorded automotive & biome banks
├── Packages/manifest.json
└── ProjectSettings/
```

**Repository Strategy:** Create a **dedicated repository** (e.g. `signal-trap-unity`) with **Git LFS** enabled for `.fbx`, `.png/.tga/.psd`, `.wav`, `.exr`, and `.bank` files. Keep `road-mobile-rash` frozen as the reference/prototype spec repo (or update its README to point to the new repo). Do **not** mix Unity `Library/` assets into the existing Gradle repository whose [android-ci.yml](file:///home/antigravity/satishkumar-dhule/road-mobile-rash/.github/workflows/android-ci.yml#L684-L983) enforces no `INTERNET`, blocks Filament, and fails above `25.0 MB` AAB.

---

## 9. Unity CI/CD & Testing Pipeline

| Stage | Tooling | Gate |
| :--- | :--- | :--- |
| **Pure Core Tests** | GitHub Actions (`game-ci/unity-test-runner`, EditMode) | Deterministic `SignalTrapAiEngine` baiting, barrier bounds, exit ramp math, economy invariants |
| **Android Build** | GameCI / Unity Build Automation (IL2CPP, ARM64, AAB + PAD packs) | Shader compilation errors = 0; base APK/AAB ≤ 90 MB |
| **Visual & Perf Soak** | Firebase Test Lab / local real-device bench (1 mid-range + 1 flagship Android) | **20-minute sustained race soak**: avg FPS ≥ 55 (Ultra) / ≥ 45 (Balanced), no thermal crash, PSS < RAM budget |
| **Crash / ANR Guard** | Firebase Crashlytics + Android Vitals | Crash-free ≥ 99.5%, ANR < 0.30% before rolling beyond soft launch |

---

## 10. Phased Delivery Roadmap (Realistic Small-Team Schedule)

```mermaid
flowchart LR
    P0["Phase 0 (Wk 1-2)<br/>Setup, IP Scrub & Spec Lock"] --> P1["Phase 1 (Wk 3-8)<br/>1-Biome Wet Live-View Slice"]
    P1 --> P2["Phase 2 (Wk 9-14)<br/>Core AI, Cockpit & FMOD Audio"]
    P2 --> P3["Phase 3 (Wk 15-24)<br/>Car Fleet, 3-5 Biomes & PAD"]
    P3 --> P4["Phase 4 (Wk 25-30)<br/>Thermal Tuning, SDKs & Soft Launch"]
```

- **Phase 0 — Foundations & Decisions (Weeks 1–2):**
  Create `signal-trap-unity` with Git LFS + Unity 6 LTS + URP Forward+, lock orientation (landscape vs portrait), export scrubbed fictional car/track JSON from Kotlin, purchase/license starter hero car + road Megascans + vehicle physics package, set up `SignalTrap.Core` `.asmdef` + EditMode tests.
- **Phase 1 — "Real Live View" Vertical Slice (Weeks 3–8) *(Go/No-Go Gate)*:**
  Build a **2 km looping Mumbai Coastal Wet Blue-Hour corridor** + 1 rigged hero car (exterior + cockpit) + 4 traffic vehicles + `SG_RoadAsphaltWet` + `SG_CarClearcoat` + `SG_WindshieldRain` + ACES/auto-exposure camera rig. **Gate:** Must hit **sustained 60 FPS on your target mid-high test phone** with < 1.8 GB RAM before writing garage menus or IAP.
- **Phase 2 — Core Gameplay & Audio Realism (Weeks 9–14):**
  Wire `TrafficCarPool`, `PoliceInterceptorPool`, 5th-lane Exit Ramp spawning, turn-signal fake-out slow-mo/reactions, working mirrors/dash RT, and FMOD recorded dyno/cabin/Doppler audio.
- **Phase 3 — Content Scaling & PAD Streaming (Weeks 15–24):**
  Scale to **8–10 fictional hero vehicles** with garage turntable PBR showroom (paint flake, wraps, calipers, plates, rev flames), add Biomes #2–#4, and configure Addressables + Play Asset Delivery (`install-time` / `fast-follow` / `on-demand`).
- **Phase 4 — Commercial Hardening & Soft Launch (Weeks 25–30):**
  Wire real Unity IAP / Play Billing v7, MAX/AdMob rewarded ads, Firebase Crashlytics/Analytics/Remote Config, Play Games cloud save & leaderboards, Adaptive Performance thermal governor, regional PPP pricing, and 2–3 week soft launch gate (**D1 ≥ 45%**, **Crash-free ≥ 99.5%**, **ANR < 0.30%**).

---

## 11. Top Risks & Mitigations

1. **Thermal throttling after 8–10 minutes** -> Never ship full-res planar reflections or 4-cascade shadows on mobile. Wire **Unity Adaptive Performance** on day one and run 20-minute soak tests in Phase 1.
2. **Shader compile stutter on first race** -> Use Unity 6 `GraphicsStateCollection` pre-warming during the boot/loading screen + minimize shader keyword permutations.
3. **Asset bloat killing conversion in 4G/India markets** -> Keep initial Play Store download strictly **< 100 MB** (`install-time` tightly budgeted), compress textures to **ASTC 6×6** everywhere except hero paint/road normals (**ASTC 4×4**), and stream Biomes #3–#5 `on-demand`.
4. **IP / Play Store rejection** -> Complete the trademark scrub **before** commissioning/buying 3D vehicle packs.
