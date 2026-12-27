# Detailed Execution Plan: 10x Graphics & Gameplay (Swarm-of-Swarm, Deep Delegation)

## 0) Mission
Deliver the 10 identified improvements to `Apex Rash` with zero APK-bloat, zero forbidden deps, regional authenticity for all 56 tracks, stronger gameplay feel, and CI-verifiable proof (screenshots/video/tests).

**Success criteria (global):**
- All 10 fixes merged via reviewed PRs with green CI (all 5 workflows where applicable).
- `app/src/test/` remains authoritative; unit tests pass and CI fails on 0 JUnit XMLs.
- No forbidden patterns (`ui.rash.gl`, Filament/Firebase/Room/Retrofit/Moshi/OkHttp/Coil, banned strings). `res/` <= 4.0 MB. Only `VIBRATE` permission. No new native `.so`.
- Emulator capture shows **Home 3D, Garage 3D, Tracks 3D, India race, non-India race, race action, settings/pause** with non-black frames.
- Preserved `testTag`s/contracts remain intact (see `PROJECT.md` guardrails).

## 1) Baseline (from repo)
- M0 complete (`e4ff792`, #8/#5 merged). M1/M3/M5 are IN_PROGRESS in worktrees: `/home/antigravity/worktrees/wt-m1` (`feat/m1-regional-packs-logic`), `/home/antigravity/worktrees/wt-m3` (`feat/m3-render3d-core`), `/home/antigravity/worktrees/wt-m5` (`feat/m5-e2e-media-capture`). M2/M4/M6 planned.
- Key runtime files: `app/src/main/java/com/satishkumardhule/apexrash/MainActivity.kt`, `rash/RashViewModel.kt`, `rash/RashWorldTracks.kt`, `ui/rash/ApexRashCanvas.kt`, `ui/rash/RashRaceScreen.kt`, `ui/rash/RashTrackVisuals.kt`, `ui/rash/RashSceneryRenderer.kt`, `ui/rash/RashHazardRenderer.kt`, `ui/rash/RashVehicleSprites.kt`, `ui/rash/RashMobileControls.kt`, `ui/rash/RashCockpitOverlay.kt`, `game/RashMusicEngine.kt`, `game/SoundEffects.kt`.
- Known gaps to address: no `RashRegionPacks.kt` yet in wt-m1; splash not held (`MainActivity.kt` uses plain `installSplashScreen()`); SHIMMER/frost/render issues tracked in PROJECT; CI/media hardening tracked in M5.

## 2) Swarm-of-Swarm Topology (Deep Delegation)

### Layer 0 — Meta-Orchestrator (1)
**Role:** owns scope, dependency order, branch/worktree discipline, conflict resolution, final merge/audit.
- Inputs: this plan + `PROJECT.md` + CI results.
- Outputs: wave gates, integration branch `feat/3d-views-regional-overhaul`, final PR.
- Cadence: gate check after every wave; no merge without evidence.

### Layer 1 — Three Meta-Swarms
| Meta-Swarm | Mission | Owns fixes | Primary milestones/worktrees |
|---|---|---|---|
| **Alpha: Core Feel** | Gameplay fairness/juice + controls/readability + launch polish | 1,2,6,8 | M1 (`wt-m1`), M4 (new `wt-m4`) |
| **Beta: World & Visuals** | Regional authenticity + in-race 3D/VFX + 3D showcase engine/screens | 3,4,5,7 | M1 (`wt-m1`), M2 (`wt-m2`), M3 (`wt-m3`), M4 (`wt-m4`) |
| **Gamma: Quality & Ship** | Tests, CI/media capture, hygiene, audit, release | 9 (cross-cut validation), 10 | M5 (`wt-m5`), M6 (integration) |

### Layer 2 — Domain Swarms (leads)
- **A1 Simulation Lead** (Alpha): traffic, collision, combat, economy/state safety.
- **A2 UX/Controls Lead** (Alpha): race HUD/cockpit/controls, launch/splash, settings.
- **B1 Regional Data Lead** (Beta): `RegionVisualPack`, track catalog/wildlife/weather rules.
- **B2 In-Race Render Lead** (Beta): Canvas scenery/VFX/assets, depth/readability fixes.
- **B3 3D Engine Lead** (Beta): `ui/rash/render3d/` pure-Kotlin engine + 3D UI screens.
- **G1 Test Lead** (Gamma): JVM/Robolectric invariants, render math tests.
- **G2 CI/Media Lead** (Gamma): workflows, emulator capture script, hygiene guard.
- **G3 Audit/Release Lead** (Gamma): forensic audit, PR evidence, visual QA.

### Layer 3 — Worker Pods (per lead, 2-4 workers each)
Each worker gets a **task packet** with isolated file ownership where possible to minimize conflicts.

## 3) Fix-to-Swarm Mapping (the 10 fixes)

| Fix | Summary | Meta-Swarm / Lead | Milestone | Key files (primary owner) |
|---|---|---|---|---|
| 1 | Cold-start/splash/presentation | Alpha / A2 | M4-hotfix (can land early on M1 integration base) | `MainActivity.kt`, `res/values/themes.xml`/splash resources, `ui/theme/*` |
| 2 | Reliable oncoming traffic + readability | Alpha / A1 | M1 | `rash/RashViewModel.kt`, `rash/RashModels.kt` |
| 3 | Data-driven `RegionVisualPack`, remove India-only leaks | Beta / B1 | M1 | `rash/RashRegionPacks.kt` (new), `rash/RashWorldTracks.kt`, `rash/RashViewModel.kt`, `ui/rash/RashTrackVisuals.kt` |
| 4 | Regional procedural roadside identity (zero-bloat) | Beta / B1+B2 | M2 | `ui/rash/RashSceneryRenderer.kt`, `ui/rash/canvas2d/RashCityFacade2D.kt`, `ui/rash/RashTrackVisuals.kt`, `RashRegionPacks.kt` |
| 5 | In-race 3D/readability VFX bugfix pass | Beta / B2 | M2 | `ui/rash/ApexRashCanvas.kt`, `ui/rash/RashSceneryRenderer.kt`, `ui/rash/RashVehicleSprites.kt`, `ui/rash/canvas2d/RashFrostShaders.kt`, `ui/rash/canvas2d/RashTrailBuffer.kt` |
| 6 | Gameplay juice: swept collision, combat, fairness, Teen 12+ | Alpha / A1 | M1 | `rash/RashViewModel.kt`, `ui/rash/RashRaceScreen.kt`, `ui/rash/RashMobileControls.kt`, `rash/RashModels.kt` |
| 7 | Real 3D showcase moments (pure-Kotlin engine + 5 views) | Beta / B3 | M3 + M4 | `ui/rash/render3d/*` (new), `RashHomeScreen.kt`, `RashGarageScreen.kt`, `RashTracksScreen.kt`, `RashEndRaceModals.kt` |
| 8 | Cockpit/controls mobile playability | Alpha / A2 | M4 | `ui/rash/RashRaceScreen.kt`, `ui/rash/RashMobileControls.kt`, `ui/rash/RashCockpitOverlay.kt`, `ui/rash/RashControlsStudioModal.kt` |
| 9 | Audio/haptics/theme coherence | Alpha / A2 (+G1 validation) | M4/M1 support | `game/RashMusicEngine.kt`, `game/SoundEffects.kt`, `ui/theme/Color.kt`, `ui/theme/Type.kt`, `ui/rash/RashUiKit.kt`, `res/values/strings.xml` |
| 10 | Verification lock-in (tests/CI/media/hygiene) | Gamma / G1+G2+G3 | M5/M6 | `app/src/test/**/*`, `.github/workflows/android-ci.yml`, `.github/scripts/capture_emulator_media.sh`, `.github/scripts/check_repo_hygiene.py`, `TEST_INFRA.md` |

## 4) Deep Delegation Tree (Task Packets)

### Alpha Meta-Swarm

#### A1 Simulation Lead (Fix 2,6) — worktree `wt-m1`
- **A1-W1 Traffic Systems Worker (Fix 2)**
  - Inputs: `RashViewModel.kt` traffic spawn/update, `RashModels.kt`.
  - Tasks: add `MAX_ONCOMING`/`MAX_SAME_WAY` caps; direction-scoped min spacing `42m`; freeze/seed spawn during countdown; “ahead refill stream” when oncoming < 2; deterministic direction selection by seed/distance.
  - Output: patch + unit/invariant hooks for spawn counts/spacing.
  - Accept: 60s sim tick never starves oncoming lane; no same-dir overlap under 42m; countdown shows stable traffic.

- **A1-W2 Collision/Fairness Worker (Fix 6a)**
  - Tasks: swept collision (`prevDz..newDz`) for vehicles/hazards; `Float.safeClamp()`; `raceEpoch` guard; thread-safe sim state copies/snapshots; fix finish/respawn edge races.
  - Output: collision util + ViewModel integration.
  - Accept: no tunnel-through at high speed; no stale post-finish mutation; deterministic replay under fixed seed.

- **A1-W3 Combat/Juice Worker (Fix 6b)**
  - Tasks: timed-rev launch boost zone; slingshot draft charge/breakout; near-miss fever (score/multiplier, no slow-mo spam); clean-landing boost; kick/pipe rebalance; counter/disarm; style kill + nemesis callout state.
  - Output: sim state fields (`feverLevel`, `launchRevZone`, `draftCharge`, `nemesisRivalId`, `styleCallout`) + HUD hooks.
  - Accept: actions produce readable feedback; no slow-mo stacking abuse; combat cooldowns feel fair.

- **A1-W4 Safety/Economy/Rules Worker (Fix 6c, supports Fix 3)**
  - Tasks: Teen 12+ softening for wildlife/pedestrians (scatter/swerve/penalty, no gore); enforce `unlocked` in `startRace()` + region tier chain; remove `0.52x effectivePrize()` exploit; fix boss name/dup names where data-touched; add `splineArchetype`/fork elev/curve bias hooks.
  - Output: rule-consistent race start/economy.
  - Accept: locked track cannot start; payouts sane; wildlife interactions non-graphic.

#### A2 UX/Controls/Feel Lead (Fix 1,8,9) — worktree `wt-m4` (or small hotfix branch)
- **A2-W1 Launch/Presentation Worker (Fix 1)**
  - Tasks: `MainActivity.kt` use `setKeepOnScreenCondition` tied to VM initial-ready flag; dark splash/window bg (`#080B12`/`RashVoid`); keep audio-focus receiver behavior intact.
  - Accept: no white flash; first frame is themed; no ANR/startup regression.

- **A2-W2 Cockpit/HUD Worker (Fix 8a)**
  - Tasks: lift `dashBaseY` above control deck; remove duplicate cockpit rain; live TFT speed/gear/arrow; MPH/MI minimap; dynamic `sideDockTopPadding` + 10dp CAM/minimap gap + opaque minimap header; `▲ 183M` gap badge.
  - Files: `RashRaceScreen.kt`, `RashCockpitOverlay.kt`.
  - Accept: no HUD/control overlap on small screens; values update live.

- **A2-W3 Controls/Gestures Worker (Fix 8b)**
  - Tasks: `try/finally` around all `awaitEachGesture`; `awaitFirstDown` for KICK/STRIKE; remove 600dp tablet clamp; ergonomic BRAKE; preserve testTags (`rash_race_button`, `rash_kick_button`, `rash_strike_button`, `steer_mode_*`, `rash_analog_joystick`, `cam_switch_button`).
  - Files: `RashMobileControls.kt`, `RashControlsStudioModal.kt`.
  - Accept: no stuck gesture after cancel; controls usable on phone/tablet.

- **A2-W4 Audio/Haptics/Theme Worker (Fix 9)**
  - Tasks: `VibrationEffect.Composition` primitives for hit/nitro/near-miss/launch; fix `RashMusicEngine` edge cases; MUSIC cyan vs HAPTICS violet token (`RashViolet`); enforce >=11.sp; extract/wire strings; biome mood accent via `LocalRashMood`; helmet visor mood portraits.
  - Files: `SoundEffects.kt`, `RashMusicEngine.kt`, `Color.kt`, `Type.kt`, `RashUiKit.kt`, screens, `strings.xml`.
  - Accept: distinct haptics; no <11sp text; no hardcoded user-facing strings added.

### Beta Meta-Swarm

#### B1 Regional Data Lead (Fix 3,4 data) — worktree `wt-m1` then `wt-m2`
- **B1-W1 Region Pack Schema Worker (Fix 3)**
  - Tasks: create `rash/RashRegionPacks.kt` with `RegionPackId`, `RegionVisualPack`, `forTrack(track)` for 56 tracks/10 clusters; add `visualPackId/routeCode/splineArchetype/bossTitle` as needed.
  - Accept: pure Kotlin, JVM-testable, no Android view deps.

- **B1-W2 World Data/Leak Removal Worker (Fix 3)**
  - Tasks: wire pack into `RashWorldTracks.kt`/`RashTrackVisuals.kt`/`RashViewModel.kt`; remove non-India cattle/dog/Indian posters/trucks; ban Autobahn red lights; snow-only frost; fix stripeColor mismatches; Americas-only `CACTUS_SAGUARO`; regional police/busted theme IDs.
  - Accept: no `track.index == 0` skybox hacks; invariant test passes.

- **B1-W3 Procedural Signage/Flora Worker (Fix 4)**
  - Tasks: add `BillboardStyle`, `GantrySignStyle`, `BarrierStyle`, `ChevronStyle`, `FloraStyle` rendering; region-specific gantries (Interstate/NHAI/Autobahn DE de-restriction/UK A/Shuto/Salik/AU/Mercosur/SE Asia toll); lazy `remember(pack.id)` bitmaps.
  - Files: `RashSceneryRenderer.kt`, `RashCityFacade2D.kt`, `RashTrackVisuals.kt`.
  - Accept: visible regional identity per cluster; no new raster bloat in `res/drawable/`.

#### B2 In-Race Render/VFX Lead (Fix 4 render,5) — worktree `wt-m2`
- **B2-W1 Depth/Geometry Worker (Fix 5a)**
  - Tasks: extruded 3D building side walls; 2-depth tunnel portals/gantries/bridges; 3D low-poly police chopper+rotor+beam; fork `segOnBridge/segInTunnel`.
  - Files: `ApexRashCanvas.kt`, `RashSceneryRenderer.kt`, `RashHazardRenderer.kt`.
  - Accept: obvious depth/parallax at speed; no HUD clip by skyscrapers.

- **B2-W2 VFX/Artifacts Worker (Fix 5b)**
  - Tasks: fix `SHIMMER_AGSL` layering (under player bike) + API 24-32 fallback; remove opaque cyan oval/black reflection box under bike; remove abrupt road cutoff behind rear tire; smooth `RashCityFacade2D` reflection fade; `RashTrailBuffer` curve projection in sim tick; persistent weather particle velocity; `SkyboxMeta` keyed off `skyRes`.
  - Files: `RashFrostShaders.kt`, `ApexRashCanvas.kt`, `RashVehicleSprites.kt`, `RashCityFacade2D.kt`, `RashTrailBuffer.kt`.
  - Accept: no black box/oval artifact; shimmer works or safely falls back on API 24-32.

- **B2-W3 Vehicle/Asset Worker (Fix 4/5 support)**
  - Tasks: fix `car.color` tinting for TAXI/POLICE; clean oncoming WebPs (no rear-end masks) if assets updated; regional wildlife silhouettes/WebPs; scrub logos/text and regenerate cleaner fallen bikes **while preserving 9 PNG guard constraints**.
  - Files: `RashVehicleSprites.kt`, `res/drawable-nodpi/*`, asset-gen scripts if used.
  - Accept: `RashCombatPoseTest` still passes; no forbidden logos/text.

#### B3 3D Engine Lead (Fix 7) — worktree `wt-m3` then `wt-m4`
- **B3-W1 Math/Mesh/Renderer Worker (M3 core)**
  - Tasks: implement `RashMath3D.kt`, `RashMesh3D.kt`, `RashCanvas3DRenderer.kt` (key+rim+Blinn-Phong+emissive+mirror+shadow+inertia orbit), zero-alloc hot path where practical.
  - Accept: JVM unit tests for projection/math/mesh bounds pass.

- **B3-W2 Model Builders Worker (M3 models)**
  - Tasks: `RashBikeModels3D.kt` (8 classes, reactive upgrade geometry + rev flames), `RashWeaponModels3D.kt` (6 weapons), trophy, globe, `TrackRibbon3D`.
  - Accept: deterministic builders, no Android dependency in model math.

- **B3-W3 UI Integration Worker (Fix 7 install)**
  - Tasks: wire 5 views: Garage 3D turntable (`3/4`/`SIDE`/`REAR`/`TOP`+`REV`), Home biome-lit 3D podium, Tracks 3D globe+ribbon preserving `world_map_panel`/`map_pin_<n>`, Victory 3D trophy+boss duel, Garage weapon inspector.
  - Files: `RashGarageScreen.kt`, `RashHomeScreen.kt`, `RashTracksScreen.kt`, `RashEndRaceModals.kt`, `ui/rash/render3d/*`.
  - Accept: all preserved testTags present; renders on emulator; no GL/Filament deps.

### Gamma Meta-Swarm

#### G1 Test Lead (Fix 10a)
- **G1-W1 Regional Invariant Worker**
  - Tasks: add `RashRegionalPackInvariantTest.kt` (no Indian assets/cattle/dogs outside India; snow-only frost; no Autobahn lights; stripeColor match; unlock enforcement; oncoming spawn stream; unique names).
- **G1-W2 3D/Render Unit Worker**
  - Tasks: add `RashRender3DTest.kt` (projection, winding/bounds, determinism, camera presets).
- **G1-W3 Regression Worker**
  - Tasks: keep/fix existing 10 tests; adapt tests for new model fields without weakening guardrails.

#### G2 CI/Media Lead (Fix 10b)
- **G2-W1 CI Workflow Worker**
  - Tasks: harden `.github/workflows/android-ci.yml` to fail on 0 JUnit XMLs; fix Robolectric cache path; tune parallelism/split heavy tests; keep shallow PR checks; ensure `ci-media-capture.yml` watches relevant paths.
- **G2-W2 Emulator Capture Worker**
  - Tasks: rewrite `.github/scripts/capture_emulator_media.sh` with `uiautomator` screen-sentinel polling, retry taps, non-black frame check; capture required 7 screenshots + MP4 + GIF + contact sheet + perf summary.
- **G2-W3 Hygiene Worker**
  - Tasks: extend `.github/scripts/check_repo_hygiene.py` (assert `app/src/test/` exists, no `track.index == 0` skybox hacks, no unconditional global Indian poster/cattle loads, guardrails preserved).

#### G3 Audit/Release Lead (Fix 10c)
- **G3-W1 Evidence Worker**
  - Tasks: collect CI run IDs/logs, screenshot artifacts, MP4/GIF, test reports; produce `TEST_INFRA.md`/`TEST_READY.md` as planned.
- **G3-W2 Visual QA Worker**
  - Tasks: manual/agent visual inspection checklist for all required captures; flag regressions (black frames, wrong region props, HUD overlap).
- **G3-W3 Forensic/Audit Worker**
  - Tasks: whole-project audit (perf, memory allocs in draw loop, determinism, permissions, asset budget, forbidden deps), adversarial review before merge.

## 5) Execution Waves & Dependencies

```text
Wave 0 (DONE): M0 baseline
  └─ test restore + CI hardening + dependabot merges

Wave 1 (Parallel, start now):
  A1 (wt-m1) Fix 2 + Fix 6 + Fix 3 data contract
  B3 (wt-m3) Fix 7 engine core (render3d math/mesh/renderer)
  G2 (wt-m5) Fix 10 CI/media/hygiene scaffolding

Wave 2 (Parallel, after Wave 1 contracts):
  B1/B2 (wt-m2, based on M1) Fix 3 leak removal completion + Fix 4 + Fix 5
  B3 (wt-m3) Fix 7 model builders + render3d tests
  G1 (wt-m1/wt-m3) Fix 10 tests (regional invariants + render3d tests)

Wave 3 (Integration-dependent):
  A2/B3 (wt-m4, based on M1+M2+M3) Fix 1 + Fix 7 UI install + Fix 8 + Fix 9

Wave 4 (Ship):
  G2/G3 (M5/M6) Fix 10 final capture + full CI + visual QA + forensic audit
  Meta-Orchestrator: merge M1-M5 into feat/3d-views-regional-overhaul, open PR to main
```

**Critical path:** M1 data contracts (`RashRegionPacks` + sim state fields) -> M2 visuals -> M4 UI install -> M5 capture -> M6 audit/PR.

## 6) Verification Matrix (must pass per wave)

| Layer | Check | Command / Evidence |
|---|---|---|
| Local quick | Hygiene/static guard | `python3 .github/scripts/check_repo_hygiene.py` |
| Local unit (when env allows) | JVM tests | `./gradlew :app:testDebugUnitTest` (or CI; local SDK mismatch noted) |
| CI mandatory | Unit+lint+build+R8/16KB/AAB | GitHub Actions `android-ci.yml` (fail on 0 JUnit XML) |
| CI media | Emulator captures | `ci-media-capture.yml` artifact review: 7 PNGs + MP4 + GIF + contact sheet |
| Gameplay invariants | Regional/traffic/rules | `RashRegionalPackInvariantTest` (Fix 2/3/6 rules) |
| Render invariants | 3D math/determinism | `RashRender3DTest` (Fix 7) |
| Visual manual | No artifacts/regional leaks | Inspect India vs non-India race, home/garage/tracks 3D, race action, settings/pause |
| Perf sanity | Draw-loop allocs/frame stability | profiler/trace in CI capture notes; no per-frame object storms in hot paths |

**Acceptance gates:**
- Gate G1 (post-Wave 1): Fix 2 deterministic sim checks + render3d math tests green.
- Gate G2 (post-Wave 2): regional invariant test green; no India assets outside India; VFX artifact checklist clear.
- Gate G3 (post-Wave 3): UI testTags preserved; 5 3D views + controls/HUD pass on emulator.
- Gate G4 (post-Wave 4): all CI green + required media captured + forensic audit signed off.

## 7) Integration, PR, and Audit Protocol

1. **Branch/worktree discipline:** keep M1/M3/M5 in their worktrees; create `wt-m2`/`wt-m4` when Wave 1 contracts are ready.
2. **Merge order:** M1 -> M3 (or parallel, then merge) -> M2 -> M4 -> M5 -> M6 integration branch.
3. **PR slicing (small, reviewable):**
   - PR-A: Fix 1 + 2 + 6 (core feel/start)
   - PR-B: Fix 3 (regional data/invariants)
   - PR-C: Fix 4 + 5 (visuals/VFX/assets)
   - PR-D: Fix 7 + 8 + 9 (3D UI + UX/audio)
   - PR-E: Fix 10 (CI/media/hygiene/docs)
4. **Each PR must include:** scope, files touched, test evidence, screenshot/video (if UI), risk/rollback note, guardrail checklist.
5. **Forensic audit (M6, G3):** forbidden-pattern scan; res size; PNG guard; testTag presence; permission/manifest diff; draw-loop allocation review; India/non-India visual diff; adversarial gameplay checks.
6. **Do not merge on red CI or missing media evidence.**

## 8) Risks & Guardrails

| Risk | Impact | Mitigation / Owner |
|---|---|---|
| Merge conflicts across M1/M2/M4 | delays | strict file ownership; B1 owns pack schema, B2 owns renderer, A2 owns screens/controls |
| Per-frame allocations in 3D/VFX | jank | B3/B2: preallocate buffers/paths/paints; review hot loops |
| Regional leak regressions | authenticity bug | G1 invariant + G2 hygiene checks block merge |
| Asset cleanup breaks `RashCombatPoseTest` | CI fail | B2-W3 must preserve 9 PNG signatures/dimensions/aspect |
| Gesture fixes cause input regressions | playability | A2-W3 keeps testTags; emulator manual tap/drag/pass |
| SDK 34-36 local vs compileSdk 37 | local build confusion | rely on GitHub Actions for Gradle; local only Python/hygiene/static checks |
| Over-scope 3D engine | schedule slip | B3: fixed feature set (5 views only), no GL/Filament, deterministic Canvas renderer |

**Non-negotiables:** no forbidden deps/patterns; no `res/drawable/` rasters; keep 9 PNG guard; keep testTags; only `VIBRATE`; Conventional Commit PR titles.

## 9) Immediate Next 72-Hour Runbook (actionable)

1. **Meta-Orchestrator (T+0h):** confirm worktree health (`wt-m1`, `wt-m3`, `wt-m5`), create `wt-m2`/`wt-m4` when Wave 1 contracts are ready; pin this plan as execution checklist.
2. **A1-W1 (T+0-6h, wt-m1):** implement Fix 2 traffic caps/spacing/countdown/refill in `RashViewModel.kt`; add debug counters/loggable assertions.
3. **B1-W1 (T+0-8h, wt-m1):** create `RashRegionPacks.kt` schema + `forTrack()` mapping for all 56 tracks; land interface contract first.
4. **B3-W1 (T+0-8h, wt-m3):** implement `RashMath3D.kt`/`RashMesh3D.kt`/`RashCanvas3DRenderer.kt` minimal spine + unit tests.
5. **G2-W1/W2 (T+0-8h, wt-m5):** harden `android-ci.yml` (0 JUnit XML fail) and start `capture_emulator_media.sh` rewrite (uiautomator sentinel + non-black frame).
6. **A1-W2/W3 (T+6-24h):** swept collision/raceEpoch + launch boost/draft/fever/combat rebalance (Fix 6).
7. **B1-W2/B2-W2 (T+8-36h):** remove India-only leaks and fix SHIMMER/under-bike/cutoff artifacts (Fix 3/5).
8. **A2-W1 (T+24-36h):** ship Fix 1 splash cold-start polish (small, low-risk, high visible gain).
9. **G1 (T+24-48h):** add/turn on `RashRegionalPackInvariantTest` + `RashRender3DTest`; wire CI fail-fast.
10. **Gate review (T+48-72h):** run hygiene + tests/CI, inspect India vs non-India captures, then greenlight Wave 3 (Fix 4/7 UI/8/9 integration).

**Delegation rule:** no worker starts coding without a task packet (owner, files, acceptance, evidence). No lead merges without gate evidence. Meta-Orchestrator resolves cross-swarm conflicts and only advances waves on green gates.
