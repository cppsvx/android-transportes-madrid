# TransporteMadrid — Data sources

Every feature that shows data starts from a feed listed here. **Read the row before implementing any task that touches data** (F02, F10–F14, F17, F18, F20). The rule of the roadmap: a task verifies first ([F02-T1](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh)), builds second.

Status values:

| Status | Meaning |
|---|---|
| `UNVERIFIED` | Candidate source, nothing tested. First job of F02-T1 is to test it. |
| `PROBED` | Checked once by hand on the date shown. Good enough to plan with; F02-T1 still has to verify it. |
| `VERIFIED` | F02-T1 ran the verification script: URL works, licence read, coverage checked. Date recorded. |
| `BROKEN` | Tried and failed. Fallback recorded. |

> Nothing is `VERIFIED` yet: guessing a licence from memory is how clone projects get taken down, and F02-T1 exists to replace every row with facts. The `PROBED` rows come from a manual check on 2026-12-24.

## Transport feeds

| ID | Mode | Candidate source | Format | Real time | Licence | Status |
|---|---|---|---|---|---|---|
| F10 | Metro de Madrid | [CRTM GTFS](https://crtm.maps.arcgis.com/sharing/rest/content/items/5c7f2951962540d69ffe8f640d94c246/data), link taken from [Mobility Database](https://mobilitydatabase.org/feeds/gtfs/mdb-794) | GTFS | not found | [CRTM licence](https://www.crtm.es/licencia-de-uso/) | BROKEN 2026-12-24 |
| F11 | Cercanías / Renfe | Static: [GTFS zip](https://ssl.renfe.com/ftransit/Fichero_CER_FOMENTO/fomento_transit.zip). Real time: `https://gtfsrt.renfe.com/` + `trip_updates`, `vehicle_positions`, `alerts` | GTFS, GTFS-RT (`.json` / `.pb`) | **yes, no key** | CC BY 4.0 ([timetables](https://data.renfe.com/dataset/horarios-cercanias), [positions](https://data.renfe.com/dataset/ubicacion-vehiculos), [alerts](https://data.renfe.com/dataset/incidencias-avisos)) | PROBED 2026-12-24 |
| F12 | EMT Madrid bus | Static: [GTFS zip](https://datos.emtmadrid.es/dataset/9b23259a-4491-494b-9695-36a7709b2c12/resource/3cba2058-9833-422c-a704-bf992d31d2ee/download/gtfs_emt.zip). Real time: [EMT API](https://datos.gob.es/en/catalogo/l01280796-emt-tiempo-real-para-autobuses-de-emt1) | GTFS; own JSON API | not used for now: needs a personal key ([D11](DECISIONS.md)); no GTFS-RT found | [EMT terms](https://mobilitylabs.emtmadrid.es/sip/terms-of-use) | PROBED 2026-12-24 (static only) |
| F13 | CRTM interurban buses | [CRTM GTFS](https://crtm.maps.arcgis.com/sharing/rest/content/items/885399f83408473c8d815e40c5e702b7/data) | GTFS | not checked | [CRTM licence](https://www.crtm.es/licencia-de-uso/) | PROBED 2026-12-24 |
| F17a | BiciMAD bikes | [GBFS](https://madrid.publicbikesystem.net/customer/gbfs/v2/gbfs.json) | GBFS 2.x | live by design, no key | not checked | PROBED 2026-12-24 |
| F17b | Bibo bikes | Public GBFS or API — verify | GBFS? | live? | unknown | UNVERIFIED |
| F17c | BiciBinRivas | Public API — verify | ? | live? | unknown | UNVERIFIED |
| F18 | Parking | Madrid open-data regulated parking dataset, or APMMP/EMT parking API | ? | unknown | unknown | UNVERIFIED |
| F20 | Weather | A key-free source; Open-Meteo is a candidate. AEMET OpenData is out for now: it needs a key and we have no backend ([D11](DECISIONS.md)) | JSON | hourly | unknown — check the terms, including commercial use | UNVERIFIED |

### What the 2026-12-24 check found

| ID | Findings |
|---|---|
| F10 | The link returned HTTP 403. Mobility Database's last copy ran out on 2026-05-27. Fallback: ask CRTM (opendata@crtm.es) for the current link. |
| F11 | National feed: 273 routes, 1,151 stops, `stop_times.txt` 272 MB unzipped, so filter to Madrid. All 396 live trips matched a static `trip_id`; 114 were on routes starting with `10`, which look like Madrid (confirm). Renfe says positions and alerts update every 20 seconds. |
| F12 | 238 routes, 4,943 stops, `stop_times.txt` 100 MB, calendar to 2027-12-31. Uses `frequencies.txt`, so the parser must support it. |
| F13 | 354 routes, 8,408 stops, `stop_times.txt` 107 MB, `shapes.txt` 195 MB, calendar to 2028-01-05. |
| F17a | The discovery file loads. Station files and licence were not checked. |

### Licence conditions that affect the app

A reading of the published terms, not legal advice.

- **CRTM:** commercial and non-commercial reuse allowed. Show "Powered by CRTM" with a link to crtm.es, say whether the data is raw or processed, keep it up to date, keep the update-date and reuse metadata, and do not imply CRTM endorses the app. Data shared as is must keep the same type of licence; derived works that add value may use another.
- **EMT:** commercial and non-commercial reuse allowed. Show "Powered by EMT de Madrid", preferably linked to emtmadrid.es. Real time needs a personal key that must be kept confidential and for exclusive use. The terms do not mention keys inside apps; we take that wording to rule it out ([D10](DECISIONS.md)).
- **Renfe:** CC BY 4.0, so attribution is required. Portal-wide legal terms (data.renfe.com/legal) still have to be read.

## Non-feed data (authored in-repo)

| ID | Content | Origin | Notes |
|---|---|---|---|
| F19 | Fares and tariffs | Official operator tariff pages, transcribed into structured ES/EN data | The reference app shows the shape of the data: ticket types, zones, abono rules, validity. Re-transcribe from official pages; record a "checked on" date per entry. |

## Backend fallback (deferred)

**Not in use.** The app runs only on the phone ([D11](DECISIONS.md)). A mode with no usable feed is left out, and a mode whose real time needs a key ships with schedules only. This section is kept for the day that decision is revisited.

If a mode has no usable feed (or its real time needs a key that cannot ship in a public APK), the fallback is a thin proxy — the reference app's entire backend is a handful of Google Cloud Functions over the same public data (`madridTransitFunctionRtEmt`, `multiplanner3`, `autocomplete`). Rules for any proxy we build:

1. It caches upstream and serves the app; it never becomes the only copy of public data.
2. Keys stay server-side; the APK ships none.
3. Every proxied source keeps its attribution in the response envelope so the app can display it.

## Verification script (F02-T1)

The script this document points to does not exist yet — writing it is task [F02-T1](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh). It must, per row: fetch the URL, record HTTP status and content type, download one period of data, print row/stop/station counts, extract the licence text verbatim into `docs/licenses/`, and write the verified status + date back into this table.