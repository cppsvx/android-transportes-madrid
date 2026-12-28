# Test results · 2026-12-28

Only F24: the accessibility of the app. It is not a run of the whole [plan](../TEST_PLAN.md).

Commit: those of F24 · Build: debug · Device: emulator, Android 16 (API 36) · Language: English, and Spanish for the text at 200 %
Feeds: those of 2026-12-28 for the four modes

## Summary

| Feature | Pass | Fail | Blocked | Not run |
|---|---|---|---|---|
| F24 | 7 | 0 | 0 | 2 |

They passed after fixing the failures of below.

## TalkBack

TalkBack was on, and the app was used only with its keyboard shortcuts. What it said was read in its log.

| Case | Result |
|---|---|
| Search for "recoletos", open the station and star it (F24-01) | It works from start to end. Each thing has a name, and the star says its state |
| Type in the search (F24-02) | "6 stops", "2 stops", "No stop matches" |
| 15 min in Aranjuez, with a train of C3 (F24-03) | Only two sentences: "Line C3, Madrid-Chamartín-Clara Campoamor, In 5 minutes", and five minutes later the same with "Now" |
| 4 min in Madrid-Atocha, with many lines and real time | Only "Line C4a, Parla, Now" |
| "Move down" in a favourite (F05-15) | The order changes. TalkBack goes back to the top of Home |

## Text at 200 % and contrast

`AccessibilityTest` passes in the light and the dark theme, in English and in Spanish (F24-06). It goes through Home, search, stops of Metro and Cercanías, lines, map, planner, journeys, alerts, bikes, car parks, fares, nearby stops, favourites, settings and the introduction. No text is cut, and no contrast is below the minimum of the WCAG (AA).

Home, a stop, the planner and the map were also looked at by eye, in Spanish and dark (F24-07): no word is broken, and nothing is over something else.

## Without dragging

| Case | Result |
|---|---|
| Tap the handle of a favourite (F24-08) | With two favourites, the menu of the first one has only "Move down". The order changes and is kept after a force-stop. Dragging works, and does not open the menu |
| Only with the keyboard (F24-09) | The focus goes through Home, the search and its results, and the top of a stop, in the order of the screen. The menu opens and moves the favourite |
| The menu with TalkBack | "Move Madrid-Recoletos", "Move down", and then it stays on the handle of the same stop |

## Failures (most serious first)

### [Medium] TalkBack did not say that the results of a search had changed — F24-02
- **Fixed** in F24-T1.

### [Medium] TalkBack did not say that a line was about to leave — F24-03
- **Fixed** in F24-T1, for a stop and for a journey.

### [Low] The buttons of two stops with the same name were the same — F24-04
- Expected: TalkBack says which side of the street each star is for.
- Actual: "Prado - Atocha, favourite" in both.
- **Fixed** in F24-T1: they also say the number of the stop.

### [Low] The buttons inside a row were of 40 dp — F24-06
- Expected: 48 dp, as in the rest of the app.
- Actual: in a search result, the area of the star was over part of the one of the map button.
- **Fixed** in F24-T2, for every row.

## Blocked and not run

| Case | Reason |
|---|---|
| F24-04, F24-05 | Not heard with TalkBack. Their texts are in the unit tests |
| TalkBack in the planner, the map and the widgets | Not tried |
| The widgets at 200 % | `AccessibilityTest` does not open them |
| Text of the map | It is drawn by the map, so the checks cannot see it |
| Switch Access | Not tried. The keyboard moves the focus in a similar way |
| A real phone | Only this emulator was used |

## Other observations

- `AccessibilityTest` needs the server of the alerts of Renfe. Once it did not answer, the app said it with "Reintentar", and the test failed. The two whole runs after that one passed.
- Once, the system of the emulator restarted in the middle of `AccessibilityTest`, and once the app closed inside Compose while a test ended (`SlotWriter.moveSlotGapTo`). Neither happened again, and their reasons are not known. The tests use the new rule of Compose (`v2`) since then.
- `OfflineTest` and `AccessibilityTest` could tap a recent search instead of a stop with the same name, and then the planner did not go on. Now they wait for the results. It was probably the failure without a reason of [the results of F23](2026-12-28-emulator-api30.md).
