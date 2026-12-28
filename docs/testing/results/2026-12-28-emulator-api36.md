# Test results · 2026-12-28

Only F24: the accessibility of the app. It is not a run of the whole [plan](../TEST_PLAN.md).

Commit: those of F24 · Build: debug · Device: emulator, Android 16 (API 36) · Language: English
Feeds: those of 2026-12-28 for the four modes

## Summary

| Feature | Pass | Fail | Blocked | Not run |
|---|---|---|---|---|
| F24 | 3 | 0 | 0 | 2 |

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

## Failures (most serious first)

### [Medium] TalkBack did not say that the results of a search had changed — F24-02
- **Fixed** in F24-T1.

### [Medium] TalkBack did not say that a line was about to leave — F24-03
- **Fixed** in F24-T1, for a stop and for a journey.

### [Low] The buttons of two stops with the same name were the same — F24-04
- Expected: TalkBack says which side of the street each star is for.
- Actual: "Prado - Atocha, favourite" in both.
- **Fixed** in F24-T1: they also say the number of the stop.

## Blocked and not run

| Case | Reason |
|---|---|
| F24-04, F24-05 | Not heard with TalkBack. Their texts are in the unit tests |
| TalkBack in the planner, the map and the widgets | Not tried |
| A real phone | Only this emulator was used |
