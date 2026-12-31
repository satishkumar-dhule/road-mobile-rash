# Unity 6 URP — 10-Stage Mobile AAA Upgrade Plan (Vertical-Slicing Deep Modules)

> **Branch:** `feat/unity6-urp-rewrite` · **Engine:** Unity `6000.0.32f1` · **Pipeline:** URP `17.0.3` (Mobile 60 FPS Budget)  
> **Related Docs:** [UNITY_6_URP_SPEC.md](./UNITY_6_URP_SPEC.md) · [UNITY_6_PIVOT_TODO.md](./UNITY_6_PIVOT_TODO.md) · [AGENTS.md](../AGENTS.md)  
> **Execution Rule:** Execute **one vertical slice (phase) at a time**. Wait for explicit **"Proceed"** before starting the next slice. Zero regression to existing touch/drag/signal controls, `SignalTrap.Core` pure C# 9.0 simulation, or core game loop.

---

## 1. Architecture Strategy: Deep Vertical Slices

Instead of scattering shallow helper classes across horizontal layers, each phase ships as a **deep vertical module**:

- **Minimal public surface** (1–4 entry points per slice) so callers stay decoupled and easy to test.
- **Substantial hidden internals** (pooling, non-alloc physics buffers, spring-damper math, Shader Graph / URP wiring, Editor builders, Inspector defaults).
- **Strictly acyclic `.asmdef` placement:** `Core -> {Audio, Rendering, Services} -> Gameplay -> UI -> Editor`.
- **Hard 60 FPS mobile guardrails (enforced by `./scripts/check.sh strict`):**
  - Zero `Instantiate`/`Destroy`, `System.Linq`, or heap allocations inside `Update` / `FixedUpdate` / `LateUpdate`.
  - Low draw calls via SRP Batcher, Static Batching, `LODGroup`, and `Graphics.DrawMeshInstanced`.
  - No SSR, no heavy SSAO, no Motion Blur, no default planar reflection RTs on mobile tiers.
  - Every C# script `<= 1000` lines.

```mermaid
flowchart TD
    S1["Slice 1: KitbashLookDevSlice<br/>(Stages 1-2: Prefab Variants, LOD, Clearcoat, 128px Probe)"]
    S2["Slice 2: LivingWorldSlice<br/>(Stages 3-4: Instanced Crowd + Spline Traffic)"]
    S3["Slice 3: AtmosphereRoadSlice<br/>(Stages 5-6: Golden Hour ACES/Bloom + Noise Puddle Shader)"]
    S4["Slice 4: TactilePhysicsSlice<br/>(Stages 7-8: Chassis Suspension Rig + Pooled Crash Rig)"]
    S5["Slice 5: JuiceTimeSlice<br/>(Stages 9-10: Pooled VFX + TimeManager Slow-Mo)"]

    S1 --> S2 --> S3 --> S4 --> S5
```

---

## 2. Live Audit Findings (Baseline Before Slice 1)

| Finding | Location | Resolution Slice |
| :--- | :--- | :--- |
| `unity/Assets/_Project/Prefabs/` contains only `README.md` (no `.prefab`/`.fbx` meshes yet) | `unity/Assets/_Project/Prefabs/` | Slice 1 (`KitbashPrefabBuilder`) |
| `ReflectionProbe` uses `Realtime` with default resolution (no 128 px / time-slice cap) | `VerticalSliceSceneBuilder.cs:111-154` | Slice 1 (`ClearcoatMaterialBuilder`) |
| No sidewalk/beach pedestrian crowd system | Missing | Slice 2 (`CrowdInstancedSystem`) |
| No ambient spline/raycast cruising traffic enhancer | Missing (Core `TrafficCarPool` exists & stays untouched) | Slice 2 (`AmbientSplineTrafficManager`) |
| `enableMotionBlur = true` on `UltraLive` (violates mobile budget) | `QualityTierDef.cs:95-97` | Slice 3 |
| `enablePlanarReflection = true` on `Balanced` & `UltraLive` (expensive on mobile TBDR) | `QualityTierDef.cs:78,95`, `RoadAsphaltWet.shader:343-350` | Slice 3 (replace with world-space noise puddle mask, `Smoothness = 0.95`) |
| `com.unity.cinemachine` not installed | `unity/Packages/manifest.json` | Slice 4 (optional `#if CINEMACHINE_ENABLED` + `LiveViewCameraRig.TriggerImpactShake` fallback) |
| No pooled kinematic→dynamic `Rigidbody` crash/flip takeover | Missing | Slice 4 (`CrashRigController`) |
| No pooled tire smoke / wet spray / metallic spark `ParticleSystem` prefabs | Only `ExhaustVfxDriver.cs` exists | Slice 5 (`VehicleVfxPool`) |
| Raw `Time.timeScale` snaps without proportional `Time.fixedDeltaTime = 0.02f * Time.timeScale` | `RaceSessionController.cs:490-1291`, `GameFlowController.cs:234-251` | Slice 5 (`TimeManager`) |

---

## 3. Deep Vertical Slice Contracts

### Slice 1 — `KitbashLookDevSlice` *(Phase 1: Stages 1 & 2)*
- **Deep goal:** Upgrade primitive graybox geometry to modular LOD-ready Prefab Variants with clearcoat automotive paint and bounded 128 px reflections.
- **Public API:**
  - `SignalTrap.Editor.KitbashPrefabBuilder.BuildAllModularPrefabs()` (`MenuItem` + batchmode)
  - `SignalTrap.Editor.ClearcoatMaterialBuilder.BuildClearcoatPresets()` (`MenuItem` + batchmode)
- **Hidden internals:**
  - Generates Prefab Variants (`HeroCar`, `Traffic`, `Police`, `HotelFacade`, `PalmTree`, `Streetlamp`) preserving sockets (`Wheel_*`, `Exhaust_*`, `DriverEye`, `Mirror_L/R/Rear`, `StrobeBar`).
  - Adds `LODGroup` (`LOD0` 60% / `LOD1` 25% / `LOD2` 8% / cull < 3%), `StaticEditorFlags` (`BatchingStatic | OccluderStatic | OccludeeStatic`) on environment props, and GPU Instancing on shared materials.
  - Tunes `SignalTrap/CarClearcoat` defaults + provides `URP/Lit` Clearcoat material preset (`Metallic = 0.85`, `Smoothness = 0.90`, `Clear Coat = 1.0`, `Clear Coat Smoothness = 0.96`) and Shader Graph node recipe.
  - Locks `ShowroomReflectionProbe` & `EnvironmentReflectionProbe` in `VerticalSliceSceneBuilder.cs` to `resolution = 128`, `timeSlicingMode = IndividualFaces` (or `Baked` for static corridors).
- **Files:** `unity/Assets/_Project/Scripts/Editor/KitbashPrefabBuilder.cs`, `ClearcoatMaterialBuilder.cs`, `VerticalSliceSceneBuilder.cs`.
- **Gate:** Zero harness violations; Inspector & Shader Graph docs included; batchmode-safe when imported into Unity `6000.0.32f1`.

### Slice 2 — `LivingWorldSlice` *(Phase 2: Stages 3 & 4)*
- **Deep goal:** Populate sidewalks/beaches and flanking lanes with zero-GC ambient life while preserving deterministic `SignalTrap.Core` Signal Trap baiting.
- **Public API:**
  - `CrowdInstancedSystem` (`Initialize(Transform origin)`, `StepCrowd(float playerZ, float dt)`)
  - `AmbientSplineTrafficManager` (`Initialize(SplineContainer[] lanes)`, `StepTraffic(float playerZ, float dt)`)
- **Hidden internals:**
  - Pre-allocated `Matrix4x4[1023]` ring buffer using `Graphics.DrawMeshInstanced` (one draw call per mesh/material batch) plus optional pooled `Animator` pedestrian tier locked to `AnimatorCullingMode.CullUpdateTransforms`.
  - Pooled taxis, civilian sedans, and police cruisers following `Unity.Splines` waypoints with `Physics.RaycastNonAlloc` (pre-allocated 8-hit buffer), speed variance, and smooth lateral lane-switching.
  - Zero edits to `TrafficCarPool.cs` / `PoliceInterceptorPool.cs` Signal Trap mechanics.
- **Files:** `unity/Assets/_Project/Scripts/Gameplay/CrowdInstancedSystem.cs`, `AmbientSplineTrafficManager.cs`, opt-in hook in `RaceSessionController.cs`.
- **Gate:** `PERF-01`/`PERF-02` clean (zero LINQ, zero `Update`/`FixedUpdate` allocations).

### Slice 3 — `AtmosphereRoadSlice` *(Phase 3: Stages 5 & 6)*
- **Deep goal:** Deliver cinematic Golden Hour lighting and mirror-gloss wet puddles on mobile TBDR GPUs **without** Motion Blur, SSR, SSAO, or planar reflection RTs.
- **Public API:**
  - `GoldenHourAtmosphereController.ApplyPreset(BiomeDef biome)`
  - `SignalTrap/RoadAsphaltWet` procedural puddle controls (`_UsePlanarReflection`, `_PuddleNoiseScale`, `_PuddleSmoothness = 0.95`)
- **Hidden internals:**
  - Sets `enableMotionBlur = false` across all tiers and `enablePlanarReflection = false` by default in `QualityTierDef.cs`.
  - Configures low-angle warm Directional Light (`pacific_golden_hour` palette: `14°` elevation, `#FFE0A3`), procedural gradient sunset Skybox, `FogMode.ExponentialSquared`, and single Global Volume (`ACES` Tonemapping + Fast `Bloom`).
  - Adds world-space 2-octave procedural noise puddle mask in `RoadAsphaltWet.shader` forcing `Smoothness = 0.95` inside puddles (Skybox + 128 px Probe + emissive highlights), plus step-by-step URP Shader Graph node guide.
- **Files:** `unity/Assets/_Project/Scripts/Rendering/QualityTierDef.cs`, `GoldenHourAtmosphereController.cs`, `unity/Assets/_Project/Shaders/RoadAsphaltWet.shader`, `unity/Assets/_Project/Scripts/Editor/GoldenHourSceneSetup.cs`.
- **Gate:** `PERF-03` mobile TBDR shader audit clean (no `discard`/`clip`, no loops > 16, no `#pragma target 5.0`).

### Slice 4 — `TactilePhysicsSlice` *(Phase 4: Stages 7 & 8)*
- **Deep goal:** Give hero and struck traffic vehicles heavy, responsive weight and cinematic crash flip/spinouts with zero control regressions.
- **Public API:**
  - `ChassisSuspensionRig.SyncVisuals(float pitchDeg, float rollDeg, float heaveM, float steerDeg, float wheelSpinDeg, float dt)`
  - `CrashRigController.TryTriggerCrash(GameObject pooledVehicle, in Vector3 hitPoint, in Vector3 impactVelocity, float massKg)`
  - `CrashRigController.ResetToKinematic(GameObject pooledVehicle)`
- **Hidden internals:**
  - Critically damped spring-damper pitch/roll/heave chassis tilt + 4-wheel steer/spin hub rotation consuming existing `VehicleController` telemetry (preserves `PlayerInputController` touch/tilt and `HighwayConstants` bounds).
  - Switches hit traffic/police vehicles above velocity threshold from kinematic to dynamic `Rigidbody`, applies `AddForceAtPosition` + `AddTorque`, triggers `CinemachineImpulseSource` (`#if CINEMACHINE_ENABLED`) or existing `LiveViewCameraRig.TriggerImpactShake`, and recycles back to kinematic pool cleanly after cooldown.
- **Files:** `unity/Assets/_Project/Scripts/Gameplay/ChassisSuspensionRig.cs`, `CrashRigController.cs`, light integration hooks in `VehicleController.cs`, `TrafficViewPool.cs`, `PoliceViewPool.cs`.
- **Gate:** Zero `Instantiate`/`Destroy` on crash or reset; `QUAL-08`/`PERF-02` clean.

### Slice 5 — `JuiceTimeSlice` *(Phase 5: Stages 9 & 10)*
- **Deep goal:** Add pooled drift/spray/spark feedback and jitter-free smooth slow-motion tied to FOV and audio pitch.
- **Public API:**
  - `VehicleVfxPool.EmitDriftSmoke(in Vector3 pos, float slip01)`
  - `VehicleVfxPool.EmitWetSpray(in Vector3 pos, float wetness01, float speed01)`
  - `VehicleVfxPool.EmitImpactSparks(in Vector3 contactPoint, in Vector3 normal, float intensity01)`
  - `TimeManager.Instance.RequestSlowMo(float targetScale, float durationSec, float blendInSec = 0.08f, float blendOutSec = 0.25f)`
  - `TimeManager.Instance.SetPaused(bool paused)` / `ResetImmediate()`
- **Hidden internals:**
  - Ring-buffered `ParticleSystem` pools (`URP/Particles/Unlit`, capped `maxParticles`, zero runtime allocs) + Editor prefab generator (`VfxPrefabBuilder.cs`).
  - Smooth unscaled lerp down to `0.35f` with **proportional `Time.fixedDeltaTime = 0.02f * Time.timeScale`** (eliminates physics jitter!), camera FOV zoom hook on `LiveViewCameraRig`, `AudioMixer` exposed pitch shift, and existing `FmodVehicleAudio`/`ProceduralFallbackAudio` `timeScale` feed.
  - Replaces direct `Time.timeScale = ...` mutations in `RaceSessionController.cs` and `GameFlowController.cs`.
- **Files:** `unity/Assets/_Project/Scripts/Rendering/VehicleVfxPool.cs`, `unity/Assets/_Project/Scripts/Editor/VfxPrefabBuilder.cs`, `unity/Assets/_Project/Scripts/Gameplay/TimeManager.cs`, `RaceSessionController.cs`, `GameFlowController.cs`.
- **Gate:** `./scripts/check.sh strict` green; zero direct `Time.timeScale` snaps outside `TimeManager`.

---

## 4. Progress Tracker

- [x] **Slice 1 — `KitbashLookDevSlice`** *(Stages 1–2)* — `KitbashPrefabBuilder.cs`, `ClearcoatMaterialBuilder.cs`, `VerticalSliceSceneBuilder.cs` (128 px probes), `AndroidBuildPipeline.BootstrapAll()` wired.
- [x] **Slice 2 — `LivingWorldSlice`** *(Stages 3–4)* — `CrowdInstancedSystem.cs` (`DrawMeshInstanced` 1023-slot + `CullUpdateTransforms` pool), `AmbientSplineTrafficManager.cs` (`Unity.Splines` + `RaycastNonAlloc[8]` + smooth lane switching), `SignalTrap.Gameplay.asmdef` (`SPLINES_ENABLED`); decoupled via optional `followTarget` (keeping `RaceSessionController.cs` untouched).
- [ ] **Slice 3 — `AtmosphereRoadSlice`** *(Stages 5–6)* — Waiting for `"Proceed"`
- [ ] **Slice 4 — `TactilePhysicsSlice`** *(Stages 7–8)* — Pending Slice 3
- [ ] **Slice 5 — `JuiceTimeSlice`** *(Stages 9–10)* — Pending Slice 4

---

## 5. Verification Note

Unity `6000.0.32f1` Editor is not installed in the remote cloud VM; each slice is verified statically via `./scripts/check.sh strict` (anti-slop, acyclic `.asmdef`, `SignalTrap.Core` C# 9.0 compile, hot-path GC/lookup checks, TBDR shader checks, security checks) and comes with exact Inspector & Shader Graph steps. Real visual/FPS verification happens in Unity Editor or `Unity 6 CI` once GameCI secrets (`EXT-04`) and licensed art assets (`EXT-01`) are in place.
