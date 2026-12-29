# Layers of Bikes and Car Parks: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or
> superpowers:executing-plans to implement this plan task-by-task.

**Goal:** the bikes and the car parks are two more layers of the Map tab.

**Architecture:** `:core:map` draws `MapMarks` over the stops, on the style that is already loaded. `:transit:kit` defines
`PlaceLayer`, which a feature implements and `:app` gives to `MapScreen`, so the kit does not know the features.

**Tech stack:** Kotlin, Compose, MapLibre, Koin, Robolectric.

**Spec:** [design](../specs/2026-12-29-map-bikes-parking-layers-design.md)

## Global constraints

- On `main`, without a branch. Commit by path: there is an unrelated `.kotlin/sessions` file in the index.
- Every text in `values` (Spanish) and `values-en`. Reuse those that exist: `bikes_title`, `parking_title`,
  `bikes_system_unavailable`, `parking_free_unavailable`.
- `BikesMap` and `CarParksMap` keep looking and working as now.

## Review focus

- No timetable was downloaded and a place layer is on: there is a map, not "no stops". (Task 2)
- The map goes to Valencia with the bikes on: the row goes away and the layer is not lost. (Task 2)
- Every row is hidden: the sheet says that there is nothing; with only place layers, it does not. (Task 2)
- The operators do not answer: a notice, and a map that still works. (Task 3)
- The background loads again (theme, retry) with a layer on: its marks come back. (Task 4, on a device)

## Task 0: the stations of BiciBinRivas

**Files:** `BikeStations.kt` (`:core:common`), `DataModule.kt` (`:core:data`), `BikeSystemUi.kt` and `values*/strings.xml`
(`:feature:bikes`); `README.md`, `docs/DATA_SOURCES.md`, `docs/FEATURES_DONE.md`, `docs/ROADMAP.md`,
`docs/review/CODE_REVIEW.md`. Tests: `GbfsBikeSourceTest.kt`, `BikesContentTest.kt`.

**Produces:** `BikeSystem.RIVAS`, last in the enum. Its name is saved with the favourites, so it cannot change later.

- [ ] Look at what the feed, `https://rivas.publicbikesystem.net/customer/gbfs/v2/gbfs.json`, answers now. Save a few of
  its stations as a fixture. If it needs something that `GbfsBikeSource` does not read, stop and say so.
- [ ] Tests: `GbfsBikeSource` reads the bikes and the docks of the fixture; `BikesContentTest` shows a station of
  BiciBinRivas with the name of its operator, and names it when it does not answer.
- [ ] Run `.\gradlew.bat :core:network:test :feature:bikes:testDebugUnitTest`: they do not compile.
- [ ] Add the operator: its URL, the name "BiciBinRivas", a ring of `colorScheme.tertiary`, and the credit "Origen de los
  datos: BiciBinRivas. Datos procesados" / "Data source: BiciBinRivas. Processed data". It names no licence.
- [ ] Docs: the app uses it by decision of the owner on 2026-12-29, without a licence or a permission. The line of the
  README about asking stays open, to do before publishing the app. The rule of CODE_REVIEW that it must not be in the app
  says this instead.
- [ ] Run the tests again, with those of `:core:data`: all pass. Commit: `F17-T3 · Add the stations of BiciBinRivas`.

## Task 1: marks over the map of stops

**Files:** create `core/map/.../MapMarks.kt`; modify `BikeLayers.kt`, `CarParksMap.kt`, `StopsMap.kt`, `Tapped.kt` and
`core/common/.../GeoArea.kt`. Tests: `core/map/.../MapMarksTest.kt`, `core/common/.../GeoAreaTest.kt` (create if missing).

**Produces:**

```kotlin
sealed interface MapMarks
class BikeMarks(val stations: List<GenericBikeStation>, val colours: Map<BikeLevel, ModeAccent>,
    val rings: Map<BikeSystem, Color>, val onClick: (BikeStationRef) -> Unit) : MapMarks
class CarParkMarks(val carParks: List<CarParkNow>, val colours: Map<ParkingLevel, ModeAccent>,
    val onClick: (id: String) -> Unit) : MapMarks

fun StopsMap(/* as now */, marks: List<MapMarks> = emptyList())
fun GeoArea.overlaps(other: GeoArea): Boolean
```

- [ ] Tests. `GeoArea`: Madrid overlaps the region, Valencia does not, and an area inside another overlaps it.
  `Tapped`: a feature of `toBikeFeatures()` becomes `Tapped.Bike(ref)`, one of `toCarParkFeatures()`
  `Tapped.CarPark(id)`, and one of `toFeatures()` is still `Tapped.OneStop`. Extract `Feature.toTapped(): Tapped?` for it.
- [ ] Run `.\gradlew.bat :core:map:testDebugUnitTest :core:common:test`: they do not compile.
- [ ] Extract `bikeLayers(colours, rings, hasFonts): List<Layer>` and `carParkLayers(colours, hasFonts): List<Layer>`, used
  by the maps that exist and by the marks.
- [ ] In `MapMarks.kt`, an effect per kind of marks adds its source and layers to `state.loaded.style`, above `FOCUS`, so
  that they are over the stops and under the user. New data only changes the source. It removes them when the marks
  leave or their colours change. As `showBikes`, it does nothing on a style that is not fully loaded.
- [ ] `tappedAt` also looks at the layers of the marks that are shown, and only at those. `StopsMap` calls their `onClick`.
- [ ] Run the tests again: all pass. Commit: `F07 · The map of stops can also have bikes and car parks`.

## Task 2: the place layers of the map screen

**Files:** create `transit/kit/.../map/PlaceLayer.kt`; modify `MapScreen.kt`, `MapLayers.kt`, `MapViewModel.kt` and
`values*/strings.xml` of `:transit:kit`. Test: `MapContentTest.kt`.

**Consumes:** `MapMarks`, `StopsMap(marks)`, `GeoArea.overlaps`. **Produces:**

```kotlin
class PlaceLayer(val id: String, @StringRes val nameRes: Int, @DrawableRes val iconRes: Int,
    val accent: @Composable () -> ModeAccent, val load: @Composable (user: GeoPoint?) -> PlaceLayerState)
class PlaceLayerState(val marks: MapMarks?, val notice: @Composable () -> Unit = {}, val sheet: @Composable () -> Unit = {})

fun MapScreen(/* as now */, places: List<PlaceLayer> = emptyList())
```

`load` is only called while the layer is on, and that is what starts and stops the network.

- [ ] Tests in `MapContentTest`: the rows are off at first; a tap turns one on without closing the sheet or touching the
  modes; outside the region the rows are not offered and what was on stays on; `NoStops` with a place layer on shows
  "map with 0"; `NoStops` without one still offers "Reintentar"; without modes but with places, the text of no layers is
  not there; the choice survives a restoration.
- [ ] Run `.\gradlew.bat :transit:kit:testDebugUnitTest --tests "*MapContentTest"`: the new ones fail.
- [ ] `MapViewModel` exposes `area: StateFlow<GeoArea?>`. The places are offered if it is null or overlaps the region,
  `GeoArea(south = 39.88, west = -4.58, north = 41.17, east = -3.05)`.
- [ ] `MapScreen` keeps the ids that are on with `rememberSaveable`, calls `load` for each inside `key(id)`, gives the marks
  to `StopsMap`, and shows the notices next to that of the location, and the sheets.
- [ ] `LayerRow` receives a name and a badge. That of a place is as in `IconCard`: a `ModeSurface` of 40 × 32 dp.
- [ ] Change `kit_map_layers_none` to "La app no tiene nada en esta zona." and "The app has nothing in this area.", and the
  test that reads it.
- [ ] Run the tests of `:transit:kit`: all pass. Commit: `F07 · The map screen accepts layers of other features`.

## Task 3: the bikes and the car parks as layers

**Files:** create `feature/bikes/.../BikesLayer.kt` and `feature/city/.../parking/ParkingLayer.kt`; modify
`TransportNavHost.kt`. Tests: `BikesLayerTest.kt` and `ParkingLayerTest.kt`.

**Consumes:** `PlaceLayer`, `PlaceLayerState`. **Produces:** `val bikesLayer: PlaceLayer` and `val parkingLayer: PlaceLayer`.

- [ ] Tests of `internal fun bikesLayerState(...)` and `parkingLayerState(...)`, composables that receive the state of
  their view model and the callbacks: loading has no marks and no notice; loaded has a mark per station or car park; an
  operator that fails shows `bikes_system_unavailable` and keeps the stations of the other; without free spaces, every
  car park is there and the notice is `parking_free_unavailable`; `onClick` shows the sheet with that name.
- [ ] Run `.\gradlew.bat :feature:bikes:testDebugUnitTest :feature:city:testDebugUnitTest`: they do not compile.
- [ ] Implement them with `BikesViewModel`, `ParkingViewModel`, `levelAccents()`, `systemRings()`, `UnavailableSystems`,
  `NoFreeSpaces`, `BikeStationSheet` and `CarParkSheet`. To open a car park also calls `refreshDetails(id)`. What is
  open is kept with `rememberSaveable`.
- [ ] Only the `MapScreen` of `MapRoute` receives `places = listOf(bikesLayer, parkingLayer)`.
- [ ] Run the tests again: all pass. Commit: `F17, F18 · The bikes and the car parks are layers of the map`.

## Task 4: check it, and the docs

**Files:** `docs/FEATURES_DONE.md` (F07, F17, F18), `docs/testing/TEST_PLAN.md`, `docs/review/CODE_REVIEW.md`.

- [ ] Run `.\gradlew.bat detekt testDebugUnitTest assembleDebug :app:lintDebug`: no new problem.
- [ ] On an emulator: both layers on over the stops, in light and dark; tap a bike station, a car park, a stop and a
  cluster; change the theme with them on; follow the user, whose dot is over the marks; go to Valencia; airplane mode;
  turn both off and see in the log that the requests end.
- [ ] Update the docs, with what was not checked, and commit: `F07 · Docs of the layers of bikes and car parks`.
