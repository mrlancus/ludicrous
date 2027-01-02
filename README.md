# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2` & `26.3`** (managed via **Stonecutter**) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** `v0.3.0-beta.1` (Milestones 0–7 live, 63 verified mixins on `26.2` / 62 on `26.3`) on **Minecraft `26.2` & `26.3`**, **Fabric Loader `0.20.1`**, **Java 25**, **`LGPL-3.0-or-later`**.

## Highlights (Milestones 0–7)

- **Desktop PC (`9800X3D` / High-Core), Iris Shaders, Voxy & Experimental Photon Optimizer (M7):**
  - **Iris Shadow-Pass Entity & Block-Entity Culling + Occlusion Shadow-Pass Safety:** Zero-dependency `MethodHandle` bridge detects Iris shadow passes in <1 ns, bypasses camera-space DDA occlusion so cast shadows never clip, skips zero-shadow entities (`ArmorStand` hologram markers, `TextDisplay`, `Marker`, `Interaction`, `AreaEffectCloud`), culls sub-pixel distant items/XP/arrows and distant signs/skulls/chests, and strictly preserves every light-emitting block entity (`lightEmission > 0`) for Photon LPV colored lighting.
  - **Idempotent Iris `26.2` Reversed-Z Shadow Frustum Fix (`Iris#3241`):** Normalizes reversed-Z perspective matrices on unpatched `26.2` Iris builds back to standard OpenGL `[-1, 1]` forward-Z while remaining a zero-overhead no-op on patched Iris builds (zero double-inversion).
  - **Experimental Runtime Photon GLSL Optimizer (Zero Bundled Photon Code):** In-memory Iris preprocessor hook that skips out-of-bounds Voxy horizon shadow `texelFetch`es in volumetric air/water fog, breaks early on opaque fog transmittance (`< 0.004`), skips `shadow_basic`'s 9-tap colored-shadow blur on fully shadowed pixels (`shadow == 0`), plus an opt-in **Photon Turbo Mode** for 1440p/4K step budgets.
  - **High-Core Desktop Scaling & Deeper Hypixel Skyblock `26.2` Acceleration:** Unlocks 12 background workers, 8 NVMe region I/O threads, and 2 parallel async occlusion threads on `>= 12`-thread desktops (while keeping Intel Mac / laptop thermal caps intact), adds `ArmorStandRenderer#extractRenderState` hologram extraction short-circuiting, doubles the 3D world text cache to 2048 entries, and expands Skyblock mod auto-detection.
- **Zero-Allocation Client Render, GUI, Particle & Model Pipeline (M6+):**
  - **Zero-Alloc `VertexConsumer`, `ModelPart` & Shadows:** Pure-scalar matrix/normal transforms inside `VertexConsumer` (`addVertex`, `addVertexWith2DPose`, `putBakedQuad`, `setNormal`), `ModelPart#translateAndRotate`, `ModelPart.Cube#compile`, and `ShadowFeatureRenderer#shadowVertex` eliminate millions of short-lived `Vector3f`/`Vector2f`/`Quaternionf` allocations per second.
  - **Zero-Alloc GUI Text, Glyphs, Font Widths, Scoreboard & O(1) Overlap:** Reuses a scratch `Matrix4f` + 2-slot `TextureSetup` cache per GUI glyph, tracks O(1) bounding envelopes on `GuiRenderState.Node` (replacing O(N²) HUD/menu scans), caches 2D/3D `PreparedText` in 2-way primitive arrays with custom-font-aware `StyleHasher`, caches ASCII glyph widths race-free, and caches Hypixel Skyblock scoreboard sidebars across frames.
  - **Zero-Alloc Quaternion-Basis Particles & O(1) Render-Type Consolidation:** Eliminates 7 allocations per particle per frame (`QuadParticleRenderState`, `SingleQuadParticle`, `Particle#getLightCoords`) with cached camera basis vectors, and replaces O(M²) `PreparedRenderType` linear scans with a lazy `Object2IntOpenHashMap` on crowded hubs.
  - **Per-Block-Entity Frustum Culling & Entity Shadow Fast Path:** Zero-allocation AABB frustum culling inside `LevelExtractor#extractVisibleBlockEntities` (exact double-chest, banner, and shulker bounds; moving pistons exempt) and zero-`BlockPos` entity light/shadow extraction.
  - **O(1) Ambient Particle & 15-Point Biome Fast Paths:** Proves default-biome-only `AMBIENT_PARTICLES` once at level load to read the already-fetched `LevelChunkSection` biome in O(1) (eliminating ~24,000 `Vec3`/sec + duplicate chunk lookups while keeping 100% of Nether/Pale Garden/Lush Caves/datapack particles) and short-circuits uniform 6×6×6 Gaussian biome probes before vanilla's 3 per-tick allocations.
- **Universal Singleplayer & Dedicated Server Engine (M5–M6+):**
  - **O(1) Entity Section Queries, Lazy `BlockCollisions` & Zero-Alloc Movement/Random Ticks:** Direct exact-order `EntitySectionStorage` grid probes (replacing O(world) `LongAVLTreeSet.subSet` scans), lazy `BlockCollisions` `entityShape` + section caching, primitive `(dx, dy, dz)` `Entity#collideWithShapes`, and zero-alloc `ServerLevel#tickChunk` random-tick probes (60k–210k fewer `BlockPos`/sec with exact vanilla LCG parity). Auto-yields to Lithium/Moonrise.
  - **Fast Light Engine, Worldgen Noise & VarInt:** Per-engine symmetric 256-slot `FaceOcclusionCache`, 16-slot chunk & collision-free 4×4×4 64-slot section light caches, pre-unpacked Perlin noise & Voronoi biomes, zero-`CubePointRange` single-box `VoxelShape` collisions/joins, `@Overwrite` `O(1)` `VarInt` encoding, and `[4..16]` bounded disk I/O pools (`IO-Worker-` only).
- **Zero-Lock Async 3D DDA Occlusion Culling, Hidden-Face/Leaf Culling & Hypixel Fast Paths (M3–M4):** Flat `volatile` hot-path flags, 100% off-thread 9-point voxel raytracing for entities, block entities, and particles, support-block-aware sign/item-frame/painting back-face culling, interior leaf-face culling, modded-layer-safe invisible armor-stand fast path, bounded hologram cache, and O(1) vanilla skull `RenderType` cache.
- **Common Memory, Client Tick Relief & Native UI (M0–M2):** Structural `BlockState`/`VoxelShape` deduplication (preserving `Shapes.block()` identity), `F3+T`-aware Blaze3D `Lightmap` cache, working idle `DebugRenderer` short-circuit, unfocused/minimized FPS throttler, laptop-safe worker governor, 6-tab Mod Menu UI + standalone Options button, curated presets, and ephemeral in-memory **`F9` live A/B toggle** (native on both `26.2` GLFW and `26.3` SDL3)—with **zero extra required library mods**.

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
