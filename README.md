# Ludicrous

A universal (**Client + Singleplayer + Dedicated Server**) Fabric performance mod for **Minecraft `26.2`** (and `26.3+` next) focused on **100% vanilla parity**, **100% Hypixel Watchdog safety**, **Blaze3D-only rendering (zero raw OpenGL calls)**, **zero extra required library mods**, and seamless compatibility with **Sodium**, **Iris**, **Voxy**, and **Mod Menu**.

> **Status:** Milestone 0 scaffolded & verified (`Minecraft 26.2`, `Fabric Loader 0.20.1`, `Java 25`, `LGPL-3.0-or-later`). Ready for Intel Mac Spark baseline and Milestone 1!

## Highlights (Milestone 0)

- **Zero Extra Required Library Mods:** Only `Fabric Loader >=0.19.3`, `Minecraft ~26.2`, and `Java 25` are required. Sodium, Mod Menu, and Fabric API are all optional.
- **Hardware Auto-Detection & Presets:** Automatically detects Intel Macs (`macOS x86_64` -> `POTATO_MAC`), low-core laptops, Skyblock modpacks (`HYPIXEL`), high-core/shader desktops (`DESKTOP`), and Dedicated Servers.
  - Built-in presets: `Auto`, `Intel Mac / Low-End Laptop`, `Balanced Vanilla+`, `Hypixel Skyblock / Crowded MP`, `Desktop / Shaders & Voxy`, `Minimal / Diagnostics`, and `Custom`.
- **Rich Native Config Screen + Optional Mod Menu Integration:** Tabbed in-game settings & live status dashboard built entirely with native Minecraft `26.2` widgets (no Cloth Config or YACL required), showing detected hardware, Blaze3D graphics backend, active/yielded module badges, plain-English descriptions, tooltips, and one-click **Copy Diagnostics**.
- **Auto-Yielding Compatibility Matrix:** `LudicrousMixinPlugin` inspects installed mods (`Lithium`, `FerriteCore`, `EntityCulling`, `MoreCulling`, `ImmediatelyFast`, `BadOptimizations`, `Dynamic FPS`, `C2ME`, etc.) before mixins apply and selectively yields overlapping modules to prevent conflicts.
- **Strict Side Isolation:** Client classes are never loaded on Dedicated Servers.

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
