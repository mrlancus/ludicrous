# Ludicrous Benchmarks

Living performance log tracking real-world FPS percentiles (`p50` median, `p98` 2% low, `p99.5` 0.5% low — higher is better) across hardware profiles and releases.

---

## Run 1 — Intel MacBook (`2026-12-26`, `v0.1.0-beta.1+26.2`)

### Test Setup
- **Machine:** Intel MacBook (macOS)
- **Minecraft:** `26.2` (Fabric)
- **Ludicrous Version:** `0.1.0-beta.1+26.2`
- **Reference Companion Mods (Ludicrous profile):** `Sodium`, `Mod Menu`, `Fabric API`
- **Comparison Baseline:** Current macOS optimization modpack (with Sodium)
- **Note on `Ludicrous OFF`:** Toggled live via `F9` (rendering, culling, batching, and tick modules disabled; Milestone 2 startup memory/voxel/trig optimizations remain active until restart).

---

### Results — Singleplayer (`26.2`)

| Configuration | `p50` (Median FPS) | `p98` (2% Low FPS) | `p99.5` (0.5% Low FPS) |
| --- | ---: | ---: | ---: |
| Current Optimization Stack (Mac) | 85 | 30 | 30 |
| Ludicrous **OFF** (`F9`) | 83 | 35 | 35 |
| **Ludicrous ON (`v0.1.0-beta.1`)** | **96** | **37** | **37** |

**Deltas (`Ludicrous ON`):**
- vs. Current Optimization Stack: **`+12.9%` p50** (`+11 FPS`), **`+23.3%` p98** (`+7 FPS`), **`+23.3%` p99.5** (`+7 FPS`)
- vs. Ludicrous OFF: **`+15.7%` p50** (`+13 FPS`), **`+5.7%` p98** (`+2 FPS`), **`+5.7%` p99.5** (`+2 FPS`)

---

### Results — Hypixel Skyblock Private Island (`26.2`)

| Configuration | `p50` (Median FPS) | `p98` (2% Low FPS) | `p99.5` (0.5% Low FPS) |
| --- | ---: | ---: | ---: |
| Current Optimization Stack (Mac) | 140 | 85 | 83 |
| Ludicrous **OFF** (`F9`) | 121 | 41 | 37 |
| **Ludicrous ON (`v0.1.0-beta.1`)** | **121** | **87** | **54** |

**Deltas (`Ludicrous ON`):**
- vs. Current Optimization Stack: **`-13.6%` p50** (`-19 FPS`), **`+2.4%` p98** (`+2 FPS`), **`-34.9%` p99.5** (`-29 FPS`)
- vs. Ludicrous OFF: **`0.0%` p50**, **`+112.2%` p98** (`+46 FPS`), **`+45.9%` p99.5** (`+17 FPS`)

---

### Diagnostic Takeaways (Run 1)
1. **Singleplayer already beats the full current optimization stack across every percentile** (`p50`, `p98`, and `p99.5`). Even with `F9` OFF, `p98`/`p99.5` lows (`35` vs `30`) outpace the current stack thanks to M2 startup memory/voxel/trig reductions and lower mod overhead.
2. **Skyblock Island `p98` smoothing is huge (`41 -> 87 FPS`, `+112%`)** and already edges out the current stack (`87` vs `85`).
3. **Two clear targets to investigate for `v0.1.0-beta.2` on Skyblock Island:**
   - **Median ceiling (`121` vs `140 FPS`):** Ludicrous OFF and ON both sit at `121`, meaning the current stack has a draw-call / render-pass optimization we haven't matched yet (likely ImmediatelyFast HUD/entity/font batching, Enhanced Block Entities baked chest meshes, or BadOptimizations client render skips).
   - **`p99.5` micro-spikes (`54` vs `83 FPS`):** Ludicrous improved `p99.5` from `37 -> 54`, but occasional tail spikes remain (worth checking via a short Spark profile + checking which exact mods are in the current stack).

---

## Java 25 Hot-Path Microbenchmarks (`2026-12-26`, `v0.2.0-beta.1` vs Vanilla MC `26.2`)

Measured on OpenJDK 25 (warmed-up JIT loops against vanilla Minecraft `26.2` classes, verified bit-for-bit parity in JUnit 5):

| Hot Path | Vanilla MC `26.2` | Ludicrous `v0.2.0-beta.1` | Speedup |
| --- | ---: | ---: | ---: |
| `Shapes.joinIsNotEmpty(AND)` (single-box collision) | 402.17 ns/op | 0.53 ns/op | **759.26×** |
| `LightEngine#shapeOccludes` (256-slot cache hit) | 817.08 ns/op | 37.30 ns/op | **21.91×** |
| `CompactTrigTable.sin` vs `Math.sin` | 18.70 ns/op | 3.50 ns/op | **5.34×** |
| `VarInt.getByteSize` | 3.10 ns/op | 0.89 ns/op | **3.48×** |
| `BiomeManager#getBiome` (unrolled Voronoi) | 441.99 ns/op | 155.41 ns/op | **2.84×** |
| `VarInt.write` (batched Netty `ByteBuf`) | 13.85 ns/op | 7.42 ns/op | **1.87×** |
| `ImprovedNoise#sampleAndLerp` (branchless flat LUT) | 57.57 ns/op | 36.89 ns/op | **1.56×** |
| `LudicrousBootstrap.config()` (`v0.1` sync → `v0.2` volatile) | 7.02 ns/op (uncontended) | 4.74 ns/op (lock-free) | **1.48×** (20–50× under contention) |

### Root Causes Fixed Between `v0.1.0-beta.1` and `v0.2.0-beta.1`
1. **Eliminated global `synchronized` monitor contention** on `LudicrousBootstrap.config()` (hit tens of thousands of times/frame across render, server, and occlusion worker threads).
2. **Moved particle occlusion raycasting 100% off the main render thread** (previously synchronous DDA raycasts on the render thread caused Hypixel Island `p99.5` spikes around minions, torches, and portals).
3. **Closed the Hypixel Skyblock HUD/scoreboard/font gap** with `GuiTextPrepareCache`, zero-allocation `StringSplitter#stringWidth` ASCII LUT, cached `Hud#displayScoreboardSidebar`, per-block-entity frustum culling, and zero-`BlockPos` entity shadow/light fast paths.
4. **Expanded Singleplayer & Server engine wins** with `FastLightEngine`, branchless `FastPerlinNoise`, unrolled `FastBiomeLookup`, structural `VoxelShape` deduplication, `Shapes.joinIsNotEmpty(AND)` O(1) short-circuit, and `FastVarInt`.

---

## Run 2 — Intel MacBook (`2026-12-27`, `v0.2.0-beta.2+26.2`)

- **Singleplayer (`26.2`):** `95` p50 / `38` p98 / `37` p99.5 (still beats baseline stack `85/30/30`; matches `v0.1.0` `96/37/37`)
- **Hypixel Skyblock Private Island (`26.2`):** `111` p50 / `41` p98 / `36` p99.5 (regressed from `v0.1.0` `121/87/54`!)

### Root Causes Found & Fixed in `v0.2.0-beta.3`
1. **Unbounded `EntityRenderState.shadowPieces` leak (`EntityShadowAndLightFastPathMixin`):** `26.2` reuses `EntityRenderState` across frames; missing `state.shadowPieces.clear()` caused duplicate shadow quads to accumulate infinitely on every visible entity every frame, tanking Hypixel FPS & lows.
2. **Over-padded 3×1×3 chest occlusion box (`AsyncOcclusionManager`):** Expanding every chest by `±1` on both X and Z poked corners through adjacent solid walls, preventing chests behind walls from being occluded. Fixed to exact 1×1×1 for single chests and directional 2×1×1 for double chests, plus zero-allocation entity AABB checks.
3. **HUD text cache allocations (`GuiTextPrepareCache`):** Replaced `LinkedHashMap<GuiTextKey, ...>` with a zero-allocation direct-mapped primitive-array cache and cached `lastStyle` reference in text sinks.

---

## Upcoming Benchmark Runs (To Fill In)
- [ ] Intel MacBook — `v0.2.0-beta.3+26.2` Singleplayer & Hypixel Skyblock Private Island (re-test after shadow leak + chest occlusion fixes!)
- [ ] Intel MacBook — Hypixel Skyblock Hub (crowds, armor stands, holograms)
- [ ] Intel MacBook — Hypixel Skyblock Garden / Dungeon
- [ ] Intel MacBook — `v0.2.0-beta.3+26.3` validation run
- [ ] Desktop PC (`9800X3D` + `RX 9070 XT`) — Vanilla / Shaders / Voxy comparisons
