# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2`** (and `26.3+` next) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** Milestone 1 live (`Minecraft 26.2`, `Fabric Loader 0.20.1`, `Java 25`, `LGPL-3.0-or-later`). Dirty-flag lightmap caching, idle debug renderer skip, background FPS throttling, laptop-safe worker thread cap, F3/HUD telemetry, and native Mod Menu settings are active and ready to test on Intel Mac & Windows/Linux.

## Highlights (Milestone 0 + Milestone 1)

- **Dirty-Flag Blaze3D Lightmap Caching (M1):** Compares all 10 `LightmapRenderState` shader uniforms against the last rendered lightmap with sub-8-bit precision, skipping redundant UBO uploads and GPU render passes while invalidating instantly on gamma, night vision, darkness, dusk/dawn, or dimension swaps.
- **Idle Debug Renderer Short-Circuit (M1):** Skips per-frame `DebugValueAccess` allocations and empty debug renderer loops when no debug overlays are enabled.
- **Background & Minimized FPS Throttler (M1):** Automatically caps unfocused (`15 FPS` on Intel Mac) and minimized (`1 FPS`) framerate via Blaze3D `Window` state—zero raw GLFW/OpenGL calls.
- **Laptop-Safe Worker Thread Cap (M1):** Bounds Minecraft's background `ForkJoinPool` worker threads on Intel Macs and low-core laptops to prevent render-thread starvation and thermal throttling (respects `-Dmax.bg.threads` and in-game slider overrides).
- **Live F3 Line & Optional Compact HUD Pill (M1):** Shows active preset, worker cap, lightmap skip rate, and debug-skip counts in real time.
- **Zero Extra Required Library Mods:** Only `Fabric Loader >=0.19.3`, `Minecraft ~26.2`, and `Java 25` are required. Sodium, Mod Menu, and Fabric API are all optional.
- **Hardware Auto-Detection & Presets:** Automatically detects Intel Macs (`macOS x86_64` -> `POTATO_MAC`), low-core laptops, Skyblock modpacks (`HYPIXEL`), high-core/shader desktops (`DESKTOP`), and Dedicated Servers.
  - Built-in presets: `Auto`, `Intel Mac / Low-End Laptop`, `Balanced Vanilla+`, `Hypixel Skyblock / Crowded MP`, `Desktop / Shaders & Voxy`, `Minimal / Diagnostics`, and `Custom`.
- **Rich Native Config Screen + Optional Mod Menu Integration:** Tabbed in-game settings & live status dashboard built entirely with native Minecraft `26.2` widgets (no Cloth Config or YACL required), showing detected hardware, Blaze3D graphics backend, active/yielded module badges, plain-English descriptions, tooltips, and one-click **Copy Diagnostics**.
- **Auto-Yielding Compatibility Matrix:** `LudicrousMixinPlugin` inspects installed mods (`Lithium`, `FerriteCore`, `EntityCulling`, `MoreCulling`, `ImmediatelyFast`, `BadOptimizations`, `Dynamic FPS`, `C2ME`, etc.) before mixins apply and selectively yields overlapping modules to prevent conflicts.
- **Strict Side Isolation:** Client classes and client mixins are never loaded on Dedicated Servers.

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
