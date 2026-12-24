# Features done

One card per finished feature. Created when the feature's tasks start shipping; updated in the same change that ticks the task in [ROADMAP.md](ROADMAP.md).

Card format:

```
## Fxx · Name
- **Level:** N
- **Done:** YYYY-MM-DD (tasks: Fxx-T1..Tn)
- **What it does:** one paragraph, user-visible.
- **How to verify:** concrete steps.
- **Notes:** deviations from the plan, follow-ups, known gaps.
```

---

## F00 · Project skeleton: modules, DI, navigation
- **Level:** 0
- **Done:** in progress (tasks: F00-T1 and F00-T2 on 2026-12-24; F00-T3 and F00-T4 open)
- **What it does:** the app opens on a placeholder list of the four transport modes, in Spanish or English. Behind it, the module graph that later tasks fill is in place, wired with Koin.
- **How to verify:** run `./gradlew assembleDebug testDebugUnitTest`, install and open the app: it lists Metro, Cercanías, EMT bus and interurban bus. `TransportMode` (`:core:common`) is used by `MainActivity` (`:app`) and `MetroFeature` (`:feature:metro`). In a debug build, Logcat tag `DiHealth` shows `DI health check passed`. The list itself comes from `TransportModeRepository`, injected into `TransportModesViewModel`.
- **Notes:**
  - `:core:common` and `:core:network` are pure Kotlin/JVM modules (D1); the others are Android libraries.
  - `minSdk` and `compileSdk` are set once in `settings.gradle.kts`. The Android Gradle Plugin version there must match `agp` in `libs.versions.toml`.
  - kotlinx-serialization is pinned to 1.9.0, because 1.13.0 does not compile with Kotlin 2.2.10. Room, WorkManager, kotlinx-datetime and KSP were compiled together with it in a temporary test; no module uses them yet.
  - New Koin modules must be included in `appModule` (`:app`). The feature modules are empty until their features start.
  - The DI health check lives in the `debug` source set of `:app`; `release` has an empty version. It crashes the app at startup and names every broken binding. `DiHealthCheckTest` runs the same check on `appModule` without a device.
  - The check creates every binding without parameters, so a binding that needs runtime parameters (including `SavedStateHandle`) is reported as broken. Extend the check when the first one appears.
  - `DiHealthCheckTest` has no Android context. The first binding that needs one will need a fake or Robolectric there.