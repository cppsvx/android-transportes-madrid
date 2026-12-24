# TransporteMadrid

An Android app (`com.vxmad.transport`) that reproduces the useful part of **Madrid MBC** (Madrid Metro Bus Cercanías, `com.greenlionsoft.free.madrid`): real-time departures for Metro, Cercanías, EMT bus and interurban buses, a journey planner, stop maps, favourites, home-screen widgets, and city services (bike sharing, parking, fares, weather). Open data first: GTFS/GBFS feeds from the operators and open-data portals, not scraped private APIs.

Status: **not started.** The repo is the Android Studio Compose template (single `:app` module). The [roadmap](docs/ROADMAP.md) breaks the app into **24 features (F00–F24) and 86 tasks**, ordered from the most basic (project modules + a data pipeline) to the most complex (the journey planner). Nothing is built yet.

The full analysis of the reference app — architecture, endpoints, feature evidence — is in [docs/analysis/MadridMBC-analysis/Report.md](docs/analysis/MadridMBC-analysis/Report.md). The blueprint table in its §12 is the origin of this roadmap.

## Contents

- [What it will do](#what-it-will-do)
- [Planned modules](#planned-modules)
- [How to take a task](#how-to-take-a-task)
- [Data sources](#data-sources)
- [Documentation](#documentation)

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

Deliberately **not planned** (see [roadmap §Not planned](docs/ROADMAP.md#features-not-planned)): NFC card reading (needs an operator agreement), ads and the five data-collection SDKs the reference app ships, premium paywall, book rankings, electricity prices.

## Planned modules

The reference app keeps its feature logic in shared Kotlin Multiplatform modules (`com.boira.univ` is a generic transit UI kit: stop times, favourites, routes list, stops map). We adopt the same decomposition from day one, but as plain Android modules — the KMP split is a later decision ([DECISIONS D1](docs/DECISIONS.md#d1--native-android-with-compose-not-yet-kotlin-multiplatform--2026-12)), not a starting constraint.

| Module | What it holds | First built by |
|---|---|---|
| `:app` | Phone screens, DI wiring, navigation graph | F00-T1 |
| `:core:common` | Shared models, result types, logging | F00-T1 |
| `:core:data` | Room cache, repositories, update scheduling, favourites | F00-T1, F02 |
| `:core:network` | HTTP clients: GTFS, GTFS-RT, GBFS, weather | F02 |
| `:core:designsystem` | Theme tokens, type scale, component kit | F01 |
| `:core:map` | Map composable and its layers (stops, shapes, my-location) | F07 |
| `:transit:kit` | The reusable UI: departures list, routes list, stop detail, stop map — parameterised by mode | F04 |
| `:feature:metro`, `:feature:cercanias`, `:feature:bus`, `:feature:planner`, `:feature:bikes`, `:feature:city`, `:feature:widgets` | One feature per module, each consuming `:transit:kit` | F10+ |

Rule of thumb from the reference app: the mode-specific code stays thin (Metro 18 classes, Cercanías 9); everything shared lives in the kit. Keep it that way or the bus feature becomes a copy-paste of the metro one.

## How to take a task

Any model (or human) can implement one task by asking for its ID, e.g. *"Implement F04-T2 from docs/ROADMAP.md"*.

1. **Read the feature block first** (goal, evidence, notes), then the task. Tasks are listed in dependency order: a task never depends on a later one.
2. Take the first unchecked task whose `deps` are all checked.
3. **One task = one branch = one commit series.** Do only that task.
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

Every data feature starts from a feed, and **licence terms matter more than format**. The catalogue of feeds, their licences and what is still unverified lives in [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md). Before implementing any task that touches data (F02, F10–F14, F17, F18, F20), read its row there.

| Transport | Feed | Status |
|---|---|---|
| EMT bus | GTFS + GTFS-RT (open data portal) | verify licence — task F02-T1 |
| Metro de Madrid | GTFS (open data) / static timetables | verify — task F10-T1 |
| Cercanías (Renfe) | GTFS (datos.gob.es / Renfe open data) | verify — task F11-T1 |
| CRTM interurban buses | GTFS (CRTM open data) | verify — task F13-T1 |
| BiciMAD | GBFS (official, open) | verify — task F17-T1 |
| Bibo / BiciBinRivas | GBFS or public API | verify — task F17-T3 |

If a feed turns out to be unusable (no real time, licence too restrictive, dead endpoint), the fallback is a small backend proxy — the reference app's whole backend is a handful of Google Cloud Functions (`multiplanner3`, `madridTransitFunctionRtEmt`, …) over the same public data. See [roadmap §Risks](docs/ROADMAP.md#risks-data-licences-and-feeds).

## Documentation

| Document | What is in it |
|---|---|
| [Roadmap](docs/ROADMAP.md) | Feature catalogue, task cards with deps and "Done when", rules for every task, milestones, risks |
| [Data sources](docs/DATA_SOURCES.md) | Every feed, licence, endpoint, update cadence, and what to verify first |
| [Decisions](docs/DECISIONS.md) | Technical choices already taken (or deliberately deferred) and why |
| [Finished features](docs/FEATURES_DONE.md) | Created as tasks complete: what was built and how it was checked |
| [Reference analysis](docs/analysis/MadridMBC-analysis/Report.md) | The static analysis of Madrid MBC this roadmap is derived from |
| [Reference fact sheet](docs/analysis/MadridMBC-analysis/00-facts.md) | Measured numbers behind the analysis (DEX census, markers, endpoints) |

Features and tasks have fixed IDs, such as F04 and F04-T2. The code, the commits and the documents use them, so an ID never changes.