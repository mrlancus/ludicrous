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

## Upcoming Benchmark Runs (To Fill In)
- [ ] Intel MacBook — Hypixel Skyblock Hub (crowds, armor stands, holograms)
- [ ] Intel MacBook — Hypixel Skyblock Garden / Dungeon
- [ ] Intel MacBook — Exact mod list of "Current Optimization Stack" + Spark profile on Island
- [ ] Desktop PC (`9800X3D` + `RX 9070 XT`) — Vanilla / Shaders / Voxy comparisons
