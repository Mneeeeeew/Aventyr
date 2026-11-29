# Aventyr Berlin pilot validation

Tests recorded on 29 November 2026. The pilot APK is compiled for Android ARM64 and signed with a debug key. Its Berlin map, road graph, 12 reference photos, and local DINOv2 and Qwen models were verified inside the APK.

## GNSS and Android

Two runs of 33 JVM unit tests passed. They cover Android's mock-location flag, implausible jumps, inaccurate, replayed, stale or future fixes, recovery, and route invalidation when GNSS becomes unavailable. The Gradle test worker failed to load on the build host. The compiled suite was run directly through JUnitCore. Case data is in the [GNSS monitor tests](../../android/app/src/test/java/com/example/mapsforgetester/domain/util/GnssFixMonitorTest.kt) and [routing view-model tests](../../android/app/src/test/java/com/example/mapsforgetester/ui/map/MapViewModelTest.kt).

The checks use software-supplied location fixes. Field tests with an Android phone, its camera, and GNSS radio hardware are pending. Slow drift and an unmarked false initial fix can pass the continuity checks.

## Landmark recognition on Windows CPU

| Test set | Landmarks identified | Frames without a catalogue landmark rejected |
| --- | ---: | ---: |
| Original Berlin set before calibration | 6/6 | 3/4 |
| Original Berlin set after calibration | 6/6 | 4/4 |
| Dimmed and downscaled variants plus scenes from other places | 5/6 | 16/16 |
| Additional scenes held back from calibration | — | 21/21 |

Calibration used the original set and the expanded set. The configured minimum similarity margin is 0.05, and the Brandenburg Gate similarity threshold is 0.70. The missed dimmed frame depicts St. Mary's Church. The dimmed landmark photos are variations of the original frames. The held-back set contains only photos without a catalogue landmark. Median processing time on the original set was **1.53 seconds** per frame after warm-up. [Original release baseline](desktop-results.tsv) · [Original set after calibration](pilot-landmarks-standard.tsv) · [Expanded set](pilot-landmarks-expanded.tsv) · [Additional negatives](pilot-landmarks-additional.tsv)

## Offline Berlin scenarios

In an offline Chrome run, the web simulation showed GNSS degradation near B03, recovery past the zone, and both blocked routes stopping before their hazards. The Windows demo replayed the simulated reports and produced `avoid` for R2 and R3 and `review` for R1 because it had no current observations. Aventyr AIR recorded ten simulated frames. Qwen marked a possible roadway hazard on frame 03, and the assessment cited that frame for `caution`. [Route report](routes.json) · [Aventyr AIR report](air.json)
