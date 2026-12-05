# Dedicated-server tick study

On a library with 192 distinct item stacks, three complete scans through one Library Interface consumed **17.63–17.70 ms per tick** on 1.18.0 and **0.22–0.25 ms** on 1.18.1. Every scan returned the same stock. Both runs of each release had a median whole-server tick below Minecraft’s 50 ms budget for 20 TPS. The difference is the time left for the rest of the world.

| Scriptorium | Run | Median server tick (ms) | 95th percentile server tick (ms) | Median time for three scans (ms) | Median time for 32 shelf notifications (ms) | Median allocation during scans and notifications (MiB) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1.18.0 | 1 | 18.300 | 33.444 | 17.703 | 0.0711 | 27.386 |
| 1.18.0 | 2 | 17.898 | 37.779 | 17.632 | 0.0456 | 27.386 |
| 1.18.1 | 1 | 0.448 | 0.657 | 0.221 | 0.0069 | 0.156 |
| 1.18.1 | 2 | 0.485 | 0.695 | 0.252 | 0.0067 | 0.156 |

## Workload

Each trial used a fresh NeoForge 21.1.249 dedicated-server JVM, Minecraft 1.21.1 and Java 21 on the same PC, with a 512 MiB initial heap and 2,304 MiB maximum. The four trials compared two independent runs per release. The server contained 32 connected shelves with six named stacks of 32 items each, one Library Interface, 128 unrelated open library views, and four outstanding orders.

Every measured tick, the fixture read every slot three times through the real item handler and notified all 32 shelves. It checked a total of 18,432 items per tick. Stock was held constant in this timing test. Separate gameplay tests changed, removed and restored component-bearing stock, revoked a Charter permission mid-order, and replenished a Bookworm pickup reserve.

After warm-up, each run captured 120 handler samples with the JVM monotonic clock and server-thread allocation counter. Whole-server results use Minecraft’s 100-entry rolling tick-duration buffer from that same run. The CSV preserves the buffer indices and the separate handler sample tick numbers. A real modpack’s other machines, chunk activity and entity AI contribute their own costs.

## What changed

The Interface reuses one sorted list until the catalogue changes. A quantity read still consults the current stock. A shelf now notifies the library views actually subscribed to it. The timings in the table cover those two paths directly.

Waiting orders reuse a network view for the same customer and location. Every attempt still checks current permissions. A Bookworm counts its protected pickup stock once per attempt. Shelves track which bays can run research, and the Armillary checks frame integrity in one pass and skips empty sections above its sky aperture. External inventories exposed through an Appendix still need live capability reads.

## Repeat the comparison

From the repository root, run the following with Java 21. The fixture uses the included hall test structure. Its dedicated run writes `tick-study.csv`, `whole-ticks.csv` and `runtime.txt` into `run/library-benchmark`. Save the three outputs before repeating. To compare another release, use its source with the same fixture and the same JVM settings.

```powershell
.\gradlew.bat -I guide/performance/benchmark.gradle runGameTestServer
```

[Benchmark source](LibraryTickStudy.java) · [Gradle run settings](benchmark.gradle) · [Recorded timing and allocation samples](measurements.csv)
