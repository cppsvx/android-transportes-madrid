# TransporteMadrid

An Android app (`com.vxmad.transport`) that reproduces the useful part of **Madrid MBC** (Madrid Metro Bus Cercanías, `com.greenlionsoft.free.madrid`): real-time departures for Metro, Cercanías, EMT bus and interurban buses, a journey planner, stop maps, favourites, home-screen widgets, and city services (bike sharing, parking, fares, weather). Open data first: GTFS/GBFS feeds from the operators and open-data portals, not scraped private APIs. It runs on the phone ([D11](docs/DECISIONS.md)); a daily GitHub Actions job prepares smaller copies of the timetables ([D13](docs/DECISIONS.md)). Live times depend on each operator's open data: Cercanías has them, and EMT needs a small proxy that keeps its key ([D14](docs/DECISIONS.md)), which is built but not running yet.

Status: **project skeleton (F00), design system (F01), stop search (F03), stop detail (F04), favourites (F05), stops map (F07), route shapes (F08), nearby stops (F09), Cercanías (F11), EMT bus (F12), journey planner (F14), home-screen widgets (F15), service alerts (F16), bike sharing (F17), parking (F18), fares (F19), weather (F20), onboarding and settings (F21), localisation (F22), offline resilience (F23) and accessibility (F24) finished; 82 of 99 tasks done.** The app is in Spanish and in English. The first time it explains what it covers and where its data comes from, and then downloads the timetables with Wi-Fi, so that it works without a connection. In its settings the user chooses the theme, their preferred transport and whether to download the timetables with mobile data, and can delete what was downloaded. It opens with six tabs: Home searches for stops by their name or number, with the nearest ones first if the user gives their location, finds the nearest ones, lists the service alerts of Cercanías, and lists the four transport modes and when their timetables were updated; Map shows the stops of every mode, in groups when they are close together, and a tap on one opens its next departures, and it can follow the user; Planner finds journeys between two places across all the modes, on the phone and without a server ([D17](docs/DECISIONS.md)), and follows each one with the real time that there is, and it can use only the stations that are accessible in a wheelchair; Favourites shows the starred stops with their next departures, in the order that the user chooses, and the starred bike stations; Weather has the forecast for the town of the user, or for Madrid; Settings has the settings. Each stop shows its lines and its next departures, with the real time of Cercanías, and each line shows its directions, its hours, its stops in order, the timetable of each stop and its path on a map. A badge marks the lines and the stops with service alerts. Four widgets, one for each mode, show the next departures from a stop on the home screen of the phone; the one of Metro shows only the lines of its station. The data pipeline (F02) is in progress: the app downloads the timetables of Cercanías, EMT and the interurban buses, keeps them on the phone and updates them by itself. Of Metro it has the lines, the stations and the paths, but no times, because nobody publishes a current timetable ([D16](docs/DECISIONS.md)); its row in Home, like those of Cercanías and the interurban buses, opens the list of its lines, with a search of its stations. Cercanías also lists its stations under each line. Home also opens the stations of BiciMAD, of Bibo, in Boadilla del Monte, and of BiciBinRivas, with the bikes and the docks that they have now, on a map or in a list with the nearest ones first. It also opens the public car parks of the city, with their hours, their prices and the free spaces of those that publish them, and the fares of the four modes, which are inside the app, with links to the official pages; for a trip of Metro it says which tickets are valid. The [roadmap](docs/ROADMAP.md) breaks the app into **27 features (F00–F26) and 99 tasks**, grouped by level from the foundations (project modules + a data pipeline) to release readiness and other cities. One of those tasks, the server planner, is not needed, because the phone is enough. The first milestone is Cercanías end to end.

What we learned from the reference app is summarised in [docs/REFERENCE_FINDINGS.md](docs/REFERENCE_FINDINGS.md). The full analysis stays on the author's machine in `docs/analysis/`, which Git ignores.

## Contents

- [Pending](#pending)
- [What it will do](#what-it-will-do)
- [Modules](#modules)
- [Build and run](#build-and-run)
- [How to take a task](#how-to-take-a-task)
- [Data sources](#data-sources)
- [Documentation](#documentation)

## Pending

What is left of the work already started. The tasks that nobody has started are in the [roadmap](docs/ROADMAP.md#open-tasks).

**To finish F02-T8 (EMT real time).** The code is ready; without these steps EMT has only its timetable.

- [ ] Register an app in [MobilityLabs](https://mobilitylabs.emtmadrid.es) to get a key. Never write it in the repository. On 2026-12-28 EMT rejected the login with the key in `secrets.properties` (HTTP 405, code 84, the same as with an invented key). Its pass key has 123 hexadecimal characters, an odd number, so it is probably cut: copy it again.
- [ ] Ask EMT (mobilitylabs@emtmadrid.es) if its terms allow a public proxy.
- [ ] Run the proxy on a computer with the real key, and `RealTimeEmtTest` on a phone ([steps](server/emt-proxy/README.md#run-it-on-a-computer)). Look at what EMT answers for a stop without buses, and at whether its lines and destinations are those of the timetable.
- [ ] Choose where to run the container, with HTTPS and only one instance. The image was built on 2026-12-28: it starts, and it reaches EMT.
- [ ] Write the address of the proxy in `emtProxyUrl`, in `gradle.properties`, and tick the task.

**To finish F06-T3 (timetable of a stop).** The screen is ready, and Cercanías and EMT match the official timetables.

- [ ] Interurban buses: the feed of CRTM mixes weekdays, Saturdays and Sundays ([F13](docs/DATA_SOURCES.md)), so the app shows departures that do not exist. They stay in the app, with a warning, until it is fixed. Tell CRTM (opendata@crtm.es).
- [ ] Metro: compare it when there is a timetable (F10).

**To check in tasks that are done.**

- [ ] F02-T5: run `RealTimeRenfeTest` in the daytime. It was only run after midnight, with few trains and none cancelled or added.
- [ ] F04-T2: open a Cercanías station in the daytime, and compare a late train with what Renfe says. It was only opened at night, with real time but without trains.
- [ ] F14-T4: open a journey with a late Cercanías train in the daytime, and compare its delay with the one of its station. It was only opened at night, without trains.
- [ ] F18-T3: compare the rates of a car park with the sign at its entrance.
- [ ] F02-T7: look at the second run of the workflow "Snapshots", which is the first one that replaces published files.


**Waiting for others.**

- [ ] Metro (F10): ask CRTM (opendata@crtm.es) for a current timetable. The known link returns 403, so the app has only the lines and stations. Ask also for the incidents (F10-T3) and the real time (F10-T4), which have no open source.
- [ ] Interurban buses (F13): tell CRTM (opendata@crtm.es) that its feed has no trips for 19 lines, such as 223 to Alcalá.
- [ ] BiciMAD (F17): ask EMT which of its two licences is right.
- [ ] BiciBinRivas (F17): ask the operator or the Rivas council for permission, because its data has no licence. The app uses it since 2026-12-29, by decision of its owner: do this before publishing the app.

## What it will do

| Area | Planned | Roadmap level |
|---|---|---|
| Transit core | Stop/station search, live departures (scheduled + real time merged), route detail, favourites | 1 |
| Map | Stops map with clustering, route shapes drawn on the map, nearby stops | 2 |
| Modes | Metro, Cercanías, EMT bus, CRTM interurban buses — one shared "transit kit" UI | 3 |
| Planner | Multi-modal journey planner (metro + bus + train in one trip) | 4 |
| Widgets | Four Glance home-screen widgets (Metro, EMT, CRTM, Cercanías) | 5 |
| Alerts | Service disruptions from the feeds, per-line badges | 5 |
| City services | BiciMAD + Bibo + BiciBinRivas bikes, parking, fare/tariff info, weather | 6 |
| Experience | Onboarding, settings, ES/EN, offline snapshot of static data, accessibility | 7 |
| Release | CI, privacy policy, signing, backup rules, performance budgets | 8 |
| Other cities | Valencia: Metrovalencia, EMT València and interurban buses | 9 |

Deliberately **not planned** (see [roadmap §Not planned](docs/ROADMAP.md#features-not-planned)): NFC card reading (needs an operator agreement), ads and the five data-collection SDKs the reference app ships, premium paywall, book rankings, electricity prices.

## Modules

The reference app keeps its feature logic in shared Kotlin Multiplatform modules (`com.boira.univ` is a generic transit UI kit: stop times, favourites, routes list, stops map). We adopt the same decomposition from day one, but as plain Android modules (`:core:common`, `:core:feeds` and `:core:network` are pure Kotlin/JVM) — the KMP split is a later decision ([DECISIONS D1](docs/DECISIONS.md#d1--native-android-with-compose-not-yet-kotlin-multiplatform--2026-12)), not a starting constraint.

F00-T1 created every module except `:core:feeds` and those of `:server` and `:tools`; the last column is the feature that fills it.

| Module | What it holds | Filled by |
|---|---|---|
| `:app` | Phone screens, DI wiring, navigation graph | F00-T1 |
| `:core:common` | Shared models, result types, logging | F00-T1 |
| `:core:data` | Room cache, repositories, update scheduling, favourites | F02 |
| `:core:feeds` | The timetable feeds, and how GTFS becomes the rows of the cache; shared with `:tools:snapshots` | F02 |
| `:core:network` | HTTP clients: GTFS, GTFS-RT, GBFS, the network of Metro, car parks, weather | F02 |
| `:core:designsystem` | Theme tokens, type scale, component kit | F01 |
| `:core:map` | Map composable and its layers (stops, shapes, my-location) | F07 |
| `:transit:kit` | The reusable UI: departures list, routes list, stop detail, stop map — parameterised by mode | F04 |
| `:feature:metro`, `:feature:cercanias`, `:feature:bus`, `:feature:planner`, `:feature:bikes`, `:feature:city`, `:feature:widgets` | One feature per module, each consuming `:transit:kit` | F10+ |
| `:server:emt-proxy` | [Small service](server/emt-proxy/README.md) that keeps the EMT key and gives the app its real time; not part of the app | F02-T8 |
| `:tools:detekt-rules` | The rules of this project for detekt, such as the one against hardcoded texts; not part of the app | F22-T1 |
| `:tools:feeds` | Program for developers that checks the feeds; not part of the app | F02-T1 |
| `:tools:snapshots` | Program for the daily job that prepares the timetables; not part of the app | F02-T7 |

Rule of thumb from the reference app: the mode-specific code stays thin (Metro 18 classes, Cercanías 9); everything shared lives in the kit. Keep it that way or the bus feature becomes a copy-paste of the metro one.

## Build and run

Built with AGP 9.5.3, Kotlin 2.5.0 and the Gradle wrapper (9.6.0), whose daemon runs on JDK 25. The app needs Android 8.0 (API 26) or later and compiles against API 37.1.

| Command | What it does |
|---|---|
| `./gradlew assembleDebug` | Builds the debug APK |
| `./gradlew detekt testDebugUnitTest` | Static analysis and unit tests |
| `./gradlew :app:lintDebug` | Android lint of all the modules, with the missing translations. The first time it takes some minutes |
| `./gradlew :app:connectedDebugAndroidTest` | Navigation tests; needs a phone or emulator |
| `./gradlew :core:data:connectedDebugAndroidTest` | Imports the real feeds and the published snapshots, and checks the time, memory and size limits; needs a phone and about 120 MB of data. |
| `./gradlew :tools:feeds:run` | Checks the real feeds and updates [DATA_SOURCES.md](docs/DATA_SOURCES.md); needs the network |
| `./gradlew :tools:feeds:carParks` | Renews the copy of the car parks and their rates that goes inside the app; needs the network |
| `./gradlew :tools:feeds:towns` | Renews the list of the towns of Spain that goes inside the app, for the weather; needs the network |
| `./gradlew :tools:snapshots:run` | Makes the timetable snapshots in `tools/snapshots/build/snapshots`, without publishing them; needs the network |

The app needs no API keys yet. When it needs one, it goes in `secrets.properties`, which Git ignores; see [secrets.properties.example](secrets.properties.example). Versioning, the secret check and other build details are in the F00 card of [FEATURES_DONE.md](docs/FEATURES_DONE.md).

## How to take a task

Any model (or human) can implement one task by asking for its ID, e.g. *"Implement F04-T2 from docs/ROADMAP.md"*.

1. **Read the feature block first** (goal, evidence, notes), then the task.
2. Pick a task from the current milestone whose `deps` are all checked. `deps` decide the order, not the position in the file.
3. **Work directly on `main`; do not create a branch per task or feature.** Do only that task, and start each commit message with its ID (`F04-T2 · Departures list UI`).
4. Meet the task's "Done when" line **and** the [rules for every task](docs/ROADMAP.md#rules-for-every-task) (build passes, no dead buttons, unit tests for pure logic, ES+EN strings, error states).
5. In the same change, tick the task in `docs/ROADMAP.md` and record what was built and how it was checked in `docs/FEATURES_DONE.md`.

Feature and task IDs never change: code, commits and documents refer to them.

Task card format (see [ROADMAP](docs/ROADMAP.md) for the full catalogue):

```
- [ ] **F04-T2 · Departures list UI** — `Phone` · deps: F04-T1, F05-T1, F01-T3
  - Do: what to build.
  - Done when: observable result that proves it works.
```

## Data sources

Every data feature starts from a feed, and **licence terms matter more than format**. The catalogue of feeds, their licences and their problems lives in [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md). Before implementing any task that touches data (F02, F10–F14, F17, F18, F20), read its row there.

| Transport | Feed | Status |
|---|---|---|
| EMT bus | GTFS; real time through a keyed API | static works; real time only through our proxy (needs a personal key) |
| Metro de Madrid | ArcGIS (CRTM) | lines, stations and paths work, **without times**: the known link of the GTFS returns 403 |
| Cercanías (Renfe) | GTFS + GTFS-RT | both work, no key |
| CRTM interurban buses | GTFS (CRTM) | static works; no real time found |
| BiciMAD | GBFS | works, no key; probably only for non-commercial use |
| Bibo (Boadilla) | GBFS | works, no key |
| BiciBinRivas | GBFS | works, but **has no licence**: ask for permission before publishing the app |
| Car parks (city council) | SOAP | free spaces, no key; it refuses who asks too much, so the rates are a copy inside the app |

Checked on 2026-12-25 with `./gradlew :tools:feeds:run`. The car parks were checked on 2026-12-27. Weather is in the catalogue too.

If a feed turns out to be unusable (no real time, licence too restrictive, dead endpoint), the app shows schedules only, or leaves that mode out. See [roadmap §Risks](docs/ROADMAP.md#risks-data-licences-and-feeds).

## Documentation

| Document | What is in it |
|---|---|
| [Roadmap](docs/ROADMAP.md) | Feature catalogue, task cards with deps and "Done when", rules for every task, milestones, risks |
| [Data sources](docs/DATA_SOURCES.md) | Every feed, licence, endpoint, update cadence, and what to verify first |
| [Decisions](docs/DECISIONS.md) | Technical choices already taken (or deliberately deferred) and why |
| [Finished features](docs/FEATURES_DONE.md) | What was built and how to check it, one card per finished feature |
| [Code review guide](docs/review/CODE_REVIEW.md) | How to review a task or feature: steps, commands, checklists, known issues and the review log |
| [Reference findings](docs/REFERENCE_FINDINGS.md) | What we took from the analysis of Madrid MBC, and what we avoid |

Features and tasks have fixed IDs, such as F04 and F04-T2. The code, the commits and the documents use them, so an ID never changes.