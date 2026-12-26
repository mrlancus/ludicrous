# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2`** (and `26.3+` next) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** Milestones 0–3 live (`Minecraft 26.2`, `Fabric Loader 0.20.1`, `Java 25`, `LGPL-3.0-or-later`). Tick/thermal relief, common memory & math optimizations, async 3D DDA occlusion culling, hidden-face/leaf culling, Hypixel armor-stand & hologram caching, live F3/HUD telemetry, and native Mod Menu settings are active and verified.

## Highlights (Milestones 0–3)

- **Async 3D DDA Occlusion Culling (M3):** Off-thread low-priority voxel raytracer skips entities, block entities (chests, signs, banners, skulls), and particles hidden behind solid walls—with conservative 9-point box visibility, configurable close safety radius, glowing/boss/beacon exemptions, and Skyblock marker safety.
- **Hypixel Skyblock Armor-Stand & Hologram Fast Paths (M3):** Bypasses full humanoid model/layer dispatch for invisible empty marker armor stands and caches laid-out `Font.PreparedText` glyph geometry for unchanged floating nametags/holograms (auto-bypassing animated `§k` text).
- **Hidden-Face & Interior Leaf Culling (M3):** Skips back-facing sign text, wall-mounted item frames & paintings viewed from behind, and configurable interior leaf faces (`Off`, `Hollow`, `Checkered`, `Depth 2`, `Depth 1`) to slash Intel iGPU overdraw.
- **Common Memory & Vanilla-Parity Math (M2):** Deduplicates immutable `BlockState` caches & per-face occlusion arrays (Client + Server), caches immutable `VoxelShape#bounds()` & short-circuits zero-offset moves, solves single-cell `VoxelShape` collisions in `O(1)` with bit-for-bit vanilla parity, and shrinks `Mth.sin`/`cos` from 256 KB to a 64 KB quarter-wave table.
- **Dirty-Flag Blaze3D Lightmap Caching, Idle Debug Skip, Background FPS Throttler & Worker Cap (M1):** Skips unchanged lightmap GPU passes, eliminates idle debug renderer allocations, caps unfocused/minimized FPS via Blaze3D `Window` state, and bounds laptop worker threads.
- **Live F3 Line, Optional Compact HUD Pill & Rich Native Mod Menu UI (M0–M3):** 6-tab vanilla-widget settings screen (`Overview`, `General`, `Tick & Thermal`, `Memory & Math`, `Culling & Hypixel`, `Render & Server`), curated presets (`Auto`, `Intel Mac`, `Balanced`, `Hypixel`, `Desktop`, `Minimal`, `Custom`), live counters, auto-compat visibility, and one-click **Copy Diagnostics**—with **zero required extra library mods**.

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

## Planning Documents

- [**v1 Implementation Plan (`docs/V1_IMPLEMENTATION_PLAN.md`)**](docs/V1_IMPLEMENTATION_PLAN.md) — Exact `26.2` Fabric toolchain, minimal runtime dependencies, repository layout, and Intel Mac–first milestones (M0–M5).
- [**Research & Architecture Blueprint (`docs/RESEARCH_BLUEPRINT.md`)**](docs/RESEARCH_BLUEPRINT.md) — Architectural decisions (`LGPL-3.0-or-later`, keeping Sodium as an optional companion), `26.2` vs `26.3` engine notes, vanilla-parity contract, auto-compatibility matrix, and Photon/Iris shader optimization research.

## License

Licensed under **LGPL-3.0-or-later**. See [`LICENSE`](LICENSE).
