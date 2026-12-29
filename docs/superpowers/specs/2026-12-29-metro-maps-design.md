# Maps of Metro to download

Draft of 2026-12-29, waiting for approval.

## Intent

Look at the official maps of Metro inside the app, also underground and without a connection.

## Behaviour

- The screen of Metro has a new entry, "Mapas". It is there also when the lines are not downloaded yet.
- It opens a grid with four cards:

| Card | What it does |
|---|---|
| Esquemático | Downloads the "Plano del metro" of CRTM (0.3 MB) |
| Red de Metro | Downloads the "Serie 1a" of CRTM (7 MB) |
| Metro Ligero | Downloads the "Plano de Metro Ligero" of CRTM |
| Más planos | Opens [the page of Metro](https://www.metromadrid.es/es/viaja-en-metro/plano-de-metro-de-madrid) in the browser |

- **Before the download**, a card has the name, the size and "Descargar". Nothing is downloaded until the user taps it,
  and then with any network, because the size is on the card. While it downloads, it can be cancelled.
- **After it**, the card has a small picture of the map and its date. A tap opens it.
- **The viewer** is full screen, with zoom and movement, and the text stays sharp when it is near. It has "Compartir" and
  "Guardar en el teléfono", which give the PDF as it came.
- **Delete** is in the card. "Delete the downloaded data" in the settings also deletes the maps, and does not download
  them again.
- **A new edition** shows "Actualizar" in the card. It is never downloaded alone. The old map is only replaced when the
  new one is complete.
- **If a download fails**, the card says so and offers to try again. A map that was already there still opens.
- The date is that of the file of CRTM, and the app says so: it is not always that of the edition.
- "Powered by CRTM", with its link, is in the list of maps and in the viewer.
- All the texts are in Spanish and English. The cards and the buttons of the viewer work with TalkBack.

## Non-goals

- The maps of Metro de Madrid inside the app. Its legal notice asks for written permission to copy or distribute them.
  Metro Sur, Metro Oeste and the tourist map are behind "Más planos". With a permission, they would be more cards.
- A card that opens the schematic PDF of Metro: the owner removed it on 2026-12-29.
- To search in a map, or to tap its stations.
- Maps of other modes.

## Constraints

- **Licence.** That of CRTM ([crtm.txt](../../licenses/crtm.txt)) allows reuse with credit, asks to keep the information
  up to date, and covers graphic documents. It does not name the maps. Ask opendata@crtm.es before publishing the app.
- **The addresses change.** The one of the schematic map has `oct26` in its name, so it is probably another one in each
  edition.
- Android 8 (minSdk 26), and no new library that collects data (D6).
- No feature module depends on another one (D3).

## Approaches

1. **The maps of CRTM in the app, and a link to the page of Metro (chosen).** Offline, with a licence that we already
   follow. Metro Sur and the tourist map are not offline.
2. Only links: much less work, but nothing works offline in the app.
3. The five maps of Metro in the app: the most complete, but it needs a permission that we do not have.

## How (calls of the builder, to be corrected if they are wrong)

- **The list of maps.** The daily job (D13) reads the two pages of CRTM and publishes a small file with the address, the
  size and the date of each map. It does not copy the PDFs: the phone downloads them from CRTM. If a page changes and a
  map is not found, the job keeps the last good entry and the run fails, so that somebody sees it.
- **Without that file**, the app uses the last list it had, or the one it has inside from the day it was built.
- **The download** uses the `FileDownloader` that exists, to a temporary file that is renamed at the end. A file that is
  not a PDF is rejected.
- **The files** are in a folder without backup, because they can be downloaded again.
- **The viewer** uses the `PdfRenderer` of Android, without a library. It draws again only the visible part when the zoom
  changes, so that the 7 MB map does not need a huge image in memory. This is the part with the most risk, so it goes
  first, with the real files on a phone.
- **The code** is in `:feature:metro`, and the parts without screens in `:core:data` and `:core:network`.

## Tests

- The list: the two pages of CRTM saved as files, a page without a map, and the fallbacks.
- The states of a card: not downloaded, downloading, downloaded, with a new edition, and failed.
- A failed or cancelled download leaves the old map as it was.
- On a phone: the three real maps with maximum zoom, without a connection, and with share and save.

## Documentation

New tasks in F10 of the roadmap, the maps and their notes in DATA_SOURCES.md, and new cases in TEST_PLAN.md.

## Left to the builder

The names in the code, the icons, and the exact look of the cards, which follows the design system of the app.
