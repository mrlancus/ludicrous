# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2` & `26.3`** (managed via **Stonecutter**) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** `v0.2.0-beta.3` (Milestones 0–6 live) on **Minecraft `26.2` & `26.3`**, **Fabric Loader `0.20.1`**, **Java 25**, **`LGPL-3.0-or-later`**.

## Highlights (Milestones 0–6)

- **Deep HUD/GUI, World-Render & Engine Suite (M6):**
  - **2D HUD/GUI Text, Font Width & Scoreboard Caching:** Caches laid-out `Font.PreparedText` across frames in `GuiTextRenderState`, replaces per-call `StringSplitter#stringWidth` `MutableFloat` + lambda allocations with an ASCII width LUT, and caches sorted/formatted/measured Hypixel Skyblock scoreboard sidebars across frames (automatically invalidated on font/resource reloads and scoreboard mutations).
  - **Per-Block-Entity Frustum Culling:** Zero-allocation AABB frustum culling inside `LevelExtractor#extractVisibleBlockEntities` with multi-block padded bounds for chests, banners, shulkers, enchanting tables, and beacons.
  - **Entity Shadow & Light Fast Paths:** Zero-`BlockPos`-allocation `EntityRenderer#getPackedLightCoords` and invisible-entity shadow skip (huge win for Hypixel Skyblock invisible hologram armor stands).
  - **Environment Biome & Ambient Tick Fast Paths:** 216→1 uniform-biome fast path in `EnvironmentAttributeProbe#tick` and direct chunk-section air/inert skip in `ClientLevel#doAnimateTick`.
  - **Fast Light Engine:** Per-thread 256-slot `FaceOcclusionCache` (`22×` faster cache hits), 16-slot `LightEngine#getChunk` cache, and 64-slot `DataLayerStorageMap#getLayer` cache (auto-yields to ScalableLux/Starlight/Phosphor).
  - **Branchless Worldgen Perlin Noise & Unrolled Voronoi Biomes:** Pre-unpacked `int[256]` permutation table + flat L1-resident gradient LUT (`1.56×` faster Perlin noise on both `26.2` `ImprovedNoise` and `26.3` `PerlinNoise`) and shared-prefix Voronoi `BiomeManager#getBiome` (`2.84×` faster, bit-for-bit identical seeds; auto-yields to Lithium/C2ME/Noiseium).
  - **Single-Box `Shapes.joinIsNotEmpty(AND)` (`759×` faster) & Fast `VarInt` (`1.87–3.48×` faster):** Eliminates 3 nested lambda + `IndexMerger` allocations in collision checks and uses O(1) `numberOfLeadingZeros` + batched Netty writes (auto-yields to Krypton).
- **Universal Singleplayer & Dedicated Server Engine (M5):** Mutation-tracked hopper `inventoryFull()` caching with 5-slot fingerprint safety, strictly lazy 512-byte chunk-section random-tick bitmasks (`O(1)` non-ticking skip with exact vanilla RNG parity), zero-boxing `PoiManager` cache, low-allocation entity collision broad-phase, and hardware-governed bounded async chunk/region I/O pools (`IO-Worker-` only, never throttling skin downloads).
- **Blaze3D World Text Batching, Static Block-Entity Fast Paths & Standalone Access (M4):** Style-aware `PreparedText` cache for `TextFeatureRenderer` (unifying nametags & 3D text on `26.3+`), O(1) `RenderType[]` skull cache, zero-boxing closed-chest fast path (with automatic animation/crumbling fallback), plus an unobtrusive **Ludicrous** shortcut in vanilla Options when Mod Menu is absent.
- **Zero-Lock Async 3D DDA Occlusion Culling, Hidden-Face/Leaf Culling & Hypixel Skyblock Fast Paths (M3):** Lock-free `volatile` config/bootstrap reads, 100% off-thread async 9-point voxel raytracing for entities, block entities, **and particles** (using render-thread primitive fastutil maps with zero boxing), support-block-aware sign/item-frame/painting back-face culling, fixed interior leaf-face culling (`Off`, `Hollow`, `Checkered`, `Depth 2`, `Depth 1`), skull/fairy-soul-safe invisible armor-stand fast path, and bounded LRU hologram glyph-layout cache.
- **Common Memory & Vanilla-Parity Math (M2):** Structural `VoxelShape` + `BlockState` cache & occlusion-array deduplication (Client + Server), immutable `VoxelShape#bounds()` caching & zero-move short-circuit, thread-safe `SingleBoxBounds` `O(1)` collision solver, and 64 KB quarter-wave `Mth.sin`/`cos` lookup table (`5.3×` faster than `Math.sin`).
- **Client Tick & Thermal Relief (M1):** Dirty-flag Blaze3D `Lightmap` caching, idle `DebugRenderer` short-circuit, unfocused/minimized FPS throttler via Blaze3D `Window` state, and laptop-safe background worker thread cap.
- **Rich Native Mod Menu UI, Presets, Live A/B Hotkey & Telemetry (M0–M6):** 6-tab vanilla-widget settings screen (`Overview`, `General`, `Tick & Thermal`, `Memory & Math`, `Culling & Hypixel`, `Render & Server`), curated presets (`Auto`, `Intel Mac`, `Balanced`, `Hypixel`, `Desktop`, `Minimal`, `Custom`), configurable **F9 live A/B toggle** (flips Master Switch ON/OFF across all live modules and auto-reloads chunks without restarting), live F3 debug line, optional compact HUD pill with live FPS, auto-yielding compatibility matrix, and one-click **Copy Diagnostics**—with **zero extra required library mods**.

## Building (Stonecutter Multi-Version: `26.2` + `26.3`)

Requires **JDK 25**.

```bash
# Build and run all unit & parity tests for both Minecraft 26.2 and 26.3
./gradlew :26.2:test :26.2:build :26.3:test :26.3:build
```

Built universal JAR outputs:
- `versions/26.2/build/libs/ludicrous-<version>+26.2.jar`
- `versions/26.3/build/libs/ludicrous-<version>+26.3.jar`

To launch dev environments for a specific Minecraft version:

```bash
./gradlew :26.2:runClient
./gradlew :26.2:runServer
./gradlew :26.3:runClient
./gradlew :26.3:runServer
```

## Documentation & Standards

- [**Changelog (`CHANGELOG.md`)**](CHANGELOG.md) — Plain-English record of every bug fix, optimization, and version update.
- [**Benchmarks (`docs/BENCHMARKS.md`)**](docs/BENCHMARKS.md) — Real-world FPS percentile comparisons (`p50`, `p98`, `p99.5`) and Java 25 hot-path microbenchmarks across hardware profiles and releases.
- [**Naming Conventions & Project Standards (`docs/NAMING_CONVENTIONS.md`)**](docs/NAMING_CONVENTIONS.md) — Canonical naming rules for versions, tags, JAR filenames, packages, mixins (`ludicrous$` prefixes), config keys, threads, localization, and Git commits.
- [**v1 Implementation Plan (`docs/V1_IMPLEMENTATION_PLAN.md`)**](docs/V1_IMPLEMENTATION_PLAN.md) — Exact Fabric toolchain, minimal runtime dependencies, repository layout, and Intel Mac–first milestones.
- [**Research & Architecture Blueprint (`docs/RESEARCH_BLUEPRINT.md`)**](docs/RESEARCH_BLUEPRINT.md) — Architectural decisions (`LGPL-3.0-or-later`, keeping Sodium as an optional companion), `26.2` vs `26.3` engine notes, vanilla-parity contract, auto-compatibility matrix, and Photon/Iris shader optimization research.

## License

Licensed under **LGPL-3.0-or-later**. See [`LICENSE`](LICENSE).
