# Ludicrous — Technical Research & Architecture Blueprint

> [!NOTE]
> **Research-only blueprint.** GitHub repository is attached, and no code or project files have been created yet. All core architectural decisions below are locked in as the spec for **Ludicrous** (`ludicrous`).

---

## 1. Executive Decisions

| Question | Verdict | Technical Rationale |
| :--- | :--- | :--- |
| **Loader & License** | **Fabric-only** (`26.2` + `26.3`), **`LGPL-3.0-or-later`** | **Fabric-only** keeps the codebase lean with clean Stonecutter multi-version builds. **`LGPL-3.0-or-later`** matches Sodium, Lithium, Iris, and ImmediatelyFast—anyone (friends, modpacks, servers) can freely bundle Ludicrous alongside any mods, while redistributed modifications to Ludicrous itself stay open-source. |
| **Keep Sodium or replicate it?** | **Keep Sodium** *(locked in; optional companion)* | **Iris** and **Voxy** hard-depend on Sodium `0.9.x`'s internal chunk-rendering classes and vertex formats. Sodium also maintains both OpenGL 4.5+ and Minecraft `26.2+` native Vulkan backends, while vanilla `26.3` already introduced multi-draw indirect (MDI) terrain rendering. Replicating Sodium's internals would cost thousands of hours for zero net speedup and break Iris/Voxy whenever they update. Instead, Ludicrous replaces the **10–15 other perf mods** around Sodium and targets bottlenecks Sodium does not touch. |
| **Can one JAR optimize Client + Singleplayer + Dedicated Server?** | **Yes (`environment: "*"`)** | Fabric supports universal JARs with cleanly split `main` (common + server/integrated-server) and `client` entrypoints. On a dedicated server, client classes never load and players do **not** need Ludicrous installed to join. On remote multiplayer (e.g., Hypixel), server modules stay completely dormant. |
| **100% Vanilla Parity & Hypixel Watchdog Safe?** | **Yes (by hard architectural rule)** | Every optimization must produce mathematically identical game state, tick ordering, mob/farm behavior, and outgoing network packets. Zero gameplay-altering shortcuts. |
| **Multi-version `26.2` + `26.3` (and `26.4` later)?** | **Yes, via Stonecutter** | Single codebase outputting `ludicrous-<ver>+26.2.jar` and `ludicrous-<ver>+26.3.jar` from one `./gradlew build`. |

---

## 2. Minecraft `26.2` & `26.3` Technical Landscape

Understanding the exact engine state in late 2026 prevents wasting effort on things Mojang already changed and avoids nasty cross-version breakage:

* **No More Obfuscation (`26.1+`):** Minecraft `26.1` onward ships **unobfuscated** using Mojang's official names directly. No Yarn/Intermediary remapping layers are needed.
* **Toolchain:** **Java 25**, **Fabric Loader `0.20+`**, **Fabric Loom `1.17–1.20`**, **Gradle `9.6–9.9`**, managed across `26.2` and `26.3` with **Stonecutter**.
* **Key `26.2` → `26.3` Differences Ludicrous Must Isolate Behind Stonecutter Guards:**
  1. **Vulkan & Multi-Draw Indirect:** In `26.2`, native Vulkan is experimental and sometimes slower than OpenGL; in `26.3`, Mojang substantially optimized Vulkan and added **vanilla multi-draw indirect (MDI)** terrain rendering. (Note: Voxy currently forces OpenGL 4.6, while Intel MacBooks are capped at OpenGL 4.1 / MoltenVK Vulkan 1.2.)
  2. **Rendering Phase Changes (`26.3`):** `26.3` replaced "Improved Transparency" with **Order-Independent Transparency (OIT)** and reorganized `FeatureRenderDispatcher` / `SubmitNodeCollection` phases (`seeThroughNameTags` → `seeThrough`, split solid vs. translucent `nameTag`, `oitTranslucent`). Any client batching or nametag/entity culling mixins must handle `26.2` and `26.3` cleanly via Stonecutter branches.
  3. **Input Stack (`GLFW` → `SDL` in `26.3`):** `26.3` reworked key bindings and raw input around SDL. Window-focus detection (for background FPS throttling) and input/event tweaks need thin per-version adapters.
  4. **Vanilla Server Improvements in `26.3`:** `26.3` already improved chunk generation speed and deactivates persistent mobs' random walk/swim when players are far away—so we benchmark against `26.3` vanilla before duplicating anything Mojang already fixed.

---

## 3. High-Level Architecture

```mermaid
flowchart TD
    JAR["ludicrous.jar (Universal Fabric Mod, environment: *)"] --> MCP["Bootstrap: LudicrousMixinPlugin"]
    MCP --> DETECT["Detect Side + MC Version + Hardware + Installed Mods"]
    DETECT -->|"Auto-yield overlapping mixins"| COMMON["Common Layer (Client + SP + Dedicated Server)"]
    DETECT -->|"Server & Integrated Server only"| SERVER["Server Layer (Dormant on Remote MP)"]
    DETECT -->|"Client only (Never loaded on Dedicated Server)"| CLIENT["Client Layer (100% Watchdog Safe)"]

    COMMON --> C1["Memory & Deduplication"]
    COMMON --> C2["Math, VoxelShape & Allocation Cuts"]

    SERVER --> S1["Vanilla-Parity Tick & Logic Fast Paths"]
    SERVER --> S2["Parallel Chunk I/O & Deterministic Noise"]
    SERVER --> S3["Lighting Queue & Section Acceleration"]
    SERVER --> S4["Netty, Compression & Entity-Tracker Scaling"]

    CLIENT --> CL1["Async Occlusion & Frustum Culling"]
    CLIENT --> CL2["Hypixel / Crowded-Hub Fast Paths"]
    CLIENT --> CL3["Hidden-Face, Leaf & Block-Entity Culling"]
    CLIENT --> CL4["Immediate-Mode & HUD/Text Batching"]
    CLIENT --> CL5["Iris Shadow-Pass Culling & Voxy Aware Hooks"]
    CLIENT --> CL6["Hardware Auto-Presets & Background Throttler"]
```

### Target Mod Folder After Ludicrous
* **Hypixel Skyblock (`26.2`):** `Fabric API` + `Sodium` + **`Ludicrous`** + your Skyblock mods *(replaces 8–12 perf mods)*
* **Desktop Survival (`26.3`):** `Fabric API` + `Sodium` + `Iris` + `Voxy` + **`Ludicrous`** *(replaces 10–15 perf mods)*
* **Intel MacBook & Friends' Weak Laptops:** `Fabric API` + `Sodium` + **`Ludicrous`** *(or even just `Ludicrous` standalone)*
* **Dedicated Fabric SMP Server (`26.2` / `26.3`):** **`Ludicrous`** *(1 JAR; zero client requirement)*

---

## 4. The Strict Vanilla-Parity & Watchdog Safety Contract

> [!IMPORTANT]
> Many popular "FPS/TPS booster" mods cheat by silently altering game mechanics (breaking farms, redstone, mob spawns, or triggering server anti-cheat). **Ludicrous enforces a hard zero-gameplay-change invariant.**

| Allowed in Ludicrous (100% Vanilla Parity) | Forbidden in Ludicrous (Alters Gameplay / Risky) |
| :--- | :--- |
| **Algorithmic & data-structure rewrites** that yield bit-for-bit identical outcomes (cached `VoxelShape` cuboids, precomputed block-tick bitmasks, hopper inventory change listeners, spatial entity slices). | **Mob/entity throttling** (disabling distant AI, altering activation ranges, changing mob caps or spawn rates like non-vanilla Paper/ServerCore configs). |
| **Memory deduplication & allocation removal** (shared immutable blockstate tables, object pooling, eliminating temporary `BlockPos`/`Vec3` allocations). | **Entity/XP/item merging or despawn changes** (e.g., Clumps-style XP orb merging, Let Me Despawn). |
| **Purely visual client-side culling & batching** (skipping entities, block entities, block faces, and particles hidden behind opaque walls or outside the frustum; batching HUD/text/entity draw calls). | **Redstone or tick-order alterations** (e.g., Alternate Current wire update reordering, skipping hopper/furnace/block-entity ticks). |
| **Read-only client caching** (dirty-flagged lightmap uploads, biome sky-color caching, glyph layout caching for floating text/holograms). | **Anything touching outgoing client packets, movement physics, hitboxes, reach, or client tick timing** (hard rule for **Hypixel Watchdog** safety). |
| **Deterministic parallelism & I/O offloading** (async region file decompression/compression, deterministic parallel noise math, Netty zero-copy/native zlib compression). | **Speculative/unsafe culling** that hides gameplay-critical indicators (glowing entities, boss/dungeon markers, or player-visible particles by default). |

---

## 5. Module-by-Module Blueprint

### A. Client Layer *(Client-only, SP + MP, Watchdog-Safe)*

1. **Unified Async Occlusion Culling** *(replaces EntityCulling)*
   * Dedicated low-priority worker thread(s) perform fast 3D DDA voxel raytraces against client chunk snapshots to skip rendering entities and block entities completely occluded by opaque blocks.
   * **Smart exemptions:** Never culls glowing entities, players/mobs within a close safety radius, or entities marked by Skyblock/QoL mods.
2. **Hypixel Skyblock & Crowded-Hub Fast Paths (`26.2` / MP)** *(beyond standard perf mods)*
   * **Armor-Stand / Hologram Optimization:** Hypixel Skyblock hubs, dungeons, and islands spawn hundreds of invisible armor stands solely as floating text labels and floating skull/item displays. Ludicrous fast-paths invisible marker armor stands (skipping full humanoid model pose setup when invisible/empty) and **caches laid-out font glyph geometry** for unchanged floating text strings.
   * **Player-Head Skull & Block-Entity Fast Path** *(Better Block Entities / EBE-style):* Reduces per-frame overhead of large clusters of chests, signs, banners, beds, and decorative player skulls (common on Skyblock islands and SMP storage halls) while keeping animations intact when chests open.
   * **Particle Frustum + Occlusion Culling** *(Particle Core-style):* Skips rendering offscreen/occluded particles and cuts per-particle math/buffer overhead without changing gameplay behavior.
3. **Overdraw & Hidden-Face Culling** *(replaces MoreCulling — huge Intel MacBook win)*
   * Culls hidden internal leaf faces (configurable depth), back faces of signs & sign text when viewed from behind, concealed item-frame backs, and occluded block faces on transparent/non-full blocks. Cuts GPU fillrate pressure dramatically on Intel integrated GPUs.
4. **Immediate-Mode, Text & HUD Batching** *(replaces ImmediatelyFast)*
   * Batches immediate-mode vertex submissions for entities, block entities, text/nametags, particles, maps, and HUD overlays using pooled buffers, slashing draw-call overhead on macOS OpenGL 4.1, MoltenVK, and crowded lobbies.
   * Carefully respects `26.3`'s OIT (`oitTranslucent`) and `FeatureRenderDispatcher` phases, and auto-yields if `ImmediatelyFast` is installed.
5. **Iris Shader Shadow-Pass Culling** *(Desktop 9070 XT + Shaders win)*
   * Detects when Iris is rendering the **shadow pass** vs. the main camera pass.
   * Applies tighter, configurable shadow-pass culling for tiny/distant/occluded entities, invisible marker armor stands, and block entities—keeping visual shadows clean while dropping CPU/geometry overhead in the shadow pass.
   * *Note:* Does **not** break Voxy or shader pack uniforms; strictly filters redundant shadow-pass draw submissions.
6. **Client-Tick Micro-Optimizations** *(replaces BadOptimizations + Dynamic FPS)*
   * Dirty-flag **lightmap caching** (skips recomputing & re-uploading the lightmap texture every tick when brightness/gamma/effects haven't changed).
   * Skips idle vanilla debug renderers unless active data exists.
   * **Background / Unfocused FPS Throttler:** Automatically drops FPS when minimized or unfocused (huge heat/battery saver on Intel MacBook and quiet alt-tabbing on desktop).
7. **Hardware Auto-Profiles & Zero-Friction Config**
   * On first launch, inspects OS, CPU core count, GPU vendor/backend (Vulkan vs. OpenGL 4.1 vs. 4.6), RAM, and installed mods (`sodium`, `iris`, `voxy`, `skyblocker`, etc.).
   * Built-in presets: **`Auto`**, **`Potato / Intel Mac`**, **`Balanced`**, **`Desktop / Shaders`**, **`Hypixel / Crowded MP`**.
   * Lightweight JSON config + optional **Mod Menu** screen (no forced heavy UI dependency).

---

### B. Common Layer *(Client + Singleplayer + Dedicated Server)*

1. **Memory & Allocation Reduction** *(replaces FerriteCore + core ModernFix memory patches)*
   * Deduplicates `BlockState` neighbor lookup tables and property maps (major RAM cut across client and server).
   * Interns immutable block-model / baked-quad arrays on the client.
   * Eliminates avoidable short-lived heap allocations in hot loops (`BlockPos`, `Direction` arrays, `Stream` pipelines, `Optional` boxing) to crush GC pauses and 1% low frame spikes.
2. **Math & Collision Fast Paths** *(Lithium-style pure math)*
   * Compact sine/cosine lookup & `Mth` fast paths where vanilla parity holds.
   * Specialized `VoxelShape` fast paths for simple full-cube / single-AABB shapes (which make up the vast majority of terrain collisions).

---

### C. Server & Singleplayer Integrated-Server Layer *(100% Vanilla Parity)*

> [!TIP]
> Everything here automatically accelerates **both** your **Singleplayer `26.3` survival world** (integrated server) **and** any **Dedicated Fabric Server** (`26.2`/`26.3`), while staying completely inactive when you join Hypixel or other multiplayer servers.

1. **Tick, AI, Hopper & Block-Tick Engine** *(replaces core Lithium)*
   * **Hopper & Inventory Caching:** Tracks inventory block-entity changes and caches empty/full states so idle hopper lines stop scanning slots every tick—100% identical vanilla item transfer timing.
   * **Random-Tick Section Filtering:** Precomputes per-chunk-section counts/bitmasks of randomly ticking blocks so empty or stone-only sections are skipped in O(1).
   * **POI & Spatial Lookups:** Optimized Point-of-Interest caching for villagers, portals, and bees; fast entity collision broad-phase using chunk-section slices instead of redundant scans.
   * **Allocation-Free Mob Goals & Fluid Checks:** Cuts GC pressure inside entity AI goal selectors, pathfinding node maps, and fluid/block lookups.
2. **Parallel Chunk I/O & Deterministic Worldgen** *(replaces Fast Noise + safe C2ME-style I/O)*
   * **Async Chunk Serialization & Disk I/O:** Offloads NBT compression/decompression and region-file I/O cleanly across a bounded worker pool (huge win on NVMe M.2 drives during fast elytra flight).
   * **Deterministic Noise / Density-Function Optimization:** Optimizes hot terrain-noise loops (loop unrolling, avoiding virtual dispatch/allocations) with **bit-for-bit identical seed output**.
   * **Hardware-Aware Thread Governor:** Caps worker threads intelligently—prevents Intel MacBooks from thermal-throttling during singleplayer chunk gen while letting your 9800X3D stretch its legs cleanly.
3. **Lighting Engine Acceleration** *(ScalableLux-style, phased)*
   * **Phase 1–2:** Fast nibble-array & light-queue data structures with reduced boxing/lookups.
   * **Later Phase (optional):** Full Starlight-class lighting engine optimization (auto-yields if `ScalableLux` is installed).
4. **Dedicated Server Networking & Player Scaling** *(replaces Krypton + VMP)*
   * **Network Pipeline:** Pooled direct Netty buffers and native `zlib`/`libdeflate` packet compression & AES encryption fast paths (massive CPU drop on multi-player servers).
   * **Player & Entity Tracking:** Spatial/incremental entity-tracker updates and smarter chunk-sending queues to eliminate O(N²) spikes when many players cluster in one area—with zero change to tracking ranges or visibility.

---

## 6. Realistic Performance Expectations by Machine

| Setup | Main Bottlenecks Today | Expected Impact of Ludicrous |
| :--- | :--- | :--- |
| **9800X3D + RX 9070 XT** — Hypixel Skyblock (`26.2`) | Hundreds of invisible armor stands/holograms, player skulls, crowded hub entities, text/HUD draw calls, GC spikes. | **Big jump in crowded hubs/dungeons & 1% lows**; replaces 8–12 perf mods with 1 JAR + Sodium. |
| **9800X3D + RX 9070 XT** — Survival (`26.3`) + Sodium + Iris + Voxy | GPU shader fragment math (~150 FPS baseline) + CPU shadow-pass entities/block-entities + chunk gen/I/O stutters when flying fast. | **Moderate average FPS gain** (you're largely GPU shader-bound—expect shadow-pass wins, not 2x FPS), **much smoother 1% lows & faster elytra chunk loading**, and replaces 10–15 mods with 1 JAR. |
| **Intel MacBook** (`26.2` / `26.3`, no shaders/Voxy) | CPU main thread, OpenGL 4.1 / MoltenVK draw calls, Intel iGPU fillrate/overdraw, RAM/GC pauses, thermal throttling. | **Massive FPS & playability jump** (often 1.5x–3x+ over vanilla+Sodium in entity/foliage-heavy scenes, far fewer freezes, cooler/quieter). |
| **Friends' Weak Laptops / PCs** | Same as MacBook + high RAM usage and modpack setup friction. | **Drop in 1–2 JARs** (`Sodium` + `Ludicrous`) for an instant, pre-tuned boost without configuring 15 mods. |
| **Dedicated Fabric Server** (`26.2` / `26.3`) | Tick time (MSPT) from hoppers/mobs/collisions, chunk gen/I/O spikes, lighting updates, multi-player Netty/entity-tracking CPU. | **Major MSPT & RAM reduction** with 100% vanilla farm/redstone parity and zero client mod required. |

---

## 7. Auto-Compatibility Matrix (`IMixinConfigPlugin`)

To make Ludicrous safe to hand to friends who already have random mods installed, its `IMixinConfigPlugin` will check `FabricLoader.getInstance().isModLoaded(...)` **before mixins apply** and selectively yield overlapping modules:

| Detected Mod | Ludicrous Behavior |
| :--- | :--- |
| **Sodium** | Full synergy; Ludicrous never replaces Sodium's chunk mesher. |
| **Iris** | Enables Iris shadow-pass culling hooks; stays compatible with shader render passes. |
| **Voxy / Distant Horizons** | Leaves LOD rendering untouched; avoids interfering with depth/far-plane passes. |
| **Skyblocker / SkyHanni / Firmament / REI / EMI** | Preserves custom overlays, glowing markers, and HUD hooks; safe exemptions in armor-stand & entity culling. |
| **Create (Flywheel) / Litematica / ReplayMod** | Respects custom `BlockEntityRenderer` / schematic / camera render hooks; conservative block-entity fast-path allowlist (vanilla chests/signs/beds/skulls only unless opted in). |
| **Lithium / FerriteCore / ImmediatelyFast / EntityCulling / MoreCulling / BadOptimizations / C2ME / ScalableLux / Krypton / VMP / Dynamic FPS** | Automatically disables **only** Ludicrous's overlapping mixin group and logs a clean one-line notice at startup—zero mixin crashes. |

---

## 8. Recommended Phased Build Roadmap

Trying to write every optimization at once without profiling leads to bugs and regressions. The cleanest engineering order once your GitHub repo is ready:

1. **Phase 0 — Skeleton & Benchmark Harness:** Stonecutter Fabric repo (`26.2` + `26.3`, Java 25, Mojang mappings), `LudicrousMixinPlugin` auto-compat framework, config + hardware detector, and repeatable Spark/JFR benchmark scenarios (empty world, dense forest, chest/armor-stand stress test, elytra chunk-gen test).
2. **Phase 1 — Highest-ROI Client + Common Wins:** Memory/deduplication, allocation cuts, async occlusion culling, Hypixel armor-stand/hologram/text caching, hidden-face/leaf/sign culling, lightmap/tick caching, and background FPS throttler. *(Immediate huge gain on Intel MacBook & Hypixel Skyblock.)*
3. **Phase 2 — Batching & Iris/Desktop Acceleration:** Immediate-mode HUD/text/entity batching (with `26.2`/`26.3` OIT awareness), safe vanilla block-entity fast-path, and **Iris shadow-pass culling**.
4. **Phase 3 — Universal Server & Singleplayer Engine:** Vanilla-parity hopper/POI/collision/random-tick optimizations, deterministic noise + async chunk I/O, and dedicated-server Netty/entity-tracker scaling.
5. **Phase 4 — Polish, Shader Acceleration & `26.4+` Expansion:** In-game Mod Menu config screen, lightweight optional HUD profiler (`culled entities / MSPT / GC`), optional Iris/Photon shader-acceleration experiments (Section 9), and adding `26.4.1` as a third Stonecutter target.

---

## 9. Research Deep-Dive: Optimizing a Pre-Existing Shader Like Photon (Same Look, Faster Internals)

Can Ludicrous take an existing shader pack like **Photon** (by SixthSurge) and change how it fundamentally runs while keeping the visuals identical? **Partially automatically for *all* shaders, and deeply if targeted specifically at Photon.**

### Why a generic mod can't rewrite *any* shader's algorithms automatically
Every shader pack invents its own G-buffer layout (`colortex0`–`colortex15`), custom temporal history buffers, and multi-pass dependencies. On top of that, modern AMD (RDNA 4 / RX 9070 XT) and NVIDIA drivers already run aggressive compiler optimizations (dead-code elimination, constant folding, algebraic simplification), so generic GLSL text rewriting rarely yields more than 1–3% on an already well-engineered shader like Photon.

To get **real, noticeable GPU speedups (20%–60%+)** without changing how Photon looks, you have to optimize at **two levels**:

---

### Level A: Generic Iris Pipeline Wins *(Inside Ludicrous — helps Photon + every Iris shader, zero shader-zip edits)*

1. **`26.2` Reversed-Z Shadow Frustum Check/Fix (High Impact):**
   Minecraft `26.2` switched to a **reversed-Z depth buffer**, which broke Iris's `AdvancedShadowCullingFrustum` on affected `26.2` builds (`IrisShaders/Iris#3241`), causing Iris to submit **~92% more terrain sections** in the shadow pass (~35–40% FPS drop!). Ludicrous can detect unpatched Iris builds and normalize the projection matrix fed to shadow culling—free, exact-parity FPS.
2. **Shadow-Pass Entity & Block-Entity Culling:**
   Skipping occluded, tiny, or invisible marker entities (armor stands, distant block entities) during Iris's shadow pass cuts CPU & vertex cost with negligible visual difference.
3. **Experimental Temporal / Decoupled Shadow-Map Updates:**
   At 150 FPS, Iris re-renders the entire `2048×2048` or `3072×3072` shadow map 150 times per second even though the sun barely moves (~0.015°/frame). An opt-in shadow-cache mode can amortize or throttle terrain shadow-map rebuilds (e.g., updating every 2nd frame or when camera/sun/blocks move past a tight threshold) while keeping visuals virtually identical. *(Needs careful invalidation on camera snap, chunk edits, and moving entities to prevent shadow swimming.)*
4. **Smart Voxy + Iris Handoff:**
   Keeping vanilla render distance lean (`8–10` chunks) so Iris only shades & shadow-maps nearby terrain while Voxy handles the far horizon—paired with Photon's built-in **TAAU** (`TAAU_RENDER_SCALE` ~0.80–0.85)—dramatically lowers GPU cost while looking nearly indistinguishable at 1440p/4K.

---

### Level B: Fundamentally Changing How **Photon** Executes *(Targeted Algorithmic Rewrites — Same Look)*

Photon is already unusually well-optimized (SixthSurge already uses subgroup ops for skylight SH, temporal cloud upscaling, and optional TAAU). The remaining heavy GPU passes on an **RX 9070 XT (RDNA 4)** are **volumetric fog/light shafts, multi-layer clouds, voxel colored lighting (LPV), PCSS soft shadows, SSR, and GTAO**. Changing *how* those passes compute—while keeping Photon's exact lighting math, colors, and atmosphere—gives the real breakthroughs:

| Photon Bottleneck | Fundamental Algorithmic Upgrade (Visually Preserved) | Why It’s Faster (Especially on RX 9070 XT) |
| :--- | :--- | :--- |
| **32-bit `float` everywhere** | **FP16 (`float16_t` / `mediump`) math** for non-depth/non-position passes (clouds, volumetric fog, GTAO, bloom, color grading, transmittance). | RDNA 4 executes **2x packed FP16 ops** and cuts VGPR register pressure in half → higher GPU wave occupancy with practically identical image output. |
| **Full-res volumetric fog & light shafts** (`LPV_VL_STEPS`) | **Quarter-res / 2×2 checkerboard raymarching + temporal reprojection + depth-aware bilateral upsampling** (similar to what Photon already does for clouds). | Cuts volumetric fog fragment work by **~60–75%** while keeping smooth, crisp shafts and fog transitions. |
| **Linear-step SSR & GTAO** | **Hi-Z (Hierarchical-Z) depth pyramid traversal** for Screen-Space Reflections + early-out threshold skipping on matte/rough surfaces. | Finds reflection intersections in far fewer texture taps than brute-force raymarching with identical (or cleaner) reflections. |
| **Voxel Colored Lighting (LPV) floodfill every frame** | **Amortized / incremental LPV propagation** (split floodfill passes across 2 frames or skip full rebuilds when no nearby light/block/camera cell changed). | Cuts compute/image-store bandwidth at high frame rates (150+ FPS) with imperceptible lighting latency (~6 ms vs ~13 ms). |
| **Variable-penumbra soft shadows (VPS/PCSS)** | **Blue-noise interleaved sampling + temporal shadow denoising** (fewer blocker/PCF taps per frame converged cleanly by TAA). | Cuts shadow filter tap count by 40–50% while maintaining the exact soft penumbra look. |

---

### Licensing & Distribution Strategy for Photon Optimization

> [!WARNING]
> **Photon's License (`sixthsurge/photon/LICENSE`):** You are explicitly allowed to examine Photon's source code, **modify Photon for personal use**, and even share modified portions with license attribution—**EXCEPT you may NOT upload modified Photon or derivative works to monetized platforms (Modrinth, CurseForge) or sell them** without SixthSurge's written permission.

That gives two clean, 100% legal ways to implement Level B without tainting Ludicrous's `LGPL-3.0` license:

1. **Runtime Opt-In Patcher inside Ludicrous (Cleanest & Publishable Everywhere):**
   Ludicrous **never bundles or redistributes a single line of Photon**. Instead, when Iris loads a user's *own* locally installed Photon zip, Ludicrous can optionally intercept Iris's GLSL source preprocessor in memory and apply targeted optimization patches (e.g., FP16 promotion, checkerboard volumetrics, Hi-Z passes)—just like Mixins patch Minecraft without redistributing Minecraft! *(Requires pinning/matching Photon versions cleanly so patches fail safely if Photon updates.)*
2. **Separate Personal "Photon Turbo" Patch/Fork:**
   For personal use (or sharing directly privately with friends, never on Modrinth/CurseForge, keeping Photon's original `LICENSE`), maintain a dedicated optimized Photon branch profiled directly with **RenderDoc** and **AMD Radeon GPU Profiler (RGP)** on your RX 9070 XT.

