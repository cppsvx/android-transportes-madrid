# TransporteMadrid — Data sources

Every feature that shows data starts from a feed listed here. **Read the row before implementing any task that touches data** (F02, F10–F14, F17, F18, F20). The rule of the roadmap: a task verifies first ([F02-T1](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh)), builds second.

Status values:

| Status | Meaning |
|---|---|
| `UNVERIFIED` | Candidate source, nothing tested. First job of F02-T1 is to test it. |
| `VERIFIED` | F02-T1 ran the verification script: URL works, licence read, coverage checked. Date recorded. |
| `BROKEN` | Tried and failed. Fallback recorded. |

> The statuses below are all `UNVERIFIED` on purpose — this document was written **before** any verification run, and guessing a licence from memory is how clone projects get taken down. F02-T1 exists to replace every row with facts.

## Transport feeds

| ID | Mode | Candidate source | Format | Real time | Licence | Status |
|---|---|---|---|---|---|---|
| F10 | Metro de Madrid | Madrid open-data portal (datos.madrid.es) GTFS download; fallback: the operator's developer API if public | GTFS, GTFS-RT? | unknown | unknown — check redistribution terms | UNVERIFIED |
| F11 | Cercanías / Renfe | Renfe open data (datos.renfe.es) or datos.gob.es dataset "Horarios Cercanías"; fallback: static timetable import | GTFS? CSV? | unlikely | unknown | UNVERIFIED |
| F12 | EMT Madrid bus | EMT open data (datos.emtmadrid.es) GTFS + GTFS-RT | GTFS, GTFS-RT | yes (expected) | unknown — EMT has historically required registration for RT keys | UNVERIFIED |
| F13 | CRTM interurban buses | Comunidad de Madrid open data / CRTM GTFS | GTFS? | unknown | unknown | UNVERIFIED |
| F17a | BiciMAD bikes | Official GBFS feed (gbfs.bicimad.com or similar) | GBFS 2.x | live by design | open (verify attribution terms) | UNVERIFIED |
| F17b | Bibo bikes | Public GBFS or API — verify | GBFS? | live? | unknown | UNVERIFIED |
| F17c | BiciBinRivas | Public API — verify | ? | live? | unknown | UNVERIFIED |
| F18 | Parking | Madrid open-data regulated parking dataset, or APMMP/EMT parking API | ? | unknown | unknown | UNVERIFIED |
| F20 | Weather | AEMET OpenData (free key required) | JSON + key | hourly | CC BY 4.0 (expected — verify) | UNVERIFIED |

## Non-feed data (authored in-repo)

| ID | Content | Origin | Notes |
|---|---|---|---|
| F19 | Fares and tariffs | Official operator tariff pages, transcribed into structured ES/EN data | The reference app's cvr tables (decoded in the [analysis report §6](analysis/MadridMBC-analysis/Report.md)) show the shape of the data: ticket types, zones, abono rules, validity. Re-transcribe from official pages; record a "checked on" date per entry. |

## Backend fallback

If a mode has no usable feed (or its real time needs a key that cannot ship in a public APK), the fallback is a thin proxy — the reference app's entire backend is a handful of Google Cloud Functions over the same public data (`madridTransitFunctionRtEmt`, `multiplanner3`, `autocomplete`). Rules for any proxy we build:

1. It caches upstream and serves the app; it never becomes the only copy of public data.
2. Keys stay server-side; the APK ships none.
3. Every proxied source keeps its attribution in the response envelope so the app can display it.

## Verification script (F02-T1)

The script this document points to does not exist yet — writing it is task [F02-T1](ROADMAP.md#f02--data-pipeline-feeds-cache-refresh). It must, per row: fetch the URL, record HTTP status and content type, download one period of data, print row/stop/station counts, extract the licence text verbatim into `docs/licenses/`, and write the verified status + date back into this table.