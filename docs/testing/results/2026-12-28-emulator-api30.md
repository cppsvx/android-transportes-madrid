# Test results · 2026-12-28

Only F23: every screen without a connection, and the download of the first run. It is not a run of the whole [plan](../TEST_PLAN.md).

Commit: those of F23-T2 and F23-T3 · Build: debug · Device: emulator, Android 11 (API 30) · Language and theme: English, light
Feeds: those of 2026-12-27 for the four modes

## Summary

| Feature | Pass | Fail | Blocked | Not run |
|---|---|---|---|---|
| F23 | 11 | 0 | 0 | 0 |

They passed after fixing the failures of below.

## Screens in airplane mode

Each one was opened by hand from a cold start, with the data of the four modes. None crashed. "Retry" is a button.

| Screen | What it shows without a connection |
|---|---|
| Home | Everything; the weather says that it is not possible to know it, with "Retry" |
| Search, nearby stops | They work as with a connection |
| Stop of Cercanías | The timetable and its date, and that there is no real time |
| Stop of EMT, station of Metro | As with a connection: they have no real time |
| Lines of Metro, Cercanías and interurban buses | They work as with a connection |
| Map | The stops, over the background that was already seen |
| Planner | It finds journeys, with the times of the timetable |
| Service alerts | They are not available, with "Retry" |
| Bikes, map and list | The stations are not available, with "Retry" |
| Car parks, map and list | The car parks, their hours and their prices. The free spaces are not known, with "Retry" |
| Fares, settings | They work as with a connection |
| Favourites | Its placeholder |

Other conditions, with `OfflineTest`:

| Condition | Result |
|---|---|
| Without data (F23-02) | The search, the alerts, the lines, the map and a stop say that the stops will be downloaded when there is a connection |
| The connection comes back (F23-04) | The four downloads ended by themselves in about 15 s |
| A network that does not answer (F23-03) | The same messages as in airplane mode, in less than 30 s |

## First download

Each case started with `pm clear`. The four modes took between 10 and 15 s.

| Case | Result |
|---|---|
| Introduction open, and then skipped (F23-06) | Nothing is downloaded before. After it, with Wi-Fi, the card counts to 4 and disappears |
| Airplane mode after it, from a cold start (F23-07) | All the screens work. The map has its stops on a plain background, with its message, because it was never opened with a connection |
| Mobile data (F23-08) | The card waits for Wi-Fi. "Download now" downloads the four modes |
| "Download now" without a network, which returns later (F23-09) | It downloads by itself |
| Force-stop in the middle (F23-10) | After opening the app it continues in about 5 s |
| About 12 MB of storage (F23-11) | Two modes, and the message of failure. With space again, "Retry" downloads the rest |

## Failures (most serious first)

### [Medium] Without data and without a connection, "Retry" did nothing — F23-04
- Expected: the screen says that the download waits for a connection.
- Actual: the screen did not change, although the download was waiting. It happened in all the screens that need stops.
- **Fixed** in F23-T2.

### [Low] With a network that does not answer, the car parks took more than a minute to say it — F23-03
- Expected: a message after some seconds.
- Actual: nothing after 60 s, because the limit of 10 s is for each address of the server, and this one has several. The weather, the bikes and the alerts had the same limit.
- **Fixed** in F23-T2: 15 s for each request.

### [Low] After closing the app in the middle of a download, it said that there was no connection — F23-10
- Expected: the download continues soon, and the text is true.
- Actual: with a connection, "There is no connection" for about 25 s, until WorkManager tried again.
- **Fixed** in F23-T3: the text only says what it waits for, and the wait is of 10 s at most.

## Blocked and not run

| Case | Reason |
|---|---|
| The widgets | They were not looked at in the launcher |
| Other devices | Only this emulator was used |
| Spanish and text at 200 % | Only the introduction, the card of the first download and the first part of the settings: nothing is cut |

## Other observations

- With no free storage at all, the app closes when it starts: Room cannot create the database. YouTube closed too in the same conditions.
- Once, `OfflineTest` did not find a row of the form of the planner in 20 s. It has not happened again in the later runs, so the reason is not known.

## Settings restored

Airplane mode and the `iptables` rules, at the end. The emulator was started with `-read-only`, so it keeps nothing.
