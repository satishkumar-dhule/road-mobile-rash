# Unity 6 URP Revamp Pivot — Actionable Todo List & Dependency DAG

> **Source Spec:** [UNITY_6_URP_SPEC.md](./UNITY_6_URP_SPEC.md) · **Branch:** `feat/unity6-urp-rewrite`  
> **Strategy:** Break the pivot plan into independent, file-disjoint workstreams ordered by dependency DAG, executed with cost-optimized model routing (`flash` for bounded audits/bugfixes/UI/scaffolds, `inherit` for core physics/camera/orchestration, local `.NET` runner for zero-credit EditMode verification).  
> **Legend:** `[x]` Done · `[-]` In Progress · `[ ]` Pending · `[!]` External (Unity Editor / art assets / SDK keys / real device required)

---

## 1. Dependency DAG

```mermaid
flowchart TD
    subgraph Done["Prior Commits (3d139d6 / 605b364 / f82eb7b)"]
        CORE["P0-CORE: SignalTrap.Core (Pure C#)"]
        DATA["P0-DATA: Scrubbed JSON Catalogs"]
        SHAD["P1-SHAD: 6 URP HLSL Shaders"]
        REND["P1-REND: 9 Rendering Drivers"]
        AUD["P2-AUD: Audio Bridges + Fallback"]
        SVC["P2-SVC: 8 Services & SDK Adapters"]
        DEFS["P0-DEFS: ScriptableObject DataDefs"]
        UXML["P2-UXML: 4 UXML/USS Screens"]
        EM["P0-EM: 8 EditMode Test Suites"]
    end

    subgraph W1["Wave 1 — Parallel Disjoint Subagents"]
        FIX["FIX-01..07: Shader/Service/USS/Asmdef Bugs (flash)"]
        GP["GP-01..09: Gameplay Runtime Stack (inherit)"]
        UI["UI-01..05: UI Toolkit Controllers (flash)"]
        ED["ED-01..06: Editor Importer, Scene Builder & CI Build (flash)"]
        QA["QA-01..04 + FMOD-01..02: PlayMode Tests & FMOD Spec (flash)"]
    end

    subgraph W2["Wave 2 — Integration & Automated Verification"]
        INT["INT-01: Wire UI <-> RaceSession <-> GameFlow"]
        VER["VER-01..03: dotnet Build + All EditMode Tests + Static Cross-Ref Audit"]
    end

    subgraph Ext["External / Studio Gates (Cannot Execute Headlessly)"]
        ART["EXT-01: Licensed 3D Hero/Traffic/Cockpit & Megascans"]
        U6["EXT-02: Unity 6000.0.32f1 Import, Scene Gen & Baking"]
        FMOD_B["EXT-03: FMOD Studio Recorded .bank Authoring"]
        SDKS["EXT-04: Unity IAP, MAX, Firebase, GPGS Keys"]
        SOAK["EXT-05: 20-Min Android Device Soak & Soft Launch"]
    end

    CORE --> GP & UI & ED & QA
    DATA --> ED
    DEFS --> ED & GP & UI
    SHAD --> FIX
    REND --> FIX & GP
    SVC --> FIX & GP & UI
    AUD --> GP & QA
    UXML --> FIX & UI

    FIX & GP & UI & ED & QA --> INT --> VER
    VER --> U6 --> SOAK
    ART --> U6
    FMOD_B --> U6
    SDKS --> U6
```

---

## 2. Already Completed Baseline (Commits `3d139d6`, `605b364`, `f82eb7b`)

- [x] **P0-01** Target repo layout under `unity/`, `ProjectVersion.txt` (`6000.0.32f1`), `Packages/manifest.json`, `.gitattributes` (Git LFS rules), `.gitignore`, `unity/README.md`, `.github/workflows/unity-ci.yml`. *(No deps)*
- [x] **P0-02** Trademark scrub & repeatable JSON export script (`unity/Tools/export_catalog.py`) -> 6 scrubbed JSON catalogs (`18` vehicles, `56` tracks, `5` biomes, `5` operators, `audio_banks.json`, `monetization.json`; **0 trademark hits**). *(No deps)*
- [x] **P0-03** Pure C# `SignalTrap.Core` assembly (`noEngineReferences: true`, `+Z` forward): `HighwayConstants`, `Models`, `CatalogDtos`, `MonetizationModels`, `MonetizationPorts`, `ProgressionEconomy`, `SignalTrapAiEngine`, `SignalTrapEventBus`, `TrafficCarPool`, `PoliceInterceptorPool`. *(No deps)*
- [x] **P0-04** ScriptableObject DataDefs under `Gameplay/DataDefs/`: `VehicleDef`, `BiomeDef`, `BiomeTrackDef`, `OperatorDef`, `AudioBankDef`, `EconomyCatalogDef`. *(Depends on: P0-03)*
- [x] **P0-05** 8 NUnit EditMode test suites under `unity/Assets/Tests/EditMode/` (`CatalogJsonIntegrityTests`, `HighwayConstantsTests`, `MonetizationPortsTests`, `PoliceInterceptorPoolTests`, `ProgressionEconomyTests`, `SignalTrapAiEngineTests`, `SignalTrapEventBusTests`, `TrafficCarPoolTests`). *(Depends on: P0-03)*
- [x] **P1-01** 6 URP HLSL shaders under `Assets/_Project/Shaders/`: `CarClearcoat`, `RoadAsphaltWet`, `WindshieldRain`, `PoliceStrobeEmissive`, `ExhaustHeatHaze`, `VolumetricLightCone`. *(No deps)*
- [x] **P1-02** 9 Rendering runtime scripts (`QualityTierDef`, `GraphicsTierManager`, `VehicleMaterialDriver`, `PoliceStrobeDriver`, `ExhaustVfxDriver`, `WeatherController`, `PlanarReflectionController`, `MirrorRenderTargetController`, `ShaderWarmupRunner`). *(Depends on: P0-03, P1-01)*
- [x] **P2-01** Audio runtime layer (`ProceduralFallbackAudio`, `FmodVehicleAudio`, `FmodAmbienceBridge`). *(Depends on: P0-03)*
- [x] **P2-02** Services & SDK adapter layer (`SaveRepository`, `ProgressionStore`, `EconomyService`, `PlayBillingAdapter`, `MaxMediationAdapter`, `AnalyticsTelemetryAdapter`, `CloudLeaderboardAdapter`, `AddressablesBiomeLoader`). *(Depends on: P0-03)*
- [x] **P2-03** 4 UI Toolkit UXML/USS screens (`MainMenu`, `RaceHud`, `DashCluster`, `GarageShowroom`). *(No deps)*

---

## 3. Audit-Discovered Bug Fixes (Wave 1 — `FIX-*`, Model: `flash`)

- [x] **FIX-01** Fix planar reflection uniform mismatch: `PlanarReflectionController` now sets `_PlanarReflEnabled` matching `RoadAsphaltWet.shader`. *(Depends on: P1-01, P1-02)*
- [x] **FIX-02** Fix windshield rain vector type bug: `WeatherController` now calls `SetVector("_VelocityShear", new Vector4(0f, velocityShear, 0f, 0f))` matching `WindshieldRain.shader`. *(Depends on: P1-01, P1-02)*
- [x] **FIX-03** Set global shader uniforms (`_Wetness`, `_CalmMode`, `_GlobalWindShear`) in `WeatherController` and `GraphicsTierManager`, removing `_LocalWetnessOffset` double-counting. *(Depends on: P1-02)*
- [x] **FIX-04** Add `Unity.Addressables` / `Unity.ResourceManager` references and `versionDefines` (`com.unity.addressables` -> `ADDRESSABLES_ENABLED`) in `SignalTrap.Services.asmdef`. *(Depends on: P2-02)*
- [x] **FIX-05** Add `#nullable enable` where C# nullable syntax is used (`SaveRepository.cs`, `AnalyticsTelemetryAdapter.cs`, `AddressablesBiomeLoader.cs`, `CloudLeaderboardAdapter.cs`) to eliminate `CS8632` warnings. *(Depends on: P2-02)*
- [x] **FIX-06** Remove unsupported CSS `order:` properties in `RaceHud.uss` so Unity Yoga does not emit warnings or ignore portrait layout. *(Depends on: P2-03)*
- [x] **FIX-07** Add `.hidden { display: none; }` utility class to `GarageShowroom.uss` for consistency with `MainMenu.uss` and `RaceHud.uss`. *(Depends on: P2-03)*

---

## 4. Gameplay Runtime Stack (Wave 1 — `GP-*`, Model: `inherit`)

- [x] **GP-01** `PlayerInputController.cs` — Unity Input System + legacy fallback; supports Landscape and Portrait one-thumb drag steer, left/right blinker tap, double-pump fake signal detection, horn/high-beam, nitro hold/swipe, brake, camera cycle, pause. *(Depends on: P0-03)*
- [x] **GP-02** `VehicleController.cs` — 4-wheel raycast suspension + Pacejka lateral slip + deterministic lateral clamping via `HighwayConstants.ComputePlayerLateralBounds`, RPM/gear/throttle/brake/boost/heat/damage physics from `VehicleDef`, feeds material/exhaust/audio drivers. *(Depends on: P0-03, P0-04, P1-02, P2-01)*
- [x] **GP-03** `RoadSplineGenerator.cs` — Modular road segment pool, 5th-lane deceleration exit ramp, Jersey barriers, expansion-joint seams (`LapLengthM`), and tunnel trigger volumes matching `HighwayConstants`. *(Depends on: P0-03, P0-04)*
- [x] **GP-04** `TrafficViewPool.cs` — Pre-allocated `GameObject` view pool synced by simulation ID to `TrafficCarPool.CurrentList` with `MaterialPropertyBlock` tinting, brake/blinker emitters, and quality-tier draw-distance culling. *(Depends on: P0-03, P1-02)*
- [x] **GP-05** `PoliceViewPool.cs` — Pre-allocated 3-unit interceptor pool synced to `PoliceInterceptorPool.CurrentList`, wired to `PoliceStrobeDriver` (Calm Mode compliant) and siren telemetry. *(Depends on: P0-03, P1-02)*
- [x] **GP-06** `LiveViewCameraRig.cs` — 4 presets (`LiveCam`, `DriverPov`, `SpeedCam`, `ArcadeChase`), speed FOV ramp, roll/yaw lag, expansion-joint cadence shake, lateral G-force head lag, near-miss buffeting, fake-out slow-mo whip, Comfort/Calm Mode toggle, mirror RT toggle. *(Depends on: P0-03, P1-02)*
- [x] **GP-07** `RaceSessionController.cs` — 60 Hz `FixedUpdate` orchestrator connecting `TrafficCarPool`, `PoliceInterceptorPool`, `SignalTrapAiEngine`, `SignalTrapEventBus`, `VehicleController`, view pools, camera rig, road generator, weather, audio, pickups, heat/bust timers, slow-mo, and first-run rigged bait tutorial hook. *(Depends on: GP-01..GP-06, P2-01, P2-02)*
- [x] **GP-08** `GarageTurntableController.cs` — Orbit turntable camera, vehicle preview swap strictly by `VehicleDef.carKind` (never `id`), live paint/clearcoat/underglow/flame preview, and rev-flame trigger. *(Depends on: P0-04, P1-02)*
- [x] **GP-09** `GameFlowController.cs` — Boot -> `ShaderWarmupRunner` -> Menu / Garage / Race scene transitions via `AddressablesBiomeLoader`, wiring persistent `SaveRepository`, `ProgressionStore`, `EconomyService`, `PlayBillingAdapter`, `MaxMediationAdapter`, `AnalyticsTelemetryAdapter`, `CloudLeaderboardAdapter`, and `GraphicsTierManager`. *(Depends on: P1-02, P2-02, GP-07, GP-08)*

---

## 5. UI Toolkit Controllers (Wave 1 — `UI-*`, Model: `flash`)

- [x] **UI-01** `SignalTrap.UI.asmdef` referencing `Core`, `Gameplay`, `Rendering`, `Services`, `Audio` (strictly acyclic). *(Depends on: P0-03, P0-04, P1-02, P2-01, P2-02)*
- [x] **UI-02** `MainMenuController.cs` — Binds `MainMenu.uxml` elements (14/14 verified), dynamically builds `.biome-card` items with Addressables download badges, quality tier cycler, settings drawer, portrait/landscape class toggle. *(Depends on: P2-03, UI-01)*
- [x] **UI-03** `RaceHudController.cs` — Binds `RaceHud.uxml` elements (57/57 verified), heat pips, bust bar, exit banner + arrows, reaction PIP + timer fill, exit stamp, calm/camera toggles, dashcam `● REC` metadata, speed/gear/nitro/health cluster, summary overlay, and C# portrait element reordering (`Insert`/`SendToBack`/`BringToFront`). *(Depends on: P2-03, UI-01)*
- [x] **UI-04** `DashClusterController.cs` — Binds `DashCluster.uxml` (15/15 verified, 1024×1024 RT) with live `Painter2D` tachometer arc, speed/gear/RPM, blinker arrows, ABS/ENG/HEAT telltales, nitro/health bars. *(Depends on: P2-03, UI-01)*
- [x] **UI-05** `GarageShowroomController.cs` — Binds `GarageShowroom.uxml` (23/24 interactive bindings verified), dynamic car cards, spec bars, PAINT/UNDERGLOW/FLAMES tabs, swatch chips, wallet readout, buy/equip via `EconomyService`. *(Depends on: P2-03, UI-01)*

---

## 6. Editor Tooling & CI Build Pipeline (Wave 1 — `ED-*`, Model: `flash`)

- [x] **ED-01** `SignalTrap.Editor.asmdef` (`includePlatforms: ["Editor"]`, guarded `versionDefines` for Addressables Editor & URP). *(Depends on: UI-01)*
- [x] **ED-02** `CatalogJsonImporter.cs` — Menu `SignalTrap/Import JSON Catalogs`; parses actual `Data/*.json` schemas (`"items"` wrappers, `#RRGGBB` hex colors, `heroBiomeId`, `impactMult`, FMOD `audio_banks.json`, full `monetization.json`) into typed ScriptableObjects under `Assets/_Project/ScriptableObjects/`. *(Depends on: P0-02, P0-04, ED-01)*
- [x] **ED-03** `QualityTierAssetGenerator.cs` — Menu `SignalTrap/Generate Quality Tiers`; creates `Low.asset`, `Balanced.asset`, `UltraLive.asset` via `QualityTierDef.PopulateDefaults`. *(Depends on: P1-02, ED-01)*
- [x] **ED-04** `VerticalSliceSceneBuilder.cs` — Menu `SignalTrap/Build Vertical Slice Scene`; scaffolds `Boot.unity`, `GarageShowroom.unity`, `Biome_MumbaiWetNight.unity` and registers them in `EditorBuildSettings.scenes`. *(Depends on: ED-02, ED-03, GP-09, UI-02..UI-05)*
- [x] **ED-05** `AndroidBuildPipeline.cs` — `SignalTrap.Editor.AndroidBuildPipeline.BuildAndroidDebugApk` & `BuildAndroidAab` (matches `unity-ci.yml` & `unity/README.md`: ARM64, IL2CPP, `minSdk 28`, Vulkan primary, ASTC, env-var signing). *(Depends on: ED-01)*
- [x] **ED-06** `AddressablesSetupTool.cs` — Configures `install-time`, `fast-follow`, `on-demand` PAD group definitions per spec §5 (guarded behind `ADDRESSABLES_EDITOR_ENABLED`). *(Depends on: ED-01)*

---

## 7. PlayMode Tests, FMOD & Asset Specs (Wave 1 — `QA-*` / `FMOD-*`, Model: `flash`)

- [x] **QA-01** `unity/Assets/Tests/PlayMode/SignalTrap.Tests.PlayMode.asmdef` + `BarrierClampingPlayModeTests.cs`. *(Depends on: P0-03)*
- [x] **QA-02** `ExitRampIntegrationTests.cs` & `AudioAndCameraPlayModeTests.cs`. *(Depends on: P0-03, P1-02, P2-01)*
- [x] **QA-03** `PerformanceSoakPlayModeTests.cs` (3,600-tick GC allocation / fixed-step determinism soak). *(Depends on: P0-03)*
- [x] **FMOD-01** `unity/FMODProject/README.md`, `AUDIO_MIX_SPEC.md`, and `fmod_bank_manifest.json` mapped 1:1 from `audio_banks.json` (6 banks, 52 entries, 105 refs / 83 unique paths). *(Depends on: P0-02, P2-01)*
- [x] **FMOD-02** `unity/ProjectSettings/AndroidBaselineSpec.md` & `unity/Assets/_Project/Prefabs/README.md` (LOD budgets, sockets, layers, PAD budgets). *(Depends on: P0-01)*

---

## 8. Integration & Automated Verification (Wave 2)

- [x] **INT-01** Wire `RaceHudController` / `MainMenuController` / `GarageShowroomController` / `DashClusterController` events and telemetry cleanly to `RaceSessionController`, `GarageTurntableController`, and `GameFlowController` via `RaceUiBridge.cs` and `MenuFlowBridge.cs` (attached in `VerticalSliceSceneBuilder.cs`) with zero circular asmdef deps. *(Depends on: GP-07..09, UI-02..05)*
- [x] **VER-01** Compile `SignalTrap.Core` + execute all 8 EditMode NUnit test suites locally via `.NET 8` zero-NuGet runner (in scratch dir — keeps repo clean). **Result:** `fixtures=8 passed=59 failed=0`. *(Depends on: P0-03, P0-05)*
- [x] **VER-02** Run static audit script checking all `.cs`, `.asmdef`, `.shader`, `.uxml`, `.uss`, and `.json` files: **Result:** `17` JSON/asmdefs (`9` acyclic asmdefs), `65` C# files, `6` shaders (`107` props/globals), `4` UXML screens, `0` errors, `1` optional warning (`btn-brake` in `RaceHudController`), `0` trademark hits, `0` `UnityEngine` imports in `Core/`, `0` duplicate symbols, `100%` `CatalogJsonImporter` top-level field match (`invalid=[]`). *(Depends on: FIX-*, GP-*, UI-*, ED-*, QA-*, INT-01)*
- [x] **VER-03** Updated this file with final verification evidence (`SignalTrap.Core` rebuilt on .NET 10 / C# 9.0 with `0` warnings / `0` errors; working tree ready on `feat/unity6-urp-rewrite` pending commit/push & Unity 6 Editor import `EXT-02`). *(Depends on: VER-01, VER-02)*

---

## 9. External Milestones (Require Unity 6 Editor, Licensed Assets, Keys, or Hardware)

- [!] **EXT-01 (Phase 0/1/3)** Source/license fictionalized rigged 3D hero vehicles (exterior + cockpit), 7 traffic archetypes, 3 police interceptors, and Megascans asphalt/barriers/props within spec §5 triangle & ASTC budgets.
- [!] **EXT-02 (Phase 1)** Open `unity/` in Unity `6000.0.32f1`, run `SignalTrap -> Import JSON Catalogs`, `Generate Quality Tiers`, `Build Vertical Slice Scene`, bake APV/lightmaps, capture `GraphicsStateCollection`, and verify 0 console errors.
- [!] **EXT-03 (Phase 2)** Record/author FMOD Studio `.bank` files matching `unity/FMODProject/fmod_bank_manifest.json` and enable `FMOD_ENABLED`.
- [!] **EXT-04 (Phase 4)** Import Unity IAP / Play Billing v7, AppLovin MAX, Firebase, and GPGS SDK packages, add scripting defines & GitHub Actions secrets (`UNITY_LICENSE`, `UNITY_EMAIL`, `UNITY_PASSWORD`, keystore).
- [!] **EXT-05 (Phase 1/4)** Run 20-minute Android real-device thermal soak tests (SD 778G / SD 8 Gen 2+), soft launch gate (`D1 ≥ 45%`, `Crash-free ≥ 99.5%`, `ANR < 0.30%`, `base.aab ≤ 90 MB`).
