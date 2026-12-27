# Test results · 2026-12-28

Only F23-T2: every screen without a connection. It is not a run of the whole [plan](../TEST_PLAN.md).

Commit: the one of F23-T2 · Build: debug · Device: emulator, Android 11 (API 30) · Language and theme: English, light
Feeds: those of 2026-12-27 for the four modes

## Summary

| Feature | Pass | Fail | Blocked | Not run |
|---|---|---|---|---|
| F23 | 5 | 0 | 0 | 0 |

They passed after fixing the two failures of below.

## Screens in airplane mode

Each one was opened by hand from a cold start, with the data of the four modes. None crashed. "Try again" is a button.

| Screen | What it shows without a connection |
|---|---|
| Home | Everything; the weather says that it is not possible to know it, with "Try again" |
| Search, nearby stops | They work as with a connection |
| Stop of Cercanías | The timetable and its date, and that there is no real time |
| Stop of EMT, station of Metro | As with a connection: they have no real time |
| Lines of Metro, Cercanías and interurban buses | They work as with a connection |
| Map | The stops, over the background that was already seen |
| Planner | It finds journeys, with the times of the timetable |
| Service alerts | They are not available, with "Try again" |
| Bikes, map and list | The stations are not available, with "Try again" |
| Car parks, map and list | The car parks, their hours and their prices. The free spaces are not known, with "Try again" |
| Fares, settings | They work as with a connection |
| Favourites | Its placeholder |

Other conditions, with `OfflineTest`:

| Condition | Result |
|---|---|
| Without data (F23-02) | The search, the alerts, the lines, the map and a stop say that the stops will be downloaded when there is a connection |
| The connection comes back (F23-04) | The four downloads ended by themselves in about 15 s |
| A network that does not answer (F23-03) | The same messages as in airplane mode, in less than 30 s |

## Failures (most serious first)

### [Medium] Without data and without a connection, "Try again" did nothing — F23-04
- Expected: the screen says that the download waits for a connection.
- Actual: the screen did not change, although the download was waiting. It happened in all the screens that need stops.
- **Fixed** in F23-T2.

### [Low] With a network that does not answer, the car parks took more than a minute to say it — F23-03
- Expected: a message after some seconds.
- Actual: nothing after 60 s, because the limit of 10 s is for each address of the server, and this one has several. The weather, the bikes and the alerts had the same limit.
- **Fixed** in F23-T2: 15 s for each request.

## Blocked and not run

| Case | Reason |
|---|---|
| The widgets | They were not looked at in the launcher |
| Other devices, Spanish and text at 200 % | Only this emulator was used |

## Other observations

- Once, `OfflineTest` did not find a row of the form of the planner in 20 s. It has not happened again in the later runs, so the reason is not known.

## Settings restored

Airplane mode and the `iptables` rules, at the end. The emulator was started with `-read-only`, so it keeps nothing.
