# Apex Rash — Current Product & Technical Specification

> **Status:** Active Prototype / Pre-Release (`compileDebugKotlin` passing)  
> **Package / Namespace:** `com.satishkumardhule.apexrash`  
> **Platform:** Android (`minSdk 24`, `targetSdk 36`, `compileSdk 37`)  
> **Stack:** Kotlin, Jetpack Compose (Material Design 3), AGSL Runtime Shaders (API 33+), Coroutines & `StateFlow`, SharedPreferences, Procedural Audio Engine  
> **Architecture:** Single-activity MVVM (`MainActivity` → `RashViewModel` → Immutable `RashUiState`)

---

## 1. Product Vision & Visual Direction

**Apex Rash** is a high-speed arcade-sim motorcycle combat racer set across 56 global circuits with a **radical Obsidian & Neon Cyberpunk** aesthetic.

- **Zero-scroll UI philosophy:** All primary screens (`HOME`, `TRACKS`, `GARAGE`, `PROFILE`, `RACE`) and overlays fit cleanly inside the viewport without vertical sprawl.
- **UI grammar:** Chamfered `CutCornerShape` neon blades, floating micro-telemetry, crisp high-contrast inks, minimum `48.dp` interactive touch targets, and `>= 11.sp` readable label sizing where updated.
- **Theme Palette (`ui/theme/Color.kt`):**
  - Void / Surfaces: `RashVoid #04050B`, `RashSurface #090C18`, `RashSurfaceElevated #0F1426`, `RashSurfaceHighlight #161E38`
  - Primary Accent: `RashMagenta #FF2A85` (`RashAmber` / `RashHotOrange` aliased to magenta)
  - Speed / Nitro / Telemetry: `RashCyan #00F0FF`
  - Secondary Holo Glow: `RashViolet #9D4EDD`
  - Economy / Overdrive / Bosses: `RashGold #FFD23F`
  - Safe / Owned / GO!: `RashGreen #28FF9E`
  - Danger / Police / Apex Tier: `RashCrimson #FF1E42`
  - Typography Ink: `TextPrimary #F5FAFF`, `TextSecondary #C4D6EE`, `TextMuted #8EA3C2`

---

## 2. Screen Map & Navigation

Navigation is managed via `RashScreen` enum state in `RashViewModel` (with `BackHandler` support on secondary screens):

| Screen | Purpose & Key Elements |
|---|---|
| `HOME` | Full-bleed animated cyberpunk highway title screen with scrolling 3D cyan/magenta synth grid, colossal sliced synth-sun, sweeping sky lasers, skyscraper canyons, diagonal cyber rain, hovering hero bike with wet-floor reflection, chromatic-glitch `APEX RASH` wordmark, floating micro-stats, **5-tier chamfered difficulty selector**, angled `RACE` CTA blade, and 4 icon navigation docks. |
| `TRACKS` | Interactive global world map & circuit selector across 56 circuits in 7 regions (`USA`, `INDIA`, `EUROPE`, `ASIA`, `S.AMER`, `AFRICA`, `OCEANIA`), showing difficulty badge (`tracks_difficulty_badge`), LHT/RHT driving side, speed unit (`MPH` / `KM/H`), surface/weather traits, boss indicators, and illegal-race entry fees when license is confiscated. |
| `GARAGE` | Zero-scroll loadout showroom for **10 vehicles**, **5 operators**, **3 melee weapons**, and **3 upgrade tracks** (`Engine`, `Armor`, `Nitro`, levels `0..5`). Uses `SHOWROOM_STAGE_AGSL` on API 33+. |
| `PROFILE` | Career dossier, editable rider name, story chapter progression (Acts I–V), license status (`ACTIVE` / `PROBATION` / `CONFISCATED`), penalty points, license reinstatement, win streak, daily bounty, and recent race log. |
| `RACE` | Live perspective highway renderer (`ApexRashCanvas`) with cyber-visor HUD, viewport corner L-brackets, priority event pill strip, live `DRIFT`/`BURST!` charge bar, customizable mobile controls, optional minimap, and overlays (`Paused`, `Settings`, `Controls`, `RaceFinish`, `RaceFail`). |

---

## 3. Core Gameplay Systems (Current Status)

### 3.1 Difficulty Tiers (`RashDifficulty`)

| Tier Key | UI Label | AI Speed | Damage | Traffic | Cop Heat | Payout | Accent |
|---|---|---|---|---|---|---|---|
| `CHILL` | `CHILL` | `0.80×` | `0.68×` | `0.78×` | `0.65×` | `0.85×` | `#28FF9E` |
| `STREET` | `PRO` | `1.00×` | `1.00×` | `1.00×` | `1.00×` | `1.00×` | `#00F0FF` |
| `OVERDRIVE` | `HARD` | `1.11×` | `1.24×` | `1.18×` | `1.28×` | `1.35×` | `#FFD23F` |
| `CYBER` | `ELITE` | `1.21×` | `1.50×` | `1.30×` | `1.55×` | `1.75×` | `#FF2A85` |
| `NIGHTMARE` | `APEX` | `1.31×` | `1.85×` | `1.45×` | `1.85×` | `2.35×` | `#FF1E42` |

### 3.2 Vehicle Physics & Handling (`RashViewModel.kt`)

- **6-speed gearbox** (`GEAR_TOP_FRAC = [0.24, 0.40, 0.56, 0.72, 0.86, 1.04]`) with RPM curve, upshift redline flash, exhaust pop SFX, and sparks.
- **Longitudinal forces:** Engine torque curve, quadratic aerodynamic drag (`v²`, reduced in slipstream wake from `cdA = 0.34` to `0.22`), rolling resistance (higher off-road), and real hill-grade gravity (`sin θ`).
- **Weight transfer & suspension:** Dynamic wheelie/squat pitch on acceleration/nitro, stoppie dive on braking, spring-damper vertical suspension travel, bridge seam bumps, and hill-crest/ramp ballistic airtime with hard-landing compression.
- **Critically damped counter-steering:** Gyroscopic poise at high speed, **trail-braking** sharper turn-in bite (`1.22×`), combined traction-circle grip load, wet-asphalt **hydroplaning** above `135 mph`, off-road gravel roost, forgiving steel W-beam guardrail slide, and **knee-slider sparks** at high lean.
- **Slipstream slingshot:** Drafting behind cars/rivals grants aero reduction; pulling out cleanly above `102 mph` triggers a `SLINGSHOT!` speed surge and bonus cash (no nitro refill).
- **Cyber Drift-Charge:** Carving high-lean corners fills `driftCharge`; reaching `100%` triggers `DRIFT BURST!` for extra speed, sparks, and cash (no nitro refill).

### 3.3 Nitro System — Road Pickups Only (No Auto-Refill)

- **Auto-refill is completely disabled.** Passive regeneration, drift-charge nitro, slingshot nitro, near-miss nitro, hazard-dodge nitro, stunt-ramp nitro, and takedown nitro refills have all been removed.
- Races start with **`32%` nitro (`0.32f`)** so players immediately feel the need to collect fuel.
- **Road Nitro Canisters (`NitroPickup`):**
  - 4 opening canisters seeded at race start (`z = 95m, 210m, 340m, 475m`).
  - Dynamic spawning ahead capped at 8 active canisters; spacing scales with difficulty (`CHILL 125m`, `PRO 150m`, `HARD 175m`, `ELITE 195m`, `APEX 215m`).
  - Fuel restored per pickup: `CHILL +42%`, `PRO +36%`, `HARD +32%`, `ELITE +28%`, `APEX +25%`, plus `+$20 × oddsMultiplier` bonus cash.
  - Generous collection envelope (`dz ∈ [-5.5, 6.5]m`, `dx < 0.34`) with subtle magnetic pull inside `16m`.
  - Rendered depth-sorted (`DEPTH_PICKUP = 6`) as floating bobbing metallic capsules with a cyan vertical hologram beacon shaft, pulsing ground halo ring, plasma core stripe, and magenta end-caps.
  - Low-fuel cue: `RashNitroBoostButton` switches label from `NITRO` to **`FIND N₂O`** in magenta when fuel `< 10%`.

### 3.4 Coincidences & Weighted Odds System (`CoincidenceKind`)

Every `8.5–18.5s` during live racing (difficulty-weighted), the simulation performs a weighted random roll across 7 highway coincidences, displaying real odds and payout multiplier on both the event banner and the live `coincidence_odds_pill` HUD badge:

| Event | Advertised Odds | Cash Mult | Duration | Live Gameplay Effect |
|---|---|---|---|---|
| `TRAFFIC_SURGE` | `20%` | `1.25×` | `8.0s` | Spawns 3 staggered traffic cars immediately ahead. |
| `NITRO_CACHE` | `18%` | `1.15×` | `7.5s` | Drops a cluster of 4 glowing nitro canisters ahead. |
| `COP_AMBUSH` | `15%` | `1.50×` | `10.5s` (`+2s` tier ≥ 3) | Raises `copHeat ≥ 0.68`, dispatches radio warning, repositions interceptors flanking the player. |
| `SLIP_WAVE` | `14%` | `1.35×` | `7.5s` | Grants an immediate `+14 mph` green-wave boost. |
| `GUNFIRE_RAID` | `12%` | `1.65×` | `9.0s` (`+2s` tier ≥ 3) | Raises `copHeat ≥ 0.45`, triggers rapid highway gunfire cadence (`1.8–3.7s`). |
| `CASH_CONVOY` | `11%` | `1.40×` | `7.0s` | Armored convoy spill awards instant `$85–$164` bonus cash. |
| `JACKPOT_ODDS` | `10%` | `2.00×` | `11.0s` | Doubles eligible cash rewards and drops 2 bonus nitro cells. |

> **Note:** `oddsMultiplier` currently scales live race payouts from drift bursts, slingshots, near misses, hazard dodges, stunt ramps, pickup bonuses, takedowns, and bullet-whiz evades.

### 3.5 Adaptive AI (Slow-Player Speed Matching)

- When the player rides slowly (`speed < rival.baseSpeed * 0.78f` after countdown), rivals dynamically throttle down toward a speed band centered around the player (`max(34 mph, speed * 0.94..1.04)`), adjusting slightly for gap ahead/behind so opponents stay competitive and visible instead of disappearing far down the road.
- Rivals far ahead (`dz > 165m`) ease off; rivals far behind (`dz < -95m`) push harder.
- Police interceptors also scale down smoothly when the player rides slowly (`minCopSpd = max(30 mph, speed * 0.92)` when `speed < 75 mph`), maintaining tense chases at any pace.

### 3.6 Enhanced Police Chase & Occasional Gunshots

- **2 active interceptors** (`INTERCEPTOR-1`, `INTERCEPTOR-2`) spawn on every race and flank both sides of the player; wrecked cops respawn back into the chase while `copHeat >= 0.22f`.
- **Heat escalation:** 3-star heat (`>= 0.22` ★, `>= 0.48` ★★, `>= 0.80` ★★★) with dispatch radio callouts, red/blue siren pulses, `bustMeter` pressure when boxed in, helicopter volumetric searchlight at 2+ stars, and **`PURSUIT EVADED! +$140`** bonus when escaping.
- **Periodic Gunshots (`BulletTracer`):**
  - Triggered during active pursuit (`copHeat >= 0.22f` or `COP_AMBUSH`: every `3.6–7.4s`), `GUNFIRE_RAID` (`1.8–3.7s`), or occasional stray encounters near patrolling cops (`8.0–14.5s`).
  - Fires from left/right flank toward the player lane with neon outer bloom + white-hot ballistic tracer line, radial muzzle-flash flare, `gunfire_alert_pill` (`INCOMING FIRE!`), and edge flash (softened/suppressed in `calmMode`).
  - Hit chance scales by mode/difficulty (`12%` in Calm Mode, `16%` stray, `24%×` pursuit, `30%×` raid). Hits deal `5–16 HP` (mitigated for heavy bikes ≥ 300 kg, never directly killing to 0 HP) with shake/sparks; evaded shots award `BULLET WHIZ!` bonus cash (`+$35 × oddsMultiplier`).

### 3.7 Combat & Multi-Path Circuits

- **Melee Combat:** Left/right strike & boot kick (`FISTS`, `CHAIN`, `PIPE`), Newton's 3rd-law recoil kickback, telegraph warnings before rival/cop swings, bike-to-bike rubbing sparks, traffic-slam takedowns, combo multipliers (`4.5s` window), kill feed, and brief hit-stop / slow-mo (disabled in `calmMode`).
- **56 World Circuits:** 6 flagship circuits (`RashCatalog`) + 50 regional circuits (`RashWorldTracks`) with authentic **LHT/RHT** lane rules, **MPH / KM/H** speedometers, white vs. amber centerlines, **7 regional Boss Duels**, and **2–4 branching route forks per track** (`EXPRESS_TUNNEL`, `SKY_VIADUCT`, `DIRT_SHORTCUT`, `CANYON_GORGE`, `COAST_CAUSEWAY`, `MAIN_ARTERY`) that physically split and re-converge.
- **12 Road Hazard Types:** `POTHOLE`, `CATTLE`, `PEDESTRIAN`, `LANDSLIDE`, `BARRICADE`, `TRAFFIC_SIGNAL` (green wave / red-light jump / speed trap), `OIL_SLICK`, `SPEED_BREAKER`, `WATER_PUDDLE`, `ROADWORK_ZONE`, `DOG_PACK`, `STUNT_RAMP`.

---

## 4. Content & Economy Catalog

### 4.1 Vehicles (10 across 8 `VehicleClass` types)

| ID | Name | Class | Price | Top Speed | Armor | Mass | Special Identity |
|---|---|---|---|---|---|---|---|
| 0 | `VX-600 STREET` | Sportbike | Free | `168` | `100` | `215 kg` | Balanced starter |
| 1 | `MOD-300 SCOOT` | Super Scooter | `$650` | `148` | `82` | `152 kg` | Nimble urban weaver |
| 2 | `BAJA 450 DIRT` | Dirt Bike | `$1,150` | `164` | `96` | `146 kg` | High off-road grip & jumps |
| 3 | `CAFE-750 TONUP` | Cafe Racer | `$1,500` | `179` | `94` | `188 kg` | High-lean retro sprinter |
| 4 | `K-900 VIPER` | Sportbike | `$1,900` | `190` | `114` | `204 kg` | Razor cornerer |
| 5 | `IRON RIDGE 1800` | Cruiser | `$2,400` | `182` | `175` | `365 kg` | Heavy rammer |
| 6 | `VALKYRIE TRIKE` | Trike | `$3,100` | `186` | `210` | `410 kg` | Flat cornering, extreme ram |
| 7 | `DUNE MONSTER ATV` | Quad ATV | `$3,600` | `176` | `195` | `330 kg` | Best off-road traction (`1.62×`) |
| 8 | `ENFORCER-X` | Heavy Interceptor | `$4,200` | `204` | `225` | `305 kg` | Armored pursuit unit |
| 9 | `R-1200 APEX` | Sportbike | `$5,200` | `220` | `160` | `192 kg` | Carbon hyper-interceptor |

### 4.2 Operators (5), Weapons (3) & Upgrades

- **Operators:** `GHOST-03` (Free, +20 armor), `VIPER-X` (`$950`, +10 mph), `BLAZE` (`$1,500`, +25% melee), `PHANTOM` (`$2,100`, +35% evasion), `VALKYRIE` (`$3,200`, +20% cash / +12 armor / +5 mph).
- **Weapons:** `FISTS` (Free, 24 dmg), `CHAIN` (`$650`, 38 dmg, long reach), `PIPE` (`$1,450`, 56 dmg, high knockback).
- **Upgrades (`Engine`, `Armor`, `Nitro`, max lvl 5):** Costs `$350 / $700 / $1,250 / $2,100 / $3,200`.
- **License & Storyline (`RashStoryline.kt`):** 5 story acts, probation at `6` penalty pts, confiscation at `12` pts (unlocking underground cash-buy-in illegal races with `+35%` payout bonus, or reinstate fee).
- **Daily Bounty & Win Streak:** Persistent daily rotating objective + podium streak cash bonus.

---

## 5. Rendering & Graphics Pipeline

### 5.1 Adaptive Quality Tiers (`RashGraphicsQuality.kt`)

| Preference | API 33+ (Android 13+) | API 31–32 | API 24–30 | Calm Mode Behavior |
|---|---|---|---|---|
| `AUTO` / `ULTRA` | `AGSL ULTRA` (Road PBR, Post-FX, Showroom, Blur, Volumetrics) | `BLUR HIGH` | `BALANCED` | Downgrades `ULTRA` → `HIGH` to soften post-FX pulses |
| `LIGHT` (Battery) | `BALANCED` | `BALANCED` | `BALANCED` | Unchanged |

### 5.2 Visual Modules (`ui/rash/` & `ui/rash/canvas2d/`)

- **`ApexRashCanvas.kt`:** Zero-allocation `DepthQueue` (`DEPTH_PROP=0, DEPTH_CHEVRON=1, DEPTH_GANTRY=2, DEPTH_CAR=3, DEPTH_RIVAL=4, DEPTH_HAZARD=5, DEPTH_PICKUP=6`) with inverse-perspective road projection, obsidian-indigo tarmac, glowing cyan (left) & magenta (right) LED edge rails with bloom halos, synth-grid pulse lines, neon-capped guardrails, bullet tracer renderer, and muzzle flashes.
- **`RashRenderShaders.kt` (API 33+ AGSL):** `ROAD_PBR_AGSL` (wet-mirror neon reflections & traveling grid pulse), `FILMIC_POST_AGSL` (chromatic halation, subtle scanlines, shadow crush), `SHOWROOM_STAGE_AGSL` (studio glass showroom).
- **`RashFrostShaders.kt`:** Native GPU blur (API 31+) & wet/frost shimmer shader (API 33+).
- **`RashAtmosphericOptics.kt`:** Neon twilight aerial haze and dual-tone speed optic-flow streaks (starting above `78 mph`, intensified on nitro).
- **`RashTrailBuffer.kt`:** Triple-layer electric cyan/magenta/violet ribbon trails.
- **`RashSceneryRenderer.kt` & `RashCityFacade2D.kt`:** Colossal sliced synth-sun, diagonal neon sky lasers, skyline silhouettes, glowing windows, cyan/magenta parallax rain across tracks.
- **`RashVisorImpactFX.kt` & `RashCockpitOverlay.kt`:** Chopper searchlight, debris bursts, visor rain droplets, progressive shattered visor cracks, crash chromatic split, slow-mo cinema bars, cyan/magenta minimap frame.

### 5.3 Interactive 3D End-Race Scenes (`ui/rash/scene3d/` & `assets/models/`)

- **`RashScene3DView.kt`:** Hardware-accelerated OpenGL ES 2.0 `GLSurfaceView` embedded in **`BUSTED`** (`busted_illustration`), **`WRECKED`** (`wrecked_3d_scene`), and **`VICTORY`** (`victory_3d_scene`) modals with Blinn-Phong shading, Fresnel cyberpunk rim lights, dynamic dual point lights (red/blue strobe, flickering fire, sweeping cyan/magenta), and drag-to-orbit camera.
- **`RashGlbLoader.kt`:** Pure-Kotlin zero-dependency glTF 2.0 `.glb` loader supporting interleaved `byteStride` buffers, node hierarchy transforms, single-frame skeletal animation pose evaluation (LINEAR/STEP + quaternion slerp), linear blend skinning (4 joints/weights), linear→sRGB material conversion, dynamic per-material color overrides, and mesh exclusion.
- **Bundled CC0-1.0 Public-Domain Assets (`app/src/main/assets/models/`, see `ATTRIBUTION.md`):**
  - `cyber_rider.glb` (Quaternius Cyberpunk Game Kit `Character`, 7,520 tris, 25-joint rig, 22 embedded clips) — posed with `HitRecieve` (`BUSTED`), `Death` (`WRECKED`), and `Idle_Sword` (`VICTORY` with glowing cyber blade tinted to equipped weapon), and tinted with the player's equipped operator colors.
  - `patrol_cop.glb` (Quaternius Cars Pack `Cop`, 3,232 tris, multi-node body + wheels) — two patrol interceptors framing the `BUSTED` arrest scene with boosted red/blue/white lightbar materials.
- **`RashTacticalRider3D.kt` & `RashMesh3D.kt`:** Compose the customizable 3D player superbike alongside the real `.glb` assets, with automatic procedural fallback if assets fail to load.

---

## 6. Audio, Haptics & Controls

### 6.1 Audio (`game/`)

- **`SoundEffects.kt`:** Procedural tone synthesis + priority-scaled haptics, plus live procedural motorcycle engine note (RPM, gear, nitro, tunnel reverb, chopper rotor mix). Includes dedicated SFX for combat, countdown, upshift pop, horn, slipstream, splash, air launch, tire screech, radar flash, thunder, police radio/evade, **nitro pickup chime** (`playNitroPickup`), **gunshot crack/hit** (`playGunshot`), and **coincidence roll chime** (`playCoincidenceRoll`).
- **`RashMusicEngine.kt` & `TrackMusicProfiles.kt`:** Dynamic procedural music engine with 7 genres (`SYNTHWAVE_NIGHT`, `OUTRUN_COAST`, `DESERT_ROCK`, `ALPINE_TRANCE`, `MONSOON_PERCUSSION`, `INDUSTRIAL_FINALS`, `GARAGE_GROOVE`), 4 intensity states (`MENU`, `RACE`, `PURSUIT`, `FINAL_STRETCH`), slow-mo modulation, and single AudioFocus owner coordinating music & SFX ducking.

### 6.2 Mobile Controls & Accessibility

- **Steering modes:** `JOYSTICK` (`FLOATING` / `FIXED`, optional pull-down brake), `BUTTONS` (dual left/right pads), `TILT` (hardware `SensorManager` remapped exclusively via `DisplayManager` rotation, zero-calibration tap button, invert toggle).
- **Presets:** `PRO STICK`, `ARCADE PADS`, `GYRO TILT`, `LEFTY PRO` (handedness mirror).
- **Fine tuning:** Sensitivity (`0.60–1.65`), deadzone (`0.00–0.22`), control scale (`0.80–1.25`), HUD opacity (`0.45–1.00`), vertical offsets for steer/action decks, road drag toggle.
- **Comfort & Accessibility:** `calmMode` (reduces flashes, shake, lightning, visor cracks, chromatic split, gunfire hit odds), separate toggles/sliders for SFX, Engine, Music, and Haptics, `testTag` annotations on interactive controls, and `contentDescription` on icons.

---

## 7. Persistence & Data Model

- **Local storage:** `SharedPreferences("apex_rash_v1")` stores cash, total takedowns, top speed, owned/selected bikes, operators, weapons, upgrade levels, track best place/time, win streak, daily bounty state, rider profile/license status, difficulty, graphics quality, audio/haptics settings, calm mode, and control customization config.
- **No cloud backend / no login:** Fully offline single-player experience with no Firebase or external API dependencies.

---

## 8. File Map (Primary Modules)

```text
app/src/main/java/com/satishkumardhule/apexrash/
├── MainActivity.kt                  # App entry & screen routing
├── game/
│   ├── RashMusicEngine.kt           # Procedural adaptive music synthesizer
│   ├── SoundEffects.kt              # Procedural SFX, engine loop & haptics
│   └── TrackMusicProfiles.kt        # Track-to-genre music profile mapping
├── rash/
│   ├── RashCatalog.kt               # Bikes, operators, tracks, forks, boss names
│   ├── RashGraphicsQuality.kt       # API-tier shader/blur resolver
│   ├── RashModels.kt                # Core models, Difficulty, Coincidences, Pickups, Tracers, RashUiState
│   ├── RashStoryline.kt             # 5-act story, rider profile, license rules
│   ├── RashViewModel.kt             # Simulation loop, physics, AI, pickups, odds, police, gunfire
│   └── RashWorldTracks.kt           # 50 additional global circuits
└── ui/
    ├── theme/                       # Color.kt, Theme.kt (Obsidian Cyberpunk M3)
    └── rash/                        # Screens, HUD, controls, world map, renderers
        ├── canvas2d/                # AGSL shaders, optics, trail buffer, visor FX, facades
        └── scene3d/                 # RashGlbLoader, RashScene3DView, RashTacticalRider3D, RashMesh3D
```

---

## 9. Build, Testing & Known Constraints

- **Build status:** Last verified with `compile_applet` → **Build succeeded**.
- **Automated tests present (`app/src/test/...` — 10 files):**
  `RashAutoPlayTest`, `RashCombatPoseTest`, `RashControlCustomizationTest`, `RashLaunchTest`, `RashMultiPathTest`, `RashStoryLicenseTest`, `RashSwarm20Test`, `RashSwarmPlaytestTest`, `RashWorldAuthenticityTest`, `TrackMusicProfilesTest`.
- **Known test constraint:** Running the entire Robolectric suite (`:app:testDebugUnitTest`) in this container has previously caused hangs / `DEADLINE_EXCEEDED`; tests are currently deferred during rapid iteration and should be executed individually or in CI.
- **Runtime note:** Existing tests predate the road-only nitro pickup change, coincidence/odds system, and gunshot bursts — test expectations around `nitroFuel` auto-refill or starting fuel (`0.32f`) should be updated when tests are re-enabled.
- **Future roadmap candidates:**
  1. Re-enable & update the 10 Robolectric suites for road-only nitro, odds multipliers, adaptive slow-speed AI, and gunfire events.
  2. Add an optional pre-race or pause-screen odds table sheet showing the 7 coincidence probabilities at a glance.
  3. Extend gunfire depth projection so bullets originate directly from the rendered 3D coordinates of flanking police/rival bikes.
