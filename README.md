# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2` & `26.3`** (managed via **Stonecutter**) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** `v0.2.0-beta.4` (Milestones 0–6 live, 42 verified mixins on `26.2` / 41 on `26.3`) on **Minecraft `26.2` & `26.3`**, **Fabric Loader `0.20.1`**, **Java 25**, **`LGPL-3.0-or-later`**.

## Highlights (Milestones 0–6)

- **Deep HUD/GUI, World-Render & Engine Suite (M6):**
  - **Zero-Allocation 2D HUD/GUI Text, Font Width & Scoreboard Caching:** 2-way set-associative `Font.PreparedText` cache in `GuiTextRenderState` with custom-font-aware `StyleHasher` (skipping obfuscated `§k`, async `PlayerSprite` icons, and hoverable `includeEmpty` text), race-free ASCII width lookup table in `StringSplitter#stringWidth`, and mutation-tracked Hypixel Skyblock scoreboard sidebar caching (auto-cleared on world and font reloads).
  - **Per-Block-Entity Frustum Culling:** Zero-allocation AABB frustum culling inside `LevelExtractor#extractVisibleBlockEntities` with exact multi-block geometry bounds for double chests, wall/standing banners, facing-aware shulkers, and enchanting tables (exempting beams and moving pistons).
  - **Entity Shadow & Light Fast Paths:** Zero-`BlockPos`-allocation `EntityRenderer#getPackedLightCoords`, invisible-entity shadow skip, and cached chunk lookups across entity shadow footprints.
  - **Environment Biome & Ambient Tick Fast Paths:** 15-point uniform-biome short-circuit in `EnvironmentAttributeProbe#tick` (skipping 216 samples + 3 per-tick allocations) and fast inert-block skip in `ClientLevel#doAnimateTick` while preserving 100% of vanilla ambient biome particles.
  - **Fast Light Engine:** Per-engine symmetric 256-slot `FaceOcclusionCache`, 16-slot `LightEngine#getChunk` cache, and collision-free 4×4×4 64-slot `DataLayerStorageMap#getLayer` cache (auto-yields to ScalableLux/Starlight/Phosphor/Moonrise).
  - **Branchless Worldgen Perlin Noise & Unrolled Voronoi Biomes:** Pre-unpacked `volatile int[256]` permutation table + flat L1-resident gradient LUT (both `26.2` `ImprovedNoise` and `26.3` `PerlinNoise`) and shared-prefix Voronoi `BiomeManager#getBiome` (bit-for-bit identical seeds; auto-yields to Lithium/C2ME/Noiseium).
  - **Single-Box `Shapes.joinIsNotEmpty(AND)` & Branchless `VarInt`:** Direct coordinate checks for simple boxes and `@Overwrite` `O(1)` `VarInt` encoding with batched Netty writes (auto-yields to Lithium/Moonrise/Krypton).
- **Universal Singleplayer & Dedicated Server Engine (M5):** Low-allocation entity collision broad-phase and hardware-governed bounded async chunk/region I/O pools (`IO-Worker-` only, `[4..16]` threads, never throttling skin downloads). Net-slower hopper, random-tick bitmask, and POI cache mixins were removed after bytecode auditing.
- **Blaze3D World Text Batching, Static Skull Fast Path & Standalone Access (M4):** Zero-allocation 2-way `PreparedText` cache for `TextFeatureRenderer` (unifying nametags & 3D text on `26.3+`), O(1) `RenderType[]` skull cache, plus a resize-safe **Ludicrous** shortcut in vanilla Options when Mod Menu is absent.
- **Zero-Lock Async 3D DDA Occlusion Culling, Hidden-Face/Leaf Culling & Hypixel Skyblock Fast Paths (M3):** Flat `volatile` hot-path flags, 100% off-thread async 9-point voxel raytracing for entities, block entities, and particles, support-block-aware sign/item-frame/painting back-face culling (checking full multi-block painting grids and 1-block pillar corners), interior leaf-face culling (`Off`, `Hollow`, `Checkered`, `Depth 2`, `Depth 1`), modded-layer-safe invisible armor-stand fast path, and bounded LRU hologram glyph-layout cache.
- **Common Memory & Vanilla-Parity Math (M2):** Structural `VoxelShape` + `BlockState` cache & occlusion-array deduplication (preserving `Shapes.block()`/`Shapes.empty()` identity and freeing startup maps after load), immutable `VoxelShape#bounds()` caching & zero-move short-circuit, and zero-allocation single-box `O(1)` collision solver.
- **Client Tick & Thermal Relief (M1):** Dirty-flag Blaze3D `Lightmap` caching (auto-invalidated on `F3+T` shader reload), working idle `DebugRenderer` short-circuit (handling vanilla's unconditionally-added `ChunkCullingDebugRenderer`), unfocused/minimized FPS throttler via Blaze3D `Window` state, and laptop-safe background worker thread cap.
- **Rich Native Mod Menu UI, Presets, Ephemeral `F9` Toggle & Telemetry (M0–M6):** 6-tab vanilla-widget settings screen, curated presets (`Auto`, `Intel Mac`, `Balanced`, `Hypixel`, `Desktop`, `Minimal`, `Custom`), temporary in-memory **F9 live A/B toggle** (never overwrites `ludicrous.json`), live F3 debug line, optional compact HUD pill with live FPS, auto-yielding compatibility matrix (including Lithium, FerriteCore, ModernFix, Moonrise, EntityCulling, MoreCulling, ImmediatelyFast, ScalableLux, Krypton), and one-click **Copy Diagnostics**—with **zero extra required library mods**.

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
