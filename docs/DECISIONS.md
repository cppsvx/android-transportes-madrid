# TransporteMadrid — Decisions

Technical choices already taken (or deliberately deferred), and why. A task may revisit a decision only by adding a new entry that supersedes it — never by silently changing one. Format: decision, date, context, what was chosen, what it rules in/out.

---

## D1 · Native Android with Compose, not yet Kotlin Multiplatform — 2026-12

**Context.** The reference app (Madrid MBC) is built on Compose **Multiplatform** with shared KMP modules (`com.boira.univ`, `com.bidea.multiplannerkmp`, …), because the same company ships an iOS app. Our goal is an Android app.

**Chosen.** Plain Android modules with the same *decomposition* as the reference app (`:transit:kit`, per-feature modules, per-module DI). Pure-logic modules (`:core:network` parsers, fare maths, alert matching) are JVM-only Kotlin from day one so a later KMP extraction is a build change, not a rewrite.

**Ruled out (for now).** KMP toolchain, moko-permissions, composeResources/.cvr — real cost with no Android-only beneficiary. Revisit if an iOS app is ever planned ([F14-T1](ROADMAP.md) pattern applies: spike, then decide).

## D2 · Koin for DI, not Hilt — 2026-12

**Context.** The analysis found the reference app uses **Koin** (31 named classes, `KoinApplication` strings); Hilt/Dagger is absent on all four detection signals.

**Chosen.** Koin. It matches the reference stack, needs no code generation, and keeps the JVM-logic modules Android-free.

**Trade-off accepted.** No compile-time graph validation; mitigated by the debug-only DI health check in [F00-T2](ROADMAP.md#f00--project-skeleton-modules-di-navigation).

## D3 · KMP module boundary policy — 2026-12

**Context.** The reference app's split between the app module (646 classes) and shared modules is the reason one UI kit serves four modes.

**Chosen.** The boundary is *dependency direction*, enforced in Gradle: feature modules depend on `:transit:kit`; the kit depends on `:core:*` only; no feature module depends on another feature module. Mode-specific code must stay thin (reference app: Metro 18 classes, Cercanías 9).

## D4 · Map provider — DEFERRED, spike F07-T0

**Context.** The reference app uses Google Maps (76+65 classes, no local engine; its map *data* comes from their own Cloud Run). Candidates for us: MapLibre (free style, no Play dependency), Google Maps SDK (least work, Play Services dependency), osmdroid (raster, offline-capable).

**Chosen.** Nothing yet. [F07-T0](ROADMAP.md#f07--stops-map) is a time-boxed spike; the winner gets recorded here with evidence before F07-T1 starts.

## D5 · Journey planner: on-device first, backend only if the spike fails — DEFERRED to F14-T1

**Context.** The reference app plans entirely server-side. An on-device planner over cached GTFS avoids operating a backend; a hosted engine (OTP-class) is heavier but handles complex multi-modal cases.

**Chosen.** Nothing yet. [F14-T1](ROADMAP.md#f14--multi-modal-journey-planner) spikes on-device options; [F14-T5](ROADMAP.md#f14--multi-modal-journey-planner) (backend) exists only as a fallback. The UI contract (F14-T2) is engine-agnostic so either outcome ships the same screens.

## D6 · No analytics, no crash reporting, no ads — 2026-12

**Context.** The reference app ships Firebase Analytics/Crashlytics, AdMob, Meta Audience Network and five data-collection SDKs (m2catalyst, Umlaut, CellRebel, Rootlake, ipinfo) with exported boot/WiFi/location receivers and their own SQLite telemetry schemas. The analysis flags this as its main privacy cost.

**Chosen.** Ship nothing of the sort. Location stays on-device except for nearby-stops queries. If crash reporting is ever added, it is opt-in with consent (a future F-task, not a silent dependency).

## D7 · minSdk 26 — 2026-12

**Context.** The template ships minSdk 24; the reference app ships minSdk 32 (Android 12L).

**Chosen.** 26 (Android 8.0): notification channels, adaptive icons and Oort-type APIs without compat pain, while keeping older handsets. Revisit only if a library forces it.

## D8 · Static data cached, real time ephemeral — 2026-12

**Context.** The reference app keeps no meaningful offline store — its Room footprint belongs to the data SDKs, and every screen is API-live; offline means empty screens.

**Chosen.** The opposite as a product stance: GTFS static data (stops, routes, shapes, calendars) is always cached with staleness metadata; GTFS-RT is a transient overlay. Every screen renders stale-but-useful data offline (F23). This is where we beat the reference app.

## D9 · Prebuilt static snapshots instead of raw GTFS on the phone — PROPOSED 2026-12-24

**Context.** The feeds are large once unzipped: `stop_times.txt` is about 100 MB for EMT, 107 MB for interurban buses and 272 MB for Renfe (national). See [DATA_SOURCES.md](DATA_SOURCES.md).

**Proposal.** A scheduled CI job downloads and filters the feeds, then publishes one small versioned SQLite file per mode. The app downloads those files. Built in [F02-T7](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh).

**Trade-off.** We must run and monitor a publishing job, and CRTM's licence conditions apply to what we redistribute. In return the app gets a fast first run, less storage and battery use, and most of F23.

**If rejected.** The app parses filtered GTFS on the device, and F02-T3 must prove that is fast enough on a mid-range phone.

## D10 · Small proxy for EMT real time — PROPOSED 2026-12-24

**Context.** EMT real time needs a personal key that must be kept confidential. A key inside an APK can be extracted, and our own rules forbid shipping one.

**Proposal.** A small service holds the key, caches arrivals for a few seconds and rate-limits callers. Built in [F02-T8](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh). It covers EMT only; Renfe and BiciMAD need no key.

**Trade-off.** We operate a server, and it must not log anything that identifies a user.

**If rejected.** EMT ships with schedules only, or each user enters their own key.