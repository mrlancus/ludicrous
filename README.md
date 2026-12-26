# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2`** (and `26.3+` next) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** Complete v1 (`0.1.0-beta.1+26.2`, Milestones 0–5 live) on **Minecraft `26.2`**, **Fabric Loader `0.20.1`**, **Java 25**, **`LGPL-3.0-or-later`**.

## Highlights (Milestones 0–5 Complete)

- **Universal Singleplayer & Dedicated Server Engine (M5):** Mutation-tracked hopper `inventoryFull()` caching, lazy 512-byte chunk-section random-tick bitmasks (`O(1)` non-ticking skip with exact vanilla RNG parity), mutation-invalidated `PoiManager` lookup cache, low-allocation entity collision broad-phase, and hardware-governed bounded async chunk/region I/O pools. (Dormant on remote multiplayer / Hypixel.)
- **Blaze3D World Text Batching, Static Block-Entity Fast Paths & Standalone Access (M4):** 128-bit style-aware `PreparedText` cache for `TextFeatureRenderer` signs/3D text, short-TTL skull `RenderType` caching, zero-boxing closed-chest fast path (with automatic animation fallback), plus an unobtrusive **Ludicrous** shortcut in vanilla Options when Mod Menu is absent.
- **Async 3D DDA Occlusion Culling, Hidden-Face/Leaf Culling & Hypixel Skyblock Fast Paths (M3):** Off-thread 9-point voxel raytracer for entities, block entities, and particles; sign/item-frame/painting back-face culling; configurable interior leaf-face culling (`Off`, `Hollow`, `Checkered`, `Depth 2`, `Depth 1`); invisible marker armor-stand fast path; and bounded LRU hologram glyph-layout cache.
- **Common Memory & Vanilla-Parity Math (M2):** `BlockState` cache & occlusion-array deduplication (Client + Server), immutable `VoxelShape#bounds()` caching & zero-move short-circuit, `O(1)` single-cell `VoxelShape` collision solver (verified bit-for-bit across 12,000 test cases), and 64 KB quarter-wave `Mth.sin`/`cos` lookup table.
- **Client Tick & Thermal Relief (M1):** Dirty-flag Blaze3D `Lightmap` caching, idle `DebugRenderer` short-circuit, unfocused/minimized FPS throttler via Blaze3D `Window` state, and laptop-safe background worker thread cap.
- **Rich Native Mod Menu UI, Presets, Live A/B Hotkey & Telemetry (M0–M5):** 6-tab vanilla-widget settings screen (`Overview`, `General`, `Tick & Thermal`, `Memory & Math`, `Culling & Hypixel`, `Render & Server`), curated presets (`Auto`, `Intel Mac`, `Balanced`, `Hypixel`, `Desktop`, `Minimal`, `Custom`), configurable **F9 live A/B toggle** (flips Master Switch ON/OFF and auto-reloads chunks without restarting), live F3 debug line, optional compact HUD pill with live FPS, auto-yielding compatibility matrix, and one-click **Copy Diagnostics**—with **zero extra required library mods**.

## Building

Requires **JDK 25**.

```bash
./gradlew test build
```

Built universal JAR output: `build/libs/ludicrous-<version>+26.2.jar`

To launch the dev environments:

```bash
./gradlew runClient
./gradlew runServer
```

## Documentation & Standards

- [**Benchmarks (`docs/BENCHMARKS.md`)**](docs/BENCHMARKS.md) — Real-world FPS percentile comparisons (`p50`, `p98`, `p99.5`) across hardware profiles and releases.
- [**Naming Conventions & Project Standards (`docs/NAMING_CONVENTIONS.md`)**](docs/NAMING_CONVENTIONS.md) — Canonical naming rules for versions, tags, JAR filenames, packages, mixins (`ludicrous$` prefixes), config keys, threads, localization, and Git commits.
- [**v1 Implementation Plan (`docs/V1_IMPLEMENTATION_PLAN.md`)**](docs/V1_IMPLEMENTATION_PLAN.md) — Exact `26.2` Fabric toolchain, minimal runtime dependencies, repository layout, and Intel Mac–first milestones (M0–M5).
- [**Research & Architecture Blueprint (`docs/RESEARCH_BLUEPRINT.md`)**](docs/RESEARCH_BLUEPRINT.md) — Architectural decisions (`LGPL-3.0-or-later`, keeping Sodium as an optional companion), `26.2` vs `26.3` engine notes, vanilla-parity contract, auto-compatibility matrix, and Photon/Iris shader optimization research.

## License

Licensed under **LGPL-3.0-or-later**. See [`LICENSE`](LICENSE).
