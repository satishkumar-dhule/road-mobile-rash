# Signal Trap — FMOD Studio Audio Mix Specification (Spec §7)

This specification locks the acoustic targets, parameter curves, snapshot behavior, and loudness ceilings for **Signal Trap** across all 5 biomes, 19 drivetrain profiles (`audio_banks.json`), and Calm/Comfort Mode.

---

## 1. Master Loudness & Dynamic Range Targets
| Target | Standard Mix | Calm / Comfort Mode | Notes |
| :--- | :--- | :--- | :--- |
| **Integrated Loudness** | `-16.0 LUFS` (±1.0 LU) | `-18.5 LUFS` (±1.0 LU) | Mobile speaker & headphone safe |
| **Short-Term Ceiling** | `-14.0 LUFS` | `-16.5 LUFS` | Prevents ear fatigue on 20-min soak |
| **True Peak Limiter** | `-1.0 dBTP` | `-2.5 dBTP` | Hard lookahead limiter on `Master` |
| **Sidechain Priority** | `UI/SignalTrap` > `Vehicles/CabinRelay` > `Pursuit/Sirens` > `PlayerEngine` > `Environment` | Same + siren peak ducking `-4 dB` | Keeps blinker cues audible at 140 mph |

---

## 2. Engine Dyno RPM & Load Curves (`bus:/Vehicles/PlayerEngine`)
- **Parameters:** `rpm` (`[0.0, 1.0]`), `load` (`[0.0, 1.0]`), `gear` (`1..8`), `wet_load` (`[0.0, 1.0]`), `in_tunnel` (`0 / 1`), `IsElectric` (`0 / 1`).
- **On-Load vs. Off-Load Crossfade:**
  - `load >= 0.35`: Crossfade into **on-load dyno sweeps** (intake bark + exhaust midrange growl).
  - `load < 0.25` (coasting/braking): Crossfade into **off-load overrun decel** loops with subtle exhaust burble on `FLAT_6`, `V8_CROSSPLANE`, `V10_NA`, and `V12_EXOTIC`.
- **RPM Pitch & Harmonic Regions:**
  - 4–6 RPM anchor loops per playable engine (`1.5k`, `3.0k`, `5.0k`, `7.0k`, `8.5k+` RPM) with overlap crossfades (`±600 RPM`) and subtle pitch tracking (`±18%`) to avoid synthetic stretching artifacts.
  - **Electric Drivetrains (`ELECTRIC_HUB`, `ELECTRIC_DUAL`):** `IsElectric = 1` drives inverter harmonic whine (`speed` + `load` + `rpm`) and suppresses combustion shift pops and turbo blow-off.
  - **Two-Stroke / Pedal (`TWO_STROKE_TWIN`, `PEDAL_DRIVE`):** Uses dedicated crisp two-stroke ring-ding / mechanical chain cadence (`cadence`, `speed`).

---

## 3. Exhaust Shifts, Turbo Flutter & Nitro (`bus:/Vehicles/ExhaustAndTurbo`)
- **Shift Bangs & Backfire (`shiftEventPath`):**
  - Triggered on upshifts (`throttleLoad > 0.65`) and hard downshifts. Randomized multi-instrument (`4–6` variations, `±1.2 semitones` pitch scatter, `-3 dB` gain scatter).
  - Disabled when `IsElectric == 1` or `engineConfig == SINGLE_CVT`.
- **Turbo Flutter / Blow-Off (`event:/Vehicles/Exhaust/TurboBlowoff`, `turbo_boost` / `Intensity`):**
  - Triggered on sudden throttle lift-off after boost (`turbo_boost > 0.45` -> `load < 0.20`).
  - `Intensity` scales flutter tail duration (`180 ms` to `420 ms`) and HF air chirp (`2.0–4.5 kHz`).
- **Nitro Boost (`BoostBurst`, `BoostHeavy`, `BoostExotic`, `OverboostPulse`):**
  - Instant transient ignition whoosh + sustained filtered plasma/turbine layer ducking background ambience by `-2.5 dB`.

---

## 4. Tunnel Convolution Reverb (`snapshot:/Environment/TunnelReverb`)
- Driven by `in_tunnel` (`0 -> 1` with `180 ms` attack / `320 ms` release).
- **Impulse Response:** Concrete highway bore IR (`1.8 s` RT60, strong `35–90 ms` slap-back early reflections).
- **Spectral Shaping:** Band-limited resonance boost (`+3.5 dB` around `280 Hz` and `1.4 kHz` on exhaust bus) + wet reflection send (`-4 dB` wet return) + exterior wind attenuation (`-6 dB`).
- **Telemetry Sync:** Matches `FmodVehicleAudio.UpdateTelemetry(..., inTunnel)` and `FmodAmbienceBridge.UpdateEnvironment(..., inTunnel)`.

---

## 5. Cockpit / Dashcam Low-Pass Snapshot (`snapshot:/CockpitLowPass`)
Activated automatically when camera preset is `DriverPov` (`Cockpit`) or `LiveCam` (`Dashcam`):
- **Exterior Wind, Traffic & Surface Buses:** Low-pass filter cut at **`1,550 Hz`** (acceptable range `1.2–2.2 kHz`, `Q = 0.85`), reducing high-frequency tire hiss and wind shear by `~9–12 dB` above `3 kHz`.
- **Player Engine Bus:** Subtle bulkhead LPF at `2,800 Hz` while preserving `90–220 Hz` cabin chassis thump and expansion-joint sub-impacts.
- **Turn-Signal Relay & UI Feedback:** Routed to `bus:/Vehicles/CabinRelay` and `bus:/UI`, **unaffected** by `CockpitLowPass` so cabin acoustics feel dry, intimate, and razor-sharp.

---

## 6. Turn-Signal Relay (`event:/Vehicles/SignalTrap/TurnSignalTick`)
- Crisp mechanical cockpit relay click (`~1.48 kHz` tick on `Phase = 1`, `~1.12 kHz` tock on `Phase = 0`), `35–45 ms` decay, zero reverb send.
- Sidechains `Environment/Biomes` by `-1.5 dB` during `tick/tock` transients so Signal Trap bait timing remains readable even during monsoon rain or level-3 pursuit.

---

## 7. Doppler Pass-By & Heavy Rig Air Brakes (`bus:/Environment/PassBy`)
- **Traffic & Oncoming Pass-By (`TriggerPassBy`):**
  - Parameters: `RelativeSpeed` (`0..180 mph`), `Pan` (`[-1, +1]`), `IsTruck` (`0 / 1`).
  - Pitch sweep follows simulated Doppler shift (`+22%` approach -> `-26%` recede across `360 ms` envelope) scaled by `RelativeSpeed`.
  - When `IsTruck == 1`, layers sub-bass air displacement (`65–140 Hz`, `+4 dB`) and chassis wind buffeting.
- **Air Brake Release (`event:/Vehicles/SignalTrap/AirBrakeRelease`):**
  - Triggered on `DIESEL_RIG` / heavy truck deceleration; pneumatic `PSSHH` burst (`3.5–7.5 kHz` shaped noise) with short `120 ms` slap reflection.

---

## 8. Calm / Comfort Mode Loudness & Trigger Rules
When `GraphicsTierManager.CalmModeEnabled == true` (accessibility / comfort mode):
1. Engage `snapshot:/UI/CalmModeCeiling` on `Master` lowering ceiling to **`-16.5 LUFS` / `-2.5 dBTP`**.
2. Clamp high-transient pursuit sirens (`SirenApproaching`, `InterceptorLoop`) and collision impacts (`SideRamHeavy`, `GuardrailScrapeLoop`) by **`-4.5 dB`** with soft-knee limiting (`4:1` ratio above `-12 dBFS`).
3. Suppress rapid repetitive alarm stingers (`SpikeStripWarning`, `HeatEscalate` rapid re-triggers) via a `1.5 s` minimum cooldown and gentle `120 ms` fade-in envelope to eliminate startle spikes.
