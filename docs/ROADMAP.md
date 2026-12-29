# TransporteMadrid — Roadmap

What to build, in order, and the rules for building it. The app has **27 features (F00–F26) split into 99 tasks**, grouped by level from the foundations (project modules and the data pipeline) to release readiness and other cities. The app runs **on the phone** ([D11](DECISIONS.md)), so the server planner, F14-T5, is not needed ([D17](DECISIONS.md)). It has two helpers that it can do without: a daily job that prepares the timetables ([D13](DECISIONS.md)), and a small proxy for the real time of EMT ([D14](DECISIONS.md)). 82 tasks are done. Every task is a small vertical slice: when it is finished, the app still builds, installs and runs, and unfinished parts of a feature are hidden behind a flag or unreachable from the UI.

/gThe feature list comes from the static analysis of Madrid MBC (summary in [REFERENCE_FINDINGS.md](REFERENCE_FINDINGS.md); the full report is kept locally, not in Git). Choices already taken are in [DECISIONS.md](DECISIONS.md); feeds and licences in [DATA_SOURCES.md](DATA_SOURCES.md).

**Contents**

1. [How to take a task](#how-to-take-a-task)
2. [Rules for every task](#rules-for-every-task)
3. [Feature catalogue](#feature-catalogue): the status of every feature
4. [Open tasks](#open-tasks), by level
5. [Milestones](#milestones)
6. [Features not planned](#features-not-planned)
7. [Risks (data, licences and feeds)](#risks-data-licences-and-feeds)

---

## How to take a task

1. Pick a task from the current [milestone](#milestones) whose dependencies (`deps`) are all checked. Skip tasks marked **DEFERRED**. `deps` decide the order, not the position in this file: a few tasks depend on one listed further down (for example F04-T2 needs F05-T1).
2. Read the whole feature block first (goal, evidence, notes), then the task.
3. Do only that task, as one change set directly on `main`. Do not create a branch per task or feature.
4. Meet the "Done when" line **and** the [rules for every task](#rules-for-every-task).
5. In the same change, tick the task, add its "Done" note, and create or update its card in [FEATURES_DONE.md](FEATURES_DONE.md).

Feature and task numbers never change.

**Task card format**

```
- [ ] **F01-T1 · Title** — `Surface` · deps: F00-T2
  - Do: what to build.
  - Done when: observable result that proves it works.
```

**Surface** tells you where the result must be verified:

| Tag | Meaning |
|---|---|
| `Phone` | Verify on a phone or emulator |
| `JVM` | Pure Kotlin module; verify with unit tests only |
| `Phone+Backend` | Needs a small server piece plus the phone client that uses it. Deferred by D11, except F02-T7 (D13) and F02-T8 (D14) |

**Size** is a rough estimate for one experienced Android developer:

| Size | Meaning |
|---|---|
| S | 1–3 days |
| M | 1–2 weeks |
| L | 3–6 weeks |
| XL | 2 months or more, and/or needs a backend, licensed data or an agreement |

---

## Rules for every task

### Definition of done

A task is finished only when all of these hold:

1. `./gradlew assembleDebug` succeeds and the app installs and launches on a phone or emulator (except `JVM`-surface tasks: then all tests pass).
2. Everything that worked before still works.
3. Unfinished parts of a larger feature are hidden behind a feature flag or not reachable from the UI. No dead buttons.
4. New pure logic (parsers, timetable merging, price maths, alert matching) lives in JVM-testable code with unit tests and **no Android dependencies**.
5. No API key or secret inside the APK. Keys go through build-time configuration that is not committed.
6. All user-visible text is in string resources, in Spanish and English.
7. Missing permission, no network and empty feeds all show a clear message with a retry instead of a crash or an empty screen.
8. The task is ticked and its card is in [FEATURES_DONE.md](FEATURES_DONE.md).

### Cross-cutting requirements

- **Attribution.** "Sources and licences", in the settings, credits every operator and feed licence (see [DATA_SOURCES.md](DATA_SOURCES.md)); the screens with their data do not. The map shows its provider's attribution.
- **Privacy.** Location stays on the device unless a feature clearly needs it (the weather sends the nearest town, [D19](DECISIONS.md)). No analytics or crash reporting ships unless a new decision supersedes [D6](DECISIONS.md) and adds consent. The reference app ships five data-collection SDKs; that is listed there as a trap to avoid, not a feature to copy.
- **Battery.** No foreground services. Periodic refresh is WorkManager only.
- **Accessibility.** Content descriptions on map controls, TalkBack on lists, minimum 48dp touch targets, text scales to 200 %.
- **Offline first.** Static data (stops, routes, shapes, tariffs) is cached; every screen shows last-updated time and works with stale data when offline.

---

## Feature catalogue

The only place where the status of a feature is kept. Ordered from basic to complex. "Tasks" counts task cards; "Done" counts the finished ones: ✓ means all.

**Level 0 — Foundations**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F00 | Project skeleton: modules, DI, navigation | M | 4 | ✓ |
| F01 | Design system and theme | S | 3 | ✓ |

**Level 1 — Transit data core**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F02 | Data pipeline: feeds, cache, refresh | L | 8 | 7 |
| F03 | Stop and station search | M | 3 | ✓ |
| F04 | Stop detail: live departures | L | 4 | ✓ |
| F05 | Favourites | S | 2 | ✓ |
| F06 | Route (line) detail | M | 3 | 2 |

**Level 2 — Map**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F07 | Stops map | M | 4 | ✓ |
| F08 | Route shapes on the map | M | 3 | ✓ |
| F09 | My location and nearby stops | S | 3 | ✓ |

**Level 3 — Modes** (one shared kit, thin per-mode screens)

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F10 | Metro | M | 4 | 2 |
| F11 | Cercanías | M | 3 | ✓ |
| F12 | EMT bus | L | 4 | ✓ |
| F13 | CRTM interurban buses | M | 3 | 2 |

**Level 4 — Planner**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F14 | Multi-modal journey planner | XL | 6 | ✓ |

**Level 5 — Widgets and alerts**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F15 | Home-screen widgets (Glance) | L | 5 | ✓ |
| F16 | Service alerts | M | 3 | ✓ |

**Level 6 — City services**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F17 | Bike sharing: BiciMAD, Bibo, BiciBinRivas | L | 4 | ✓ |
| F18 | Parking | M | 3 | ✓ |
| F19 | Fares and tariffs | M | 3 | ✓ |
| F20 | Weather | S | 2 | ✓ |

**Level 7 — Experience**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F21 | Onboarding and settings | M | 3 | ✓ |
| F22 | Localisation (ES/EN) | S | 2 | ✓ |
| F23 | Offline resilience | M | 3 | ✓ |
| F24 | Accessibility pass | M | 3 | ✓ |

**Level 8 — Release**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F25 | Release readiness | M | 5 | |

**Level 9 — Other cities**

| ID | Feature | Size | Tasks | Done |
|---|---|:-:|:-:|:-:|
| F26 | Valencia: Metrovalencia, EMT València and interurban buses | L | 6 | |

---

## Open tasks

### Level 0 — Foundations

#### F00 — Project skeleton: modules, DI, navigation
**Level 0** · **Size M**

Goal: the module graph and app shell every later task plugs into. Evidence: the reference app is a single-activity Compose app with per-module `di/` packages and a reusable transit UI kit (`com/boira/univ`: 580 classes). We mirror that shape from day one ([D1](DECISIONS.md), [D2](DECISIONS.md)).

- [x] **F00-T1 · Module scaffold** — `Phone` · deps: —
  - Do: create `:core:common`, `:core:data`, `:core:network`, `:core:designsystem`, `:core:map`, `:transit:kit`, `:feature:metro` and the remaining `:feature:*` stubs (`:feature:cercanias|bus|planner|bikes|city|widgets`) with `:app` depending on all of them; version catalog entries for Koin, Room, WorkManager, kotlinx-serialization, kotlinx-datetime; `minSdk 26`.
  - Done when: the app builds and launches, and a trivial class in `:core:common` is used from `:app` and from `:feature:metro`.
  - Done: 2026-12-24. 13 modules added; `TransportMode` is the shared class; launched on a phone. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F00-T2 · DI wiring with Koin** — `Phone` · deps: F00-T1
  - Do: Koin root module in `:app`, per-feature Koin modules, an `Application` class, and a debug-only "DI health" check that resolves every declared binding at startup.
  - Done when: the app starts, the DI health check passes, and a repository injected into a ViewModel resolves.
  - Done: 2026-12-24. `appModule` includes `dataModule` and one module per feature; the check passed on an emulator. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F00-T3 · Navigation shell** — `Phone` · deps: F00-T2
  - Do: Navigation Compose with a bottom bar (Home, Map, Planner placeholder, Favourites) and a placeholder screen per destination; deep-link-ready nav graph.
  - Done when: the four tabs navigate, state survives rotation, and back behaves correctly.
  - Done: 2026-12-24. Type-safe routes with a deep link per tab; `NavigationShellTest` passed on an emulator and a phone. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F00-T4 · Build hygiene** — `Phone` · deps: F00-T1
  - Do: detekt with ktlint rules, unit test scaffolding in every module, `versionCode`/`versionName` from Git tags, debug/release split of config, with keys read from an uncommitted properties file.
  - Done when: `./gradlew detekt testDebugUnitTest assembleDebug` passes locally and a release build fails if a secret is committed. CI is F25-T1.
  - Done: 2026-12-24. One `detekt` task for the whole repository; the version, the keys and the secret check live in `build-logic`. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F01 — Design system and theme
**Level 0** · **Size S**

Goal: tokens and components so feature tasks never style ad hoc. Evidence: the reference app ships the full Jost typeface family (27 TTFs) and Material 3 adaptive.

- [x] **F01-T1 · Theme tokens** — `Phone` · deps: F00-T1
  - Do: colour scheme (light/dark), the mode accent colours (metro white, EMT blue, Cercanías red, bike teal), spacing and shape tokens in `:core:designsystem`.
  - Done when: a preview in each feature module uses only tokens; dark mode renders.
  - Done: 2026-12-25. `TransporteMadridTheme` moved to `:core:designsystem`, without dynamic colour; interurban buses got a green accent. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F01-T2 · Typography** — `Phone` · deps: F01-T1
  - Do: a type scale; pick one open-licence font (Jost is OFL — check before embedding) with sizes from small to display.
  - Done when: text scales to 200 % without clipping in previews.
  - Done: 2026-12-25. Jost, checked to be OFL 1.1, as one variable font file with its licence in the APK. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F01-T3 · Component kit** — `Phone` · deps: F01-T1, F01-T2
  - Do: list cell, chip row, section header, empty/error/loading state composables, refresh indicator, badge (for alerts).
  - Done when: each component has a preview in light and dark, and the error state offers a retry.
  - Done: 2026-12-25. Eight components in the `component` package of `:core:designsystem`; no screen uses them yet. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 1 — Transit data core

#### F02 — Data pipeline: feeds, cache, refresh
**Level 1** · **Size L**

Goal: one pipeline that downloads, parses, caches and refreshes every feed, so all mode features are screens on top. Evidence: the reference app keeps **no meaningful offline DB** (its Room schemas belong to the data SDKs, not to transit) — every screen is API-live. We do better: cache static data, treat real time as ephemeral. See [DATA_SOURCES.md](DATA_SOURCES.md) for feeds and licences; a task here verifies each one.

- [x] **F02-T1 · Feed verification report** — `JVM` · deps: F00-T1
  - Do: download each feed listed in DATA_SOURCES.md with a script, record: URL, licence text, update cadence, coverage, whether real time exists. Write the result back into DATA_SOURCES.md and flag dead or unlicensed feeds.
  - Done when: every row in DATA_SOURCES.md has a verified URL, licence and date, tested by the script in the repo.
  - Done: 2026-12-25. `./gradlew :tools:feeds:run` checks 11 feeds: 9 are verified and 2 are flagged, the Metro timetable (dead link) and BiciBinRivas (no licence). Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T2 · GTFS models and parser** — `JVM` · deps: F02-T1
  - Do: pure-Kotlin streaming GTFS (stops, routes, trips, stop_times, shapes, calendar, calendar_dates, frequencies) parser to immutable models, with a filter so unwanted routes are never kept in memory; kotlinx-datetime for time; unit tests with small fixture CSVs.
  - Done when: the parser reads the fixtures and rejects malformed rows with named errors; no Android imports.
  - Done: 2026-12-25. `GtfsReader` in `:core:network`; it also read the real Renfe, EMT and interurban feeds without rejecting a row. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T3 · Cache and repositories** — `Phone` · deps: F02-T2
  - Do: Room schema for static data, a `TransitRepository` per data domain (stops, routes, departures), staleness metadata per feed.
  - Do also: import feeds in batches in the background, Madrid routes only for Renfe, and swap the new data in only when the import succeeds. Set limits for import time, memory and database size before starting.
  - Done when: a repository returns cached data offline and marks it stale, and importing the real Renfe and EMT feeds on a mid-range phone stays within those limits.
  - Done: 2026-12-25. Renfe takes 13 s and EMT 27 s, with less than 50 MB of memory and a database of 20 MB for both; the limits are in [D12](DECISIONS.md). Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T4 · Refresh scheduler** — `Phone` · deps: F02-T3
  - Do: WorkManager periodic sync per feed respecting each feed's published cadence; exponential backoff on failure; "last updated" exposed to the UI layer.
  - Done when: killing and restarting the app keeps the schedule, and a failed fetch shows the stale badge.
  - Done: 2026-12-26. `FeedRefresher` updates Cercanías and EMT every day and the interurban buses every week, over Wi-Fi; Home shows the last update, the badge and a button to try again. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T5 · Real-time client** — `Phone` · deps: F02-T3
  - Do: a source-agnostic `RealTimeSource` interface that returns a `LiveDeparture` model (scheduled + predicted + delay + cancelled), plus a GTFS-RT implementation tested against Renfe Cercanías. EMT has no real time for now (D11), so a mode without a source must fall back to its schedule.
  - Done when: unit tests cover trip-update matching, additions and cancellations; the Renfe feed returns live predictions in the app.
  - Done: 2026-12-26. `LiveDepartureRepository` joins the timetable with the real time of Cercanías; the other modes give their timetable. Checked on a phone with the real feed; no screen shows it until F04. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T6 · GBFS client** — `JVM` · deps: F02-T1
  - Do: GBFS discovery + station status + free-bike count client (used later by F17), pure Kotlin with fixtures.
  - Done when: the BiciMAD GBFS feed (or its verified replacement) parses into station models in tests.
  - Done: 2026-12-26. `GbfsClient` in `:core:network`; it also read the live systems of BiciMAD (682 stations) and Bibo (39). Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F02-T7 · Prebuilt static snapshots** — `Phone+Backend` · deps: F02-T2
  - Do ([D13](DECISIONS.md)): a scheduled CI job that downloads each feed, filters it (Renfe: Madrid only), and publishes one small versioned SQLite file per mode with checksum, validity dates and attribution. The app downloads snapshots instead of raw GTFS.
  - Done when: the app loads a published snapshot, rejects a bad checksum, and the job fails visibly when a feed is missing or expired.
  - Done: 2026-12-26. The workflow `snapshots.yml` publishes the snapshots that `:tools:snapshots` makes. A phone downloaded and imported each published one in less than 7 seconds; the tests cover the checksum and the bad feeds. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [ ] **F02-T8 · EMT real-time proxy** — `Phone+Backend` · deps: F02-T1
  - Do ([D14](DECISIONS.md)): a small service that holds the EMT key, caches arrivals per stop for a few seconds and rate-limits callers.
  - Done when: the phone gets arrivals for a real stop, the APK contains no key, and repeated requests hit the cache.
  - Built: 2026-12-26. `:server:emt-proxy` and `EmtRealTimeSource` in the app. A phone read a stop through the proxy, but from a stand-in for EMT. **Left to finish it:** a key of EMT, a place to run the proxy, and `RealTimeEmtTest` with both. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F03 — Stop and station search
**Level 1** · **Size M**

Goal: find any stop, station or address-like query across all modes. Evidence: the reference app has a server-side `autocomplete` function; we do it on-device over cached static data.

- [x] **F03-T1 · Local search index** — `JVM` · deps: F02-T3
  - Do: in-memory index over stop/station names (prefix + diacritic-insensitive, Spanish collation), plus aliases from the feeds (stop_desc).
  - Done when: tests cover accents ("Sol" vs "Sól"), abbreviations and empty results.
  - Done: 2026-12-26. `StopSearchIndex` in `:core:common`; the description of the stop, often its address, is the alias. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F03-T2 · Search screen** — `Phone` · deps: F03-T1, F00-T3
  - Do: search bar with debounced query, result rows grouped by mode with the mode badge, recents.
  - Done when: with fixture data for three modes, typing "Atocha" shows metro, Cercanías and bus stops with correct badges.
  - Done: 2026-12-26. The screen is in `:transit:kit`, and opens from a search button on Home. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F03-T3 · Result actions** — `Phone` · deps: F03-T2, F05-T1
  - Do: tap opens stop detail (stub until F04), star toggles favourite, "show on map" action (hidden until F07-T1).
  - Done when: the favourite persists and the visible actions navigate.
  - Done: 2026-12-26. A result opens `StopScreen`, and has a star. The button for the map exists, and is hidden until F07-T1. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F04 — Stop detail: live departures
**Level 1** · **Size L**

Goal: the core screen of the whole app — what leaves from here and when. Evidence: `com/boira/univ/ui/stoproutestimes` (65 classes, scheduled and realtime variants) is the reference app's biggest UI module. This screen is built **once** in `:transit:kit`, parameterised by mode.

- [x] **F04-T1 · Departures use case** — `JVM` · deps: F02-T5
  - Do: merge scheduled + real-time departures per stop and direction, filter past trips, group by route, handle cancellations and "no data".
  - Done when: unit tests cover delay, cancellation, missing prediction and timezone edges.
  - Done: 2026-12-26. `toBoard` and `countdown` in `:core:common`; no screen uses them until F04-T2. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F04-T2 · Departures list UI** — `Phone` · deps: F04-T1, F05-T1, F01-T3, F11-T1
  - Do: the kit composable: route badge, destination, countdown ("3 min", "12:40"), delays struck through, alert icon, pull-to-refresh with last-updated.
  - Done when: a real Cercanías station renders live data, offline shows stale data with a banner.
  - Done: 2026-12-26. Checked on an emulator with Madrid-Atocha and the real feed of Renfe, but at night, without trains to predict: see the pending checks in the README. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F04-T3 · Direction switching** — `Phone` · deps: F04-T2
  - Do: tabs or segmented control per direction when the feed provides it; remembered per stop.
  - Done when: switching direction swaps departures and survives restart.
  - Done: 2026-12-26. Chips with the destinations, and one for all the directions, which is the default. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F04-T4 · Stop info header** — `Phone` · deps: F04-T2
  - Do: stop code, accessibility flag from the feed, platform if present, link to route detail (stub until F06).
  - Done when: header matches feed data for three verified stops.
  - Done: 2026-12-26. Compared with the timetables for one stop of Cercanías, one of EMT and one interurban. There is no platform, because no feed has it. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F05 — Favourites
**Level 1** · **Size S**

Goal: star stops, routes and bike stations; they appear on Home. Evidence: `univ/ui/favorites` (37 classes).

- [x] **F05-T1 · Favourites store** — `Phone` · deps: F02-T3
  - Do: Room table for favourites (type: stop/route/station, id, order), repository, toggles from anywhere.
  - Done when: a favourite survives restart and syncs across screens reactively.
  - Done: 2026-12-26. `FavouriteRepository` in `:core:data`, with a database of its own, `user.db`. The first star is in the search (F03-T3). Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F05-T2 · Home favourites** — `Phone` · deps: F05-T1, F04-T2
  - Do: Home screen shows favourited stops with their next departures inline; reorder by drag.
  - Done when: Home lists favourites with live countdowns and drag-reorder persists.
  - Done: 2026-12-26. `rememberFavouriteStops` in `:transit:kit`, package `favourites`. Checked on an emulator with real trains and buses. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F06 — Route (line) detail
**Level 1** · **Size M**

Goal: one line end to end: its stops in order, first/last times, service alerts. Evidence: `univ/ui/routeslist` (28) and `univ/ui/routedetail`.

- [x] **F06-T1 · Route model and stop sequence** — `JVM` · deps: F02-T2
  - Do: derive ordered stop lists per route+direction from trips/calendar; headway summary (first, last, frequency at noon).
  - Done when: tests produce the correct sequence for two real routes including branch lines.
  - Done: 2026-12-26. `lineDirections` and `typicalTimetable` in `:core:common`, package `lines`, tested with C5, C8a and the interurban 632; no screen uses them until F06-T2. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F06-T2 · Route detail screen** — `Phone` · deps: F06-T1, F04-T2
  - Do: header (route, operator, direction), vertical stop list with tap-through to stop detail, "show on map".
  - Done when: the screen renders a full metro line and a full bus line.
  - Done: 2026-12-26. Checked on an emulator with EMT 27 and Cercanías C8a. There is no feed of Metro (F10), so a metro line is checked only in a test, written by hand. "Show on map" is hidden until F08. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [ ] **F06-T3 · Timetable views** — `Phone` · deps: F06-T2
  - Do: per-stop timetable table (weekday/Saturday/Sunday) from calendar data.
  - Done when: schedules match the official PDF for one spot-checked stop per mode.
  - Built on 2026-12-26, **but not done**: Cercanías and EMT match, many interurban lines do not, and Metro has no feed (F10). The feed of the interurban buses mixes the types of day ([F13](DATA_SOURCES.md)), so the app shows departures that do not exist, with a warning. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 2 — Map

#### F07 — Stops map
**Level 2** · **Size M**

Goal: all stops of a mode on one map. Evidence: `univ/ui/stopsmap` (22) plus the Zoomable library (155 classes) in the reference app; their map data comes from their own Cloud Run `/maps/*` endpoints, ours comes from cached GTFS. Map provider decision: [D4](DECISIONS.md).

- [x] **F07-T0 · Map provider spike** — `Phone` · deps: F00-T1
  - Do: time-boxed spike of MapLibre vs Google Maps vs osmdroid for stop-density rendering; write the outcome into DECISIONS.md D4.
  - Done when: D4 records a choice with a rendered screenshot of 1 000 markers.
  - Done: 2026-12-26. MapLibre with the tiles of OpenFreeMap. MapLibre and osmdroid were measured on an emulator; Google Maps was ruled out by its conditions, without running it. Details in [D4](DECISIONS.md).
- [x] **F07-T1 · Map screen** — `Phone` · deps: F07-T0, F02-T3
  - Do: `:core:map` composable: stops of the selected mode, mode filter chips, tap opens stop bottom sheet with next departures (reuse F04 kit).
  - Done when: panning Madrid shows metro stops; tapping one shows live departures.
  - Done: 2026-12-26. Checked on an emulator with Cercanías, whose stations open with real time, and EMT. There is no feed of Metro (F10), so its chip says that it is not on the map yet. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F07-T2 · Clustering and density** — `Phone` · deps: F07-T1
  - Do: cluster at low zoom, per-mode marker styling with the F01 accents; keep 60 fps at zoom 12.
  - Done when: a GPU-profiled trace shows smooth panning with all modes on.
  - Done: 2026-12-26. A Perfetto trace at zoom 12 with every mode has 90 fps on a moto g86, and 60 fps on an emulator. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F07-T3 · Map attribution and style** — `Phone` · deps: F07-T1
  - Do: provider attribution, light/dark style following the theme.
  - Done when: attribution is visible in both themes.
  - Done: 2026-12-26. Checked on an emulator in both themes, also with the text at 200 %. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F08 — Route shapes on the map
**Level 2** · **Size M**

Goal: draw a line's path with its stops. Evidence: GTFS `shapes.txt`; the reference app draws route shapes in `univ/ui/routedetail/shapes`.

- [x] **F08-T1 · Shape decoder** — `JVM` · deps: F02-T2
  - Do: parse `shapes.txt`, simplify for zoom levels, unit tests on fixtures.
  - Done when: encoded polylines decode and simplify with correct endpoints.
  - Done: 2026-12-26. `decodePolyline` and `simplifiedForZoom` in `:core:common`, tested with the real path of EMT 27. `shapes.txt` was already read since F02-T2. No screen uses them until F08-T2. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F08-T2 · Polyline rendering** — `Phone` · deps: F08-T1, F07-T1
  - Do: draw the selected route's shape per direction in the mode accent.
  - Done when: a metro line and a bus line render their true paths.
  - Done: 2026-12-26. Checked on a phone with the bus M1 of EMT, in both directions, and Cercanías C8a. There is no feed of Metro (F10), so no metro line has been drawn yet. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F08-T3 · Camera fit** — `Phone` · deps: F08-T2
  - Do: "fit route" camera bounds with padding; keep the shape when the stop is tapped.
  - Done when: opening a route from F06-T2 frames the whole line.
  - Done: 2026-12-26. Checked on an emulator with Cercanías C8a and EMT 27. A button frames the line again after the user moves the map. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F09 — My location and nearby stops
**Level 2** · **Size S**

Goal: "stops near me" — the reference app's map-centre search equivalent.

- [x] **F09-T1 · Location permission flow** — `Phone` · deps: F00-T3
  - Do: runtime permission request with rationale, graceful denial path (search by map centre instead).
  - Done when: denied permission never crashes and the UI adapts.
  - Done: 2026-12-26. A button of the map asks for the permission and goes to the user. Without it, a message offers the settings, or to go on moving the map. Checked on an emulator. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F09-T2 · Follow mode** — `Phone` · deps: F09-T1, F07-T1
  - Do: my-location layer and a follow button on the map screen.
  - Done when: the camera tracks movement and re-centres on tap.
  - Done: 2026-12-26. Checked on an emulator with a simulated walk from Sol to Calle de Sevilla. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F09-T3 · Nearby list** — `Phone` · deps: F09-T1, F04-T1
  - Do: nearest N stops per mode sorted by distance, from Home.
  - Done when: the list order matches physical reality at three test points.
  - Done: 2026-12-26. Checked on an emulator at Sol, Atocha and Chamartín. Without location, the user chooses a place on a map. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 3 — Modes

Each mode is a thin screen over the kit plus its feed ingest. Evidence: in the reference app Metro is 18 classes, Cercanías 9, bus/CRMT ~43 — the logic is shared.

#### F10 — Metro
**Level 3** · **Size M**

- [x] **F10-T1 · Metro feed ingest** — `Phone` · deps: F02-T4, DATA F10
  - Do: load the verified Metro feed (DATA_SOURCES.md row F10b) through the F02 pipeline; nightly refresh. Row F10, with the timetable, still returns 403.
  - Done when: Madrid metro network is in the cache with stations and routes.
  - Done: 2026-12-26, with lines, stations and paths, but **without times**, because nobody publishes a current timetable ([D16](DECISIONS.md)). Checked on an emulator with the real data: 13 lines and 242 stations. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F10-T2 · Metro screen** — `Phone` · deps: F10-T1, F04-T2
  - Do: Metro tab: line list with current incidents, station search, tap-through to stop detail.
  - Done when: all metro lines are listed and openable.
  - Done: 2026-12-26. It opens from the row of Metro in Home, not from a tab of its own. The list has no incidents, which are F10-T3. Checked on an emulator with the 13 lines. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [ ] **F10-T3 · Metro incidents** — `Phone` · deps: F10-T1, F16-T1
  - Do: show feed incidents as badges on lines and banners on affected stations.
  - Done when: an injected fixture incident appears and disappears with the feed.
  - **Blocked** on 2026-12-26: no open source of the incidents of Metro was found ([DATA_SOURCES.md](DATA_SOURCES.md), F10b). F16-T1, which it needs, is done since 2026-12-27: with a source, only its reader is missing.
- [ ] **F10-T4 · Real time for metro** — `Phone` · deps: F10-T1, F02-T5
  - Do: wire whichever metro real-time source F02-T1 verified (GTFS-RT or the operator's public API through a cache).
  - Done when: metro departures show delays on a live device.
  - **Blocked** on 2026-12-26: F02-T1 found no real time of Metro, and a second search found none either. There is also no timetable to compare it with ([D16](DECISIONS.md)).

#### F11 — Cercanías
**Level 3** · **Size M**

- [x] **F11-T1 · Cercanías feed ingest** — `Phone` · deps: F02-T4
  - Do: load the verified Renfe/Cercanías Madrid feed (DATA_SOURCES row F11); handle its quirks (zone data if present).
  - Done when: Cercanías stations in Chamartín, Atocha and three outer stops are in the cache.
  - Done: 2026-12-26. F02 already loaded the feed; this task checks it on an emulator with the real data: 95 stations and 13 lines. The feed has no fare zones. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F11-T2 · Cercanías screen** — `Phone` · deps: F11-T1, F04-T2
  - Do: Cercanías tab over the kit: station search, line/group list, stop detail.
  - Done when: C-1..C-10 groups list their stations with schedules.
  - Done: 2026-12-26. Like Metro, it opens from its row in Home. The 13 lines were opened on an emulator, each with its stations and its hours. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F11-T3 · Line and zone grouping** — `Phone` · deps: F11-T2
  - Do: group stations by Cercanías Madrid line, and by fare zone when the feed supports it.
  - Done when: Atocha appears under every line that serves it, and zones are hidden if the feed has none.
  - Done: 2026-12-26. Checked with the real data: Atocha is under its 9 lines. The feed has no fare zones, so the app has only the lines. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F12 — EMT bus
**Level 3** · **Size L**

Goal: the hardest mode: thousands of stops and high frequency. It has real time only if the proxy of F02-T8 is running ([D14](DECISIONS.md)); without it, it uses schedules only, and the UI says so. Evidence: EMT is the reference app's flagship (`madridTransitFunctionRtEmt`, EMT widget, four EMT screens).

- [x] **F12-T1 · EMT feed ingest** — `Phone` · deps: F02-T4
  - Do: load the verified EMT GTFS through the pipeline. Do not expand its `frequencies.txt`: every departure is already a trip (DATA_SOURCES.md row F12).
  - Done when: EMT stops and routes are cached, and a real stop lists scheduled departures labelled "scheduled".
  - Done: 2026-12-26. F02 already loaded the feed; this task checks it on an emulator with the real data: 4,923 stops and 238 lines. The stop 72 says that its times are those of the timetable. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F12-T2 · Bus stop detail polish** — `Phone` · deps: F12-T1, F04-T3
  - Do: distance-sorted stop list, stop code search, favourite-from-map.
  - Done when: searching a street shows its stops sorted by walking distance.
  - Done: 2026-12-26. In the search, for every mode. The distances are in a straight line, and the screen says so: there is no router for the way on foot (F14). The star in the map was already there since F07-T1. Checked on an emulator at Sol with "calle alcala". Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F12-T3 · Night buses (Nm)** — `Phone` · deps: F12-T1
  - Do: recognise night routes in calendar data and label them; correct "next departure" across midnight.
  - Done when: at 00:30 a night route shows correctly in tests with a clock fixture.
  - Done: 2026-12-26. The app knows the night lines by the hours of their trips, and marks them with a moon. The departures across midnight were already right, except on holidays: the feed of EMT ran two timetables at once. Tested with a clock at 00:30, and the label checked on an emulator. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F12-T4 · Real-time health (all modes)** — `Phone` · deps: F12-T1, F02-T5
  - Do: for any mode with real time (Cercanías today), monitor RT freshness; fall back to scheduled with a visible "no live data" badge after a threshold.
  - Done when: killing the RT source degrades gracefully within the threshold.
  - Done: 2026-12-26. One limit for every mode: predictions are never shown as live when they are more than 3 minutes old, also if the source does not answer. Then the banner says that there is no real time, and the times are those of the timetable. Checked on an emulator by cutting the network with a Cercanías station open. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F13 — CRTM interurban buses
**Level 3** · **Size M**

- [x] **F13-T1 · CRTM feed ingest** — `Phone` · deps: F02-T4
  - Do: load the verified CRTM interurban feed (DATA_SOURCES row F13).
  - Done when: interurban routes between Madrid and the provinces are cached.
  - Done: 2026-12-26. F02 already loaded the feed; this task checks it on an emulator with the real data: 6,696 stops and 354 lines. CRTM gives no trips for 19 of the lines, such as 223 to Alcalá. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F13-T2 · CRTM screen** — `Phone` · deps: F13-T1, F04-T2
  - Do: tab over the kit with its own accent; interurban stop search.
  - Done when: a Madrid–Alcalá route opens with schedules.
  - Done: 2026-12-26. Like Metro and Cercanías, it opens from its row in Home, not from a tab of its own. Checked on an emulator with the line 824, from the airport to Alcalá. The lines from Avenida de América to Alcalá (223, 227 and 229) are in the list, but CRTM gives no trips for them, and their screens say so. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [ ] **F13-T3 · Integration with metro fare checks** — `Phone` · deps: F13-T1, F19-T1, F19-T2
  - Do: flag which interurban trips are covered by the Abono CRTM/Metro (the reference app documents these overlaps).
  - Done when: covered routes show the pass badge linking to the fares screen.
  - It was blocked until 2026-12-27, when the fares (F19-T1) and the screen that the badge opens (F19-T2) were built.

### Level 4 — Planner

#### F14 — Multi-modal journey planner
**Level 4** · **Size XL**

Goal: A→B across metro, bus, Cercanías and (stretch) bike, with transfers and real-time awareness. Evidence: the reference app's planner is entirely server-side (`multiplanner3` Cloud Function, `multiplannerkmp` 135 classes client). Ours runs on the device over cached GTFS ([D11](DECISIONS.md)); a spike decides whether that is viable.

- [x] **F14-T1 · On-device engine spike** — `JVM` · deps: F02-T2, F06-T1
  - Do: time-boxed spike: evaluate routing-over-GTFS options (an existing JVM library, or a small hand-written RAPTOR or connection-scan algorithm). Write results into DECISIONS.md.
  - Done when: D-decision records latencies and memory for a Madrid-wide query on a mid-range device.
  - Done: 2026-12-27. The phone is enough: a hand-written RAPTOR finds the ways across Madrid in 0.2 to 1.4 seconds, with 20 MB of memory. Metro has no timetable, so its times are estimated ([D17](DECISIONS.md)). Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F14-T2 · Planner contract and UI flow** — `Phone` · deps: F03-T2, F14-T1
  - Do: origin/destination pickers (search, favourites, map pick), depart-at/arrive-by, mode preferences (walk, avoid transfers).
  - Done when: the flow produces a query against a fake engine and renders results.
  - Done: 2026-12-27. The tests use a fake engine, and the app the real one of F14-T1. A place can also be where the user is; the app never saves it. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F14-T3 · Results list** — `Phone` · deps: F14-T2
  - Do: itinerary cards: depart/arrive times, duration, transfers, mode icons per leg; walking segments in metres.
  - Done when: three known Madrid trips (Sol→Barajas, Chamberí→Alcalá, Atocha→El Escorial stub) render plausibly.
  - Done: 2026-12-27. The three trips are in the tests with example data, and the last two were also checked on an emulator with the real timetables. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F14-T4 · Leg detail** — `Phone` · deps: F14-T3, F08-T2
  - Do: per-leg detail: stop sequence, shape on map, live updates applied to the itinerary, "leave now" vs planned.
  - Done when: a delayed leg shows its updated arrival with the delay badge.
  - Done: 2026-12-27. A tap on a journey opens it. The delay, the cancelled train and the missed connection are checked only with tests: on the emulator it was after midnight, without trains. The rest was checked there with the C2 to Guadalajara. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [ ] **F14-T5 · Backend planner (NOT NEEDED)** — `Phone+Backend` · deps: F14-T3
  - Do: only if F14-T1 says on-device is not viable: a server planner (e.g. self-hosted OTP or a connections service over GTFS) with the same client contract.
  - Done when: the app switches engines by config and results match within tolerance.
  - **Not needed** on 2026-12-27: F14-T1 showed that the phone is enough ([D17](DECISIONS.md)), so its condition is not met and there is no code. `JourneyPlanner` is still the place for another engine.
- [x] **F14-T6 · Accessibility-aware routing** — `Phone` · deps: F14-T3
  - Do: step-free option where feeds flag it; minimal-walking preference.
  - Done when: the option is respected in tests and hidden when no feed supports it.
  - Done: 2026-12-27. Only Metro and Cercanías say which stations are accessible in a wheelchair, so the option uses only them. The preference to walk less was already there since F14-T2. Checked on an emulator from Quevedo, which is not accessible. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 5 — Widgets and alerts

#### F15 — Home-screen widgets (Glance)
**Level 5** · **Size L**

Goal: the reference app's four widgets: Metro, EMT bus, Cercanías, CRTM bus. Evidence: Glance 1.1.1 + WorkManager refresh; four receiver/config-activity pairs.

- [x] **F15-T1 · Widget foundation** — `Phone` · deps: F04-T2
  - Do: Glance module, shared refresh worker that writes departures into a cache the widget reads (no network or heavy work while composing the widget).
  - Done when: a debug widget renders three departures for a configured stop.
  - Done: 2026-12-27. Checked on an emulator with the real trains of Atocha: the widget, its refresh button, and the tap that opens the stop. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F15-T2 · Metro widget** — `Phone` · deps: F15-T1
  - Do: next departures for a chosen station, size variants (2×1, 4×1, 4×2).
  - Done when: the widget shows live data on a launcher and updates on the refresh cycle.
  - Done: 2026-12-27, with a change: Metro publishes no timetable and no real time ([D16](DECISIONS.md)), so its widget shows the station and its lines, and says that there are no times. The live data and the refresh cycle were checked on an emulator with the trains of the test widget of F15-T1, which has the same code. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F15-T3 · EMT widget** — `Phone` · deps: F15-T2
  - Do: same for a bus stop, with route badges.
  - Done when: verified on a launcher beside the metro widget.
  - Done: 2026-12-27. Two of them were checked on an emulator beside the Metro widget, with the times of the timetable: the proxy that gives the real time of EMT (F02-T8) is not running yet. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F15-T4 · Cercanías and CRTM widgets** — `Phone` · deps: F15-T2
  - Do: reuse the foundation for Cercanías (rail) and CRTM interurban buses.
  - Done when: both render and refresh.
  - Done: 2026-12-27. Checked on an emulator with the trains of Atocha, in real time, and with the line 824 in Alcalá. The test widget of F15-T1 is no longer needed and was removed. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F15-T5 · Widget configuration** — `Phone` · deps: F15-T2
  - Do: configuration activity with stop search (reuse F03), dark-theme support.
  - Done when: adding a widget from the launcher offers search and persists the choice.
  - Done: 2026-12-27. Checked on an emulator: the search opens when a widget is added, the stop stays after the app is installed again, and it can be changed later; also with the dark theme. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F16 — Service alerts
**Level 5** · **Size M**

Goal: disruptions from the feeds (not user reports). Evidence: `domain/entities/busemt/EmtServiceAlert*` (cause/effect/period models) in the reference app.

- [x] **F16-T1 · Alert model and matcher** — `JVM` · deps: F02-T2
  - Do: parse GTFS-RT alerts / feed incident feeds into a common model; match to routes, stops and periods.
  - Done when: unit tests cover cause/effect codes, period windows and multi-route alerts.
  - Done: 2026-12-27. Only Renfe publishes alerts without a key, so they are those of Cercanías. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F16-T2 · Alert centre** — `Phone` · deps: F16-T1
  - Do: one screen listing active alerts per mode, tap-through to the affected route/stop.
  - Done when: a fixture alert appears under the right mode and links correctly.
  - Done: 2026-12-27. It opens from Home. Only Cercanías has alerts, and the screen names the modes that have none. Checked on an emulator with the real ones: C5, C9 and the lifts of the stations. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F16-T3 · Alert badges everywhere** — `Phone` · deps: F16-T2, F04-T2, F06-T2
  - Do: badge on route lines, stop lists and planner legs when affected.
  - Done when: badges appear and disappear with the feed in an integration test.
  - Done: 2026-12-27. The test starts from the answer of a fake server. On an emulator, C5 and C9 had their badges with the real feed. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 6 — City services

#### F17 — Bike sharing: BiciMAD, Bibo, BiciBinRivas
**Level 6** · **Size L**

Goal: stations with free bikes/docks, favourites, map. Evidence: the reference app unifies three operators behind `GenericBikeStation` (see the decoded entities and `biboBikesFunction`). GBFS makes this straightforward.

- [x] **F17-T1 · BiciMAD stations** — `Phone` · deps: F02-T6
  - Do: BiciMAD GBFS through the pipeline: station list with free bikes/docks, refresh every few minutes while the screen is open.
  - Done when: station counts match the official app at check time.
  - Done: 2026-12-27. The counts were compared with the feed of BiciMAD at the same minute, not with its app. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F17-T2 · Bike map and list** — `Phone` · deps: F17-T1, F07-T1
  - Do: stations on the map with availability colouring, list mode sorted by distance.
  - Done when: a station near the test device shows plausible availability.
  - Done: 2026-12-27. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F17-T3 · Other operators** — `Phone` · deps: F17-T1, DATA F17
  - Do: add Bibo and BiciBinRivas via their verified feeds/APIs behind the same `GenericBikeStation` model. BiciBinRivas publishes no licence: get permission first, or leave it out.
  - Done when: all three operators render in one map with per-operator styling.
  - Done: 2026-12-27, with two operators. BiciBinRivas is left out, because it still publishes no licence and nobody has asked for permission. Added on 2026-12-29 by decision of the owner, still without either. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F17-T4 · Favourite stations** — `Phone` · deps: F17-T2, F05-T1
  - Do: star stations; show them on Home with availability.
  - Done when: a favourited BiciMAD station appears on Home.
  - Done: 2026-12-27. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F18 — Parking
**Level 6** · **Size M**

Goal: regulated parking map/detail. Evidence: the reference app has `ParkingStation`, `ParkingRates`, `ParkingDetail`. Data availability must be verified first (EMT/APMMP open data or their public API).

- [x] **F18-T1 · Parking data verification** — `JVM` · deps: F02-T1
  - Do: verify the parking open-data source (coverage of Madrid city, licence, format); fallback documented in DATA_SOURCES.md.
  - Done when: DATA_SOURCES row F18 is verified or a fallback is chosen.
  - Done: 2026-12-27, with a fallback. The service has 75 car parks and 43 have rates, but it refuses clients that send many requests, so the app will have a copy inside. Nothing gives the regulated zones of the streets. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F18-T2 · Parking map and list** — `Phone` · deps: F18-T1, F07-T1
  - Do: zones/precios on the map, list by district, tap for detail.
  - Done when: three real car parks render with rates.
  - Done: 2026-12-27. It has the public car parks, and not the zones of the streets, which no feed gives. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F18-T3 · Parking detail** — `Phone` · deps: F18-T2
  - Do: rates table, tariffs by day/time from the feed, directions link.
  - Done when: rates match the official signage for one checked car park.
  - Done: 2026-12-27, except for the sign, which somebody has to look at in a car park. The rates are those of the official service. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F19 — Fares and tariffs
**Level 6** · **Size M**

Goal: static, curated fare info per mode — the reference app's most text-heavy feature (its cvr tables are full of zone tables, abono rules, Bonotren, Zona Verde prices).

- [x] **F19-T1 · Fare content model** — `JVM` · deps: F00-T1
  - Do: structured fare model (ticket types, zones, prices, validity, passes) with ES/EN text; content authored in-repo as data, reviewed against official pages.
  - Done when: the model covers metro+bus integrated fares and Cercanías zones for the current year.
  - Done: 2026-12-27. It also has the prices already announced for 2027. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F19-T2 · Fares screens** — `Phone` · deps: F19-T1, F00-T3
  - Do: one screen per mode over the model; entry points from stop/route detail ("how much is this trip?").
  - Done when: a Trip between two metro zones suggests the right ticket.
  - Done: 2026-12-27. One screen, with a chip for each mode. Only Metro asks for the two stations of a trip. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F19-T3 · Official-source links** — `Phone` · deps: F19-T2
  - Do: every fare screen links to the operator's official tariff page with a "checked on <date>" stamp.
  - Done when: links resolve and the stamp renders.
  - Done: 2026-12-27. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F20 — Weather
**Level 6** · **Size S**

Goal: a small weather card on Home. Evidence: `com/bidea/weatherkmp` (72 classes). Source: one that needs no secret key, because the app has no backend to hide one. That rules out AEMET OpenData.

- [x] **F20-T1 · Weather client** — `JVM` · deps: F00-T1, DATA F20
  - Do: choose a key-free source and check its terms (Open-Meteo is a candidate), then write the client with fixtures; hourly + tomorrow summary.
  - Done when: tests parse a real recorded response.
  - Done: 2026-12-27, with Open-Meteo. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F20-T2 · Home weather card** — `Phone` · deps: F20-T1, F05-T2
  - Do: card on Home: now, next hours, tomorrow; refreshes with the app.
  - Done when: the card shows and degrades to "unavailable" offline.
  - Done: 2026-12-27. Since 2026-12-28 it is not a card in Home, but a tab of its own. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 7 — Experience

#### F21 — Onboarding and settings
**Level 7** · **Size M**

- [x] **F21-T1 · First-run onboarding** — `Phone` · deps: F00-T3
  - Do: 3–4 screens: what the app covers, attribution/licences, location rationale, notifications rationale.
  - Done when: first launch shows it once; data attribution is reachable from it.
  - Done: 2026-12-27. The app has no notifications yet, so their page says that, and that it will not ask for the permission. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F21-T2 · Settings** — `Phone` · deps: F00-T3, F22-T1
  - Do: theme, default mode, refresh behaviour on Wi-Fi/cellular, clear cache, licences screen.
  - Done when: settings persist and take effect immediately.
  - Done: 2026-12-27. They open from the gear of Home. The choice of the network is for the timetables, which are the large downloads. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F21-T3 · Feature flags screen (debug)** — `Phone` · deps: F00-T4
  - Do: debug-only screen listing flags and their state.
  - Done when: toggling a flag changes app behaviour without reinstall.
  - Done: 2026-12-27. There were no flags, so it adds two: the tab of the favourites, which is not finished, and the weather in Home. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F22 — Localisation (ES/EN)
**Level 7** · **Size S**

- [x] **F22-T1 · String resources ES/EN** — `Phone` · deps: F00-T1
  - Do: all user-visible strings in `values` and `values-en`; lint rule against hardcoded text.
  - Done when: the whole app renders in English with no missing translations.
  - Done: 2026-12-27. The texts were already in both languages; now detekt and lint fail if one is missing. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F22-T2 · Locale-aware times** — `Phone` · deps: F02-T2
  - Do: 24h clocks, relative times in the active locale, feed timezone handling.
  - Done when: tests cover both locales and a DST transition.
  - Done: 2026-12-27. Every date and time is that of Madrid, with 24 hours, in the language of the texts. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F23 — Offline resilience
**Level 7** · **Size M**

Goal: the reference app has nothing here (fully live). Ours is a differentiator: static data always available, live data degrades gracefully.

- [x] **F23-T1 · Static snapshot export/import** — `JVM` · deps: F02-T3
  - Do: serialise the static cache to a versioned snapshot; tests for migration.
  - Done when: an old snapshot migrates to the new schema.
  - Done: 2026-12-27. `FeedImporter.exportSnapshot` writes the same file as the daily job, and the import migrates an old one first ([D18](DECISIONS.md)). No screen uses the export yet.
- [x] **F23-T2 · Offline states audit** — `Phone` · deps: F04-T2, F07-T1, F12-T4
  - Do: every screen with airplane mode on: stale banner, retry, no crashes; map works from cache.
  - Done when: a manual matrix of screens × offline passes.
  - Done: 2026-12-28. The matrix is in [the results](testing/results/2026-12-28-emulator-api30.md), and `OfflineTest` repeats most of it. Two problems were found and fixed. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F23-T3 · Preload on first run** — `Phone` · deps: F23-T1, F10-T1
  - Do: after onboarding, download and import the operators' feeds in the background with progress; Wi-Fi by default, because the zips are 15–75 MB each.
  - Done when: a fresh install works offline after the preload completes.
  - Done: 2026-12-28. A card in Home has the progress. The background of the map is not part of it: it is kept as the user sees it. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

#### F24 — Accessibility pass
**Level 7** · **Size M**

- [x] **F24-T1 · TalkBack audit** — `Phone` · deps: F04-T2, F07-T1
  - Do: reading order, labels and actions on the core screens; live-region announcements for countdown updates.
  - Done when: the core flow (search → stop → favourite) is fully operable by voice.
  - Done: 2026-12-28. The flow was followed with TalkBack on an emulator, only with its keys. TalkBack says by itself how many stops a search finds, and when the first line leaves in five minutes and now. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F24-T2 · Large text and contrast** — `Phone` · deps: F01-T2
  - Do: verify 200 % font scale and contrast ratios on every screen; fix offenders.
  - Done when: screenshots at 200 % pass a contrast check on core screens.
  - Done: 2026-12-28. `AccessibilityTest` checks every screen on an emulator, in both themes. The contrast and the large text were already right; it found that the buttons of the rows were too small, and that is fixed. Details in [FEATURES_DONE.md](FEATURES_DONE.md).
- [x] **F24-T3 · Motor accessibility** — `Phone` · deps: F00-T4
  - Do: 48dp targets, no drag-only actions without an alternative, switch-access friendly flows.
  - Done when: the favourites reorder has a menu-based alternative.
  - Done: 2026-12-28. A tap on the handle of a favourite opens a menu to move it. It was tried with a finger, with TalkBack and with only a keyboard, but not with Switch Access itself. Details in [FEATURES_DONE.md](FEATURES_DONE.md).

### Level 8 — Release

#### F25 — Release readiness
**Level 8** · **Size M**

Goal: everything a store release needs that no feature covers. F25-T1 is worth doing right after F00-T4.

- [ ] **F25-T1 · Continuous integration** — `JVM` · deps: F00-T4
  - Do: run detekt, unit tests and `assembleDebug` on every push and pull request.
  - Done when: a failing test blocks the merge.
- [ ] **F25-T2 · Privacy policy and Data safety form** — `Phone` · deps: F09-T1
  - Do: write the ES/EN privacy policy, link it in the app, and prepare the Play Data safety answers (location, direct calls to operators' servers).
  - Done when: the answers match the permissions and network calls in the release build.
- [ ] **F25-T3 · Release signing** — `Phone` · deps: F00-T4
  - Do: Play App Signing with an upload key of at least 2048-bit RSA, stored outside the repo with a backup.
  - Done when: a signed release bundle builds and no key is in Git.
- [ ] **F25-T4 · Backup rules** — `Phone` · deps: F05-T1
  - Do: fill in `backup_rules.xml` and `data_extraction_rules.xml`: back up favourites and settings. The transit cache is already out of the backup ([D12](DECISIONS.md)).
  - Done when: a backup and restore keeps favourites and re-downloads the cache.
- [ ] **F25-T5 · Performance budgets** — `Phone` · deps: F04-T2, F07-T1
  - Do: set budgets for cold start, scrolling, database size and download size; add a macrobenchmark and a baseline profile.
  - Done when: the budgets are written here and measured on a mid-range phone.

### Level 9 — Other cities

#### F26 — Valencia: Metrovalencia, EMT València and interurban buses
**Level 9** · **Size L**

Goal: in Valencia, the app has the networks of Valencia, with their own names, logos, stops and timetables, as it has those of Madrid. Today only Cercanías covers it (F11), and the layers of the map offer only what has stops near (F07). The hard part is not the data: the app has one operator for each `TransportMode`, and the feeds, the snapshots, the cache, the favourites, the names, the logos and the credits all depend on it. Fares, bikes, car parks and real time of Valencia are not part of this feature.

- [ ] **F26-T1 · Verify the data of Valencia** — `JVM` · deps: F02-T1
  - Do: download the three feeds and check their dates, size, licence and quirks, as in F02-T1. Where to start, found on 2026-12-28 and **not downloaded yet**: [Metrovalencia](https://mobilitydatabase.org/feeds/gtfs/mdb-2830) (its listed dates end in December 2025), [EMT València](https://datos.gob.es/catalogo/l01462508-google-transit-lineas-paradas-horarios-de-autobuses-de-la-emt-de-valencia) (CC BY 4.0; a copy of its page says 2019) and the [interurban buses of the Generalitat](https://mobilitydatabase.org/feeds/gtfs/mdb-1870) (its listed dates end in April 2026).
  - Done when: each feed has a row in [DATA_SOURCES.md](DATA_SOURCES.md) that says if it can be used. A network without a current feed is dropped or blocked here, before any code.
- [ ] **F26-T2 · Several operators for each mode** — `Phone` · deps: F26-T1
  - Do: decide how to tell apart the networks of a mode, and write it in [DECISIONS.md](DECISIONS.md). Then change the feeds, the snapshots, the cache, the stops and the lines to use it. Migrate the favourites, the recent searches, the widgets and the links, which keep the mode today.
  - Done when: the app does the same as before in Madrid, and an update keeps the favourites and the widgets.
- [ ] **F26-T3 · Metrovalencia** — `Phone` · deps: F26-T2
  - Do: load its feed, with its name, logo, line colours and credits, also as a layer of the map.
  - Done when: with the map in Valencia, the layers offer Metrovalencia and not Metro de Madrid, and one of its stations shows its departures.
- [ ] **F26-T4 · EMT València** — `Phone` · deps: F26-T2
  - Do: the same for its buses.
  - Done when: the layers offer EMT València and not EMT Madrid, and one of its stops shows its departures.
- [ ] **F26-T5 · Interurban buses of Valencia** — `Phone` · deps: F26-T2
  - Do: the same for the interurban buses. The feed is of the whole region: decide which part to load.
  - Done when: the layers offer them, and a line from Valencia to a town near it opens with its timetable.
- [ ] **F26-T6 · The city in the rest of the app** — `Phone` · deps: F26-T3, F26-T4, F26-T5
  - Do: in Home, the search, the lists of lines and the planner, show the networks of the city of the user, and let them choose the city without the location. Download only the feeds of that city. Hide what is only of Madrid: fares, car parks and bikes.
  - Done when: a new user in Valencia searches a stop and plans a journey there, and downloads nothing that is only of Madrid.

---

## Milestones

| Milestone | Contains | What you can do with it |
|---|---|---|
| **M1 — Cercanías end to end** | F00, F01, F02 (T1–T5), F03, F04, F05, F11-T1, F11-T2, F25-T1 | Search any Cercanías station, see live departures, favourite them |
| **M2 — Real app** | + F06–F09, F10 (except T3), F11-T3, F12, F13 (except T3) | All four modes with map, route detail and night buses; EMT with schedules only |
| **M3 — Planner and home** | + F14 (except T5), F15, F16, F10-T3 | Plan a trip across modes; alerts; widgets on the home screen |
| **M4 — Complete** | + F02-T6, F13-T3, F17–F24 | Bikes, parking, fares, weather, offline, accessible, ES/EN |
| **M5 — Valencia** | + F26 | The same app in a second city |

Cercanías goes first because it has the best open data: static and real time, no key, CC BY 4.0.

Ship nothing to any store before M2, the rest of F25, and the licence review in Risks.

## Features not planned

Found in the reference app, deliberately left out (with reasons — revisit only if the reason changes):

| Feature | Why not |
|---|---|
| NFC card reading (`nfcCard/*` endpoints, `CardActivity`) | Requires an operator agreement and card-protocol access; a legal wall, not an engineering one |
| Ads (AdMob, Meta AN) and the mediation stack | Contradicts the no-data-collection rule; revisit only with a consented, non-invasive plan |
| The five data-collection SDKs (m2catalyst, Umlaut, CellRebel, Rootlake, ipinfo) | The reference report lists them as a privacy trap; we copy none of it |
| Premium/paywall (RevenueCat) | Nothing to charge for until M4; add post-launch if the app earns it |
| Book rankings, electricity prices, news | Distraction features of the reference app, off-thesis |
| User community (reports, corrections) | Needs moderation and a backend; XL and out of scope for a clone |

## Risks (data, licences and feeds)

| Risk | Impact | Mitigation |
|---|---|---|
| A feed's licence forbids redistribution or commercial use | A mode cannot ship | F02-T1 verifies **before** any screen is built; attribution built into the design system; drop or replace the mode if needed |
| No current Metro feed (the known CRTM link still returned 403 on 2026-12-25) | Metro cannot ship with schedules, only its lines and stations (row F10b) | Contact CRTM (opendata@crtm.es) early; build the other modes first |
| BiciMAD (probably) and Open-Meteo allow only non-commercial use | Ads or subscriptions would break their terms | Keep the app free and without ads; before changing that, ask EMT and find another weather source |
| Raw feeds are too big for phones (`stop_times.txt`: about 100 MB for EMT and for interurban, 272 MB for Renfe) | Slow first run, large storage use | Small prebuilt snapshots (F02-T7, [D13](DECISIONS.md)); without one, streaming import with filters and set limits (F02-T3) |
| The daily job of the snapshots stops (GitHub turns off the schedule of a public repository after 60 days without activity) | Larger downloads and slower updates | After 2 days the app uses the feeds of the operators; a failed run is red in GitHub Actions |
| EMT has no real time without a server | Weaker than rival apps on the busiest bus network | The proxy of F02-T8 ([D14](DECISIONS.md)); without it, label times as scheduled |
| Real time does not exist for a mode (none found for Metro and interurban) | No live countdowns | Scheduled fallback with an explicit "no live data" badge (F12-T4 pattern for all modes) |
| Operator changes or kills a public endpoint | Silent breakage | Run the verification script (`:tools:feeds:run`) before each data task and release; stale detection is a first-class UI state |
| Madrid-only scope traps | Reuse elsewhere is hard | Mode-agnostic kit (`:transit:kit`) and feed-per-row DATA_SOURCES make the screens reusable. A second operator of the same mode still needs code: F26-T2 |
| Planner engine choice (F14-T1) blocks M3 | Milestone slip | On-device spike is time-boxed; the fake-engine UI flow (F14-T2) proceeds in parallel |

---

*Generated from the Madrid MBC static analysis, 2026-12. Task IDs are permanent.*