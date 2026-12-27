# TransporteMadrid — Data sources

Every feature that shows data starts from a feed listed here. **Read the row before implementing any task that touches data** (F02, F10–F14, F17, F18, F20). The rule of the roadmap: a task verifies first ([F02-T1](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh)), builds second.

The two tables below are written by a [script](#verification-script), so do not edit them by hand. The notes are written by hand.

Status values:

| Status | Meaning |
|---|---|
| `VERIFIED` | On the date shown the feed worked and covered that day, and its licence was read and saved in [licenses](licenses). |
| `UNLICENSED` | The feed works, but its publisher gives no licence. Do not use it without written permission. |
| `UNVERIFIED` | The feed works, but its licence could not be read or is no longer the one we knew. |
| `BROKEN` | The feed does not answer, is out of date or has unexpected content. |

`VERIFIED` does not mean "no conditions": read the [licence conditions](#licence-conditions-that-affect-the-app) too.

## Feeds

<!-- feeds:start -->
| ID | Mode | Source | Format | Real time | Licence | Status |
| --- | --- | --- | --- | --- | --- | --- |
| F10 | Metro de Madrid, timetables | [CRTM GTFS](https://www.arcgis.com/sharing/rest/content/items/5c7f2951962540d69ffe8f640d94c246/data) | GTFS | none found | [CRTM licence](licenses/crtm.txt) | BROKEN 2026-12-25 |
| F10b | Metro de Madrid, network only | [CRTM feature service](https://services5.arcgis.com/UxADft6QPcvFyDU1/arcgis/rest/services/M4_Red/FeatureServer) | ArcGIS JSON | none found | [CRTM licence](licenses/crtm.txt) | VERIFIED 2026-12-25 |
| F11 | Cercanías / Renfe | Static: [GTFS zip](https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip). Real time: `https://gtfsrt.renfe.com/` + `trip_updates`, `vehicle_positions`, `alerts` | GTFS, GTFS-RT (`.json` / `.pb`) | **yes, no key**; every 20 s | [CC BY 4.0](licenses/cc-by-4.0.txt) and [Renfe terms](licenses/renfe.txt) | VERIFIED 2026-12-25 |
| F12 | EMT Madrid bus | [GTFS zip](https://datos.emtmadrid.es/dataset/9b23259a-4491-494b-9695-36a7709b2c12/resource/3cba2058-9833-422c-a704-bf992d31d2ee/download/gtfs_emt.zip) | GTFS | only through our proxy: the EMT API needs a personal key ([D14](DECISIONS.md)) | [ODC-BY 1.0](licenses/odc-by-1.0.txt) and [EMT terms](licenses/emt.txt) | VERIFIED 2026-12-25 |
| F13 | CRTM interurban buses | [CRTM GTFS](https://www.arcgis.com/sharing/rest/content/items/885399f83408473c8d815e40c5e702b7/data) | GTFS | none found | [CRTM licence](licenses/crtm.txt) | VERIFIED 2026-12-25 |
| F17a | BiciMAD bikes | [GBFS](https://madrid.publicbikesystem.net/customer/gbfs/v2/gbfs.json) | GBFS 2.3 | yes, no key | Contradictory: [CC BY-NC](licenses/cc-by-nc-2.0.txt) in EMT's portal, [EMT terms](licenses/emt.txt) in the city's. Treat it as non-commercial | VERIFIED 2026-12-25 |
| F17b | Bibo bikes (Boadilla del Monte) | [GBFS](https://gbfs.nextbike.net/maps/gbfs/v2/nextbike_by/gbfs.json) | GBFS 2.3 | yes, no key | [CC0 1.0](licenses/cc0-1.0.txt) | VERIFIED 2026-12-25 |
| F17c | BiciBinRivas | [GBFS](https://rivas.publicbikesystem.net/customer/gbfs/v2/gbfs.json) | GBFS 2.3 | yes, no key | **none published** | UNLICENSED 2026-12-25 |
| F18 | Parking, free spaces | [SOAP service](https://servpub.madrid.es/MTPAR_WSINFO/InfoParking?wsdl) of the city council | SOAP / XML | yes, no key; only some car parks | [CC BY 4.0](licenses/cc-by-4.0.txt) | VERIFIED 2026-12-25 |
| F18b | Parking, list of public car parks | [JSON](https://datos.madrid.es/dataset/202625-0-aparcamientos-publicos/resource/202625-5-aparcamientos-publicos-json/download/202625-0-aparcamientos-publicos.json) | JSON-LD | no | [CC BY 4.0](licenses/cc-by-4.0.txt) | VERIFIED 2026-12-25 |
| F20 | Weather | [Open-Meteo](https://api.open-meteo.com/v1/forecast?latitude=40.4168&longitude=-3.7038&hourly=temperature_2m&forecast_days=1) | JSON | hourly forecast, no key | [Open-Meteo terms](licenses/open-meteo.txt): **non-commercial use only**; data under [CC BY 4.0](licenses/cc-by-4.0.txt) | VERIFIED 2026-12-25 |
<!-- feeds:end -->

### What the last run found

<!-- findings:start -->
| ID | Content type | Update cadence | Findings |
| --- | --- | --- | --- |
| F10 | — | — | **Problem:** HTTP 403 from https://www.arcgis.com/sharing/rest/content/items/5c7f2951962540d69ffe8f640d94c246/data: the file is not in CRTM's public catalogue |
| F10b | application/json; charset=utf-8 | not stated | 293 station records, 802 entrances, 592 stops in line order |
| F11 | application/zip | not stated; file dated Wed, 23 Dec 2026 03:08:50 GMT | 273 routes, 1151 stops, 130290 trips, 1802691 stop_times, 124332 shapes; calendar 2026-12-23 to 2027-01-21. `trip_updates.json`: 124 live entries, 124 with a static `trip_id`. `vehicle_positions.json`: 124 live entries. `alerts.json`: 73 live entries |
| F12 | application/zip | not stated; file dated Fri, 25 Dec 2026 15:02:50 GMT | 238 routes, 4923 stops, 84837 trips, 2219132 stop_times, 190272 shapes, 84801 frequencies; calendar 2026-12-24 to 2027-12-31 |
| F13 | application/zip | not stated | 354 routes, 8408 stops, 57090 trips, 1430139 stop_times, 2402840 shapes, 0 frequencies; calendar 2026-12-05 to 2028-01-05 |
| F17a | application/json | new data in 3 s (`ttl`) | 682 stations, 682 with status, 6006 bikes available |
| F17b | application/json; charset=utf-8 | new data in 60 s (`ttl`) | 39 stations, 39 with status, 102 bikes available |
| F17c | application/json | new data in 1 s (`ttl`) | 42 stations, 42 with status, 350 bikes available. **Problem:** no licence: neither the feed nor the operator's website gives a licence |
| F18 | text/xml;charset=UTF-8 | not stated | 75 car parks, 23 give free spaces, 23 of them from the last hour |
| F18b | application/json | not stated | 63 car parks |
| F20 | application/json; charset=utf-8 | not stated | 24 hourly values |
<!-- findings:end -->

### Notes

Checked by hand on 2026-12-25, unless another date is given.

- **F10 Metro.** There is no usable timetable. CRTM's public catalogue has the GTFS files of the other networks (EMT, Cercanías, interurban and urban buses, light metro) but not this one, and the known link returns HTTP 403 (also on 2026-12-26). The copy in [Mobility Database](https://mobilitydatabase.org/feeds/gtfs/mdb-794) ran out on 2026-05-27. Next step: ask CRTM (opendata@crtm.es) for the file.
- **F10b Metro network.** What the app uses, since F10 has no timetable ([D16](DECISIONS.md)): stations, entrances, the stops of each line in order, and the path between each two. It has no times and no colours of the lines. Read on 2026-12-26:
  - A station with several lines has several records, joined by `CODIGOCTMESTACIONREDMETRO`. That code also joins stations with different names that share a corridor (Noviciado and Plaza de España, Embajadores and Acacias), so the name has to be the same too.
  - Lines 7, 9 and 10 are in two parts (`7a`, `7b`), because passengers change trains in the middle. Lines 6 and 12 are circular: their two directions are `6-1` and `6-2`, and both say `SENTIDO` 1.
  - The names are in capitals, and most of them have no accents.
  - Two records of stations are almost empty, and no line uses them.
- **F11 Cercanías.** The feed is national. **Keep only the routes whose `route_id` starts with `10`:** they are 40 routes with 95 stops, all of them around Madrid, and no other route has a stop there. Some station codes differ from those in Renfe's own station list (Vallecas is 70005 in one and 70001 in the other), so do not join them by code. The calendar covers only about 30 days, so a phone that does not refresh for a month has no timetable. `stops.txt` has no fare zones (`zone_id`), and the names of the routes are those of one way ("Principe Pio -Aeropuerto-T4"), so a line has several (seen on 2026-12-26).
- **F11 real time.** Each trip update has only the arrival at the next stop, without the delay or the date. After midnight the dates are wrong (seen on 2026-12-26 at 00:31): every train has the service of the new day in its `trip_id`, also those that started the day before, and some times are 24 hours late. Match them by area, train number and line (`1058V75644C2` without `58V`) and by the nearest time. Each day has only one service, so this is not ambiguous.
- **F11 alerts.** `alerts.json` is also for the whole country. Each alert has a text, the moment when it starts, and its routes or its stops. It has no title, cause, effect or end: an alert that ends leaves the feed. The ids of the routes and the stops are those of the timetable, and an alert of a line can name only some of its routes. Most of them are lifts out of service. Some texts come twice, both marked as Spanish; the first one is the Spanish one (seen on 2026-12-27).
- **F12 EMT.** Almost every trip is in `frequencies.txt`, but **do not expand it**. Each departure is already a trip with its own times, and the table only repeats the average interval of its time band: the 84,801 trips in it are what those intervals give for the whole day (84,527). Expanding every trip would show 1.9 million departures, 23 times too many. Lines `1` and `001` are different.
- **F12 holidays.** On its 15 holidays the feed adds the service of Sundays (`FE`) and removes only `LA` (Monday to Friday) or `SA` (Saturday). The night lines and `SE6` run in others, `LJ` (Monday to Thursday) and `VV` (Friday), so they would have two timetables on the same night. Each line that uses them also has `FE`, so on those days the app keeps only `FE` (seen on 2026-12-26).
- **F12 real time.** `POST /v2/transport/busemtmad/stops/{stop}/arrives/` of the [EMT API](https://apidocs.emtmadrid.es) gives the next buses of each line, with the seconds they will take (999999 if they are far away) but without the trip. It needs a key, so the app reads it through `:server:emt-proxy` ([D14](DECISIONS.md)). An account can make 25,000 calls a day, and a registered app 250,000 (read on 2026-12-26; not checked with a real key).
- **F13 Interurban.** CRTM describes the content as "Datos parciales" (partial data), so some routes or times may be missing. `shapes.txt` is the largest table (195 MB on 2026-12-24). In 168 of the 57,090 trips a stop has an earlier time than the one before it, because of mistakes in the feed.
- **F13 lines without trips.** 19 of the 354 lines are in `routes.txt` but have no trips, so nothing says where they stop or when (seen on 2026-12-26): 196, 223, 224, 224A, 226, 227, 229, 720 to 728, 819, N702 and N908. They include most of the lines from Avenida de América to Alcalá and Torrejón, and those from Madrid to Colmenar Viejo. Next step: tell CRTM (opendata@crtm.es).
- **F13 types of day.** **Many lines have the trips of weekdays, Saturdays and Sundays mixed**, in services that run on all of them (seen on 2026-12-26). In 139 of the 211 lines with service on Sunday, at least 95% of the trips of a Sunday are also in the most repeated weekday, and 88 of them have the same trips on both. In some lines that can be right. At Moncloa, line 641 has the same 33 departures every day, which are the three tables of its [official timetable](https://www.crtm.es/datos_lineas/horarios/8641H1.pdf) together. Line 424 has the hourly buses of the Saturday also on Mondays and Tuesdays, but not on the other weekdays. Line 521 also repeats trips, and most of them start at Cuatro Vientos and not at Príncipe Pío. Nothing in the feed says which trips are wrong, so the app can show interurban departures that do not exist. Next step: tell CRTM (opendata@crtm.es).
- **F17a BiciMAD.** The two official portals give different licences for the same feed. EMT should be asked which one is right.
- **F17b Bibo.** It is the system of Boadilla del Monte, run on nextbike. Many of its stations are virtual: they have no docks, but say that they have 0 free.
- **F17c BiciBinRivas.** The app does not use it (F17-T3): ask the operator or the Rivas council for permission first.
- **F18 Parking.** Car parks join the service voluntarily: about a third of them send free spaces. The others must be shown as "unknown", never as 0. The service is SOAP and needs one request per car park to read the free spaces.
- **F20 Weather.** AEMET OpenData is out because it needs a key ([D11](DECISIONS.md)).
- **Real time.** Only Cercanías has it without a key, and EMT with one. None was found for Metro or interurban buses in CRTM's catalogue.
- **Incidents of Metro.** No open source was found on 2026-12-26: only the web and the app of Metro show them. CRTM's catalogue has a layer of closed entrances ("Accesos y Vestíbulos cerrados"), but it was last edited on 2020-04-06, so it must not be used.

### Licence conditions that affect the app

A reading of the published terms, not legal advice. The full texts are in [licenses](licenses).

- **CRTM:** commercial and non-commercial reuse allowed. Show "Powered by CRTM" with a link to crtm.es, say whether the data is raw or processed, keep it up to date, keep the update-date and reuse metadata, and do not imply CRTM endorses the app. Data shared as is must keep the same type of licence; derived works that add value may use another.
- **EMT:** commercial and non-commercial reuse allowed. Show "Powered by EMT de Madrid", preferably linked to emtmadrid.es. EMT's portal also puts the GTFS under ODC-BY 1.0, which asks for attribution. Real time needs a personal key that must be kept confidential and for exclusive use. The terms do not mention keys inside apps; we take that wording to rule it out ([D10](DECISIONS.md)).
- **Renfe:** CC BY 4.0, and the terms of the portal allow commercial and non-commercial reuse. Name the source, for example "Origen de los datos: Renfe Operadora"; show the date of the last update when the data has one; do not distort the data, remove its metadata or imply that Renfe endorses the app.
- **BiciMAD:** treat it as **non-commercial** until EMT clarifies it, with the same attribution as EMT.
- **Bibo:** CC0, no conditions.
- **Parking (Madrid city council):** CC BY 4.0, so attribution is required.
- **Open-Meteo:** the free service is for **non-commercial use only**, which excludes apps with advertising or subscriptions, and allows fewer than 10,000 requests a day. Attribution is required (CC BY 4.0).

The snapshots of F11, F12 and F13 that we publish ([D13](DECISIONS.md)) are processed copies. The manifest of each one has its attribution, its licence, the source with its date, and what was changed. If a condition above changes, update `SnapshotBuilder.kt` too.

BiciMAD and Open-Meteo therefore depend on the app staying free, without ads or subscriptions. If that changes, both need another agreement first.

## Non-feed data (authored in-repo)

| ID | Content | Origin | Notes |
|---|---|---|---|
| F19 | Fares and tariffs | Official operator tariff pages, transcribed into structured ES/EN data | The reference app shows the shape of the data: ticket types, zones, abono rules, validity. Re-transcribe from official pages; record a "checked on" date per entry. |

## Backend fallback

The only proxy is the one of EMT real time ([D14](DECISIONS.md)); the timetable snapshots ([D13](DECISIONS.md)) are only files. A mode with no usable feed is left out.

If a mode has no usable feed (or its real time needs a key that cannot ship in a public APK), the fallback is a thin proxy — the reference app's entire backend is a handful of Google Cloud Functions over the same public data (`madridTransitFunctionRtEmt`, `multiplanner3`, `autocomplete`). Rules for any proxy we build:

1. It caches upstream and serves the app; it never becomes the only copy of public data.
2. Keys stay server-side; the APK ships none.
3. Every proxied source keeps its attribution in the response envelope so the app can display it.

## Verification script

```
./gradlew :tools:feeds:run
```

It takes about half a minute and downloads about 110 MB. For every feed it downloads the data, counts what is inside, checks that it covers today (or, for live data, that it is less than an hour old), saves the licence text in [licenses](licenses) and checks that the publisher still declares that licence. Then it rewrites the two tables above.

- It fails if a feed that should work does not. Feeds with a known problem (F10, F17c) do not make it fail.
- It prints `THE LICENCE HAS CHANGED` when a text is not the saved one. Compare them with `git diff docs/licenses`, and update the conditions above.
- The feeds are listed in [Feeds.kt](../tools/feeds/src/main/kotlin/com/vxmad/transport/tools/feeds/Feeds.kt). To add or change one, edit that file and run the script.
- It needs the network, so it is not part of the tests.
