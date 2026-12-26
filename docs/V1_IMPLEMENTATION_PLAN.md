# Ludicrous — Concrete v1 Implementation Plan (Minecraft `26.2` Fabric, Intel Mac First)

> [!NOTE]
> **Ready for a new session.** No code has been created yet. This plan covers building **Ludicrous** from scratch on **Minecraft `26.2` (Fabric-only, `LGPL-3.0-or-later`)**, designed so every early milestone produces measurable gains directly on an **Intel MacBook** (Hypixel Skyblock `26.2` + Singleplayer `26.2`) while staying architected for `26.3`, Dedicated Servers, and your desktop (`9800X3D + RX 9070 XT` + Iris + Voxy + Photon) next.

---

## 1. Exact Toolchain & Minimal Dependency Spec (`26.2`)

### Build Toolchain (Developer Side)
| Component | Version / Spec | Notes |
| :--- | :--- | :--- |
| **Minecraft** | `26.2` | Ships **unobfuscated** (official Mojang names directly—no Yarn remapping). |
| **Java** | **Java 25** | Required runtime & compile target for Minecraft `26.x`. |
| **Gradle** | `9.5.1+` (recommend `9.6`–`9.8` for Stonecutter) | Matches Fabric `26.2` requirements. |
| **Fabric Loom** | `1.17+` | Official `26.2` Loom plugin. |
| **Multi-version layout** | **Stonecutter** *(or clean `core/` + `mc26_2/` split)* | Start with `26.2` as the first active target so adding `26.3` later requires zero restructuring. |
| **License** | `LGPL-3.0-or-later` | Same license family as Sodium, Lithium, Iris, and ImmediatelyFast. |

### Player Runtime Dependencies (Kept Ultra-Minimal)
| Mod / Library | Requirement | Why |
| :--- | :--- | :--- |
| **Fabric Loader** `>=0.19.3` | **Required** | Bundles **Mixin** + **MixinExtras** automatically; Minecraft already ships **Gson** and **FastUtil**. |
| **External library mods** *(Cloth Config, YACL, Kotlin, Architectury, etc.)* | **NONE (0 required)** | Config uses built-in Gson JSON; in-game settings screen uses vanilla Minecraft `Screen` widgets directly. |
| **Sodium** `0.9.4+` (`26.2`) | **Optional (Recommended)** | Handles terrain chunk meshing + async terrain occlusion; Ludicrous works both *with* and *without* it. |
| **Fabric API** (`0.161.0+26.2`) | **Optional** | Only used when present for `/ludicrous` client/server commands & keybinds; core optimizations never crash without it. |
| **Mod Menu** | **Optional** | Exposes Ludicrous's built-in vanilla-widget settings screen in the Mods list if installed. |
| **Spark** (`1.10.187-fabric`) | **Dev / Benchmarking Only** | Used on your Intel Mac to profile real CPU/GC/FPS before & after every milestone. |

---

## 2. Hard Engineering Invariants (Checked on Every PR / Milestone)

1. **Zero Raw OpenGL Calls:** All client rendering/state hooks must stay **Blaze3D / API-agnostic** so they work cleanly on Intel Mac **OpenGL 4.1**, **MoltenVK Vulkan 1.2**, and Windows **Vulkan/OpenGL** (and survive Mojang's future OpenGL removal).
2. **100% Vanilla Parity:** Never alter mob AI behavior, mob caps, despawn rules, XP/item merging, redstone order, or hopper transfer rates.
3. **100% Hypixel Watchdog Safe:** Never modify outgoing client packets, packet order, movement physics, hitboxes, reach, or client tick timing.
4. **Universal JAR (`environment: "*"`):** Strict `client/` vs `common/` vs `server/` package boundaries—client classes must **never** be loaded or referenced on a dedicated server.
5. **Auto-Yielding Mixins:** Every optimization group lives in its own toggleable mixin package gated by `LudicrousMixinPlugin` so installed mods (`Lithium`, `FerriteCore`, `EntityCulling`, `MoreCulling`, `ImmediatelyFast`, `BadOptimizations`, `Dynamic FPS`, etc.) never cause mixin conflicts.

---

## 3. Target Repository Layout

```text
ludicrous/
├── LICENSE                          # LGPL-3.0-or-later
├── build.gradle.kts                 # Fabric Loom 1.17+ / Java 25 / Minecraft 26.2
├── settings.gradle.kts              # Stonecutter-ready root
├── gradle.properties                # Pinned 26.2 versions
└── src/main/
    ├── resources/
    │   ├── fabric.mod.json          # environment: "*", optional modmenu/fabric-api hooks
    │   └── ludicrous.mixins.json    # Controlled by LudicrousMixinPlugin
    └── java/com/ludicrous/
        ├── bootstrap/
        │   ├── LudicrousMixinPlugin.java    # Side + Mod-conflict + Config gating
        │   ├── CompatMatrix.java            # Auto-yield rules per detected mod ID
        │   └── HardwareDetector.java        # OS, CPU cores, RAM, GPU/API -> Auto preset
        ├── config/
        │   ├── LudicrousConfig.java         # Gson-backed JSON config + per-module toggles
        │   └── PerformancePreset.java       # AUTO, POTATO_MAC, BALANCED, HYPIXEL, DESKTOP
        ├── common/                          # Client + SP + Dedicated Server
        │   ├── memory/                      # BlockState table dedup, allocation cuts
        │   └── math/                        # Pure vanilla-parity VoxelShape & Mth fast paths
        ├── client/                          # Client-only (never loaded on Dedicated Server)
        │   ├── LudicrousClient.java
        │   ├── culling/                     # Async DDA entity/BE occlusion, particle & face culling
        │   ├── hypixel/                     # Armor-stand / hologram fast-path & text layout cache
        │   ├── tick/                        # Lightmap dirty-flag cache, idle debug skip, FPS throttler
        │   ├── render/                      # Safe static block-entity fast-path & draw profiling
        │   └── ui/                          # Vanilla-widget config screen + optional F3 line
        └── server/                          # Dedicated Server + SP Integrated Server (dormant on MP)
            ├── LudicrousServer.java
            ├── tick/                        # Hopper caching, random-tick bitmasks, POI & collision slices
            └── io/                          # Bounded async chunk region I/O & thread governor
```

---

## 4. Phased Build Milestones (Intel Mac + `26.2` First)

```mermaid
flowchart LR
    M0["M0: Scaffold & Spark Baseline"] --> M1["M1: Tick Cache & Thermal Relief"]
    M1 --> M2["M2: Common Memory & Math"]
    M2 --> M3["M3: Async Occlusion, Face & Hypixel Culling"]
    M3 --> M4["M4: Block-Entity Fast Path & Config UI"]
    M4 --> M5["M5: SP & Dedicated Server Engine"]
    M5 --> NEXT["Future Session: 26.3 + Iris/Voxy/Photon on Desktop"]
```

### Milestone 0 — Repo Scaffold, Auto-Compat Bootstrap & Intel Mac Baseline
* **Deliverables:**
  * Working Fabric `26.2` Gradle project (`./gradlew build` produces a clean universal JAR; `./gradlew runClient` and `./gradlew runServer` both boot).
  * `LudicrousMixinPlugin` + `CompatMatrix` + `HardwareDetector` + `LudicrousConfig` (`config/ludicrous.json`).
  * Automatic Intel Mac / low-core detection that selects `POTATO_MAC` by default on macOS x86_64.
* **Verification / Benchmark Baseline (run on Intel Mac before adding optimizations):**
  * Install only `Fabric Loader` + `Sodium 0.9.4` + `Spark` on `26.2`.
  * Record Avg FPS, 1% lows, RAM usage, and a 60-second `spark` profile in 3 test cases:
    1. Singleplayer dense forest/village (`render distance = 8`).
    2. Local stress world (500 chests + 300 armor stands with nametags + 200 signs).
    3. Hypixel Skyblock Hub (`26.2`).

### Milestone 1 — Zero-Risk Client Tick & Thermal Wins *(Fastest Intel Mac Relief)*
* **Modules to build:**
  1. **Dirty-Flag Lightmap Caching:** Skip lightmap vector math and GPU texture re-upload when gamma, skylight flicker, potion effects, and dimension haven't changed (with clean invalidation hooks).
  2. **Idle Debug Renderer Short-Circuit:** Skip vanilla debug renderer iteration/dispatch when no debug data is active.
  3. **Background / Unfocused FPS Throttler (`26.2` GLFW):** Cap framerate when unfocused (e.g. `15 FPS`) or minimized (`1 FPS`) so your Intel Mac stops cooking itself while tabbed out.
  4. **Laptop-Safe Worker Thread Cap:** Bound background chunk/culling worker threads on low-core Intel CPUs to stop thread contention and thermal spikes.
* **Exit Gate:** Noticeably lower idle CPU/fan noise, zero visual glitches on gamma/night-vision/dimension swaps, Spark confirms lightmap ticks drop near zero.

### Milestone 2 — Common Memory, GC & Vanilla-Parity Math *(Client + SP + Server)*
* **Modules to build:**
  1. **BlockState Neighbor & Property Table Deduplication:** Share identical immutable state tables (FerriteCore-style) to cut heap footprint by hundreds of MB on both Intel Mac and servers.
  2. **Hot-Path Allocation Cuts:** Profile `spark --alloc` on `26.2` and eliminate the top temporary object allocations in client render/tick loops and world accessors.
  3. **Fast-Path `VoxelShape` & Math:** Short-circuit single-AABB / full-cube shape checks (with unit tests verifying identical collision outputs against vanilla).
* **Exit Gate:** Measurable heap drop in F3/Spark + fewer GC pause spikes during movement; unit tests pass with 100% vanilla parity.

### Milestone 3 — Async Occlusion Culling, Overdraw Cuts & Hypixel Skyblock Fast-Paths *(Biggest Intel Mac & Skyblock FPS Jump)*
* **Modules to build:**
  1. **Async DDA Entity & Block-Entity Occlusion Culler:** Low-priority worker thread(s) raytracing against lightweight client chunk opacity caches to skip rendering entities and block entities hidden behind solid walls.
     * *Note:* Sodium `0.9.x` already handles async terrain occlusion, so Ludicrous strictly targets **entities, block entities, and particles**.
     * *Hard exemptions:* Glowing entities, close safety radius (`<= 6` blocks), boss/skyblock markers, and configurable entity whitelist.
  2. **Hypixel Skyblock Armor-Stand / Hologram Fast-Path (`26.2`):**
     * Fast-path invisible marker armor stands (skip full humanoid limb/pose matrix setup when invisible with no armor/held items).
     * Cache laid-out glyph/render data for unchanged floating hologram text strings (massive win in Skyblock hubs, dungeons, and islands).
  3. **Overdraw & Hidden-Face Culling *(Huge Intel iGPU Win)*:**
     * Cull back-faces of signs and sign text when viewed from behind.
     * Cull hidden back-faces of item frames and paintings.
     * Configurable interior leaf-face culling (reduces fragment overdraw drastically in forests on Intel UHD/Iris Plus graphics).
  4. **Particle Frustum & Occlusion Culling:** Skip rendering offscreen and wall-occluded particles without altering client logic.
* **Exit Gate:** Re-run the 3 Milestone 0 benchmarks on your Intel Mac (including Hypixel Skyblock Hub + the 500-chest/300-armor-stand stress world) and verify measurable Avg FPS + 1% low gains with zero missing visible entities or Watchdog issues.

### Milestone 4 — Safe Block-Entity Fast-Path, Batching Audit & Zero-Dependency Config UI
* **Modules to build:**
  1. **Profile-Driven Draw-Call Batching:** Run `spark` on `26.2` + `Sodium 0.9.4` on Intel Mac to target only the real remaining immediate-mode bottlenecks (HUD, text/nametags, maps, skulls) using Blaze3D-safe pooling (auto-yields if `ImmediatelyFast` is present).
  2. **Safe Static Block-Entity Fast-Path:** Optimize static unopened chests, signs, beds, and player skulls while seamlessly falling back to vanilla BER rendering whenever animated or modded.
  3. **Zero-Dependency Vanilla-Widget Config Screen + Optional F3 Debug Line:** Clean in-game toggle screen built with native Minecraft widgets (no Cloth Config / YACL required), reachable via Mod Menu or optional `/ludicrous` command, plus an opt-in F3 line (`[Ludicrous] Preset: POTATO_MAC | Culled E:42 BE:118 P:310`).
* **Exit Gate:** Friends can drop `Sodium` + `Ludicrous` into a fresh `26.2` Fabric profile, toggle any feature in-game, and immediately see clean gains.

### Milestone 5 — Universal Singleplayer & Dedicated Server Engine (`26.2`, 100% Vanilla Parity)
* **Modules to build:**
  1. **Hopper & Inventory State Caching:** Track inventory mutations to skip scanning idle full/empty hoppers every tick (100% identical vanilla timing).
  2. **Random-Tick Section Bitmasks:** Track randomly ticking block counts per chunk section to skip empty/stone-only sections in `O(1)`.
  3. **POI Lookup Cache & Chunk-Slice Collision Broad-Phase:** Cut entity/villager/portal tick time with identical vanilla results.
  4. **Bounded Async Chunk Region I/O:** Offload chunk NBT compression/decompression & disk writes without saturating laptop CPUs.
  5. **Dedicated Server Verification:** Boot `./gradlew runServer` with only `ludicrous.jar`, verify zero client classes load, connect from a vanilla `26.2` client, and benchmark MSPT with `spark`.

---

## 5. Deferred to Future Session *(Once Back on Desktop `9800X3D + RX 9070 XT`)*

1. **Add Minecraft `26.3` Stonecutter Target:** Adapt `26.3`'s SDL input layer and `FeatureRenderDispatcher` / OIT render-phase renames, plus `26.4` later.
2. **Iris `26.2` Reversed-Z Shadow-Frustum Fix & Shadow-Pass Culling:** Patch Iris's reversed-Z shadow-culling regression (`Iris#3241`) where needed and add aggressive shadow-pass entity/block-entity culling.
3. **Voxy + Photon Shader Acceleration:** Implement Voxy-aware vanilla render-distance handoff and experiment with an opt-in in-memory GLSL patcher for Photon (RDNA 4 FP16 math, checkerboard volumetric fog, Hi-Z SSR, amortized LPV)—profiled directly on your RX 9070 XT with RenderDoc / RGP.

---

## 6. Copy-Paste Starter Prompt for Your New Session

> *"We are building **Ludicrous** (`ludicrous`), a universal Fabric (`26.2`, Java 25, `LGPL-3.0-or-later`) performance mod in this repo, starting with **Intel MacBook + Hypixel Skyblock `26.2` + Singleplayer `26.2`** and keeping **zero extra required library mods** (Sodium, Fabric API, and Mod Menu all optional), **zero raw OpenGL calls** (Blaze3D-only), **100% vanilla parity**, and **100% Hypixel Watchdog safety**. Please read `docs/V1_IMPLEMENTATION_PLAN.md` and `docs/RESEARCH_BLUEPRINT.md` and start by scaffolding **Milestone 0**."*
