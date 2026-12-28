# City Filter of the Alerts: Implementation Plan

**Goal:** a row of chips in "Avisos del servicio" that leaves only the alerts of one city.

**Architecture:** `AlertsUiState` says which cities have alerts and whether an alert matters to one. `AlertsContent`
keeps the chosen city with `rememberSaveable`, so it survives a rotation and is gone when the screen opens again.

**Spec:** [design](../specs/2026-12-29-alerts-city-filter-design.md)

**Review focus:** an alert of several cities, or of the whole country, disappears with a filter; the chip of the chosen
city goes away while it is chosen; the list stays scrolled to the end after a change of city.

## Task 1: the filter

**Files:** `AlertsViewModel.kt`, `AlertsScreen.kt`, `AlertsContentTest.kt` and `values*/strings.xml` of `:transit:kit`;
`docs/FEATURES_DONE.md` and `docs/testing/TEST_PLAN.md`.

**Interfaces**, in `AlertsUiState`:

- `fun citiesWith(chosen: CercaniasArea?): List<CercaniasArea>`: those with alerts, and the chosen one, in order.
- `fun mattersTo(city: CercaniasArea?, match: MatchedAlert): Boolean`: always true if the city is null.

**Steps:**

- [ ] Tests in `AlertsContentTest`: a city keeps its own alerts, the shared ones and those of the country; "Todas" brings
  back the rest; no chips with one city; the chosen chip stays when its alerts end; the choice survives a restoration.
- [ ] Run `./gradlew :transit:kit:testDebugUnitTest --tests "*AlertsContentTest"`: the new ones fail.
- [ ] Implement it, with the text `kit_alerts_all_cities`: "Todas" and "All".
- [ ] Run the tests of `:transit:kit`, and the static checks of the project: all pass.
- [ ] Update the docs and commit.
