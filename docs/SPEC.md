# Apex Rash — Current Product & Technical Specification

> **Status:** Active Prototype / Pre-Release (`compile_applet` passing)  
> **Package / Namespace:** `com.satishkumardhule.apexrash`  
> **Platform:** Android (`minSdk 24`, `targetSdk 36`, `compileSdk 37`)  
> **Stack:** Kotlin, Jetpack Compose (Material Design 3), AGSL Runtime Shaders (API 33+), OpenGL ES 2.0 + Pure-Kotlin glTF 2.0 (`.glb`) Loader, Coroutines & `StateFlow`, SharedPreferences, Procedural Audio Engine  
> **Architecture:** Single-activity MVVM (`MainActivity` → `RashViewModel` → Immutable `RashUiState`)

---

## 1. Product Vision & Visual Direction

**Apex Rash** is a high-speed arcade-sim motorcycle combat racer set across 56 global circuits with a **gritty, grounded Realistic Motorsport** aesthetic (weathered wet asphalt, galvanized steel guardrails, sodium-vapor lamps, blue-hour dusk skies, concrete jersey barriers, and authentic tactical gear).

- **Zero-scroll UI philosophy:** All primary screens (`HOME`, `TRACKS`, `GARAGE`, `PROFILE`, `RACE`, `STUDIO_3D`) and overlays fit cleanly inside the viewport without vertical sprawl.
- **UI grammar:** Chamfered `CutCornerShape` brushed-steel/carbon panels, high-contrast telemetry inks, minimum `48.dp` interactive touch targets, and `>= 11.sp` readable label sizing where updated.
- **Theme Palette (`ui/theme/Color.kt` — legacy symbol names preserved for zero-break compatibility):**
  - Void / Surfaces: `RashVoid #0B0D10`, `RashSurface #12161C`, `RashSurfaceElevated #191F28`, `RashSurfaceHighlight #232B36`, `RashBorder #364252`
  - Primary Racing Amber / Burnt Orange: `RashMagenta #E8741E` (`RashAmber` / `RashHotOrange` / `RashEmber` aliased)
  - Tactical Steel Blue / Xenon Telemetry: `RashCyan #53A9DB`
  - Brushed Gunmetal / Slate: `RashViolet #6E7F94`
  - Road-Line Amber / Championship Brass: `RashGold #E5B23A`
  - Signal Emerald / Ready: `RashGreen #2FB377`
  - Brake-Light / Siren Red: `RashCrimson #D9303E`
  - Typography Ink: `TextPrimary #F2F5F9`, `TextSecondary #C5CFD9`, `TextMuted #8E9CAD`

---

## 2. Screen Map & Navigation

Navigation is managed via `RashScreen` enum state in `RashViewModel` (with `BackHandler` support on secondary screens):

| Screen | Purpose & Key Elements |
|---|---|
| `HOME` | Full-bleed animated blue-hour dusk wet-asphalt highway screen with misty ridge & city silhouettes, warm sodium streetlamps, double-amber center divider, dashed white lanes, galvanized steel guardrails, fine natural rain, grounded hero bike shadow & damp reflection, clean metallic `APEX RASH` wordmark, floating micro-stats, **5-tier difficulty selector**, primary `RACE` launch button, and 5 quick-dock actions (`3D`, `GARAGE`, `TRACKS`, `PROFILE`, `SETTINGS`). |
| `TRACKS` | Interactive global world map & circuit selector across 56 circuits in 7 regions (`USA`, `INDIA`, `EUROPE`, `ASIA`, `S.AMER`, `AFRICA`, `OCEANIA`), showing difficulty badge (`tracks_difficulty_badge`), LHT/RHT driving side, speed unit (`MPH` / `KM/H`), surface/weather traits, boss indicators, and illegal-race entry fees when license is confiscated. |
| `GARAGE` | Zero-scroll loadout showroom for **10 vehicles**, **5 operators**, **3 melee weapons**, and **3 upgrade tracks** (`Engine`, `Armor`, `Nitro`, levels `0..5`). Uses concrete-bay `SHOWROOM_STAGE_AGSL` on API 33+. |
| `PROFILE` | Career dossier, editable rider name, story chapter progression (Acts I–V), license status (`ACTIVE` / `PROBATION` / `CONFISCATED`), penalty points, license reinstatement, win streak, daily bounty, and recent race log. |
| `RACE` | Live perspective highway renderer (`ApexRashCanvas`) with subtle brushed-steel corner sightlines, priority event pill strip, live `DRIFT`/`BURST!` charge bar, customizable mobile controls, optional minimap, and overlays (`Paused`, `Settings`, `Controls`, plus interactive spherical-orbit 3D end-race showcases on `RaceFinish` (`victory_3d_scene`) and `RaceFail` (`busted_illustration` / `wrecked_3d_scene`)). |
| `STUDIO_3D` | Full-screen **3D Tactical Test-Pad Arena & All-Angles Inspector** (1-tap from Home `3D` dock & Garage `3D` button): live rigged `cyber_rider.glb` on a weathered asphalt courtyard with concrete jersey barriers, **360° spherical orbit + pinch-to-zoom camera** with 6 presets (`360°`, `FRONT`, `SIDE`, `BACK`, `TOP`, `LOW`), camera-relative virtual joystick, **Earth gravity (`g = -9.81 m/s²`)** rigid-body physics, OBB cop-car collisions, industrial crimson fuel drums, olive/steel cargo crates, road barricades, warm brass raycast gunfire, and 7 playable combat/emote actions (`PUNCH`, `KICK`, `SLASH`, `SHOOT`, `ROLL`, `JUMP`, `WAVE`) plus `HIT TEST` & `RESET`. |

---

## 3. Core Gameplay Systems (Current Status)

### 3.1 Difficulty Tiers (`RashDifficulty`)

| Tier Key | UI Label | AI Speed | Damage | Traffic | Cop Heat | Payout | Accent |
|---|---|---|---|---|---|---|---|
| `CHILL` | `CHILL` | `0.80×` | `0.68×` | `0.78×` | `0.65×` | `0.85×` | `#2FB377` |
| `STREET` | `PRO` | `1.00×` | `1.00×` | `1.00×` | `1.00×` | `1.00×` | `#53A9DB` |
| `OVERDRIVE` | `HARD` | `1.11×` | `1.24×` | `1.18×` | `1.28×` | `1.35×` | `#E5B23A` |
| `CYBER` | `ELITE` | `1.21×` | `1.50×` | `1.30×` | `1.55×` | `1.75×` | `#E8741E` |
| `NIGHTMARE` | `APEX` | `1.31×` | `1.85×` | `1.45×` | `1.85×` | `2.35×` | `#D9303E` |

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
  - Rendered depth-sorted (`DEPTH_PICKUP = 6`) as floating bobbing anodized steel & blue N₂O bottles with brass valve caps, gunmetal base collars, grounded contact shadows, and subtle pulsing ground target rings.
  - Low-fuel cue: `RashNitroBoostButton` switches label from `NITRO` to **`FIND N₂O`** in racing amber when fuel `< 10%`.

### 3.4 Dynamic Highway Dispatch Events (`CoincidenceKind`)

Every `10.5–23s` during live racing (difficulty-weighted), the simulation dispatches one of 3 grounded highway events (casino odds percentages, jackpots, cash spills, and stray gunfire raids were dropped to preserve realistic motorsport immersion):

| Event | Weight | Cash Mult | Duration | Live Gameplay Effect |
|---|---|---|---|---|
| `TRAFFIC_SURGE` (`RUSH TRAFFIC`) | `40%` | `1.25×` | `8.5s` | Spawns 3 staggered traffic cars immediately ahead. |
| `COP_AMBUSH` (`PURSUIT UNIT`) | `35%` | `1.50×` | `10.5s` (`+2s` tier ≥ 3) | Raises `copHeat ≥ 0.68`, dispatches radio warning, repositions interceptors flanking the player. |
| `NITRO_CACHE` (`FUEL DROP`) | `25%` | `1.15×` | `7.5s` | Drops 3 blue steel N₂O canisters ahead along the active route. |

> **Note:** Active payout multipliers scale drift bursts, slingshots, near misses, hazard dodges, stunt ramps, pickup bonuses, takedowns, and close-call evades.

### 3.5 Adaptive AI (Slow-Player Speed Matching)

- When the player rides slowly (`speed < rival.baseSpeed * 0.78f` after countdown), rivals dynamically throttle down toward a speed band centered around the player (`max(34 mph, speed * 0.94..1.04)`), adjusting slightly for gap ahead/behind so opponents stay competitive and visible instead of disappearing far down the road.
- Rivals far ahead (`dz > 165m`) ease off; rivals far behind (`dz < -95m`) push harder.
- Police interceptors also scale down smoothly when the player rides slowly (`minCopSpd = max(30 mph, speed * 0.92)` when `speed < 75 mph`), maintaining tense chases at any pace.

### 3.6 Enhanced Police Chase & Occasional Gunshots

- **2 active interceptors** (`INTERCEPTOR-1`, `INTERCEPTOR-2`) spawn on every race and flank both sides of the player; wrecked cops respawn back into the chase while `copHeat >= 0.22f`.
- **Heat escalation:** 3-star heat (`>= 0.22` ★, `>= 0.48` ★★, `>= 0.80` ★★★) with dispatch radio callouts, red/blue siren pulses, `bustMeter` pressure when boxed in, helicopter volumetric searchlight at 2+ stars, and **`PURSUIT EVADED! +$140`** bonus when escaping.
- **Rare Pursuit Warning Shots (`BulletTracer`):**
  - Triggered strictly during active high-heat police chases (`copHeat >= 0.45f` or `COP_AMBUSH`: every `5.8–10.6s`). Random non-pursuit gunfire raids have been removed.
  - Fires from left/right flank toward the player lane with warm brass ballistic tracer streak, muzzle-flash flare, `gunfire_alert_pill` (`WARNING SHOTS!`), and subtle edge flash (softened/suppressed in `calmMode`).
  - Hit chance scales by mode/difficulty (`10%` in Calm Mode, `22%×` pursuit). Hits deal `5–15 HP` (mitigated for heavy bikes ≥ 300 kg, never directly killing to 0 HP); evaded shots award `CLOSE CALL!` bonus cash (`+$35 × oddsMultiplier`).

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

- **`ApexRashCanvas.kt`:** Zero-allocation `DepthQueue` (`DEPTH_PROP=0, DEPTH_CHEVRON=1, DEPTH_GANTRY=2, DEPTH_CAR=3, DEPTH_RIVAL=4, DEPTH_HAZARD=5, DEPTH_PICKUP=6`) with inverse-perspective road projection, natural biome skybox presentation (subtle neutral horizon vignette only — purple/magenta wash removed), weathered asphalt tones, painted white shoulder & dashed lane dividers, double solid centerlines (amber/white per region), galvanized steel guardrails with amber/white reflectors, tar expansion seams, warm brass bullet tracers, and muzzle flashes.
- **`RashRenderShaders.kt` (API 33+ AGSL):** `ROAD_PBR_AGSL` (aggregate asphalt micro-grain, tar crack seams, rubbered tire tracks, Schlick Fresnel rain puddle sky/sun/sodium-lamp reflections), `FILMIC_POST_AGSL` (subtle natural vignette, optical nitro/redline edge glow, photographic dither), `SHOWROOM_STAGE_AGSL` (dark sealed concrete bay with warm/cool overhead softboxes).
- **`RashFrostShaders.kt`:** Native GPU blur (API 31+) & wet/frost shimmer shader (API 33+).
- **`RashAtmosphericOptics.kt`:** Natural twilight/daylight aerial haze and subtle neutral aerodynamic speed streaks (starting above `78 mph`, intensified on nitro).
- **`RashTrailBuffer.kt`:** Realistic brake-red taillight, amber exhaust, and cool airflow ribbon trails.
- **`RashSceneryRenderer.kt` & `RashCityFacade2D.kt`:** Natural atmospheric low sun/moon disc with Mie haze, mountain/mesa/city silhouettes, authentic glass & art-deco limestone high-rise photography (`img_facade_cyber.webp` removed), warm tungsten & cool office windows, and cool-white translucent parallax rain.
- **`RashVisorImpactFX.kt` & `RashCockpitOverlay.kt`:** Chopper searchlight, debris bursts, translucent visor rain droplets, progressive shattered visor cracks, crash split, slow-mo cinema bars, carbon/steel TFT race dash with green/amber/red MotoGP shift lights, and brushed-steel minimap frame.

### 5.3 Interactive 3D Engine, Physics Arena & End-Race Scenes (`ui/rash/scene3d/` & `assets/models/`)

- **`RashPlayer3DView.kt` (`RashScreen.STUDIO_3D`):** Full-screen OpenGL ES 2.0 interactive 3D tactical courtyard using separate static (`staticBuf`) and zero-allocation dynamic (`dynamicBuf`) vertex buffers for smooth 60 FPS playback:
  - Weathered damp asphalt deck with concrete expansion joints, painted amber bay markings, concrete jersey perimeter barriers, olive/steel cargo crates, industrial crimson steel fuel drums, road barricades, and overhead floodlight poles.
  - Spherical 360° drag orbit (yaw unlimited, pitch `-6°..+82°`) + two-finger pinch-to-zoom (`1.85m..9.6m`) + 6 spring-damped angle presets (`360°`, `FRONT`, `SIDE`, `BACK`, `TOP`, `LOW`).
  - Camera-relative left-thumb joystick, right-thumb combat action deck (`PUNCH`, `KICK`, `SLASH`, `SHOOT`, `ROLL`, `JUMP`, `WAVE`), `HIT TEST`, `RESET`, and live telemetry (`ACT`, `m/s`, `YAW°/PITCH°`, `COL`, `HIT`).
  - Grounded lighting: warm overhead floodlight key + cool night sky fill + authentic police cruiser red/blue strobes + fiery muzzle/blast flash bursts.
- **`RashPlayer3DPhysics.kt`:** Real-world Earth rigid-body physics & collision world (**`g = -9.81 m/s²`**, athletic jump `4.9 m/s`, sprint `4.8 m/s`, roll `6.4 m/s`, restitution, friction, hit-stop, camera trauma shake):
  - Solid **OBB collision & hood/roof parkour support** against both real `patrol_cop.glb` interceptors.
  - **9 dynamic props:** 4 olive/steel cargo crates, 3 explosive crimson fuel drums (chain-reaction radial shockwave blasts), 2 road barricades with linear bounce, tumbling angular spin, prop-to-prop elastic collisions, and player pushing (sci-fi floating drone removed).
  - **Warm brass ballistic raycast gunfire** (`Tracer3D`) + **96 pooled metallic spark & concrete dust particles** (`Spark3D`).
  - **13-state action machine** crossfading `cyber_rider.glb`'s embedded clips (`Idle_Sword`, `Run`, `Roll`, `Punch_Left/Right`, `Kick_Left/Right`, `Sword_Slash`, `Gun_Shoot`, `HitRecieve`, `Death`, `Wave`).
- **`RashScene3DView.kt`:** Hardware-accelerated OpenGL ES 2.0 `GLSurfaceView` embedded in **`BUSTED`** (`174.dp`, `testTag("busted_illustration")`), **`WRECKED`** (`174.dp`, `testTag("wrecked_3d_scene")`), and **`VICTORY`** (`126.dp`, `testTag("victory_3d_scene")`) modals with **full spherical orbit (yaw + pitch `4°..78°` + pinch-to-zoom)**, Blinn-Phong + Fresnel rim lighting, warm tungsten/cool-moonlight lighting on `VICTORY`, authentic red/blue strobe on `BUSTED`, flickering fire on `WRECKED`, `calmMode` softening, preview fallback, and safe `DisposableEffect` pause.
- **`RashGlbLoader.kt`:** Pure-Kotlin, zero-dependency glTF 2.0 `.glb` parser & real-time skeletal animation engine (`SkinnedGlbAsset` + binary-searched keyframes + `slerp` crossfade blending + 4-joint linear blend skinning + interleaved `byteStride` + linear→sRGB + material overrides + `minY → 0` grounding).
- **Bundled CC0-1.0 Public-Domain Assets (`app/src/main/assets/models/`, see `ATTRIBUTION.md` — zero copyrighted/ripped third-party game assets):**
  - `cyber_rider.glb` (~708 KB, Quaternius Cyberpunk Game Kit `Character`, 7,520 tris, 25-joint rig, 22 embedded clips, scaled `1.24×`).
  - `patrol_cop.glb` (~222 KB, Quaternius Cars Pack `Cop`, 3,232 tris, 4 nodes: body + 3 wheel meshes, scaled `0.96×`/`0.98×`).
- **`RashTacticalRider3D.kt` & `RashMesh3D.kt`:** Interleaved vertex buffer builder (10 floats/vert, 40-byte stride, reusable `reset()`/`writeToDirectBuffer()`), customizable 3D player superbike, and automatic procedural fallback.

---

## 6. Audio, Haptics & Controls

### 6.1 Audio (`game/`)

- **`SoundEffects.kt`:** Procedural tone synthesis + priority-scaled haptics, plus live procedural motorcycle engine note (RPM, gear, nitro, tunnel reverb, chopper rotor mix). Includes dedicated SFX for combat, countdown, upshift pop, horn, slipstream, splash, air launch, tire screech, radar flash, thunder, police radio/evade, **nitro pickup chime** (`playNitroPickup`), **gunshot crack/hit** (`playGunshot`), and **coincidence roll chime** (`playCoincidenceRoll`).
- **`RashMusicEngine.kt` & `TrackMusicProfiles.kt`:** Dynamic procedural music engine with 7 genres (`SYNTHWAVE_NIGHT`, `OUTRUN_COAST`, `DESERT_ROCK`, `ALPINE_TRANCE`, `MONSOON_PERCUSSION`, `INDUSTRIAL_FINALS`, `GARAGE_GROOVE`), 4 intensity states (`MENU`, `RACE`, `PURSUIT`, `FINAL_STRETCH`), slow-mo modulation, and single AudioFocus owner coordinating music & SFX ducking.

### 6.2 Mobile Controls & Accessibility

- **Steering modes:** `JOYSTICK` (`FLOATING` / `FIXED`, optional pull-down brake), `BUTTONS` (dual left/right pads), `TILT` (hardware `SensorManager` remapped exclusively via `DisplayManager` rotation, zero-calibration tap button, invert toggle).
- **Presets:** `PRO STICK`, `THUMB PADS`, `GYRO TILT`, `LEFTY PRO` (handedness mirror).
- **Fine tuning:** Sensitivity (`0.60–1.65`), deadzone (`0.00–0.22`), control scale (`0.80–1.25`), HUD opacity (`0.45–1.00`), vertical offsets for steer/action decks, road drag toggle.
- **Comfort & Accessibility:** `calmMode` (reduces flashes, shake, lightning, visor cracks, chromatic split, gunfire hit odds), separate toggles/sliders for SFX, Engine, Music, and Haptics, `testTag` annotations on interactive controls, and `contentDescription` on icons.

---

## 7. Persistence & Data Model

- **Local storage:** `SharedPreferences("apex_rash_v1")` stores cash, total takedowns, top speed, owned/selected bikes, operators, weapons, upgrade levels, track best place/time, win streak, daily bounty state, rider profile/license status, difficulty, graphics quality, audio/haptics settings, calm mode, and control customization config.
- **No cloud backend / no login:** Fully offline single-player experience with no Firebase or external API dependencies.

---

## 8. File Map (Primary Modules)

```text
app/src/main/
├── assets/models/
│   ├── ATTRIBUTION.md               # CC0-1.0 public-domain license & source notes
│   ├── cyber_rider.glb              # Quaternius Cyberpunk Character (rigged, 22 clips)
│   └── patrol_cop.glb               # Quaternius Patrol Cop Interceptor
└── java/com/satishkumardhule/apexrash/
    ├── MainActivity.kt              # App entry & screen routing
    ├── game/
    │   ├── RashMusicEngine.kt       # Procedural adaptive music synthesizer
    │   ├── SoundEffects.kt          # Procedural SFX, engine loop & haptics
    │   └── TrackMusicProfiles.kt    # Track-to-genre music profile mapping
    ├── rash/
    │   ├── RashCatalog.kt           # Bikes, operators, tracks, forks, boss names
    │   ├── RashGraphicsQuality.kt   # API-tier shader/blur resolver
    │   ├── RashModels.kt            # Core models, Difficulty, Coincidences, Pickups, Tracers, RashUiState
    │   ├── RashStoryline.kt         # 5-act story, rider profile, license rules
    │   ├── RashViewModel.kt         # Simulation loop, physics, AI, pickups, odds, police, gunfire
    │   └── RashWorldTracks.kt       # 50 additional global circuits
    └── ui/
        ├── theme/                   # Color.kt, Theme.kt (Realistic Motorsport M3)
        └── rash/                    # Screens, HUD, controls, end-race modals, world map, renderers
            ├── canvas2d/            # AGSL shaders, optics, trail buffer, visor FX, facades
            └── scene3d/             # RashGlbLoader, RashPlayer3DPhysics, RashPlayer3DView, RashScene3DView, RashTacticalRider3D, RashMesh3D
```

---

## 9. Build, Testing & Known Constraints

- **Build status:** Last verified with `compile_applet` → **Build succeeded**.
- **Automated tests present (`app/src/test/...` — 10 files):**
  `RashAutoPlayTest`, `RashCombatPoseTest`, `RashControlCustomizationTest`, `RashLaunchTest`, `RashMultiPathTest`, `RashStoryLicenseTest`, `RashSwarm20Test`, `RashSwarmPlaytestTest`, `RashWorldAuthenticityTest`, `TrackMusicProfilesTest`.
- **Known test constraint:** Running the entire Robolectric suite (`:app:testDebugUnitTest`) in this container has previously caused hangs / `DEADLINE_EXCEEDED`; tests are currently deferred during rapid iteration and should be executed individually or in CI.
- **Runtime note:** Existing tests predate the road-only nitro pickup change, coincidence/odds system, and gunshot bursts — test expectations around `nitroFuel` auto-refill or starting fuel (`0.32f`) should be updated when tests are re-enabled.
- **Future roadmap candidates:**
  1. Re-enable & update the 10 Robolectric suites for road-only nitro, odds multipliers, adaptive slow-speed AI, gunfire events, and procedural 3D fallback.
  2. Add an optional pre-race or pause-screen odds table sheet showing the 7 coincidence probabilities at a glance.
  3. Extend gunfire depth projection so bullets originate directly from the rendered 3D coordinates of flanking police/rival bikes.
  4. Upgrade end-race 3D scenes from single-frame baked poses to live looped skeletal playback (e.g., breathing `Idle_Sword`, cycling `HitRecieve`) and optional CC0-1.0 weapon/vehicle `.glb` props (such as a rifle or sports car traffic).
