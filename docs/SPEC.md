# Apex Rash — Current Product & Technical Specification

> **Status:** Active Prototype / Pre-Release (`compile_applet` passing)  
> **Package / Namespace:** `com.satishkumardhule.apexrash`  
> **Platform:** Android (`minSdk 24`, `targetSdk 36`, `compileSdk 37`)  
> **Stack:** Kotlin, Jetpack Compose (Material Design 3), AGSL Runtime Shaders (API 33+), Coroutines & `StateFlow`, SharedPreferences, Procedural Audio Engine  
> **Architecture:** Single-activity MVVM (`MainActivity` → `RashViewModel` → Immutable `RashUiState`)

---

## 1. Product Vision & Visual Direction

**Apex Rash** is a high-speed arcade-sim motorcycle combat racer set across 56 global circuits with a **gritty, grounded Realistic Motorsport** aesthetic (weathered wet asphalt, galvanized steel guardrails, sodium-vapor lamps, blue-hour dusk skies, concrete jersey barriers, and authentic tactical gear).

- **Zero-scroll UI philosophy:** All primary screens (`HOME`, `TRACKS`, `GARAGE`, `PROFILE`, `RACE`) and overlays fit cleanly inside the viewport without vertical sprawl.
- **UI grammar:** Radical **Acid-Brutalist Street Motorsport** system pairing **Anton** ultra-condensed display typography with **Space Mono** telemetry, razor-sharp **`CutCornerShape`** chamfered surfaces, hard offset shadow plates on primary CTAs (`pulseSheen`), minimum `48.dp` interactive touch targets, and extreme high-contrast Volt-on-Carbon legibility (`~16:1`).
- **Theme Palette (`ui/theme/Color.kt` — legacy symbol names preserved for zero-break compatibility):**
  - Void / Surfaces: `RashVoid #080907`, `RashSurface #10120E`, `RashSurfaceElevated #171A14`, `RashSurfaceHighlight #22271D`, `RashSurfaceHighest #2D3326`, `RashSurfaceGlass #E00A0C09`, `RashBorder #394230`, `RashBorderSubtle #38D6FF00`, `RashBorderBright #D6FF00`
  - Primary Electric Acid Volt: `RashMagenta #D6FF00` (`RashAmber` / `RashHotOrange` / `RashEmber` aliased, `RashInk #080907`)
  - Hyper Ice Cyan / N₂O & Overdrive: `RashCyan #00F0FF`
  - Raw Industrial Titanium: `RashViolet #9AA392`
  - Trophy Chartreuse-Gold: `RashGold #FFE600`
  - Signal Neon Mint / Ready & Health: `RashGreen #00FF87`
  - Signal Laser Crimson / Redline & Danger: `RashCrimson #FF1F4B`
  - Typography Ink: `TextPrimary #F5F7F0`, `TextSecondary #C9D1C0`, `TextMuted #86907C`

---

## 2. Screen Map & Navigation

Navigation is managed via `RashScreen` enum state in `RashViewModel` (with `BackHandler` support on secondary screens):

| Screen | Purpose & Key Elements |
|---|---|
| `HOME` | Acid-Brutalist motorsport zine poster (`img_hero_home.jpg`, desaturated carbon grade) with giant tilted Volt ghost track index watermark, kinetic diagonal speed streaks & subtle scanlines, **full-bleed skewed `-2.8°` `#D6FF00` Electric Volt hazard ticker ribbon**, colossal skewed **`Anton` `APEX / RASH` wordmark** (bone white with cyan shadow + black-on-volt stamp), segmented daily bounty strip, inverted **solid-Volt active difficulty multiplier blocks**, brutalist Volt `RACE` slab with cyan offset shadow plate, and hairline-divided cut-corner 4-icon bottom deck (`GARAGE`, `TRACKS`, `PROFILE`, `SETTINGS`). |
| `TRACKS` | Interactive global world map & circuit command board across 56 circuits in 7 regions (`USA`, `INDIA`, `EUROPE`, `ASIA`, `S.AMER`, `AFRICA`, `OCEANIA`), chamfered `CutCornerShape` panels, region filter tabs, difficulty badge (`tracks_difficulty_badge`), LHT/RHT arrow, speed unit (`MPH` / `KM/H`), weather/surface icons, boss crown indicator, illegal-race buy-in badges, and sheen-animated Volt `RACE` CTA. |
| `GARAGE` | Zero-scroll chamfered Acid-Volt showroom for **10 vehicles**, **5 operators**, **3 melee weapons**, and **3 upgrade tracks** (`Engine`, `Armor`, `Nitro`, levels `0..5`), featuring a **full-width panoramic concrete-bay showcase** (`img_hero_garage.jpg`, `174.dp` / `138.dp` compact) with bold `#D6FF00` cut-corner framing, interactive drag-to-tilt parallax, a clean 2-column telemetry stat bar grid underneath, and a sticky bottom buy/equip + `RACE` dock. |
| `PROFILE` | Chamfered motorsport dossier, `48.dp` accessible callsign edit button, license status card (`VALID` / `WARN` / `REVOKED`) with 12-pip heat/penalty bar, story chapter progression (Acts I–V), license reinstatement, win streak, daily bounty, and compact race log. |
| `RACE` | **F1 / Superbike Tactical Shift-Light Cockpit HUD**: full-width **18-cell LED progress/shift-light bar** along the top edge (`Volt → Gold → Crimson`, `Cyan` on nitro), skewed `-4°` cut-corner **Position stamp** (solid Volt/Gold for P1–P3) with **10-cell segmented Armor/HP bar**, skewed `-3°` cut-corner **Digital Speedometer slab** with hard offset accent plate & RPM arc, chamfered `CutCornerShape` Volt/Cyan/Crimson cockpit paddles (`N₂O` with segmented gauge, `BRAKE`, `KICK`/`STRIKE`), dynamic **NFS/Wipeout radial perimeter speed-streak burst** (`>85 mph` / nitro), sharp **Volt/Crimson double threat chevrons**, and live impact/near-death visibility FX. |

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
  - Dynamic spawning ahead capped at `9` total pickups; spacing scales with difficulty (`CHILL 125m`, `PRO 150m`, `HARD 175m`, `ELITE 195m`, `APEX 215m`).
  - Fuel restored per pickup: `CHILL +42%`, `PRO +36%`, `HARD +32%`, `ELITE +28%`, `APEX +25%`, plus `+$20 × oddsMultiplier` bonus cash.
  - Generous collection envelope (`dz ∈ [-5.5, 6.5]m`, `dx < 0.34`) with subtle magnetic pull inside `16m`.
  - Rendered depth-sorted (`DEPTH_PICKUP = 6`) as floating bobbing anodized steel & blue N₂O bottles with brass valve caps, gunmetal base collars, grounded contact shadows, and subtle pulsing ground target rings.
  - Low-fuel cue: `RashNitroBoostButton` displays an amber warning icon beside **`N₂O`** and `%` when fuel `< 10%` (replaces verbose `FIND N₂O` copy).
- **Road Health Packs (`PickupKind.HEALTH`):**
  - High-contrast white/emerald First-Aid cases with crimson cross and pulsing emerald beacon rendered in the depth-sorted pickup queue (`DEPTH_PICKUP = 6`).
  - Opening medkit seeded at `z = 275m`; dynamic spawns capped at `2` active health packs (`10` total pickups) with adaptive spacing based on player HP (`165m` below `35%`, `240m` below `70%`, `440m` when healthy).
  - Healing fraction scales by difficulty: `CHILL 40%`, `PRO 34%`, `HARD 30%`, `ELITE 27%`, `APEX 24%` (minimum `+18 HP`), triggers `healFlashAlpha = 0.90f` emerald lens-recovery wash, reduces `impactBlurAmt` (`×0.25`) and `wobbleAmp` (`×0.30`), and plays pickup SFX (`playNitroPickup`). Collecting at full HP awards `+$30 × oddsMultiplier` bonus cash (`FULL HP`).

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
  - Fires from left/right flank toward the player lane with warm brass ballistic tracer streak, muzzle-flash flare, compact `gunfire_alert_pill` (warning icon + `SHOTS`), and directional edge flash (softened/suppressed in `calmMode`).
  - Hit chance scales by mode/difficulty (`10%` in Calm Mode, `22% × min(1.30, damageMult)` pursuit). Hits deal `5–15 HP` (mitigated `0.8×` for heavy bikes ≥ 300 kg, never directly killing to 0 HP), apply directional lateral shove (`0.42`), camera roll kick (`6.5`), directional hit flash, and impact dimming; evaded shots award `CLOSE CALL!` bonus cash (`+$35 × oddsMultiplier`).

### 3.7 Combat, Recoil & Impact Physics + Multi-Path Circuits

- **Melee Combat & Recoil Physics (`performAttack`):**
  - Left/right strike & boot kick (`FISTS`, `CHAIN`, `PIPE`) scaled by bike mass stability (`massStability = (230 / massKg).coerceIn(0.62, 1.32)`) and target weight (`1.32×` for interceptors/bosses, `1.0×` for rivals).
  - **Connected hit counter-impulse (Newton's 3rd law):** Base recoil (`Kick 0.88`, `Pipe 0.62`, `Chain 0.44`, `Fists 0.38`) × `massStability` × `targetWeight` drives opposite-side `lateralVel`, `leanVel` (`Kick 1.38` / strike `0.90`), `impactRollVel` (`Kick 14.5` / strike `9.5`), positional kickback (`Kick 0.045` / strike `0.024`), `wobbleAmp` (`Kick 0.20` / strike `0.12`), peripheral `impactBlurAmt` (`Kick 0.24` / strike `0.16`, `0.36` on KO), and speed drag cost (`Kick ×0.965`, strike `×0.980`).
  - **Whiff balance shift:** Swinging or kicking into open air still torques the rider laterally (`Kick 0.34` / strike `0.16`), leans (`Kick 0.65` / strike `0.32`), rolls the camera (`Kick 6.5` / strike `3.2`), and trims speed (`Kick ×0.985`, strike `×0.993`).
  - Includes telegraph warnings before rival/cop swings, bike-to-bike rubbing sparks, traffic-slam takedowns, combo multipliers (`4.5s` window), kill feed, and brief hit-stop / slow-mo (disabled in `calmMode`).
- **Incoming Impact Responses:**
  - **Traffic crashes:** Directional shove (`±1.15`), camera roll (`±4.8°` + `±12` vel), live flash (`0.34`), `impactBlurAmt = 0.85`, heavy bike mitigation (`0.82×` at ≥ `300 kg`), `IMPACT!` / `WRECKED!` banner.
  - **Rival & cop strikes:** Cop hits shove harder (`0.92` vs `0.68`), stronger lean/wobble/roll (`13` vs `9.5`), `impactBlurAmt` (`0.56` vs `0.40`), directional hit flash (`0.32` vs `0.24`), and speed loss (`×0.94` vs `×0.96`).
  - **Potholes & cattle:** Potholes jolt suspension (`-2.4`), wobble (`0.30`), `impactBlurAmt = 0.28`, random roll (`±8`), `-5 HP`, and `JOLT` popup; cattle hits apply `-18 HP`, `impactBlurAmt = 0.78`, roll (`±14`), crash flash (`0.30`), and brief slow-mo.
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
- **`RashVisorImpactFX.kt` & `RashCockpitOverlay.kt`:**
  - Chopper searchlight, asphalt/spark debris bursts, translucent visor rain droplets, progressive shattered visor cracks, crash chromatic split, and slow-mo cinema bars.
  - **Live impact & near-death visibility pass:** Decaying hit flash (`impactFlashAlpha`, replaces previous hardcoded `0f`), damped-spring camera roll tilt (`k = 48`, damping `11.5`, clamped `±6.5°`; combined canvas roll clamped `±10.5°`), `drawImpactVisionShock` (peripheral focus dimming & radial shock wash), `drawDirectionalImpactArc` (left/right visor hit arc), `drawNearDeathTunnelVision` (progressive crimson vignette below `45%` HP with double-pulse heartbeat lub-dub curve intensified below `28%` HP; softened in `calmMode`), and `drawHealRecoveryWash` (emerald outer-rim wash on medkit pickup).
  - **Minimal-text icon-first HUD (`RashRaceScreen.kt`, `RashMobileControls.kt`, `RashEndRaceModals.kt`):** Pulsing low-HP heart (`<35%`) with thicker bar, police-icon-only `bustMeter` progress bar, compact warning-icon `SHOTS` badge, icon + `N₂O` + `%` boost button with amber warning glyph when empty, glyph launch hints (`◀ ▶  •  ↓`, `◀ ▶  •  ⚡`, `⇄  •  ⚡`, `↻  •  ◎`), crisp 2-word end-race tips (`BAIL • PROFILE`, `EVADE COPS`, `ARMOR UP`), carbon/steel TFT race dash with green/amber/red MotoGP shift lights, and brushed-steel minimap frame.

### 5.3 Photorealistic Rider & End-Race Visuals (`res/drawable-nodpi/`)

- **Dedicated `STUDIO_3D` screen and low-poly OpenGL `.glb` robot assets have been removed** to keep the app lean, grounded, and visually cohesive.
- **`HOME`:** `img_hero_home.jpg` (human street racer beside matte superbike on rain-slick coastal highway at dusk) with slow Ken Burns motion and drifting rain streaks.
- **`GARAGE`:** `img_hero_garage.jpg` (human rider beside matte-black carbon superbike in concrete workshop) with interactive drag-to-tilt parallax.
- **End-Race Modals (`RashEndRaceModals.kt`):**
  - `VICTORY`: `img_end_victory.jpg` (`testTag("victory_3d_scene")`).
  - `BUSTED`: `img_end_busted.jpg` (`testTag("busted_illustration")`).
  - `WRECKED`: `img_end_wrecked.jpg` (`testTag("wrecked_3d_scene")`).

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
├── res/drawable-nodpi/              # Photorealistic hero/end-race stills, rider sprites, skies, facades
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
            └── canvas2d/            # AGSL shaders, optics, trail buffer, visor FX, facades
```

---

## 9. Build, Testing & Known Constraints

- **Build status:** Last verified with `compile_applet` → **Build succeeded**.
- **Automated tests present (`app/src/test/...` — 10 files):**
  `RashAutoPlayTest`, `RashCombatPoseTest`, `RashControlCustomizationTest`, `RashLaunchTest`, `RashMultiPathTest`, `RashStoryLicenseTest`, `RashSwarm20Test`, `RashSwarmPlaytestTest`, `RashWorldAuthenticityTest`, `TrackMusicProfilesTest`.
- **Known test constraint:** Running the entire Robolectric suite (`:app:testDebugUnitTest`) in this container has previously caused hangs / `DEADLINE_EXCEEDED`; tests are currently deferred during rapid iteration and should be executed individually or in CI.
- **Runtime note:** Existing tests predate road-only nitro pickups, health packs, updated dispatch events, pursuit warning shots, and recoil/visibility state fields — test expectations around `nitroFuel` auto-refill or starting fuel (`0.32f`) should be updated when tests are re-enabled.
- **Future roadmap candidates:**
  1. Re-enable & update the 10 Robolectric suites for road-only nitro, roadside health packs, dispatch multipliers, adaptive slow-speed AI, pursuit warning shots, and kick/fist recoil physics.
  2. Add an optional compact pre-race or pause-screen icon legend showing the 3 highway dispatch events (`TRAFFIC_SURGE`, `COP_AMBUSH`, `NITRO_CACHE`) and pickup icons.
  3. Extend gunfire depth projection so tracers originate directly from the projected screen coordinates of flanking police interceptors.
  4. Add optional haptic heartbeat pulse sync alongside the `<28%` HP double-pulse tunnel vision curve (respecting `calmMode` and haptics toggle).
