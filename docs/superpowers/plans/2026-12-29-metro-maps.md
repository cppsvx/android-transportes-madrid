# Maps of Metro: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or
> superpowers:executing-plans to implement this plan task-by-task.

**Goal:** the official maps of Metro of CRTM can be downloaded in the app and seen without a connection.

**Architecture:** the daily job finds the PDFs in the pages of CRTM and publishes `metro-maps.json` in the release of the
snapshots. `MetroMapRepository` (`:core:data`) reads that list, downloads the PDFs from CRTM and keeps them.
`:feature:metro` has the grid and a viewer over `PdfRenderer`.

**Tech stack:** Kotlin, Compose, Koin, kotlinx.serialization, `android.graphics.pdf.PdfRenderer`, Robolectric.

**Spec:** [design](../specs/2026-12-29-metro-maps-design.md)

## Global constraints

- On `main`, without a branch. Commit by path: there is an unrelated `.kotlin/sessions` file in the index. Do not push.
- minSdk 26. No new library, except those already in `libs.versions.toml`.
- Every text in `values` (Spanish) and `values-en`. Every button works with TalkBack.
- Nothing is downloaded until the user taps, except the small list of maps.
- The PDFs are shown, shared and saved as they came. The credit is "Powered by CRTM", links to https://www.crtm.es and
  says that the data is raw: `kit_attribution_crtm` says "processed", so it needs another text.
- `:feature:metro` does not depend on another feature.

## What the real files say (2026-12-29)

| Map | Text of its link | Page | Bytes | `Last-Modified` |
|---|---|---|--:|---|
| `SCHEMATIC` | Plano del metro | `/tu-transporte-publico/metro/planos` | 316,434 | 2026-10-05T10:37:28Z |
| `NETWORK` | Serie 1a. Red de Metro de la Comunidad de Madrid | the same | 6,983,410 | 2026-11-05T11:14:16Z |
| `LIGHT_METRO` | Plano de Metro Ligero | `/tu-transporte-publico/metro-ligero/planos/` | 190,738 | 2022-06-28T09:56:59Z |

- Some `href` start with a space (`" /media/hmllv0q3/0a-esqmetro-oct26-copia.pdf"`), and all are relative.
- `SCHEMATIC` and `NETWORK` have an `/Encrypt` entry. They probably open without a password and only restrict what can
  be done with them, but `PdfRenderer` has to prove it: Task 1.
- The map of light metro is from 2022, so its date in the card matters.

## Review focus

- The PDF is encrypted or damaged: the viewer says that it cannot open it, and does not crash. (Tasks 1 and 6)
- CRTM answers 200 with a web page instead of a PDF: the download fails and the old map stays. (Task 4)
- The process dies in the middle of a download or of an update: there is the old map or none, never half of one. (Task 4)
- The user taps "Descargar" and leaves the screen: the download goes on, and the card is right when they come back. (Task 4)
- The published list has an address that is not of CRTM: the app ignores that list. (Task 2)

## Task 1: prove the viewer on a phone

It is the part with the most risk, and it can change the design, so it goes first. Its code is thrown away.

- [ ] In a temporary `androidTest` of `:feature:metro`, download the three PDFs and open them with `PdfRenderer`. For each,
  log the pages, the size, and the time and the memory to render: the whole page 1,000 px wide, and a region that fills
  a 1080 × 2400 bitmap at 8× zoom, with a `Matrix`. Run it on the connected phone.
- [ ] It passes if the three open, have one page, the text of the region is sharp in a saved PNG, and the region takes less
  than 1 s. If one does not open, or takes longer, **stop and tell the owner**, with the numbers.
- [ ] Delete the test. Write the numbers in the notes for Task 7. No commit.

## Task 2: the list of maps

**Files:** create `core/common/.../metro/MetroMap.kt`, `core/network/.../crtm/MetroMapList.kt`,
`core/network/.../crtm/CrtmMapPages.kt` and `core/network/src/main/resources/metro/metro-maps.json`. Tests:
`MetroMapListTest.kt` and `CrtmMapPagesTest.kt` in `core/network/src/test/.../crtm/`, with the two real pages saved in
`src/test/resources/crtm/`.

**Produces:**

```kotlin
enum class MetroMap { SCHEMATIC, NETWORK, LIGHT_METRO }

@Serializable data class MetroMapFile(val url: String, val sizeBytes: Long, val modifiedAt: Instant)
@Serializable data class MetroMapList(val maps: Map<MetroMap, MetroMapFile>) {
    fun encode(): String
    companion object {
        const val FILE_NAME = "metro-maps.json"
        fun decode(text: String): MetroMapList // IOException if it is malformed or a url is not https of www.crtm.es
    }
}
fun metroMapsOfTheApp(): MetroMapList // the resource, as faresOfTheApp()

class CrtmMapPages(fetcher: TextFetcher) { fun find(): Map<MetroMap, String> } // absolute urls; without those not found
```

- [ ] Tests. `CrtmMapPages`: the saved pages give the three addresses, `https://www.crtm.es/media/hmllv0q3/0a-esqmetro-oct26-copia.pdf`
  among them, without the space; the map of Parla is not there; a page without a link leaves out only that map; a page
  that fails leaves out only its maps. `MetroMapList`: it survives encode and decode; `http://` and another host throw;
  the list of the app has the three maps with the values of the table above.
- [ ] Run `.\gradlew.bat :core:network:test`: they do not compile. Implement. A map is recognised by the text of its link,
  without tags, extra spaces or case. Run again: they pass.
- [ ] Commit: `F10-T5 · The list of the maps of Metro`.

## Task 3: the daily job publishes the list

**Files:** create `tools/snapshots/.../MetroMaps.kt`; modify its `Main.kt`, `publish.sh` and
`.github/workflows/snapshots.yml` (only if a step is needed). Test: `tools/snapshots/src/test/.../MetroMapsTest.kt`.

**Consumes:** Task 2. **Produces:** `build/snapshots/maps/metro-maps.json`, and

```kotlin
class MetroMapsBuilder(pages: CrtmMapPages, downloader: FileDownloader, previous: () -> MetroMapList, directory: File) {
    fun build(): Set<MetroMap> // writes the list, and returns the maps that failed
}
```

It downloads each PDF to a temporary file, to know its size, its `Last-Modified` and that it starts with `%PDF-`.
`previous` is the published list or, if it cannot be read, `metroMapsOfTheApp()`.

- [ ] Tests: the three good maps are in the list with size and date; a map that is not found, does not download, is not a
  PDF or has no `Last-Modified` keeps its previous entry and is returned as failed; the others are still updated.
- [ ] Run `.\gradlew.bat :tools:snapshots:test`: they do not compile. Implement. `main` builds the maps also when a feed
  failed, and exits with 1 if anything did. Run again: they pass.
- [ ] `publish.sh` takes every `*.json` of the folder as the manifest of a snapshot, so the list is in `maps/`, and the
  script uploads it apart with `--clobber`, also if there is no manifest. Check it with `bash -n` and a fake `gh` in the
  `PATH` that prints its arguments: with maps and snapshots, and with only maps.
- [ ] Run `.\gradlew.bat :tools:snapshots:run` once, and compare the list with the table above.
- [ ] Commit: `F10-T5 · The daily job publishes the list of the maps of Metro`.

## Task 4: download, keep and delete the maps

**Files:** create `core/data/.../MetroMapRepository.kt`; modify `DataModule.kt`, `AppModule.kt` and the
`settings_clear_explanation` of `app` ("Horarios, líneas, paradas y mapas." / "Timetables, lines, stops and maps.").
Test: `core/data/src/test/.../MetroMapRepositoryTest.kt`.

**Consumes:** Task 2, `FileDownloader`, `TextFetcher`, `SNAPSHOTS_URL`. **Produces:**

```kotlin
enum class MapDownload { IDLE, RUNNING, FAILED }
data class InstalledMap(val file: File, val source: MetroMapFile)
data class MetroMapState(val map: MetroMap, val offered: MetroMapFile, val installed: InstalledMap?, val download: MapDownload) {
    val hasUpdate: Boolean // installed, and its url or modifiedAt is not that of offered
}
class MetroMapRepository(fetchList: () -> MetroMapList, listOfTheApp: () -> MetroMapList, downloader: FileDownloader,
    directory: File, scope: CoroutineScope, dispatcher: CoroutineDispatcher) {
    val maps: StateFlow<List<MetroMapState>?> // null until the folder is read; then the three, in the order of the enum
    suspend fun refreshList()                 // keeps the last list if it fails
    fun download(map: MetroMap)               // also to update; nothing if it is running
    fun cancel(map: MetroMap)
    suspend fun delete(map: MetroMap)
    suspend fun clear()                       // cancels, and deletes everything
}
```

The folder is `File(noBackupFilesDir, "metro-maps")`. A PDF has a new name in each edition. `installed.json`, a
`MetroMapList`, says which are good: it is written to a temporary file and renamed after the PDF is complete. At the
start, the PDFs that it does not name are deleted. `list.json` is the last list. The `scope` is that of the app.

- [ ] Tests, in a temporary folder with fake downloads: a download ends as installed, with the bytes of the file; a new
  instance on the same folder still has it; a new date or a new url in the list gives `hasUpdate`, and downloads nothing;
  an update that fails, is cancelled or is not a PDF leaves the old file and its entry; a PDF that `installed.json` does
  not name is deleted at the start; a second `download` while one runs does nothing; without a list from the network
  there is the last one, and without it that of the app; `delete` leaves the others; `clear` during a download leaves the
  folder empty and nothing installed.
- [ ] Run `.\gradlew.bat :core:data:testDebugUnitTest --tests "*MetroMapRepositoryTest"`: they do not compile. Implement,
  and add `{ maps.clear() }` to the parts of `CacheCleaner`. Run again, with `:app:testDebugUnitTest`: they pass.
- [ ] Commit: `F10-T5 · Download and keep the maps of Metro`.

## Task 5: the screen of the maps

**Files:** create `MetroMapsScreen.kt`, `MetroMapCard.kt`, `MetroMapsViewModel.kt` and `MetroMapPdf.kt` in
`feature/metro/.../maps/`, `values*/strings.xml` and `metro_ic_map.xml`; move `Context.openPage` from `OfficialPage.kt` to
`transit/kit/.../OpenPage.kt`, with its text as `kit_page_failed`; modify `LinesScreen.kt`, `MetroScreen.kt`,
`MetroModule.kt`, `feature/metro/build.gradle.kts` (as that of `:feature:city`), `TopLevelDestination.kt` and
`TransportNavHost.kt`. Tests: `feature/metro/src/test/.../maps/MetroMapsContentTest.kt`, and the test of the lines in
`:transit:kit`.

**Consumes:** `MetroMapRepository`. **Produces:**

```kotlin
fun LinesScreen(/* as now */, top: (@Composable () -> Unit)? = null) // under the header, in every state
fun MetroScreen(/* as now */, onOpenMaps: () -> Unit)
fun MetroMapsScreen(onBack: () -> Unit, onOpenMap: (MetroMap) -> Unit, modifier: Modifier = Modifier)
internal class MetroMapPdf(file: File) : Closeable { // IOException if it cannot be opened, also for a password
    val width: Int; val height: Int
    suspend fun render(bitmap: Bitmap, scale: Float, left: Float, top: Float)
}
@Serializable data object MetroMapsRoute
@Serializable data class MetroMapRoute(val map: String) // the name of a MetroMap
```

| Text | Spanish | English |
|---|---|---|
| Entry and title | Mapas | Maps |
| Cards | Esquemático · Red de Metro · Metro Ligero · Más planos | Schematic · Metro network · Light metro · More maps |
| Last card, below | En la web de Metro | On the website of Metro |
| Actions | Descargar · Cancelar · Actualizar · Borrar · Reintentar | Download · Cancel · Update · Delete · Try again |
| Date | Archivo del %s | File of %s |
| Failure | No se ha podido descargar | Could not be downloaded |
| Credit | Powered by CRTM. Datos en bruto | Powered by CRTM. Raw data |

- [ ] Tests of `MetroMapsContent(maps, actions)`: a map that is not there shows its size (`0,3 MB` in Spanish) and
  "Descargar"; one that is there shows its date and opens with a tap; with an update there is also "Actualizar", and it
  still opens; running shows "Cancelar"; failed shows the text and "Reintentar", and opens if there was one; "Más planos"
  calls with `https://www.metromadrid.es/es/viaja-en-metro/plano-de-metro-de-madrid`; the credit is there; the action of
  each card names its map for TalkBack ("Descargar Esquemático"). In `:transit:kit`: `top` is there also with `NoLines`.
- [ ] Run `.\gradlew.bat :feature:metro:testDebugUnitTest :transit:kit:testDebugUnitTest`: they do not compile. Implement.
  The grid is adaptive, with one column if two do not fit. The view model calls `refreshList()` when it starts. The
  picture of a card is made once with `MetroMapPdf` and kept as PNG in `cacheDir`, with the name of the PDF. If it
  fails, the card has the icon.
- [ ] Run again, with `:feature:city` and `:app` (`DiHealthCheckTest`): they pass.
- [ ] Commit: `F10-T5 · The screen of the maps of Metro`.

## Task 6: the viewer

**Files:** create `MetroMapScreen.kt`, `MapViewport.kt` and `MapFiles.kt` in `feature/metro/.../maps/`,
`feature/metro/src/main/AndroidManifest.xml` and `res/xml/metro_shared_files.xml`; modify `TransportNavHost.kt` and
`TransportApp.kt`. Tests: `MapViewportTest.kt`, `MetroMapContentTest.kt` and `MapFilesTest.kt`.

**Consumes:** `MetroMapPdf`, `MetroMapRoute`, `MetroMapRepository.maps`. **Produces:**

```kotlin
internal data class MapViewport(val page: Size, val screen: Size, val zoom: Float = 1f, val centre: Offset = page.center) {
    fun transformedBy(zoomChange: Float, pan: Offset, focus: Offset): MapViewport // 1f (it all fits) to MAX_ZOOM = 12f
    fun resizedTo(screen: Size): MapViewport
}
fun MetroMapScreen(map: MetroMap, onBack: () -> Unit, modifier: Modifier = Modifier)
internal fun Context.shareMap(file: File, name: String)
internal suspend fun Context.saveMap(file: File, target: Uri) // IOException if it fails
```

- [ ] Tests. `MapViewport`: at first the whole page fits, in the centre; the zoom stays between 1 and 12; the point under
  `focus` does not move when zooming; the page never leaves the screen; a rotation keeps the centre and the zoom.
  `MapFiles`: what is shared and saved has the bytes of the PDF. `MetroMapContent`: a file that cannot be opened shows
  "No se puede abrir el mapa" / "The map cannot be opened", with the way back; "Compartir", "Guardar en el teléfono",
  "Acercar" and "Alejar" are there with those names; the credit is there.
- [ ] Run `.\gradlew.bat :feature:metro:testDebugUnitTest`: they do not compile. Implement:
  - One bitmap has the whole page, and another only what is seen. The second one is made when the gesture stops, and is
    the size of the screen. While moving, the last ones are stretched. Only one render runs at a time.
  - Pinch, drag, double tap (3×), and two buttons for those who cannot pinch. White background also in the dark theme.
  - The zoom and the centre survive a rotation (`rememberSaveable`).
  - To share, copy the PDF to `cacheDir/shared`, which `FileProvider` (`${applicationId}.metromaps`, not exported) gives
    with `ACTION_SEND` and read permission. To save, `CreateDocument("application/pdf")`, so no permission is needed.
  - `TransportApp` hides the bottom bar while the destination is `MetroMapRoute`.
  - If the map is deleted from the settings while its screen is saved, it goes back.
- [ ] Run again, with `:app`: they pass. Commit: `F10-T5 · The viewer of the maps of Metro`.

## Task 7: check it, and the docs

**Files:** `docs/ROADMAP.md` (F10-T5, done, and the counts of tasks), `docs/FEATURES_DONE.md`, `docs/DATA_SOURCES.md` (a
note about the maps and their licence, by hand and outside the generated tables), `docs/testing/TEST_PLAN.md`,
`docs/review/CODE_REVIEW.md` if it lists screens, and `README.md` (ask CRTM about the maps before publishing the app).

- [ ] Run `.\gradlew.bat detekt test testDebugUnitTest assembleDebug :app:lintDebug`: no new problem.
- [ ] On the phone, with the real files: download the three; airplane mode, close the app and open each one; maximum zoom
  with sharp text; rotate; share to another app; save, and open the file from Files; cancel a download; delete one;
  delete the downloaded data in the settings; "Más planos"; dark theme, text at 200 % and TalkBack.
- [ ] Check with Android 8 in an emulator that a map opens, if there is an image of it. If not, say so in the docs.
- [ ] Update the docs, with the numbers of Task 1 and what was not checked. Commit: `F10-T5 · Docs of the maps of Metro`.

The list is only published when the owner pushes, which runs the job. Until then, the app uses the list it has inside.
