# Signal Trap — Unity 6 Android Baseline Player Settings Spec (FMOD-02)

Target Unity Version: **Unity 6 LTS (`6000.0.32f1`)**  
Target Package ID: `com.satishkumardhule.signaltrap`

---

## 1. Android Player Settings Checklist
| Setting | Locked Baseline Value | Verification / Rationale |
| :--- | :--- | :--- |
| **Scripting Backend** | **IL2CPP** | Required for ARM64 release builds & Burst/native throughput |
| **Target Architectures** | **ARM64 (`ARM64-v8a`) only** | Uncheck ARMv7 to cut native binary bloat (~35% smaller AAB) |
| **API Compatibility Level** | **.NET Standard 2.1** | Matches `SignalTrap.Core` pure C# & System.Text.Json/Unity APIs |
| **Minimum API Level** | **Android 9.0 (`minSdk 28`)** | Guarantees Vulkan 1.1+, ASTC hardware decode, modern audio latency |
| **Target API Level** | **Automatic (highest installed / API 35)** | Satisfies Google Play targetSdk mandate |
| **Color Space** | **Linear** | Required for physically accurate PBR clearcoat & wet asphalt reflections |
| **HDR Display / Buffer** | **Enabled (`R11G11B10` / `ARGBHalf` fallback)** | Required for ACES Filmic tone mapping & strobe/taillight bloom |
| **Auto Graphics API** | **Disabled** | Explicit deterministic ordering only |
| **Graphics APIs (Order)** | **1. Vulkan (Primary) · 2. OpenGLES3 (GLES 3.2 Low-tier fallback)** | Vulkan enables SRP Batcher + GPU Resident Drawer + lower CPU draw overhead |
| **Texture Compression** | **ASTC** (`ASTC 4x4` normals/hero paint · `ASTC 6x6` albedo/traffic/props) | Eliminates ETC2 alpha splitting & cuts VRAM ~40% |
| **Optimized Frame Pacing** | **Enabled (Swappy)** | Prevents 30/60 Hz micro-judder via Android Swappy (`FrameTimingManager`) |
| **Adaptive Performance** | **Enabled (`com.unity.adaptiveperformance` + Android/Samsung providers)** | Hooks `GraphicsTierManager` thermal scaling (`0.95x` warning / `0.90x` throttling) |
| **Multithreaded Rendering** | **Enabled** | Offloads command buffer submission on Snapdragon/Dimensity big cores |
| **SRP Batcher & Forward+** | **URP Forward+ (`UniversalRenderPipelineAsset`)** | Eliminates 8-light per-object limits for headlights, lamps & police strobes |
| **PSO Pre-Warming** | **`GraphicsStateCollection` warmup on Boot scene** | Prevents first-race Vulkan pipeline compilation hitches |
| **Managed Stripping Level** | **Medium (link.xml preserving DTOs & FMOD)** | Balances IL2CPP size with reflection safety |

---

## 2. Quality Tier Target Mapping (`GraphicsTierManager`)
- **Low (`4 GB RAM`, SD 778G / Dimensity 7050):** `30–45 FPS`, `0.65x–0.75x` render scale + FXAA, `1x 1024` shadow cascade, GLES 3.2 fallback permitted.
- **Balanced (`6 GB RAM`, SD 8 Gen 1 / 7+ Gen 2):** `60 FPS`, `0.80x–0.85x` render scale + STP/GSR, `2x 1024` cascades, quarter-res wet reflection map.
- **Ultra Live (`8–12 GB+ RAM`, SD 8 Gen 2/3/Elite / Dimensity 9200+):** `60 FPS` locked (optional `90 FPS`), `0.90x–1.0x` + TAA/STP, `3x 2048` cascades, half-res planar reflection + dynamic ripples.

---

## 3. Play Asset Delivery (PAD) & Memory Budgets
| Deliverable / Pack | Delivery Mode | Budget Ceiling | Contents |
| :--- | :--- | :--- | :--- |
| **Base AAB (`base.aab`)** | Install binary | **55–90 MB** (`<= 90 MB` hard cap) | IL2CPP ARM64, Boot/UI, Hero Car #1, Core FMOD (`Master`, `UI`, `Vehicles` base), Biome #1 slice |
| **Install-Time Pack** | `install-time` | **250–350 MB** | Shared highway materials, 7 pooled traffic archetypes, 3 police interceptors, Mumbai Expressway full corridor |
| **Fast-Follow Pack** | `fast-follow` | **300–500 MB** | Additional playable hero cars + Biome #2 (Pacific Coast Highway) |
| **On-Demand Packs** | `on-demand` | Per-biome streamed | Biomes #3–#5 (`Alpine`, `Desert`, `Neon Viaduct`) + seasonal livery/car bundles |
| **Runtime RAM / VRAM PSS** | Device runtime | **< 1.8 GB (4 GB dev) / < 3.2 GB (8 GB dev)** | Enforced via LOD0–LOD2 culling, ASTC 6x6 pooling, and Addressables unload on biome switch |
