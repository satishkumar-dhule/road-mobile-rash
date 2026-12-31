# Signal Trap — FMOD Studio Project & Integration Guide

## 1. Purpose & Fallback Architecture
`FMODProject/` houses the FMOD Studio authoring project for **Signal Trap** (real recorded dyno engines, turbo flutter, cockpit low-pass snapshots, tunnel slap-back convolution reverb, Doppler traffic pass-bys, and police pursuit audio).

Until the FMOD Studio Unity integration package (`com.fmod.unity >= 2.0.0`) and built `.bank` files are imported, `SignalTrap.Audio` automatically compiles against `ProceduralFallbackAudio` so all PlayMode tests and vertical-slice builds run with zero missing-assembly errors.

---

## 2. FMOD Studio Setup (Unity 6 LTS)
1. **FMOD Studio Version:** Install FMOD Studio `2.02.x` or `2.03.x` matching the installed **FMOD for Unity** package version (`com.fmod.unity >= 2.0.0`).
2. **Sample Rate & Mobile Encoding:**
   - Project Output Format: **Stereo** (mobile speakers/headphones) with `48,000 Hz` project rate (`24,000 Hz`–`48,000 Hz` bank compression on Android).
   - Android Bank Compression: **Vorbis** (quality `65–75`) for long ambience/engine beds, **FADPCM** for low-latency one-shots (blinker relay, shift bangs, countdown ticks, UI clicks).
3. **Bank Build Output Path:**
   - Configure FMOD Studio **Preferences -> Build -> Built banks output directory** to:
     `../Assets/StreamingAssets/` (resolving to `unity/Assets/StreamingAssets/`).
   - Set **FMOD Settings** in Unity (`FMOD -> Edit Settings`) to:
     - **Import Type:** `StreamingAssets` (or Addressables/PAD asset packs for Biomes #2–#5).
     - **Load Banks:** `Master`, `Master.strings`, `Vehicles`, `Environment`, `Pursuit`, `UI` (matching `fmod_bank_manifest.json`).
     - **Live Update:** Enabled in Editor/Development builds only; **disabled** in Release Android builds.

---

## 3. Bus Topology & Routing
```text
Master Bus (Limiter: -1.0 dBTP, Calm Mode Ceiling)
├── bus:/Vehicles
│   ├── bus:/Vehicles/PlayerEngine        (Dyno RPM/load loops, EV whine)
│   ├── bus:/Vehicles/ExhaustAndTurbo     (Shift pops, backfire, turbo flutter, nitro)
│   ├── bus:/Vehicles/CabinRelay          (TurnSignalTick — bypasses exterior wind ducking)
│   └── bus:/Vehicles/Impacts             (SideRamHeavy, GuardrailScrapeLoop)
├── bus:/Environment
│   ├── bus:/Environment/Biomes           (Biome beds + weather layers)
│   ├── bus:/Environment/Surface          (WetTireSpray, DryAsphaltRoll, Gravel/Sand)
│   └── bus:/Environment/PassBy           (Doppler traffic & oncoming rig pass-bys)
├── bus:/Pursuit
│   ├── bus:/Pursuit/Sirens               (SirenApproaching, InterceptorLoop)
│   └── bus:/Pursuit/CommsAndChopper      (DispatchChatter, ChopperRotorLoop, Stings)
└── bus:/UI
    ├── bus:/UI/SignalTrap                (BaitSuccess, CleanMerge, ExitRampLock)
    └── bus:/UI/Menus                     (Clicks, Garage, Countdown, Finish)
```

### Snapshots
- `snapshot:/CockpitLowPass` — Triggered by `FmodVehicleAudio` when camera is `DriverPov` or `LiveCam` (dashcam).
- `snapshot:/Environment/TunnelReverb` — Triggered when `in_tunnel` / `inTunnel` is active inside highway tunnels.
- Biome reverb snapshots (`CoastalOpenNight`, `OpenHighway`, `MountainValleyEcho`, `CanyonSlapEcho`, `UrbanCanyon`) — Loaded per active `BiomeId`.

---

## 4. Enabling `FMOD_ENABLED` in Unity
`unity/Assets/_Project/Scripts/Audio/SignalTrap.Audio.asmdef` defines a `versionDefines` rule:
```json
{
  "name": "com.fmod.unity",
  "expression": "2.0.0",
  "define": "FMOD_ENABLED"
}
```
1. Import the official **FMOD for Unity** package (`com.fmod.unity >= 2.0.0`) via Unity Package Manager or `.unitypackage`.
2. Ensure the FMOD assembly definition is referenced in `SignalTrap.Audio.asmdef` (or `autoReferenced` in `FMODUnity`).
3. Verify `FMOD_ENABLED` resolves automatically across `FmodVehicleAudio` and `FmodAmbienceBridge`. If installing FMOD outside UPM without `com.fmod.unity` package metadata, add `FMOD_ENABLED` manually to **Project Settings -> Player -> Scripting Define Symbols** for Android and Standalone targets.
4. Build banks from FMOD Studio into `unity/Assets/StreamingAssets/` and verify all 6 banks (`Master`, `Master.strings`, `Vehicles`, `Environment`, `Pursuit`, `UI`) against `fmod_bank_manifest.json`.
