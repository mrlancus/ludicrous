# Changelog

All notable changes to **Ludicrous** are documented here in plain language.

---

## `v0.2.0-beta.3` (`2026-12-27`) — Minecraft `26.2` & `26.3`

### Critical Regression Fixes Found by Run 2 MacBook Test (`111 / 41 / 36` on Hypixel)
- **Fixed unbounded entity shadow-quad leak (`EntityShadowAndLightFastPathMixin.java`):** Minecraft `26.2` reuses `EntityRenderState` across frames, and our shadow fast path missed `state.shadowPieces.clear()` and `minecraft.options.entityShadows().get()`. Every visible mob/minion/player was piling up duplicate shadow quads every frame, tanking FPS and `p98/p99.5` lows on Hypixel. Now clears `shadowPieces` first, honors the Entity Shadows setting and `state.isInvisible` identically to vanilla, and skips shadows past 16 blocks immediately.
- **Fixed chest occlusion box poking through walls (`AsyncOcclusionManager.java`):** `v0.2.0-beta.1` expanded every chest's occlusion box to a 3x1x3 square, causing chests behind walls to poke into open air and stop culling. Single chests now use their exact 1x1x1 block and double chests only expand 1 block toward their actual connected half. Also removed per-entity `AABB.inflate()` allocations on every frame and added `IN_FLIGHT` set safety caps.
- **Made HUD/GUI text cache zero-allocation (`GuiTextPrepareCache.java`, `PreparedTextBatchCache.java`):** Replaced `LinkedHashMap<GuiTextKey, ...>` with a zero-allocation direct-mapped primitive-array table and cached the previous `Style` pointer inside the text sink (cutting `Style#hashCode()` calls by ~90%).

---

## `v0.2.0-beta.2` (`2026-12-27`) — Minecraft `26.2` & `26.3`

### Pre-Test Client Launch Crash Fix
- **Moved inner helper classes out of `com.ludicrous.mixin.*`:** SpongeMixin blocks loading any nested class or record declared inside the mixin package at client startup (`Illegal classload from mixin package`). Moved `CachedSidebarRow` (from `ScoreboardSidebarCacheMixin`) and `FastFontWidthState` / `WidthSink` (from `FastFontWidthMixin`) into `com.ludicrous.client.render`.
- **Permanent CI regression guard (`AuditRegressionTest.java`):** Added a JUnit 5 test that scans compiled `com/ludicrous/mixin/` output and fails the build if any `$*.class` file ever enters the mixin package again.

---

## `v0.2.0-beta.1` (`2026-12-27`) — Minecraft `26.2` & `26.3`

### Why This Update Exists
After the first real Intel MacBook test of `v0.1.0-beta.1`, Singleplayer beat the baseline stack (`96/37/37` vs `85/30/30`), and Hypixel Skyblock Island `p98` jumped from `41` to `87`, but Island median FPS (`121` vs `140`) and `p99.5` lows (`54` vs `83`) still trailed. A full 77-file audit revealed why, and this release fixes every bug found plus adds the missing high-impact client and singleplayer/server optimizations and full Minecraft `26.3` support.

### Bugs & Bottlenecks Fixed (from 77-file audit)
1. **Removed global config lock (`LudicrousBootstrap.java`):** Every time an entity, block entity, particle, or frame checked a setting, `v0.1.0` grabbed a `synchronized` lock. Across render, server, and worker threads this caused massive lock contention. Replaced with lock-free `volatile` reads.
2. **Moved particle occlusion off the main render thread (`AsyncOcclusionManager.java`):** In `v0.1.0`, particles were running line-of-sight checks directly on the main render thread every frame, causing frame drops around Hypixel minions, torches, and portals. Particle checks now run asynchronously off-thread alongside entities and block entities.
3. **Fixed world memory leak & worker flooding (`AsyncOcclusionManager.java`, `ClientLevelLifecycleMixin.java`):** World snapshots now use a `WeakReference` and caches are wiped automatically when switching worlds or leaving servers. Deduplication sets prevent queuing the same entity/block entity to workers repeatedly within a frame.
4. **Stopped checking non-rendered block entities (`BlockEntityOcclusionMixin.java`):** Furnaces, hoppers, barrels, and distant block entities no longer touch the occlusion manager at all. Multi-block objects (double chests, banners, enchanting tables, shulker boxes) now use padded boxes so they never pop out when partially visible, and beacons/end gateways/conduits/bells are exempt.
5. **Fixed Hypixel fairy souls, dungeon skulls, and minion heads disappearing (`ArmorStandFastPathMixin.java`):** Invisible armor stands wearing a skull or head item are no longer skipped by the marker fast path.
6. **Fixed crashes/garbled text after pressing `F3+T` or changing language/font (`FontManagerReloadMixin.java`):** All text, scoreboard, hologram, and font width caches now auto-clear whenever fonts or resource packs reload.
7. **Fixed wall signs losing front text (`SignBackfaceCullingMixin.java`):** Back-face checks now use the sign's actual hitbox center instead of the block center.
8. **Fixed item frames and paintings vanishing on glass or barriers (`ItemFrameBackfaceMixin.java`, `PaintingBackfaceMixin.java`):** Back-face culling now only runs when the block directly behind the frame or painting is a solid opaque cube.
9. **Fixed broken leaf culling modes (`FaceCullingMath.java`, `LeafFaceCullingMixin.java`):** `Checkered`, `Depth 2`, `Depth 1`, and `Hollow` now work properly on both natural and player-placed leaves without extra property-lookup allocations.
10. **Fixed `F9` live toggle breaking with Caps Lock or Num Lock (`LiveToggleHotkeyMixin.java`):** Modifier checks now mask out lock keys, and all non-startup modules now respect live toggling without a restart.
11. **Fixed hopper cache staleness (`HopperStateCacheMixin.java`, `BaseContainerChangeTrackerMixin.java`):** Hoppers now invalidate on NBT load, `clearContent()`, and `removeItemNoUpdate()`, and double-check a 5-slot fingerprint so items never desync.
12. **Fixed village/POI cache staleness (`PoiManagerCacheMixin.java`, `PoiLookupCache.java`):** Invalidates on section loads and consistency checks, and uses primitive maps instead of boxed objects.
13. **Fixed collision math race & boundary edge case (`SingleBoxShapeView.java`, `VoxelShapeFastCollideMixin.java`, `FastVoxelShapeMath.java`):** Published single-box bounds atomically via one immutable record and fixed a `<=` boundary bug.
14. **Stopped throttling player skin downloads (`BoundedIoPoolMixin.java`):** The I/O thread cap now applies only to chunk `IO-Worker-` threads and leaves `Download-` threads untouched.
15. **Fixed chunk-load stalls from random-tick scanning (`LevelChunkSectionBitmaskMixin.java`):** Bitmasks are now built lazily on first tick instead of looping through 4,096 blocks on every chunk load.
16. **Replaced slow skull cache (`StaticBlockEntityCache.java`, `SkullRenderTypeCacheMixin.java`):** Switched from a hash map to a tiny array lookup indexed by skull type.
17. **Fixed UI/config polish (`LudicrousConfigScreen.java`, `LudicrousConfigList.java`, `LudicrousConfig.java`, `OptimizationModule.java`):** Unimplemented Iris placeholders now show `SOON` instead of `ACTIVE`, manual JSON edits under `AUTO` are preserved (config schema v2), widget click coordinates stay synced, HUD pill text updates at 4 Hz instead of rebuilding strings every frame, and missing localization keys were added.

### New Optimizations Added
- **2D HUD & Menu Text Caching (`GuiTextPrepareCacheMixin.java`):** Remembers already-shaped text for HUD elements, tooltips, chat, actionbar, bossbar, and menus instead of re-laying out every character every frame.
- **Faster Text Width Measurement (`FastFontWidthMixin.java`):** Replaces per-call allocations with a small lookup table for standard ASCII characters.
- **Hypixel Scoreboard Sidebar Caching (`ScoreboardSidebarCacheMixin.java`, `ScoreboardMutationTrackerMixin.java`):** Caches the sorted, formatted, and measured sidebar lines across frames and only rebuilds when the server actually changes a score or team line.
- **Per-Block-Entity Frustum Culling (`BlockEntityFrustumCullingMixin.java`, `FrustumAabbMixin.java`):** Vanilla only checks whether a whole 16x16x16 chunk section is on screen; chests, signs, and skulls behind you in the same section are now skipped individually.
- **Entity Shadow & Light Fast Path (`EntityShadowAndLightFastPathMixin.java`):** Skips allocating `BlockPos` objects when checking entity light and skips shadow math completely for invisible entities (such as Hypixel hologram armor stands).
- **Biome & Ambient Particle Tick Shortcuts (`GaussianBiomeSamplerCacheMixin.java`, `ClientAnimateTickFastPathMixin.java`):** Skips blending 216 biome samples when all nearby samples are the same biome, and skips empty air/inert sections during ambient particle ticks.
- **Faster Lighting Engine (`FastLightEngineMixin.java`, `FaceOcclusionCache.java`, `FastDataLayerStorageMapMixin.java`):** Caches repeated block-face light blocking checks (`~22x` faster on hits) and expands the tiny 2-slot lighting section caches to 16 and 64 slots. Auto-yields to ScalableLux/Starlight/Phosphor.
- **Faster Terrain Noise & Biome Lookups (`FastPerlinNoiseMixin.java`, `FastPerlinMath.java`, `FastBiomeLookupMixin.java`, `FastBiomeLookupMath.java`):** Uses flat lookup tables for Perlin noise (`1.56x` faster, identical world seeds on both `26.2` and `26.3`) and unrolls Voronoi biome selection (`2.84x` faster, identical biomes). Auto-yields to Lithium/C2ME/Noiseium.
- **Faster Single-Box Collisions & Structural Shape Deduplication (`FastVoxelShapeJoinMixin.java`, `FastBlockCollisionsMixin.java`, `BlockStateDeduplicator.java`):** Replaces heavy `Shapes.joinIsNotEmpty(AND)` calls on simple boxes with direct coordinate checks (`~759x` faster), skips air blocks earlier in collision loops, and merges identical slab/stair/fence shapes in memory. Auto-yields to Lithium/FerriteCore.
- **Faster Network VarInt Encoding (`FastVarIntMixin.java`, `FastVarIntMath.java`):** Faster byte-size calculation (`3.48x`) and batched packet integer writes (`1.87x`). Auto-yields to Krypton.

### Multi-Version Build (`26.2` + `26.3`)
- Migrated build system to **Stonecutter `0.10.1`** (`settings.gradle.kts`, `stonecutter.gradle.kts`, `versions/26.2/`, `versions/26.3/`).
- Adapted the 6 APIs that changed in Minecraft `26.3` (`DeviceInfo`/`GpuDevice` package move, `Window#isIconified`, `ChestRenderer#submit`, `TextFeatureRenderer#renderText` merging nametags, float `PerlinNoise`, and `BiomeResolver`).
- Updated GitHub Actions CI and Release workflows so every push tests both `26.2` and `26.3`, and every release tag publishes JARs for both versions automatically.

---

## `v0.1.0-beta.1` (`2026-12-26`) — Minecraft `26.2`

Initial beta release covering Milestones 0–5:
- **M0:** Bootstrap, hardware auto-detection, auto-compatibility matrix, presets, Mod Menu settings screen, `F9` live toggle, F3 telemetry, and optional HUD pill.
- **M1:** Dirty-flag lightmap caching, idle debug-renderer skip, unfocused/minimized FPS cap, and worker thread budget.
- **M2:** `BlockState` cache deduplication, `VoxelShape` bounds caching & single-box collision solver, and compact sin/cos table.
- **M3:** Async 3D DDA occlusion culling, sign/item-frame/painting back-face culling, leaf face culling, armor-stand fast path, and hologram text cache.
- **M4:** World text `PreparedText` cache, skull `RenderType` cache, closed-chest fast path, and vanilla Options button when Mod Menu is absent.
- **M5:** Hopper inventory caching, chunk-section random-tick bitmasks, POI lookup cache, entity collision broad-phase, and bounded async chunk I/O pool.
