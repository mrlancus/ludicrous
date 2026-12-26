# Ludicrous — Naming Conventions & Project Standards

> **Single source of truth** for all identifiers, versions, JAR artifacts, packages, classes, mixins, config keys, threads, localization strings, and Git workflows across Ludicrous (`26.2`, `26.3+`, and future releases).

---

## 1. Core Brand & Mod Identifiers

| Item | Convention | Exact Value |
| :--- | :--- | :--- |
| **Display Name** | Title Case | `Ludicrous` |
| **Mod ID** | Lowercase single word | `ludicrous` |
| **Maven / Java Base Package** | Reverse domain, lowercase | `com.ludicrous` |
| **Config File** | `<modid>.json` in `config/` | `config/ludicrous.json` |
| **Mixin Config** | `<modid>.mixins.json` | `ludicrous.mixins.json` |
| **Access Widener** | `<modid>.accesswidener` | `ludicrous.accesswidener` |
| **Asset / Lang Namespace** | `assets/<modid>/...` | `assets/ludicrous/icon.png`, `assets/ludicrous/lang/en_us.json` |
| **SLF4J Logger Name** | Display Name | `Ludicrous` (`LudicrousConstants.LOGGER`) |
| **License SPDX ID** | SPDX standard | `LGPL-3.0-or-later` |

---

## 2. Versioning, Git Tags & Artifact Filenames

We follow **Semantic Versioning (`SemVer`)** paired with the target Minecraft version as build metadata (`+<mc_version>`), matching Sodium and Lithium conventions.

### Version Format
- **Mod Version (`mod_version` in `gradle.properties`):**
  - Pre-releases: `<major>.<minor>.<patch>-alpha.<n>`, `-beta.<n>`, `-rc.<n>` (e.g., `0.1.0-beta.1`)
  - Stable releases: `<major>.<minor>.<patch>` (e.g., `1.0.0`, `1.1.0`, `1.1.1`)
- **Full Artifact Version (`project.version`):** `<mod_version>+<mc_version>`
  - Example: `0.1.0-beta.1+26.2`, `1.0.0+26.3`

### JAR Filenames
- **Primary universal JAR:** `ludicrous-<mod_version>+<mc_version>.jar`
  - Example: `ludicrous-0.1.0-beta.1+26.2.jar`
- **Sources JAR:** `ludicrous-<mod_version>+<mc_version>-sources.jar`
- **No loader suffix needed** because Ludicrous is Fabric-only (universal `environment: "*"`).

### Git Tags & GitHub Releases
- **Git Tag:** `v<mod_version>` (no Minecraft version in the tag so one tag publishes all Stonecutter targets cleanly).
  - Examples: `v0.1.0-beta.1`, `v0.2.0`, `v1.0.0`
- **Release Title:** `Ludicrous v<mod_version> (Minecraft <mc_version_range> Fabric)`
  - Example: `Ludicrous v0.1.0-beta.1 (Minecraft 26.2 Fabric)`

---

## 3. Java Package Architecture & Side Boundaries

Side boundaries are enforced by package name and checked by `LudicrousMixinPlugin`. **Client packages must never be referenced from `common`, `server`, or `bootstrap`.**

```text
com.ludicrous
├── LudicrousConstants.java          # Shared constants & logger
├── LudicrousMod.java                # Universal ModInitializer entrypoint
├── bootstrap/                       # Early mixin plugin, hardware detector, compat matrix, runtime metrics
├── config/                          # Gson config schema, presets, enums (zero MC client imports)
├── common/<domain>/                 # Client + Singleplayer + Dedicated Server logic
│   ├── memory/
│   └── math/
├── client/                          # Client-only (NEVER loaded on Dedicated Server)
│   ├── LudicrousClient.java         # ClientModInitializer entrypoint
│   ├── compat/                      # Optional soft-dependency hooks (e.g., Mod Menu)
│   ├── culling/
│   ├── hypixel/
│   ├── render/
│   ├── tick/
│   └── ui/
├── server/                          # Dedicated Server + SP Integrated Server (dormant on remote MP)
│   ├── LudicrousServer.java         # DedicatedServerModInitializer entrypoint
│   ├── tick/
│   └── io/
└── mixin/                           # Mirrors side -> domain -> module package prefix
    ├── common/<domain>/<module>/
    ├── client/<domain>/<module>/
    └── server/<domain>/<module>/
```

---

## 4. Class, Interface & Mixin Naming

| Kind | Pattern | Examples |
| :--- | :--- | :--- |
| **Entrypoints** | `Ludicrous<Side>` | `LudicrousMod`, `LudicrousClient`, `LudicrousServer` |
| **Optional Mod Compat Hooks** | `Ludicrous<ModName>Api` | `LudicrousModMenuApi` |
| **Mixins** | `<TargetOrFeature>Mixin` inside `com.ludicrous.mixin.<side>.<domain>.<module>` | `LightmapCacheMixin`, `VoxelShapeFastCollideMixin`, `HopperStateCacheMixin` |
| **Duck Interfaces** | `<Target>View` (read-only) or `<Target>Tracker` (stateful) | `BlockStateCacheView`, `RandomTickSectionView`, `InventoryChangeTracker` |
| **Pure Logic Helpers** | `<Feature><Role>` (`Cache`, `Controller`, `Governor`, `Deduplicator`, `Math`, `Raytracer`, `Manager`, `Factory`) | `BackgroundFpsController`, `BlockStateDeduplicator`, `VoxelDdaRaytracer`, `BoundedIoExecutorFactory` |
| **UI Widgets & Screens** | `Ludicrous<Component>` | `LudicrousConfigScreen`, `LudicrousConfigList`, `LudicrousIntSlider` |
| **Unit Tests** | `<Subject>Test` or `<Subject>ParityTest` (in matching package under `src/test/java/`) | `HardwareDetectorTest`, `FastVoxelShapeMathParityTest`, `CompactTrigTableParityTest` |

---

## 5. Mixin Member Prefixing (Zero Mod-Conflict Rule)

To guarantee zero field or method collisions with Minecraft or other mods on mixed-in classes:

- **Instance `@Unique` fields & helper methods:** prefix with `ludicrous$` in `camelCase`.
  - Example: `@Unique private AABB ludicrous$cachedBounds;`
  - Example: `@Unique private static boolean ludicrous$isPureInvisibleHologram(...)`
- **Mixin injector methods (`@Inject`, `@Redirect`, `@Modify*`):** prefix with `ludicrous$` using a clear verb phrase.
  - Example: `ludicrous$skipRedundantLightmapRender`, `ludicrous$cullOccludedEntity`
- **Static `final` `@Unique` constants inside Mixins:** prefix with `LUDICROUS_` in `SCREAMING_SNAKE_CASE`.
  - Example: `@Unique private static final HologramTextCache LUDICROUS_CACHE = ...;`
- **Duck interface methods:** prefix with `ludicrous$` in `camelCase`.
  - Example: `ludicrous$getChangeVersion()`, `ludicrous$mayRandomTickAt(int, int, int)`

---

## 6. Modules, Config Keys, Presets & Localization

### Optimization Module IDs (`OptimizationModule`)
- Enum constant: `SCREAMING_SNAKE_CASE` describing the feature (`LIGHTMAP_CACHING`, `ASYNC_OCCLUSION_CULLING`).
- String `id`: `<side>.<domain>.<feature_snake_case>`
  - Examples: `client.tick.lightmap_cache`, `common.math.voxel_shape`, `server.io.async_chunk_region`.
- Mixin package prefix: `com.ludicrous.mixin.<side>.<domain>.<short_package>` (matched by `LudicrousMixinPlugin`).

### JSON Config Keys (`config/ludicrous.json`)
- Top-level sections: lowercase single nouns (`general`, `tick`, `memory`, `culling`, `hypixel`, `render`, `server`).
- Field names: descriptive `camelCase` (`masterEnabled`, `unfocusedFpsLimit`, `closeSafetyRadius`, `leafCullingMode`).
- Boolean toggles: positive phrasing (avoid double negatives like `disableNoCache`).

### Presets & Option Enums
- Enum constants: `SCREAMING_SNAKE_CASE` (`AUTO`, `POTATO_MAC`, `BALANCED`, `HYPIXEL`, `DESKTOP`, `ULTRA_SAFE`, `CUSTOM`).
- Serialized / log `id`: lowercase `snake_case` (`potato_mac`, `ultra_safe`).
- UI labels: concise human-readable `displayName()` (`Intel Mac / Low-End Laptop`, `Balanced Vanilla+`).

### Localization Keys (`assets/ludicrous/lang/en_us.json`)
- Pattern: `<scope>.ludicrous.<key_snake_case>`
  - Mod Menu metadata: `modmenu.nameTranslation.ludicrous`, `modmenu.summaryTranslation.ludicrous`, `modmenu.descriptionTranslation.ludicrous`
  - Screens & controls: `screen.ludicrous.<element>` (e.g., `screen.ludicrous.title`, `screen.ludicrous.done`)

---

## 7. Runtime Threads, Logs & In-Game Labels

- **Background Threads:** `Ludicrous-<Purpose>` (PascalCase after hyphen).
  - Example: `Ludicrous-Occlusion`
- **Log Messages:** Use `LudicrousConstants.LOGGER` (never `System.out` / `System.err`). Keep startup logs concise and one-line unless `verboseStartupLog` is enabled.
- **In-Game Telemetry & Action-Bar Prefix:**
  - F3 debug line: `[Ludicrous] <Preset> | Workers:<N> | ...`
  - Compact HUD pill: `Ludicrous [<Preset>] • <FPS> FPS • ...`
  - Action-bar toggle toast: `Ludicrous: ON [<Preset>]` / `Ludicrous: PAUSED (...)`

---

## 8. Git Branches & Commit Messages

### Branches
- Default integration branch: `main`
- Feature / fix branches: `<type>/<short-kebab-slug>`
  - Examples: `feat/stonecutter-26-3`, `fix/iris-reversed-z`, `perf/lighting-queue`, `docs/naming-conventions`

### Commits (Conventional Commits)
- Format: `<type>: <imperative lowercase summary>` (optional scope `<type>(<scope>): ...`)
- Allowed types:
  - `feat:` new optimization module, UI feature, or milestone
  - `fix:` bug fix or parity regression fix
  - `perf:` measurable optimization tuning on an existing module
  - `refactor:` code structure cleanup with no behavior change
  - `test:` unit or vanilla-parity tests
  - `docs:` blueprint, README, or convention documentation
  - `ci:` GitHub Actions workflow updates
  - `chore:` Gradle, dependency, or version bumps

---

## 9. Documentation Files (`docs/`)

- Markdown docs under `docs/` use `SCREAMING_SNAKE_CASE.md`:
  - `docs/RESEARCH_BLUEPRINT.md`
  - `docs/V1_IMPLEMENTATION_PLAN.md`
  - `docs/NAMING_CONVENTIONS.md`
