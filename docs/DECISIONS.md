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

## D4 · MapLibre with the tiles of OpenFreeMap — 2026-12-26

**Context.** The reference app uses Google Maps (76+65 classes, no local engine; its map *data* comes from their own Cloud Run). Candidates for us: MapLibre, Google Maps SDK and osmdroid. The spike [F07-T0](ROADMAP.md#f07--stops-map) drew 1,000 markers over Madrid and moved the map in a circle for 10 seconds.

**Chosen.** MapLibre Native 13.8 (`android-sdk-vulkan-opengl`), with the map of [OpenFreeMap](https://openfreemap.org), which comes from OpenStreetMap.

- **No key, account or limit of requests**, and commercial use is allowed. Nothing secret goes in the APK ([D11](#d11--phone-only-no-backend-at-first--2026-12-24)).
- **The markers are layers of the map**, drawn by the graphics card, with clustering included. They cost almost nothing: see the table.
- **The artifact with both Vulkan and OpenGL.** It uses Vulkan, and OpenGL on phones without it. The one with only Vulkan asks Play to hide the app from those phones, against [D7](#d7--minsdk-26--2026-12).

**Ruled out.**

- **Google Maps:** needs a key, a project with billing enabled and Google's services, and its SDK collects data from the phone (IP address, a pseudonymous identifier, how the map is used), against [D6](#d6--no-analytics-no-crash-reporting-no-ads--2026-12). For those reasons it was not run: there are no measurements of it.
- **osmdroid:** it moved well, but its repository has been archived since 2024-11-20, its map is made of images (no dark style, blurry between zoom levels), and the tile server of OpenStreetMap forbids offline use.

**Measured** on 2026-12-26 on an Android 16 emulator (NVIDIA RTX 4070), with a debug build. The first runs, just after starting the emulator, were slower (9 frames per second for MapLibre with OpenGL, 46 for osmdroid) and are not in the table; the rest are one run each. **Not measured on a phone:** none was connected.

| Engine | Markers | Frames per second | Median | 95 % below |
|---|--:|--:|--:|--:|
| MapLibre, Vulkan and OpenGL (it used Vulkan) | 0 | 57 | 15.8 ms | 33.3 ms |
| MapLibre, Vulkan and OpenGL (it used Vulkan) | 1,000 | 55 | 16.2 ms | 34.6 ms |
| MapLibre, only OpenGL | 0 | 15 | 64.0 ms | 77.6 ms |
| MapLibre, only OpenGL | 1,000 | 14 | 72.2 ms | 90.0 ms |
| osmdroid | 1,000 | 55 | 16.7 ms | 33.3 ms |

The frames of MapLibre are those of its own thread, and those of osmdroid are of the main thread, where it draws. OpenGL is slow in the emulator even without markers, so the emulator's translation of OpenGL is probably the reason, but only a phone without Vulkan can tell.

![1,000 markers over Madrid, with MapLibre](images/F07-T0-maplibre-1000-markers.png)

**Trade-off.**

- **Size:** the two native libraries take about 24 MB per processor type, before compression. With an app bundle, each phone gets only its own.
- **OpenFreeMap gives no guarantees** and can stop. The style is one address, so the provider can be changed without touching the rest, and the stops must be visible even without the background map.
- **Privacy:** OpenFreeMap receives the IP address and which part of the map is seen. It says that it has no accounts and no cookies. The privacy policy (F25) must mention it.
- **Permissions:** the library adds the location and Wi-Fi state ones to the manifest. The app removes them; F09 decides about location.

## D5 · Journey planner: on-device first, backend only if the spike fails — RESOLVED 2026-12-27 by D17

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

## D9 · Prebuilt static snapshots instead of raw GTFS on the phone — DEFERRED 2026-12-24 by D11, taken up again 2026-12-26 by D13

**Context.** The feeds are large once unzipped: `stop_times.txt` is about 100 MB for EMT, 107 MB for interurban buses and 272 MB for Renfe (national). See [DATA_SOURCES.md](DATA_SOURCES.md).

**Proposal.** A scheduled CI job downloads and filters the feeds, then publishes one small versioned SQLite file per mode. The app downloads those files. Built in [F02-T7](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh).

**Trade-off.** We must run and monitor a publishing job, and CRTM's licence conditions apply to what we redistribute. In return the app gets a fast first run, less storage and battery use, and most of F23.

**Until then.** The app parses filtered GTFS on the device, and F02-T3 must prove that is fast enough on a mid-range phone.

## D10 · Small proxy for EMT real time — DEFERRED 2026-12-24 by D11, taken up again 2026-12-26 by D14

**Context.** EMT real time needs a personal key that must be kept confidential. A key inside an APK can be extracted, and our own rules forbid shipping one.

**Proposal.** A small service holds the key, caches arrivals for a few seconds and rate-limits callers. Built in [F02-T8](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh). It covers EMT only; Renfe and BiciMAD need no key.

**Trade-off.** We operate a server, and it must not log anything that identifies a user.

**Until then.** EMT ships with schedules only. Letting each user enter their own EMT key is a possible later addition; it needs no server.

## D11 · Phone only, no backend at first — 2026-12-24

**Context.** D9, D10 and the server planner in D5 each need something we would have to run and monitor.

**Chosen.** The first versions run only on the phone. The app downloads open data straight from the operators, and parses, stores and searches it on the device.

**What this means.**

- F02-T7, F02-T8 and F14-T5 are deferred.
- Cercanías has real time (no key needed). EMT has schedules only.
- Large feeds are streamed and filtered on the device, never loaded whole into memory.
- Any source that needs a secret key is out, including AEMET for weather (F20).
- If the F14-T1 spike shows that on-device planning is not viable, F14 waits. It does not bring in a server.

**Revisit when** on-device import misses the F02-T3 limits, or EMT real time becomes a must-have.

## D12 · How timetables are stored on the phone, and the limits of the import — 2026-12-25

**Context.** F02-T3 imports the raw feeds on the phone (D11). As they come, EMT alone has 2.2 million stop times.

**Limits**, set before building it. For each feed, on a mid-range phone, without counting the download: at most **60 seconds** and **128 MB** of Java memory in use. For Renfe and EMT together, a database of at most **60 MB**.

**Chosen.**

- **Patterns instead of stop times.** Most trips repeat the stops and the running times of another one. Each different sequence is stored once, with times relative to the start of the trip, and a trip is a pattern plus a start time. In the feeds of 2026-12-25, EMT goes from 2,219,132 rows to 239,652, interurban from 1,430,139 to 121,352 and Renfe in Madrid from 501,221 to 2,900.
- **Snapshots.** Each import writes its rows under a new snapshot number, in batches. One small transaction makes it the current one, and only then are the old rows deleted. A failed or interrupted import changes nothing that the app reads.
- **A bad feed does not replace a good one.** The import is rejected if the feed has no trips, does not cover today, or more than 1 % of its rows are malformed.
- **A file of its own.** The cache is `transit.db`, in the folder that Android does not back up, because it can be downloaded again. Favourites and settings (F05, F21) must go in another file.

**Measured** on 2026-12-25 on a moto g86 5G, with a debug build (`RealFeedsImportTest`):

| Feed | Import | Java memory | Database so far |
|---|--:|--:|--:|
| Renfe | 13 s | 49 MB | 3 MB |
| EMT | 27 s | 44 MB | 20 MB |
| Interurban | 43 s | 42 MB | 40 MB |

The limits are met, so D9 stays deferred. While a feed is replaced, its old and new rows are both there, so the database needs more space for a moment.

## D13 · Prebuilt snapshots, with the operators as the fallback — 2026-12-26

**Supersedes** the deferral of D9 in D11 and D12. The rest of D11 stays: no server of ours, no keys, and F02-T8 and F14-T5 are still deferred.

**Context.** The import on the phone meets its limits, but each update downloads up to 74 MB and works for up to 43 seconds. Already converted, the three feeds go from about 110 MB to less than 9 MB.

**Chosen.**

- **A daily job in GitHub Actions** (`.github/workflows/snapshots.yml`) runs `:tools:snapshots`, and uploads the result to the release `snapshots-v1` of this repository. There is nothing to host or pay, and no key.
- **Two files per mode.** The snapshot is a SQLite file compressed with gzip, and its name has part of its checksum. The manifest is a small JSON with the name, the SHA-256, the dates it covers, the source, the attribution and the licence.
- **The same code on both sides.** `:core:feeds` turns GTFS into rows, with the checks of D12, for the phone and for the job. The app copies the rows into its cache as one more import, so a failed one changes nothing.
- **The operators are the fallback.** The app imports the raw feed, as before, if the snapshot is missing, has a bad checksum, does not cover today, or was last checked more than 2 days ago. If the job stops one day, the app still works.
- **One release per format.** Changing the tables needs a new `SNAPSHOT_FORMAT` and a new release name, so that installed apps keep theirs.

**Trade-off.** We redistribute the data, so each manifest has the attribution and the licence, and says that the data was processed. The checksum finds damaged files; it does not protect against somebody who can change the repository, because the manifest is in the same place.

**Measured** on 2026-12-26 on the moto g86 5G, with a debug build (`RealSnapshotsImportTest`, with the files copied to the phone, so without the network):

| Feed | Raw download | Snapshot | Raw import | Snapshot import |
|---|--:|--:|--:|--:|
| Renfe | 15.6 MB | 0.5 MB | 13 s | 1.8 s |
| EMT | 20.9 MB | 4.2 MB | 27 s | 6.1 s |
| Interurban | 74 MB | 4.0 MB | 43 s | 3.9 s |

Renfe was then only Madrid. With the 15 networks of the country (F11, measured on 2026-12-28 on the same phone), its snapshot has 2.0 MB and its import takes 3.6 s. The raw import on the phone, which is the fallback, takes 23 s with 53 MB of Java memory, and leaves a database of 11 MB (29 MB with EMT), so the limits of D12 are still met.

## D14 · A proxy for EMT real time, which the app can do without — 2026-12-26

**Supersedes** the deferral of D10 in D11 and D13. F14-T5 (server planner) is still deferred.

**Context.** EMT is the busiest network, and its real time needs a personal key that must stay secret.

**Chosen.**

- **A small program, `:server:emt-proxy`**, in Kotlin like the rest, with the HTTP server of the JDK and no framework. It is a container for any platform, so the choice of the platform stays open.
- **It does one thing:** the next buses at a stop. It is not a way to the rest of the API of EMT. The answer has the attribution, as [DATA_SOURCES.md](DATA_SOURCES.md) asks.
- **The key is only in environment variables** of the server. The APK has the address of the proxy (`emtProxyUrl` in `gradle.properties`), which is public.
- **Limits.** An answer is kept for 15 seconds, a caller can make 60 requests a minute, and there is a maximum of calls to EMT per day, below the one of the account.
- **Private.** It logs neither who asks nor for which stop. The address of the caller is in memory for a minute, only to count.
- **The app does not need it.** Without an address, or if the proxy fails, EMT shows its timetable, as before.

**Trade-off.** The proxy has no login, so anybody who finds its address can use it. The limits keep that from being serious, and a secret in the APK would not prevent it. The cache and the limits are in memory, so there must be only one instance.

**To confirm with EMT.** Its terms ask to keep the key confidential and for exclusive use, and allow the data to be passed on. We take that to permit a proxy; ask mobilitylabs@emtmadrid.es before opening it to the public.

## D15 · Location from Android, without the services of Google — 2026-12-26

**Completes** D4, which left the location permissions for F09.

**Context.** F09 needs to know where the user is. The usual way is the fused provider of Google Play services.

**Chosen.**

- **The `LocationManager` of Android**, through AndroidX. From Android 12 on it has a fused provider of its own; before, the app listens to the network and the GPS and keeps the best.
- **The precise and the approximate permissions**, never the one for the background. The user can give only the approximate one, or none, and everything else works.
- **Only while a screen that needs it is visible.** The location is not saved, sent or logged ([D6](#d6--no-analytics-no-crash-reporting-no-ads--2026-12)).

**Ruled out.** Google Play services: one more library that collects data, and it does not work on phones without Google.

**Trade-off.** Before Android 12, the first location can take longer indoors. And on phones with Google, the fused provider of Android is usually the one of Google: the app adds nothing of theirs, but it does not choose who finds the location.

## D16 · Metro without times — 2026-12-26

**Context.** F10 needs a timetable of Metro, and nobody publishes a current one that the app may use ([DATA_SOURCES.md](DATA_SOURCES.md), F10). CRTM does publish the network: lines, stations and paths (F10b).

**Chosen.**

- **The app has the network, and says that there are no times.** It is enough for the search, the map, the nearby stops and the lines. A stop of Metro never says "no departures", because that would be false.
- **No invented times**, not even average intervals.
- **It is read directly from the service of CRTM**, once a day, and not from a snapshot (D13). It is small, and there is nothing to prepare.
- **The same tables as the other modes.** Each direction of a line is a trip without times, in a service that never runs. So the screens of the kit need nothing special, and a real timetable can take its place without changing them.

**Ruled out.** The expired GTFS of Mobility Database, whose times are old. The private API of the app of Metro, which has no licence for others.

**When there is a timetable:** give `TransitFeed.METRO` its address and `hasTimetable = true`, and add it to `SnapshotBuilder`. The identifiers of the stations may change, and with them the favourites.

## D17 · The planner runs on the phone, and estimates Metro — 2026-12-27

**Resolves** D5. **Supersedes** the "no invented times" of D16, only inside the planner.

**Context.** F14-T1 had to find out if a phone can look for journeys in all the timetables of Madrid: 11,947 stops and 174,129 trips.

**Chosen.**

- **RAPTOR, written by hand**, in `:core:common`, package `planner`. It goes by rounds, and each one is one more ride, so it knows the fastest way for each number of changes. Our cache already has the patterns that it needs (D12).
- **Everything in memory.** `PlannerTimetableLoader` (`:core:data`) reads the timetables once, into arrays, and keeps them while Android has memory for them. Each search takes only the trips of its hours.
- **To arrive before a time**, the same search runs with the time going backwards.
- **Metro has estimated times.** Without Metro, a planner for Madrid is useless. A ride takes 35 seconds per station plus the distance at 45 km/h, and the wait is always 4 minutes. The planner has to say that these times are approximate. The rest of the app still shows no times of Metro.
- **Metro opens from 6:00 to 1:30** every day. The app does not know the few holidays with other hours.
- **Trips that are too fast are left out.** 927 trips of the interurban feed go faster than 120 km/h, such as some of line 664, which get from Moncloa to El Escorial in no time. They would win every search.

**Measured** on 2026-12-27 on the moto g86 5G, with a debug build (`RealJourneysTest`), looking at 10 hours of a Monday. It is one run, so the times are only a guide:

| Journey | Leave at 10:00 | Arrive by 10:00 |
|---|--:|--:|
| Sol – Barajas T4 | 1.34 s (the first one) | 0.25 s |
| Chamberí – Alcalá | 0.58 s | 0.22 s |
| Atocha – El Escorial | 0.55 s | 0.16 s |
| Móstoles – San Sebastián de los Reyes | 0.53 s | 0.39 s |
| Villaverde – Hortaleza | 0.41 s | 0.34 s |

Reading the timetables took between 2.8 and 4.2 seconds in several runs, and it is done once. They take 13 MB of Java memory, and with the searches there were at most 20 MB in use. With Cercanías of the whole country (2026-12-28) they take 16 MB, with at most 23 MB in use, and are read in 3.0 seconds.

**Consequence.** The phone is enough, so F14-T5 (server planner) is not needed.

**Ruled out.** A library: this was decided on paper, and none was tried. OpenTripPlanner and similar engines are made for servers, and read the raw GTFS, which the phone no longer has (D13). A connection scan would need every pair of stops of every trip in memory, instead of the patterns.

**Limits.**

- The walks are the straight distance and 30 % more, at 1.2 m/s. There are no streets, so a motorway or a river in between is not seen.
- At most 5 rides, and 10 hours.
- The mistakes of the interurban feed (F13) are also here: some trips run on the wrong type of day.

## D18 · The snapshot file has a version, and can be migrated — 2026-12-27

**Adds to** D13, whose rule of one release per format stays.

**Context.** The tables are in three places: the cache of the app, the files of the daily job and, since F23-T1, the files that the app can export from its cache. When they change, a file with the old tables must still be useful.

**Chosen.**

- **One description of the tables**, `snapshotTables` in `:core:feeds`. The daily job, the export and the import use it, and a test compares it with the cache of the app.
- **The version is inside the file**, in the `user_version` of SQLite. The import brings an old file to the current tables before it copies the rows, in one transaction. A file from a newer format, or from an unknown one, is rejected and changes nothing.
- **The migrations are plain SQL**, one for each step from a format to the next one.

**To change the tables**, in one commit:

1. Change the entities and `snapshotTables`.
2. Increase `SNAPSHOT_FORMAT` and add a `SnapshotMigration` to `SnapshotFormat.current`.
3. Increase the version of `TransitDatabase`, with a Room migration that runs the same SQL.
4. Use a new release name in the daily job and in the app (D13).

**Trade-off.** There is only one format so far, so the tests migrate from an invented older one.

## D19 · The weather service receives the town of the user — 2026-12-28

**Supersedes**, only for the weather, "location stays on-device" of D6 and "not sent" of D15.

**Context.** The weather was always that of Madrid, so that Open-Meteo never knew where the user was. In Toledo that weather is of no use.

**Chosen.**

- **The nearest town, found on the phone.** The app has inside a list of the 8,132 municipalities of Spain, from GeoNames. Nobody is asked in which one the user is.
- **Only the centre of that town is sent**, never the place of the user. The location is neither saved nor logged, as before.
- **The app says so** in the introduction, in the explanation of the permission and in the Weather tab.
- **Optional.** Without the permission, or more than 50 km away from every town, it is the weather of Madrid. It asks for the permission only when the user taps the button.

**Ruled out.** Sending rounded coordinates: they say more than the town, and have no name. The `Geocoder` of Android: on phones with Google, it sends the exact place to Google.

**Trade-off.** Open-Meteo sees the IP address and the town, and in a small village that says a lot. The privacy policy (F25) must mention it.