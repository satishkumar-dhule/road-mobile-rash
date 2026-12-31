# Signal Trap — Prefab Conventions, Sockets, LODs & PAD Tags (FMOD-02)

All prefabs under `Assets/_Project/Prefabs/` follow Unity left-handed coordinates (`+Z` forward, `+X` right, `+Y` up, `1 unit = 1 meter`) with root pivot centered on the road contact plane (`y = 0`).

---

## 1. Directory Layout
```text
Assets/_Project/Prefabs/
├── HeroCars/        # Playable exterior + detachable cockpit interior prefabs
├── Traffic/         # 7 pooled highway traffic archetypes (Sedan, SUV, Muscle, Van, Pickup, Taxi, HeavyTruck)
├── Police/          # 3 pooled interceptor cruisers with PoliceStrobeDriver rig
├── RoadSegments/    # 50 m modular straight, curve, exit-gore (5th lane), viaduct & tunnel modules
└── Props/           # GPU-instanced guardrails, sodium/LED poles, cones, gantries, foliage
```

---

## 2. Required Hierarchy Sockets & Pivots
Every vehicle prefab (`HeroCars/`, `Traffic/`, `Police/`) must expose exact child transforms for physics wheel alignment, audio emitters, mirrors, and VFX:

| Socket / Child Name | Required On | Purpose & Orientation |
| :--- | :--- | :--- |
| `Wheel_FL`, `Wheel_FR`, `Wheel_RL`, `Wheel_RR` | All 4-wheel vehicles | Spin around local `+X`, front wheels steer around local `+Y`; center at wheel hub axis (`radius ~0.33–0.38 m`; HeavyTruck `~0.52 m`) |
| `Caliper_FL`, `Caliper_FR`, `Caliper_RL`, `Caliper_RR` | HeroCars | Non-spinning brake calipers parented to knuckle pivots (glow driven by braking heat) |
| `Exhaust_L`, `Exhaust_R` (or `Exhaust_Center`) | HeroCars, Police | Local `-Z` emission axis for nitro flames, shift backfire sparks, and FMOD 3D exhaust emitter |
| `DriverEye` | HeroCars | Seated cockpit camera anchor (`DRIVER_POV`) aligned forward `+Z`, eye height `~1.12 m` above ground |
| `DashcamMount` | HeroCars | Windshield centerline anchor (`LIVE_CAM`) behind glass with slight hood/A-pillar framing |
| `Mirror_L`, `Mirror_R`, `Mirror_Rear` | HeroCars | Low-res (`256x128`) reflection probe / planar mirror quads culled outside `DRIVER_POV` |
| `StrobeBar` | Police | Roof lightbar parent holding child `MeshRenderer` meshes driven by `PoliceStrobeDriver` (`_HdrIntensity`, `_PulseRate`, `_PhaseOffset`, `_IdleFloor`) |
| `Headlight_L`, `Headlight_R`, `Taillight_L`, `Taillight_R`, `Blinker_L`, `Blinker_R` | All vehicles | Forward+ spot lights (player/police) + emissive lens submeshes / `MaterialPropertyBlock` |

---

## 3. Triangle & Texture Budgets (Spec §5)
| Asset Class | LOD0 | LOD1 | LOD2 | Texture Budget (ASTC) |
| :--- | :--- | :--- | :--- | :--- |
| **Hero Car (Exterior)** | `45k–65k` | `20k` | `7k` | `2x 2048²` (`ASTC 4x4` normals / `ASTC 6x6` albedo & ORD) |
| **Hero Car (Cockpit)** | `20k–30k` | Culled outside cockpit | — | `2048²` interior trim + `1024²` live dash UI RT |
| **Traffic Vehicles (7 pooled)** | `12k–18k` | `6k` | `2.5k` | Shared `2048²` atlas per archetype (`ASTC 6x6`), tinted via `MaterialPropertyBlock` |
| **Police Interceptor (3 pooled)** | `22k–30k` | `10k` | `4k` | `2048²` livery + emissive strobe bar (`ASTC 6x6`) |
| **Road Spline Segment (50 m)** | `2k–4k` | `1.2k` | — | `2048²` tiling asphalt + ORD + normal (`ASTC 4x4`) |
| **Props / Guardrails / Foliage** | `200–2,500` | `100–800` | Culled | Shared `2048²` biome trim sheet (`ASTC 6x6`), GPU instanced |

---

## 4. Physics Layers & Collision Matrix
| Layer Index / Name | Collides With | Purpose |
| :--- | :--- | :--- |
| `8: PlayerVehicle` | `RoadSurface`, `GuardrailBarrier`, `TrafficVehicle`, `PoliceInterceptor`, `PickupHazard`, `ExitRampZone`, `TunnelTrigger` | Player sedan raycast suspension & barrier bounds (`±7.75 m` inner concrete wall) |
| `9: TrafficVehicle` | `PlayerVehicle`, `RoadSurface`, `GuardrailBarrier` | Pooled same-way traffic (`TrafficCarPool`, `capacity = 7`) |
| `10: PoliceInterceptor` | `PlayerVehicle`, `RoadSurface`, `GuardrailBarrier` | Pooled pursuit cruisers (`PoliceInterceptorPool`, `capacity = 3`) |
| `11: RoadSurface` | `PlayerVehicle`, `TrafficVehicle`, `PoliceInterceptor` | 4-lane highway (`14.20 m` asphalt) + `4.20 m` 5th exit deceleration lane |
| `12: GuardrailBarrier` | `PlayerVehicle`, `TrafficVehicle`, `PoliceInterceptor` | Jersey barriers at `BarrierInnerX = ±7.75 m` (`BarrierCenterOffset = 8.11 m`) |
| `13: ExitRampZone` | `PlayerVehicle` (Trigger) | 5th-lane gore & exit commit trigger (`ExitRampApproachM = 120 m` to `-20 m`) |
| `14: TunnelTrigger` | `PlayerVehicle` (Trigger) | Drives `inTunnel` (`AudioReverbFilter` / `snapshot:/Environment/TunnelReverb`) |
| `15: PickupHazard` | `PlayerVehicle` (Trigger) | Nitro / Health / LosePolice pills and road hazards |
| `16: CockpitInterior` | None (Visual/Layer Cull) | Active only in `DriverPov` camera culling mask |
| `17: MirrorReflection` | None (Visual/Layer Cull) | Rendered exclusively by `Mirror_L/R/Rear` cameras on Ultra/Balanced |

---

## 5. Addressables & Play Asset Delivery (PAD) Group Tags
| Addressable Group | PAD Delivery Mode | Assigned Prefabs |
| :--- | :--- | :--- |
| `Base_InstallTime` | `install-time` | Starter Hero Car #1 (Exterior + Cockpit), 7 Traffic archetypes, 3 Police Interceptors, shared Highway/Jersey barrier modules, Biome #1 (`Mumbai Coastal`) prefabs |
| `FastFollow_Biome2` | `fast-follow` | Hero Cars #2–#4, Biome #2 (`Pacific Golden Hour`) road segments & props |
| `OnDemand_Biome3` | `on-demand` | Biome #3 (`Alpine Fog Pass`) tunnel segments, snow props, Hero Cars #5–#6 |
| `OnDemand_Biome4` | `on-demand` | Biome #4 (`Desert Noon Heat`) road segments, mirage/canyon props, Hero Cars #7–#8 |
| `OnDemand_Biome5` | `on-demand` | Biome #5 (`Neon Downtown Viaduct`) viaducts, urban facades, Hero Cars #9–#10 |
