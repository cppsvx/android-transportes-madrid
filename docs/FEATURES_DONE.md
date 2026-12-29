# Features done

One card per finished feature. Created when the feature's tasks start shipping; updated in the same change that ticks the task in [ROADMAP.md](ROADMAP.md).

Card format:

```
## Fxx · Name
- **Level:** N
- **Done:** YYYY-MM-DD (tasks: Fxx-T1..Tn)
- **What it does:** one paragraph, user-visible.
- **How to verify:** concrete steps.
- **Notes:** deviations from the plan, follow-ups, known gaps.
```

---

## F00 · Project skeleton: modules, DI, navigation
- **Level:** 0
- **Done:** 2026-12-24 (tasks: F00-T1..T4)
- **What it does:** the app has a bottom bar with four tabs: Home, Map, Planner and Favourites, in Spanish or English. Home lists the four transport modes; the other tabs say what they will show and that it is not available yet. Behind it, the module graph that later tasks fill is in place, wired with Koin.
- **How to verify:** run `./gradlew detekt testDebugUnitTest assembleDebug`, install and open the app: it lists Metro, Cercanías, EMT bus and interurban bus. `TransportMode` (`:core:common`) is used by `HomeScreen` (`:app`) and `MetroFeature` (`:feature:metro`). In a debug build, Logcat tag `DiHealth` shows `DI health check passed`. The list itself comes from `TransportModeRepository`, injected into `TransportModesViewModel`. For the tabs, run `./gradlew :app:connectedDebugAndroidTest`, or by hand: open each tab, rotate the phone (the tab stays selected), then press back (it returns to Home, and a second back leaves the app). For a deep link: `adb shell am start -n com.vxmad.transport/.MainActivity -d transportemadrid://app/planner`. For the secret check: put `release.DEMO=some-long-value` in `secrets.properties`, `git add` a file that contains `some-long-value`, and run `./gradlew assembleRelease`: it fails and names the file and line. Undo both afterwards.
- **Notes:**
  - `:core:common` and `:core:network` are pure Kotlin/JVM modules (D1); the others are Android libraries.
  - `minSdk` and `compileSdk` are set once in `settings.gradle.kts`. The Android Gradle Plugin version there must match `agp` in `libs.versions.toml`.
  - Kotlin is 2.5.0, kotlinx-serialization 1.13.0 and `compileSdk` 37.1, which Compose 1.13 needs. Room, KSP and kotlinx-datetime are in use since F02.
  - New Koin modules must be included in `appModule` (`:app`). The feature modules are empty until their features start.
  - The DI health check lives in the `debug` source set of `:app`; `release` has an empty version. It crashes the app at startup and names every broken binding. `DiHealthCheckTest` runs the same check on `appModule` without a device.
  - The check creates every binding with the examples in `sampleParameters`, since F03-T3. A binding that needs another runtime parameter (including `SavedStateHandle`) is reported as broken until its example is there.
  - Routes and tabs are in `TopLevelDestination.kt`, the graph in `TransportNavHost.kt` and the bottom bar in `TransportApp.kt` (`:app`).
  - Deep links are `transportemadrid://app/home|map|planner|favourites`. The manifest has no intent filter for them, so other apps and web pages cannot open them by link; widgets and notifications can, with an explicit intent. `MainActivity` is `singleTask`: there is only one, and a link that arrives while the app is open is followed in place.
  - A tab is highlighted while a screen of its graph is showing. Home has a nested graph since F03-T2, and Map since F07-T1; another tab needs its own when it gets its first detail screen.
  - `DiHealthCheckTest` runs on Robolectric, because the database needs an Android context.
  - **Static analysis:** `./gradlew detekt` checks every Kotlin file, build scripts included, with the ktlint rules. Exceptions to the defaults are in `config/detekt/detekt.yml`. It uses an alpha of detekt 2, because detekt 1 does not work with AGP 9; move to the stable release when there is one.
  - **Unit tests:** every module has JUnit. The feature modules other than Metro have no logic yet, so they have no tests either. The root `testDebugUnitTest` task runs the tests of the JVM modules and of `build-logic`; a new JVM module must be added there.
  - **Version:** tag `v1.2.3` gives `versionCode` 10203 and `versionName` 1.2.3. Later commits keep the code and get a name like `1.2.3-4-gabc1234`, so tag before every upload to Play. There are no tags yet, so the app is `0.0.0-g<hash>` with code 1. Tags with a suffix (`v1.0.0-rc1`) are ignored. CI must fetch the tags.
  - **Keys:** `secrets.properties` (ignored by Git) holds `debug.NAME` and `release.NAME`; see `secrets.properties.example`. No key is in use yet. A listed key that is missing is empty in debug and an error in release.
  - **Secret check:** `checkCommittedSecrets` runs before every release build of `:app`. It looks in the tracked files for the values of `secrets.properties`, some common key formats and keystore files. It reads UTF-8 and UTF-16, which Windows PowerShell 5.1 writes. It does not look in the Git history.

---

## F01 · Design system and theme
- **Level:** 0
- **Done:** 2026-12-25 (tasks: F01-T1..T3)
- **What it does:** the app has its own colours, in a light and a dark theme that follow the phone's setting, one accent colour per transport mode, and its own typeface, Jost. Behind it there is a kit of components for the screens to come: list cell, chip row, section header, loading, empty and error states, pull to refresh and alert badge.
- **How to verify:** run `./gradlew detekt testDebugUnitTest assembleDebug`. In Android Studio, open the previews of `ModeSurface.kt` (`:core:designsystem`) and of the `*ThemePreview.kt` file in `src/debug` of each feature module: each one has a light and a dark version. On a phone, change the theme with `adb shell cmd uimode night yes` (back with `no`) and open the app. For the type scale, open the previews of `Typography.kt`: one of them shows every style at 200 %. For the components, open the previews of the `component` package, all in light and dark. To see one on a phone with a debug build: `adb shell am start -n com.vxmad.transport/androidx.compose.ui.tooling.PreviewActivity --es composable com.vxmad.transport.core.designsystem.component.ScreenStatesKt.ErrorStatePreview`.
- **Notes:**
  - Tokens are in the `theme` package of `:core:designsystem`: `MaterialTheme.colorScheme`, `MaterialTheme.shapes`, `MaterialTheme.modeColors` and `Spacing`. Wrap previews in `TransporteMadridTheme` and annotate them with `@ThemePreviews`.
  - The theme does not use dynamic colour (the colours of the wallpaper), so that the accents always contrast with the surfaces around them. `ModeColorsTest` checks those contrasts in both themes.
  - The window shows before Compose draws, so `themes.xml` in `values` and `values-night` of `:app` repeats the background colour of each scheme. Change them together.
  - Metro is white, so it needs a border on light backgrounds. `ModeSurface` draws it.
  - The roadmap gives no colour for interurban buses; they are green, like the real ones.
  - The font is the variable `Jost[wght].ttf` of the Google Fonts repository (135 KB), under the SIL Open Font License 1.1, which allows embedding it if the licence goes with it: it is in `assets/licenses/jost-OFL.txt`. Regular, medium and bold are available; add other weights in `Typography.kt`.
  - Jost looks smaller than Roboto, so the title, body and label sizes are up to 2 sp larger than those of Material 3.
  - The components are `ListCell`, `ChipRow`, `SectionHeader`, `LoadingState`, `EmptyState`, `ErrorState`, `RefreshableContent`, `AlertBadge`, `StaleBadge` (since F02-T4), and `WarningBanner` and `ChipFlow` (since F04). They have no automated tests: only previews.
  - `ErrorState` always has a retry button: `onRetry` is a required parameter.
  - The loading, empty and error states do not scroll by themselves. Put them inside something that does.
  - TalkBack users cannot pull to refresh: a screen with `RefreshableContent` also needs a button or similar.
  - `:core:designsystem` exposes Material 3 and the preview annotations with `api`. A module with UI only needs the Compose plugin, `buildFeatures.compose` and this module.

---

## F02 · Data pipeline: feeds, cache, refresh
- **Level:** 1
- **In progress:** F02-T1 to T3 done on 2026-12-25, F02-T4 to T7 on 2026-12-26. F02-T8 is built, but it has no key of EMT and is not running anywhere
- **What it does:** the app downloads the timetables of Cercanías, EMT and the interurban buses by itself, over Wi-Fi, and keeps them up to date. Home says when each one was last updated. If an update fails, it shows an "Out of date" badge and a button to try again. Behind it, a script checks every feed the app plans to use, and writes in [DATA_SOURCES.md](DATA_SOURCES.md) whether it works, what it contains and under which licence. A parser reads the timetables that the operators publish as GTFS, and a database keeps them on the phone, so stops, routes and scheduled departures can be read without a connection. For Cercanías, those departures can also have real time: delays, cancellations and added trains.
- **How to verify:** run `./gradlew :tools:feeds:run` (needs the network, about half a minute). It ends well, with every feed `VERIFIED` except F10 (`BROKEN`) and F17c (`UNLICENSED`), and updates the tables of DATA_SOURCES.md and the texts in `docs/licenses`. `./gradlew :tools:feeds:test` runs its tests without the network. For the parser, run `./gradlew :core:network:test`; its fixtures are in `src/test/resources/gtfs`. For the cache, run `./gradlew :core:data:testDebugUnitTest`. To import the real feeds on a phone and check the limits of [D12](DECISIONS.md), run `./gradlew :core:data:connectedDebugAndroidTest` (about 110 MB of data and two minutes) and look at the Logcat tag `RealFeedsImport`. If the test process crashes, Gradle can still say `BUILD SUCCESSFUL`, so check that the tag has lines. For the updates, open the app on Wi-Fi: Home shows "Updating the timetable…" and then the time, and the Logcat tag `FeedRefresh` has a line per feed. `adb shell dumpsys jobscheduler com.vxmad.transport` lists a job for each feed; after `adb shell am force-stop com.vxmad.transport` and opening the app, they are there again with the same times. To see the badge, use an emulator with root: block the network with `iptables -I OUTPUT -p tcp --dport 443 -j REJECT`, move the clock forward a day, and stop and open the app. For real time, run `./gradlew :core:data:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.vxmad.transport.core.data.realtime.RealTimeRenfeTest"` while there are trains, and look at the Logcat tag `RealTimeRenfe`: it has the next live train of each station and its delay.
- **Notes:**
  - The script is the module `:tools:feeds`. It is a JVM program for developers: no other module depends on it, so it is not in the APK.
  - "Every row has a verified URL and licence" is not possible for two feeds. The Metro timetable is not published now, and BiciBinRivas has no licence. They are flagged, with the next step in DATA_SOURCES.md.
  - The licence of BiciMAD is contradictory, and Open-Meteo is only for non-commercial use. Both are marked `VERIFIED` because their terms were read, but they depend on the app having no ads or subscriptions.
  - `GtfsSummary` only counts rows and reads dates. The real parser is `GtfsReader`.
  - The script does not run by itself. Run it before a task that uses a feed; CI (F25-T1) could run it on a schedule.
  - **Parser:** `GtfsReader` (`:core:network`, package `gtfs`) reads a feed as a stream and passes it to a `GtfsHandler`, one route, trip or stop at a time. `keepRoute` chooses the routes; the trips, stops, services and shapes of the others are skipped.
  - A malformed row is left out and reported as a `GtfsRowError` with the table, the line and a `GtfsProblem`. A feed that cannot be used at all ends in a `GtfsException`.
  - The rows of a trip, and those of a shape, must be together in the file. GTFS does not promise it, but the three real feeds do it. If one stops doing it, the import fails with `GtfsException.NotGrouped` instead of mixing up trips.
  - The parser gives `frequencies.txt` as it is. Whether to expand it depends on the feed: EMT's must not be expanded (DATA_SOURCES.md, row F12).
  - It was compared once with another program on the real feeds of 2026-12-25: the same routes, trips, stops and stop times, and no rejected rows.
  - **Cache:** `TransitDatabase` (`:core:data`, package `cache`). How it stores the timetables, and why, is in [D12](DECISIONS.md). `TransitFeed` lists the feeds. That of Metro has no timetable (F10).
  - `FeedUpdater.update(feed)` downloads a feed, if the server has a new version, and imports it. It does one feed at a time.
  - There is a repository for each kind of data: `StopRepository`, `RouteRepository` and `DepartureRepository`. They give a `Flow` of `Cached`: the value and the `FeedStatus` of its feed. The models are in `:core:common`.
  - Data is stale if the last update failed, if it is older than three refresh intervals, or if its timetable has ended. The status is worked out when the data is read or changes, not as time passes.
  - `DepartureRepository` gives only scheduled times. It leaves out the last stop of each trip, and stops where the vehicle only lets people off.
  - A stop without an exact time in the feed gives no departures. None of the three feeds has any now.
  - Departures of a station do not include those of its platforms (`parent_station`). No feed uses it now.
  - The tests of `:core:data`, and `DiHealthCheckTest` in `:app`, use Robolectric with Android 16 (`robolectric.properties`), and download it the first time.
  - The database schema is exported to `core/data/schemas`. A change needs a new version and a migration.
  - **Updates:** `FeedRefresher` (`:core:data`, package `refresh`) has one periodic WorkManager job per feed, with the `refreshInterval` of `TransitFeed`. The jobs need a network without data limits, and enough battery and storage. `TransportApplication` schedules them each time it starts, which changes nothing if they exist. **If the app starts to read a feed in another way, increase its `readerVersion` in `TransitFeed`:** the phones that already have the app then update it when they open the new version, as soon as the network allows it, also if the source has not changed. For a feed with a published snapshot, the new rows come when the daily job publishes them.
  - A failed update is tried again after 10 minutes, then 20, 40 and so on, up to 6 attempts; then it waits for the next period. A feed that cannot be read is not tried again until then.
  - The button on Home makes one attempt, on any network, mobile data included. It appears only if the data is stale or missing.
  - Without a connection the jobs wait instead of failing, so the badge appears when the data is three intervals old, not at once.
  - Force-stopping an app removes its jobs from Android until it is opened again. WorkManager then restores them.
  - WorkManager is started by `TransportApplication`, not by its own initializer, so that Koin can create the workers. A new worker needs an entry in `FeedWorkerFactory`, or a factory of its own.
  - The workers start together and wait for each other, and Android stops a job after 10 minutes. With the screen off, the first download took 5 minutes and 20 seconds in total on a moto g86. If a slower phone does not finish, the job runs again later, with less to wait for.
  - The first update, Home and the kill were checked on the phone. The failed update, the retry and the texts at 200 % were checked on an Android 16 emulator, because blocking the network needs root.
  - **Real time:** `LiveDepartureRepository.departures` (`:core:data`) gives the timetable at once, and then a new value every 30 seconds with `LiveDeparture`s and a `RealTimeState`. Collect it only while the screen is visible. A mode without a `RealTimeSource` has the state `UNSUPPORTED`; if the network fails or the predictions are too old (F12-T4), the state is `UNAVAILABLE`. Both give scheduled times.
  - `TripUpdateMatcher` (`:core:network`, package `gtfsrt`) has the logic, without Android. The feed is read as JSON, so there is no library for protocol buffers.
  - Renfe gives only the arrival at the next stop of each train. Its delay is applied to the stops after it. A train that arrives early is not expected to leave early.
  - Around midnight Renfe gives trips the service of the wrong day, and some times are a day late. `RenfeTripUpdates` corrects it by matching the number of the train and the time (DATA_SOURCES.md, row F11).
  - Trains more than 2 hours late are not found. Trips of `frequencies.txt` cannot be matched, and Cercanías has none.
  - The check with real trains was made at 00:37, with 16 trains running and only one that still had stops left at the end; it had its prediction. Repeat it in the daytime, with more trains. Renfe had no cancelled or added trains then, so those are checked only with fixtures.
  - The screen of a stop uses it since F04-T2.
  - **Bikes:** `GbfsClient` (`:core:network`, package `gbfs`) reads GBFS 2: `discover`, and then the stations, their status and the number of free bikes. They are separate because the stations change rarely and the status every few seconds; `LiveValue.timeToLive` says how long to wait. F17 uses it.
  - BiciMAD counts apart the bikes left next to a full station (`num_bikes_overflow`); they are not in `bikesAvailable`. It publishes no free bikes, so their count is null and not 0.
  - **Snapshots (F02-T7):** the design is in [D13](DECISIONS.md). `:tools:snapshots` makes the files, `tools/snapshots/publish.sh` uploads them, and `PublishedSnapshots` (`:core:data`, package `feed`) downloads them. `FeedUpdater` tries it first, and the feed of the operator if it fails; the Logcat tag `FeedUpdater` says why.
  - The code that turns GTFS into rows, `TransitFeed` and the tables moved from `:core:data` to the new `:core:feeds`, which has no Android. The schema of the database did not change.
  - To check the snapshots, run `./gradlew :tools:snapshots:run` (needs the network, under a minute): it leaves three `.db.gz` and three `.json` in `tools/snapshots/build/snapshots`, and fails if a feed is missing, expired or has too many mistakes. To load them on a phone before they are published, copy them to a folder such as `/data/local/tmp/snapshots`, and run `RealSnapshotsImportTest` with the instrumentation argument `snapshots` and that folder. Without the argument it uses the published ones.
  - The workflow "Snapshots" runs every day, and when the code that makes them changes on `main`. It can also be started by hand in GitHub Actions. The first run, on 2026-12-26, published the three modes, and a phone loaded them with `RealSnapshotsImportTest`.
  - **Not checked yet:** a second run, which replaces the files of the first one, and a run with a bad feed. The tests cover only what `:tools:snapshots` does then, not `publish.sh`.
  - A bad feed does not stop the others: they are published, and the run ends in red.
  - "Last updated" on Home is when the job checked the feed, not when the phone did.
  - **EMT real time (F02-T8):** the design is in [D14](DECISIONS.md), and how to run and publish the proxy in its [README](../server/emt-proxy/README.md). In the app, `EmtRealTimeSource` (`:core:data`) reads it, and `LiveDepartureRepository` uses it if `emtProxyUrl` in `gradle.properties` has an address. It is empty now, so EMT has the state `UNSUPPORTED`, as before.
  - EMT does not say which trip a bus is making. `EmtArrivalMatcher` gives it the nearest departure of its line and destination, up to 15 minutes away, so **the delay of an EMT bus is approximate**. The departures before the last expected bus that no bus takes are left out.
  - To check the proxy, run `./gradlew :server:emt-proxy:test`: it starts the whole proxy with a fake EMT, and covers the cache, the expired token, the limits and the wrong key.
  - **Not checked yet:** a real key. Without one, EMT gives HTTP 401 and the code 80 for a bad token, and HTTP 405 and the code 84 for a bad login; the successful answers come from its documentation. It is not known what it answers for a stop without buses: if its code is not 00, the app shows the timetable as if there were no real time. Look at that, and at whether the names of the lines and the destinations are those of the timetable. The container image has not been built either.
  - The virtual stations of Bibo say that they have 0 free docks because they have no docks, not because they are full.

---

## F03 · Stop and station search
- **Level:** 1
- **Done:** 2026-12-26 (tasks: F03-T1..T3)
- **What it does:** a button on Home opens the search. It finds the stops and stations of every mode while the user types, by the words of their name or address, without a connection. The results are in a group per mode, and each one has the badge of its mode and its number. Without a text, it shows the last searches. A tap on a result opens the stop, and its star makes it a favourite.
- **How to verify:** run `./gradlew :core:common:test :core:data:testDebugUnitTest :transit:kit:testDebugUnitTest`. By hand: when Home says that the timetables are updated, tap the search button and type "atocha". Press the search key of the keyboard, clear the text, and the search is in the list. Star a stop, open it, stop the app with `adb shell am force-stop com.vxmad.transport` and look for it again: it still has its star.
- **Notes:**
  - **Index:** `StopSearchIndex` (`:core:common`, package `search`) is pure Kotlin. Every word typed must be the start of a word of the stop. Accents, capital letters and the order do not matter, and "n" finds "ñ".
  - The operators shorten many names (`PZA.`, `EST.`, `PºEXTREMADURA`). The table of abbreviations is in `SearchWord.kt`; each one matches its long form, and the other way round. Words such as "de" or "la" are ignored if there are others.
  - The order is: the same name, names that start with the text, other names, and then addresses. Inside each group, the Spanish alphabet.
  - Only Metro and the interurban buses have addresses (`stop_desc`). The number of the stop and the order by distance are from F12-T2.
  - **Screen:** `SearchScreen` and its ViewModel are in `:transit:kit`, package `search`. `:app` only has the button and the route. The names, badges and attributions of the modes are in the kit too.
  - `SearchContentTest` covers Metro, Cercanías and EMT with fixtures.
  - It shows up to 20 stops of each mode. The search starts 200 ms after the last letter, and a new letter cancels it.
  - The last 8 searches are saved in the preferences file `searches`, apart from the timetables. A search is saved when the user presses the search key; when they open a result, the name of the stop is saved instead. All the searches share the list, but that of one mode, which the widgets also use, shows only those that find a stop of the mode.
  - **Actions:** each result has a button that opens the map over that stop, since F07-T1.
  - `StopScreen` (package `stop`) is described in F04.
  - `StopViewModel` is the first binding with a parameter. The DI health check gives an example of each one (`sampleParameters`); a new type of parameter must be added there.
  - The Home tab is now a nested graph (`HomeGraph`), so it stays selected inside the search. Tapping the selected tab goes back to its first screen.
  - Checked on an Android 16 emulator with the real timetables. The kit has its own Robolectric tests.

---

## F04 · Stop detail: live departures
- **Level:** 1
- **Done:** 2026-12-26 (tasks: F04-T1..T4)
- **What it does:** a stop shows what leaves in the next 6 hours: each line with its colour, its destination, how long until the next one, and the times of the next three. A time that has changed is struck through next to the new one, and so is a cancelled one. An icon marks what is real time. The screen updates by itself while it is visible, and also by pulling it down or with a button. Without a connection it shows the timetable, with a warning. If buses leave in both directions, the user can see only one, and each stop remembers it. At the top there are the number of the stop, its address, whether it is wheelchair accessible, and its lines, which open their own screen.
- **How to verify:** run `./gradlew :core:common:test :transit:kit:testDebugUnitTest`. By hand: search for "atocha" and open the Cercanías station. It says "Real time from" and the time. Turn off the network and refresh: after a few minutes at most, a banner says that there is no real time, and the times of the timetable are still there. Turn it on and pull down: the banner goes away. For the directions, open the EMT stop 72 (search for "cibeles casa"), choose one, stop the app with `adb shell am force-stop com.vxmad.transport` and open the stop again.
- **Notes:**
  - **Panel:** `LiveDepartures.toBoard` (`:core:common`, package `departures`) groups by direction, line and destination, and leaves out what has already left. It is pure Kotlin, so the screen can call it again as time passes, without the network.
  - A late vehicle stays until its predicted time. Cancelled departures stay until the time of the timetable, and do not take the place of the ones that run.
  - Renfe publishes some lines as several routes with the same short name; they are one line in the panel.
  - `countdown` rounds down to whole minutes, and from an hour on gives the time in the zone of the stop, not in that of the phone.
  - **Screen:** the rows are in `:transit:kit`, package `departures`, to use them again in Home, the map and the modes. `StopScreen` puts them together.
  - `departuresStates` decides what is shown. During a refresh the old real time stays until the new one arrives, and every 10 seconds the panel is made again, so that the minutes go down.
  - The network is used only while the screen is visible, and five seconds more, so that turning the phone does not start again.
  - "Real time from" is when the operator made the predictions (`LiveDepartures.updatedAt`), not when the phone read them. The predictions of Renfe are used for up to 3 minutes without a connection, so the banner can take that long (F12-T4).
  - The colour of a line is that of the operator, but not the colour of its text: white on the yellow of C5 cannot be read. The badge uses black or white, whichever contrasts more.
  - `DepartureRow` shows how many service alerts its line has at the stop (since F16-T3).
  - If the timetable is out of date, there is another banner, with a button to update it. If it was never downloaded, the screen offers it.
  - The dates of "Timetable updated" are always in Madrid time, as on Home and like the departures, wherever the phone is.
  - **Directions:** there are chips only if the departures have more than one direction, which happens with EMT and the interurban buses. Renfe does not give the direction. "All" is the default, so that nobody misses a bus because it was in the other one.
  - Some interurban lines go to the same place in both directions, such as 455 at stop 08316. Each direction has its own departures, and "All" has them together in one row.
  - The feeds give only 0 or 1, and each line decides what it means. So a chip has the destinations as its name, and at a stop with many lines it can mix places that are far apart.
  - `StopDirections` (`:core:data`) remembers the choice, in the preferences file `stop_directions`. If nothing leaves now in that direction, the screen shows them all.
  - **Header:** `StopInfo` shows only what the feed says. EMT does not say if its stops are accessible, so there is nothing. The interurban feed says that most are not and nothing about the others. Cercanías has no numbers of stops.
  - No feed has platforms (`platform_code`), so the header has none.
  - The lines are those of any day, not only those of the next hours. Each line is there once, and its link has the first of its routes: Renfe has several with the same name. `RouteScreen` (F06) joins them.
  - Compared with the timetables on 2026-12-26: Madrid-Atocha (accessible, 9 lines), EMT 72 (14 lines) and interurban 17480 (not accessible, 32 lines).
  - **Not checked yet:** a real late train. The screen was opened at night, and Renfe had no trains. Delays, cancellations and added trains are checked only with fixtures.

---

## F05 · Favourites
- **Level:** 1
- **Done:** 2026-12-26 (tasks: F05-T1..T2)
- **What it does:** the app remembers the stops that the user stars. The Favourites tab shows them with the next departures of the first three lines, which update by themselves, and a tap opens the stop. The user can drag them by their handle to change the order, which is saved. A tap on the handle opens a menu to move the stop up or down.
- **How to verify:** run `./gradlew :core:data:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `FavouriteRepositoryTest` and `FavouriteStopsTest`. By hand: star three or four stops in the search and open the Favourites tab. Drag the first one down, and hold it at the bottom edge: the list scrolls. Stop the app with `adb shell am force-stop com.vxmad.transport` and open it: the order is the same. In airplane mode, a banner says that there is no real time.
- **Notes:**
  - `FavouriteRepository` (`:core:data`) gives the favourites as a `Flow`, so a star changes in every screen at once. `toggle` adds or removes one.
  - They are in `UserDatabase` (package `user`, file `user.db`), not with the timetables, which can be deleted and downloaded again ([D12](DECISIONS.md)). A change of its tables always needs a migration.
  - A favourite is only a type, a source (the mode) and an id. The stop can disappear from a new timetable: who shows the favourites has to cope with it.
  - A new favourite goes last. Bike stations are also saved here (F17-T4). Routes can be saved, but nothing stars them yet.
  - **Section:** `rememberFavouriteStops` (`:transit:kit`, package `favourites`) gives it, and `FavouritesScreen` puts it in its list.
  - Each stop shows only the direction chosen in its own screen, if there is one.
  - The network is used only while the Favourites tab is visible. All the stops of Cercanías share one download; with the proxy (F02-T8), each EMT stop would be a request.
  - `ReorderState` has the logic of the drag. The order is saved when the finger is lifted. `FavouriteRepository.reorder` moves only the favourites that it receives, so those that are not stops keep their places.
  - The menu of the handle has only the moves that are possible, and with one favourite there is no handle. TalkBack also offers the same moves as actions of each stop. Tried with TalkBack on 2026-12-28: both work. After the menu it stays on the stop; after an action it goes back to the top of the screen.
  - A stop that is no longer in the timetable stays, says so, and has a star to remove it, because its screen has none.
  - **Favourites tab:** `FavouritesScreen` (`:app`) has the stops and the bikes. Until 2026-12-28 they were in Home, and the tab was a placeholder. They open inside the tab, from `favouritesGraph`. The test is `FavouritesTabTest`.

---

## F06 · Route (line) detail
- **Level:** 1
- **In progress:** F06-T1 and F06-T2 done on 2026-12-26. F06-T3 is built, but the interurban buses do not match the official timetables
- **What it does:** a tap on a line, in the screen of a stop, opens the line: its name and operator, its directions, the first and last departures and the frequency at midday for each type of day, and all its stops in order, joined by a stripe of its colour. If the line has branches, the user chooses one. A tap on a stop opens it, and its clock opens the timetable of the line there: a table of hours and minutes for weekdays, Saturdays and Sundays.
- **How to verify:** run `./gradlew :core:common:test :core:data:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `LineDirectionTest`, `DayTimetableTest`, `LineRepositoryTest`, `RouteContentTest` and `TimetableContentTest`. By hand: search for "cibeles casa", open the stop 72 and tap the line 27: it has 28 stops, from Embajadores to Plaza Castilla. Then search for "el escorial" and open C8a, which has two branches.
- **Notes:**
  - **Directions:** `lineDirections` (`:core:common`, package `lines`) takes the trips of a line, which can be those of several routes. EMT and the interurban buses say the direction of each trip. Renfe does not, so it is found by comparing the order of the stops with the most used sequence.
  - **Branches:** a sequence that is a part of a longer one (a short trip, or one that skips stops) is not a branch. Neither is one with the same stops in another order: the circular line FS2 has one for each place where a bus starts. In the feeds of 2026-12-25, every EMT line has one branch per direction, no Cercanías line has more than two, and 429 of the 659 directions of the interurban buses have one.
  - Some interurban lines have up to 10 branches per direction (191, 197), with very few trips each. They are real.
  - **Types of day:** weekday, Saturday and Sunday. `typicalTimetable` compares the days of a type in the next four weeks and takes the timetable that is repeated the most, so a holiday does not count as a weekday. If Fridays are different from the other weekdays, only the most common one is seen.
  - The frequency at noon is the average from 11:00 to 13:00.
  - **Data:** `LineRepository.line` (`:core:data`) reads a line with one transaction of `LineDao`, and puts it in order outside the main thread. The tables have no index by route, so it reads the trips and patterns of the whole feed once.
  - **Screen:** `RouteScreen` is in `:transit:kit`, package `route`. The hours are those of the first stop where almost every trip can be taken, which is not always the end of the line: on C10, half of the trains start after it.
  - The name of the line is that of the operator. Renfe has several per line, one for each route, so there it is the two ends of the main branch.
  - Two branches with the same ends also say one stop that tells them apart. If their stops have the same names, they say the number of one: at Plaza Castilla, lines such as 155 leave from two bays with the same name.
  - Two directions with the same destination, as in lines 154 and 252, also say where they start, here and on the map of the line. With these rules, no line of the interurban feed of 2026-12-29 has a repeated name.
  - The button for the map gives `onShowOnMap` the direction that is chosen, and opens the map of the line (F08).
  - A line without a timetable, such as those of Metro (F10), has no hours and no clocks, and says why.
  - **Timetable of a stop:** `TimetableScreen` is in `:transit:kit`, package `timetable`. It opens on the type of day of today, without looking at holidays, and says which day the table is from. The trips that do not end where most of them do have a letter. The last stop of a direction has no clock, because nobody gets on there.
  - **Compared with the operators on 2026-12-26:**
    - Cercanías, C5 at Embajadores: the 126 departures of a weekday on the screen are those of Renfe's timetable search (horarios.renfe.com). For a Saturday and a Sunday, the downloaded data was compared, without the screen, and is the same from 03:00 on. The PDFs of CRTM for Cercanías are from 2022, so they were not used.
    - EMT, line 27 at Embajadores: the first and last departures of the three types of day are those of the [PDF of April 2026](https://www.crtm.es/datos_lineas/horarios/6027H1.pdf), and the frequencies are inside its ranges. The PDF does not have every departure.
    - Interurban buses: **they do not match in many lines,** because the feed mixes the types of day ([DATA_SOURCES.md](DATA_SOURCES.md), F13). Line 424 at Legazpi has the weekdays and Saturdays of its [PDF](https://www.crtm.es/datos_lineas/horarios/8424H1.pdf), and one bus too many on Sundays (07:00). Line 641 at Moncloa is wrong on the three types of day, and 521 has far too many buses. `MixedDaysNote` warns about it in the line, in the timetable and in the next departures of a stop (F04). The cards of the favourite stops (F05) only say "Horario sin confirmar", because they are small.
    - Metro: not compared, because it has no timetable.
  - Service alerts, which are in the goal of the feature, came with F16-T3.

---

## F07 · Stops map
- **Level:** 2
- **Done:** 2026-12-26 (tasks: F07-T0..T3)
- **What it does:** the Map tab shows the stops of every mode over the streets of Madrid, and a button over the one of the location opens a sheet to remove and add the stops of each mode. The stops that are close together are a circle with their number; a tap on it zooms in. A tap on a stop opens a sheet with its lines and its next departures, in real time if there is any; a tap on a line opens it, and back returns to the sheet. In the search, each result has a button that shows it on the map, with a ring around it. Without a connection the stops are still in their places. The map is light or dark, like the theme, and always says who makes it.
- **How to verify:** run `./gradlew :core:map:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `StopFeaturesTest`, `MapCreditsTest` and `MapContentTest`. By hand: open Map, move it, tap a circle with a number until there are stops, and tap one. Then search for "recoletos" and tap the button of the map. Change the theme with `adb shell cmd uimode night yes` (back with `no`). For the plain background: `adb shell am force-stop com.vxmad.transport`, `adb shell run-as com.vxmad.transport rm files/mbgl-offline.db`, turn off the network and open Map. After 10 seconds at most there is a message with a button to try again.
- **Notes:**
  - Why MapLibre and OpenFreeMap, with the measurements, is in [D4](DECISIONS.md). The program of the spike was thrown away.
  - **Map:** `StopsMap` (`:core:map`) receives the stops and the colours, and knows nothing about the timetables. The stops are circles that the graphics card draws, not views.
  - **Icons:** each stop that is not in a cluster has the logo of [Metro de Madrid](https://es.wikipedia.org/wiki/Archivo:MetroMadridLogo.svg) or of [Cercanías](https://es.wikipedia.org/wiki/Archivo:Cercanias_Logo.svg), or a disc with a bus (`StopIcons.kt`). The map of a line has no clusters, so before zoom 14 its stops are plain circles: the icons would cover each other.
  - **Clusters:** the library groups the stops up to zoom 13. A cluster has the colour of its mode, or a neutral one if it has several; it knows it because it keeps the first and the last mode of its stops (`StopLayers.kt`). Trains are drawn over buses.
  - The numbers use a font of the server of the map, so the plain background has clusters without a number.
  - **Speed:** a Perfetto trace of 12 seconds dragging the map at zoom 12, with every mode, on a moto g86 (debug build, 2026-12-26): 1,093 frames, 90 fps, and only one more than 16.7 ms after the previous one (22.5 ms). A frame takes 2.8 ms of the drawing thread, and 10.3 ms the slowest. The emulator gives 60 fps, which is its limit. To repeat it, record `gfx` and `sched` and look at the time between the `QueuePresentKHR` slices of the app.
  - The stops are found again when the finger is up to 24 dp away, because the circles are small. If there are several, the nearest one is opened.
  - It cannot be turned or tilted, so the north is always up.
  - **Style:** `MapBackground` has the light and the dark one, which are "positron" and "dark" of OpenFreeMap. It follows the theme of the app, not the setting of the phone. The names of the dark one are too dark to read, so the app paints them again.
  - **Credits:** `MapCredits` has the text that OpenFreeMap asks for, with links. It is over the map and not behind a button, so the logo and the "i" button of the library are off.
  - The library keeps the last areas of the map that it has shown, so those are visible without a connection.
  - The library asks for the location and for the state of the Wi-Fi in its manifest. `:app` removes the second one, because nothing uses it. The location is used since F09.
  - The servers of OpenFreeMap see the IP address of the phone and the area that it looks at. The privacy policy (F25) has to say it.
  - **Screen:** `MapScreen` and `StopSheet` are in `:transit:kit`, package `map`. The sheet has the same content as `StopScreen`, from `stopItems`.
  - TalkBack cannot reach the circles. The map says so in its description, and that the stops can be searched by name.
  - **Layers:** the sheet (`LayersSheet`) replaced the chips on 2026-12-28. It stays open to change several modes, and the map can be left without any. It is not a menu over the button, because the credits changed with the layers (until 2026-12-28) and the menu moved under the finger. Each mode has its `ModeBadge`; the one of EMT is the symbol of [its logo](https://commons.wikimedia.org/wiki/File:EMTlogo.svg), also in the rest of the app, but its stops on the map are still discs with a bus.
  - **Layers of the place:** the sheet offers only the modes with stops in what the map shows, or less than 20 km away (`StopRepository.modesNear`). In Valencia that is only Cercanías; its other networks are F26. It follows the map and not the location of the phone. A mode that was not downloaded yet is always offered. The hidden modes keep their choice for when the map goes back. With several modes, one whose stops are not downloaded yet is left out without a message.
  - **Layers of other features:** since 2026-12-29 the sheet of the Map tab also has the bikes (F17) and the car parks (F18), which are off at first. Each feature makes a `PlaceLayer` (`BikesLayer.kt`, `ParkingLayer.kt`) and `:app` gives them to `MapScreen`, because `:transit:kit` cannot see the features. Their view models are only used while the layer is on, so nothing asks the operators before. `StopsMap` draws their `MapMarks` on the style that is already loaded, over the stops and under the user, and a tap opens the nearest thing of all. With one of them on there is a map also without timetables, with the message and the button to download them over it. The messages take at most a third of the screen, and scroll.
  - They are offered only while the map shows a part of the region of Madrid. Away from it, one that is on waits without asking or saying anything, and is there again when the map comes back. The colours have no legend here: it is in the screens of the bikes and the car parks.
  - The two layers were checked on an Android 16 emulator, in English, in both themes: over the stops, taps on each kind of thing, following the user in Rivas, Valencia, and without a connection. They were not checked on a phone, and the speed of the map with both on was not measured.
  - Checked on an Android 16 emulator and on a moto g86 with Android 17. The navigation tests and the text at 200 % were checked only on the emulator.
  - On a phone in landscape the map is only a strip, because the tabs take much of the height.

---

## F08 · Route shapes on the map
- **Level:** 2
- **Done:** 2026-12-26 (tasks: F08-T1..T3)
- **What it does:** the screen of a line has a button that opens its map, in the direction that was chosen. The map shows the way that the line follows over the streets or the rails, in the colour of its badge, with its stops. It opens with the whole line on the screen, and a button shows it whole again after moving the map. The user can change the direction, and a tap on a stop shows its next departures.
- **How to verify:** run `./gradlew :core:common:test :core:data:testDebugUnitTest :core:map:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `PolylineDecoderTest`, `PathSimplifierTest`, `LineDirectionTest`, `LineRepositoryTest`, `LineFeaturesTest`, `LineFrameTest` and `LineMapContentTest`. The fixture `shapes/emt27.txt` is the real path of EMT 27. By hand: search for "escorial", open the station, tap C8a and then the button of the map. The whole line is on the screen. Change the direction, zoom in and tap a stop: the path is still there when the sheet closes. Then tap the button in the corner of the map.
- **Notes:**
  - `GtfsReader` reads `shapes.txt` since F02-T2, and the table `shapes` has each path as an encoded polyline since F02-T3.
  - `decodePolyline` (`:core:common`) gives the points of a path. A text that is cut or is not a polyline throws an `IllegalArgumentException`.
  - `simplifiedForZoom` uses Douglas-Peucker, with a tolerance of half a dp at that zoom of MapLibre. It always keeps the first and the last point. EMT 27 has 290 points: 16 are left at zoom 10, 40 at 12, 84 at 14 and 165 at 16.
  - **Which path:** `lineDirections` gives each branch the path that most of its whole trips follow (`LineBranch.pathKey`). Short trips do not count, because their path does not reach the ends. `LineRepository.path` reads it, only for the map.
  - **Map:** `LineMapScreen` (`:transit:kit`, package `map`) shows all the branches of a direction at once. `StopsMap` draws them if it receives `LinePaths`; then the stops are not in groups, because the groups would hide the path.
  - The path has the colour of the badge of the line (`Route.accent`) since 2026-12-29; before, it had that of the mode, which is white for Metro. The stops still have that of the mode. The path has an outline for the light colours, such as the white of the line R (`LineLayers.kt`).
  - The points are simplified once, for the nearest zoom of the map. For the zooms that are further away, MapLibre leaves out more by itself, so nothing has to be made again when the user zooms.
  - If the operator does not publish the path of a branch, a banner says so, and the stops are still there. It is checked only in a test, because every trip has a path now.
  - **Camera:** `FrameLineOnce` (`LineFrame.kt`, `:core:map`) fits the paths and the stops of every branch, with 48 dp around, or less if the map is only a strip. It does it only once: changing the direction, tapping a stop or turning the phone leaves the map where the user had it. `FitLineButton` does it again.
  - The path that Renfe publishes for C8a goes on to Guadalajara, where the line has no stops. It is drawn and framed as it is published, so the line looks smaller than it could.
  - The camera was checked on an Android 16 emulator on 2026-12-26: C8a in the light theme, also in landscape, and EMT 27 in the dark one. It was not tried on a phone.
  - The path goes over the names of the streets.
  - Checked on a moto g86 on 2026-12-26: the bus M1 of EMT in both directions, in the light theme, and Cercanías C8a in the dark one. Metro 6 was drawn later (F10). Interurban lines were not opened.
  - In the snapshots of 2026-12-26 every trip has a path. The longest one has 6,112 points, in the interurban buses.

---

## F09 · My location and nearby stops
- **Level:** 2
- **Done:** 2026-12-26 (tasks: F09-T1..T3)
- **What it does:** the Map tab shows where the user is with a blue dot, if they allow it. A button takes the map there and makes it follow them, until they drag it. The first time, Android asks for the permission. If the user says no, or the location of the phone is off, a message says so, with a button to solve it in the settings and another one to go on without location, moving the map by hand. Home has a button with the nearest stops: five of each mode, from near to far, with their distance; a tap on one opens it. Who does not want to give their location chooses a place on a map instead.
- **How to verify:** run `./gradlew :core:common:test :core:data:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `NearbyStopsTest`, `LocationRepositoryTest`, `LocationAccessTest`, `NearbyStatesTest` and `NearbyContentTest`. By hand, on an emulator: set a place with `adb emu geo fix -3.6883 40.4065` (the longitude goes first), open Map and tap the button in the corner. Say no; tap it again, and the app explains why it asks. Say no again, and from then on Android does not ask: the message leads to the settings. To start again: `adb shell pm revoke com.vxmad.transport android.permission.ACCESS_FINE_LOCATION`, the same with `ACCESS_COARSE_LOCATION`, and `adb shell pm clear-permission-flags com.vxmad.transport android.permission.ACCESS_FINE_LOCATION user-set user-fixed`. Do not use `pm reset-permissions`, which resets every app of the device. To turn off the location of the phone: `adb shell cmd location set-location-enabled false` (back with `true`). To follow a walk, tap the button and repeat `geo fix` with near places; then drag the map, and tap the button again. For the nearby stops, open them from Home and repeat `geo fix` with Sol (`-3.7038 40.4168`), Atocha (`-3.6883 40.4065`) and Chamartín (`-3.6824 40.4722`): the station of that name is the first of Cercanías each time.
- **Notes:**
  - **Permission:** `rememberLocationAccess` (`:transit:kit`, package `location`) asks only when the user taps the button. The approximate location is enough.
  - Android does not say whether the user refused for ever or only closed the dialog. So after any refusal the message offers the settings, and the button of the map asks again if Android allows it.
  - **Location:** `LocationRepository` (`:core:data`, package `location`) uses the location service of Android, without those of Google ([D15](DECISIONS.md)). It notices when the user turns the location of the phone on or off.
  - The phone looks for the location only while the screen that needs it is visible. To check it: `adb shell dumpsys location`, which says when the app asks for it and when it stops.
  - **On the map:** `MyLocationLayer` (`:core:map`) uses the location layer of MapLibre, but gives it the location: the library does not look for it. The circle around the dot is the possible error; the dot is grey if the location is old.
  - With the permission given, the dot is always on the map. `FollowButton` is filled while the map follows the user. Zooming with two fingers does not stop it; dragging, or tapping a group of stops, does.
  - The location is not saved, sent or logged. But the map downloads the streets around it, so the server of OpenFreeMap sees that area. The dialog says it, and the privacy policy (F25) has to say it too.
  - The map of a line (F08) does not have the button.
  - **Nearby stops:** `nearestTo` (`:core:common`) measures the distance in a straight line, and the screen says so. `NearbyScreen` and `NearbyViewModel` are in `:transit:kit`, package `nearby`. The list does not change until the user moves 20 metres. A mode without stops is not in it.
  - **A place of the map:** with `onChoosePlace`, `MapScreen` has a cross in the centre and a button that opens the list of that place. Only a place chosen like this goes in a navigation route, because Android saves the routes; the location of the user never does.
  - With only the approximate location, the list warns that it can be wrong by more than a kilometre. Android gives that location at most every 10 minutes, and takes it from the Wi-Fi and mobile networks. The emulator has none, so there it keeps looking, unless there was a precise location a moment before.
  - The list was checked on an Android 16 emulator at Sol, Atocha and Chamartín, without permission, with the approximate one, in the dark theme and with the text at 200 %.
  - Checked on an Android 16 emulator: both refusals, the permission given from the settings, the location of the phone off and on, and following a walk in both themes. It was not tried on a phone in the street.

---

## F10 · Metro
- **Level:** 3
- **In progress:** F10-T1 and F10-T2 done on 2026-12-26
- **What it does:** the app has the 13 lines of Metro and the light metro ML1, ML2 and ML3, with their 276 stations: in the search, on the map, in the nearby stops and among the favourites. A station shows its address, whether it is accessible, and its lines; a line shows its directions, its stations in order and its path on the map. The row of Metro in Home opens the list of its lines, and from there a search that finds only stations of Metro. There are no times, and the app says so.
- **How to verify:** run `./gradlew :core:network:test :core:data:testDebugUnitTest :transit:kit:testDebugUnitTest`; the tests are in `CrtmMetroClientTest`, `StationNameTest`, `MetroImportTest`, `FeedUpdaterTest`, `LinesContentTest` and `SearchContentTest`. `NavigationShellTest`, on a device, opens Metro from Home and its search. By hand: open the app on Wi-Fi, and Home says "Lines and stations, without a timetable". Search for "plaza de españa": the first result has the lines 3 and 10. Then search for "laguna", open the line 6 and its map: it is a closed loop. Back in Home, tap Metro: there are 16 lines, from 1 to 12, R, and ML1 to ML3, and each one opens. Tap the search and write "atocha": there are only stations of Metro.
- **Notes:**
  - Why there are no times, and what to do when there are, is in [D16](DECISIONS.md).
  - **Blocked:** the incidents (F10-T3) and the real time (F10-T4). No open source of them was found ([DATA_SOURCES.md](DATA_SOURCES.md)), so no code was written for them.
  - **Reading:** `CrtmMetroClient` (`:core:network`, package `crtm`) makes six requests: three to the service of Metro, about 0.5 MB, and three to that of light metro. If one fails, nothing is changed. `writeMetroNetwork` (`:core:feeds`) turns them into rows. If a station of a line is missing, nothing is changed.
  - The service gives no version, so it is a hash of the answers. If it is the same, the data is not imported again.
  - **Stations:** the records of a station, one for each line, are one stop if they have the same name. It says that it is accessible only if it is in all its lines.
  - **Names:** `stationName` writes them with small letters. CRTM leaves out most accents ("Opera", "Chamartin"), and they are not added by hand.
  - **Lines:** 7, 9 and 10 have two parts, as in the trains. So line 10 goes "To Tres Olivos", and from there another train goes to Hospital Infanta Sofia: the two parts are the ways of the line.
  - 6 and 12 are circular. Both directions end where they start, so each one has the name of its next station (`destinationOf`). It is the same for the circular lines of the buses.
  - **Colours of the lines:** no open source gives them, so the app has those of the signs of Metro (`MetroLineColours.kt`). The text is black where the white of the sign could not be read.
  - `FeedStatus.hasTimetable` tells the screens that there are no times.
  - **Screen:** `LinesScreen` (`:transit:kit`, package `lines`) lists the lines of any mode, and `MetroScreen` (`:feature:metro`) only tells it the mode. The other modes can use it in the same way: their row in Home opens a screen when they are in `modeScreens`, in `TransportNavHost`.
  - `SearchRoute` has an optional mode, which limits the search to it.
  - Every mode has a feed now, so the state "the operator publishes nothing" was removed from Home and from the map.
  - Checked on an Android 16 emulator with the real data: the search, Plaza de España, line 10 in the light theme, line 6 and its map in the dark one, and the list of lines in both.

---

## F11 · Cercanías
- **Level:** 3
- **Done:** 2026-12-26 (tasks: F11-T1..T3)
- **What it does:** the app has the stations and the lines of the 15 networks of Cercanías in Spain, with their timetables. Madrid, with 95 stations and 13 lines, goes first; the others follow by name, each one under its title. The row of Cercanías in Home opens the list of its lines, and from there a search that finds only its stations. Next to the lines there is a list of the stations: each line opens and shows its own, by name, and a tap on one opens it.
- **How to verify:** with a device connected, run `./gradlew :core:data:connectedDebugAndroidTest`. `RealSnapshotsImportTest` downloads the published timetable and looks for Chamartín, Atocha, Aranjuez, Cercedilla, Guadalajara and Bilbao la Concordia, with trains in the next 24 hours, and for lines of the 15 networks. The other tests are in `CercaniasAreaTest`, `LineRepositoryTest`, `LineNameOrderTest`, `LinesContentTest`, `StationGroupsTest`, `TransitRepositoriesTest` and `NavigationShellTest`. By hand: tap Cercanías in Home. The lines go from C1 to C10; each one opens with its hours and its stations, and the clock of a station opens its timetable. Then tap "Stations" and open C1 and C3: Atocha is in both.
- **Notes:**
  - The pipeline of F02 already loaded this feed. F11-T1 only added the check with the real data.
  - The feed has no fare zones, so the app has none either: there is no code for them. If Renfe publishes them one day, the stops need a new column in the cache.
  - **Other cities**, since 2026-12-28: before, only the lines of Madrid were imported. `CercaniasArea` (`:core:common`) has the 15 networks. The network is the first two digits of the id of a route (`10T0001C1` is Madrid), because Renfe publishes it nowhere else.
  - Most networks have a C1, so a line is its network and its name, and not only its name: in the lists, in the screen of a line and in its alerts.
  - The titles come from `areaSections` (`:transit:kit`). The search, the map, the nearby stops and the planner have the stations of every network, without a title.
  - The lines of Madrid are C1, C2, C2c, C3, C4, C4a, C4b, C5, C7, C8a, C8b, C9 and C10. There is no C6.
  - **Screen:** `CercaniasScreen` (`:feature:cercanias`) is `LinesScreen` of the kit with its mode, as in F10.
  - The feed has C10 before C2, so `lineNameOrder` (`:core:common`, package `lines`) puts the lines in the order of their numbers. The interurban buses do the same (F13); the other modes keep the order of the operator.
  - Renfe names each route after only one way ("Principe Pio -Aeropuerto-T4"), so the list says "Line C1", and the ends are in the screen of the line.
  - C2c says "No service" for every type of day: in the feed of 2026-12-26 it runs only on four days of January.
  - **Stations:** `stationsByLine` (`:transit:kit`, package `lines`) puts each station under every line that serves it, so Atocha is there 9 times. They are those of any day, also the last ones of a line. They are read only when the list is shown.
  - `LinesScreen` has that list if it receives `onOpenStop`. Metro does not use it.
  - Checked on an Android 16 emulator with the real data, in the light theme.

---

## F12 · EMT bus
- **Level:** 3
- **Done:** 2026-12-26 (tasks: F12-T1..T4)
- **What it does:** the app has the 4,923 stops and the 238 lines of EMT, with their timetables. Without the proxy of its real time ([D14](DECISIONS.md)), a stop says that its times are those of the timetable. The search finds a stop by the number on its sign. If the app can know where the user is, the results go from near to far, with their distance; if not, a button asks for it. The lines that run only at night have a moon.
- **How to verify:** with a device connected, run `./gradlew :core:data:connectedDebugAndroidTest`. `RealSnapshotsImportTest` downloads the published timetable and looks at the stop 72. The other tests are in `NightLineTest`, `NightBusTest`, `StopSearchIndexTest`, `SearchStatesTest` and `SearchContentTest`. By hand: search for "72": the first one of EMT is Cibeles. Open it. Then set a place with `adb emu geo fix -3.7038 40.4168` (Sol) and search for "calle alcala": the stops of the street go from Sevilla to Canillejas.
- **Notes:**
  - The pipeline of F02 already loaded this feed. F12-T1 only added the check with the real data: no trip leaves twice on the same day, which would happen if `frequencies.txt` were expanded.
  - **Order by distance:** `StopSearchIndex` receives the place, so the limit of 20 stops leaves out the furthest ones. The stop with that number goes first, then those that have the whole words, and then those where the text is only the start of a word ("Solano" for "sol").
  - It is for every mode, and inside each one. The distances are in a straight line, as in the nearby stops (F09), and the list does not change until the user moves 20 metres.
  - A street is only a word in the name or the address of a stop: "alcalá" also finds Mártires de Alcalá.
  - "Calle" is ignored if there are other words, because EMT does not write it.
  - **Location:** the search looks for it only while there are results. With the permission already given, the order changes by itself. Without it, nothing is asked for until the user taps the button; if they say no, a message offers the settings, and the results are still there. The place is not saved or sent.
  - The favourite from the map was already done: the sheet of a stop has a star (F07-T1).
  - Checked on an Android 16 emulator: with and without permission, and a refusal.
  - **Night lines:** no feed says which ones they are. `isNightLine` (`:core:common`, package `lines`) looks at when their trips start: never from 8:00 to 21:59, and some from 0:00 to 4:59. With the feeds of 2026-12-26 it finds exactly the 32 night lines of EMT, and 38 of the 40 of the interurban buses; N702 and N908 have no trips there (F13).
  - `NightLines` (`:core:data`) reads the hours of a whole feed and remembers them until the next timetable, so there must be only one. It marks `Route.isNight`; the tables did not change.
  - **Across midnight:** EMT gives the whole night to the day when it starts (24:35 is 00:35 of the next day), and the interurban buses give each trip to its own day. `DepartureRepository` reads both days, so both work. Next to the hours of a line of EMT, a note says it.
  - **Holidays:** the feed adds the service of Sundays, but does not remove that of the night buses, so they ran twice. `addedServicesReplaceOthers` of `TransitFeed` corrects it when the snapshot is made. The published snapshots have it after the workflow "Snapshots" runs with this code.
  - The moon was checked on the emulator in the evening, at the stop 72 and in the line N1. The departures at 00:30 are checked only with tests.
  - **When real time stops (every mode):** `LiveDepartureRepository` has the only limit, `maxLiveAge`, of 3 minutes. The sources do not look at the age of what they give. Each value is on the screen until the next one, 30 seconds later plus the 15 that an answer can take, so an answer counts as live only up to 2 minutes and 15 seconds. Renfe makes new predictions every 20 seconds (seen on 2026-12-26).
  - A request that blocks its thread cannot be stopped, so nobody waits for it more than 15 seconds. When the source works again, the next value is live.
  - If the clock of the phone is wrong by more than that, there is no real time.
  - The tests are in `LiveDepartureRepositoryTest`. By hand: open Madrid-Atocha, turn on the airplane mode, and wait. The real time of EMT was tested only with a fake proxy, because the real one is not running (F02-T8).

---

## F13 · CRTM interurban buses
- **Level:** 3
- **In progress:** F13-T1 and F13-T2 done on 2026-12-26
- **What it does:** the app has the 354 lines of the interurban buses and the 6,696 stops that they use, with their timetables. Their row in Home opens the list of the lines, by number, and from there a search that finds only their stops. A line whose trips are not published says so.
- **How to verify:** with a device connected, run `./gradlew :core:data:connectedDebugAndroidTest`. `RealSnapshotsImportTest` downloads the published timetable and looks at the lines 191 (Buitrago), 423 (Aranjuez), 551 (Cebreros), 664 (San Lorenzo de El Escorial) and 824 (Alcalá de Henares): each one stops in Madrid and in its town, and leaves from Madrid in the next 24 hours. The other tests are in `LinesContentTest`, `RouteContentTest` and `NavigationShellTest`. By hand: tap Interurban bus in Home. The lines go from 151 to 913, and then FS1, FS2 and those of the night. Open 223: it says that its stops and times are not published. Go back, tap the search, write "complutense brihuega", open the stop 12242 and tap the line 824: it has its hours and 32 stops.
- **Notes:**
  - **Not done yet:** the badge of the lines that the Abono covers (F13-T3). It was blocked until 2026-12-27, when the fares and their screen (F19-T1 and F19-T2) were built. No code was written for it.
  - The pipeline of F02 already loaded this feed. F13-T1 only added the check with the real data.
  - **Lines without trips:** CRTM publishes 19 lines without any trip, so they have no stops and no times: 223, 227 and 229 to Alcalá, 721 to Colmenar Viejo and others ([DATA_SOURCES.md](DATA_SOURCES.md), F13). The app has all the 57,090 trips of the feed, so they are not lost on the way.
  - The feed has 8,408 stops; those that no trip uses are left out.
  - **Size:** the published snapshot is 4 MB, and 16 MB when it is open. The emulator downloads and imports it in 3 seconds.
  - Many timetables mix the types of day, and the app warns about it (F06-T3).
  - **Screen:** `InterurbanScreen` (`:feature:bus`) is `LinesScreen` of the kit with its mode, as in F10.
  - **Order:** the feed has the lines by bus company (421, 260, 171…), so `eachLineOnce` puts them in the order of their numbers, as in Cercanías. It is the same for the lines of a stop.
  - Before, the screen of a line without trips said that it was no longer in the timetable. Now `LineUi.directions` can be empty, for any mode, and there is no button for the map.
  - The signs have the green that CRTM gives in the feed; the stops have the accent of the mode.
  - Checked on an Android 16 emulator with the real data: the list in the light theme, 223 in both, and the search and 824 in the dark one.

---

## F14 · Multi-modal journey planner
- **Level:** 4
- **Done:** 2026-12-27 (tasks: F14-T1..T4 and F14-T6; F14-T5 is not needed)
- **What it does:** the app can find journeys across Metro, Cercanías, EMT and the interurban buses, with walks, without a server. In the Planner tab the user chooses the two ends (a stop from the search or from their favourites, a place on the map, or where they are), when they want to leave or arrive, and if they prefer to arrive soon, to change less or to walk less. They can also ask for journeys only with accessible stops. The next screen has the journeys, each one in a card: when it starts and ends, how long it takes, its lines and its walks in order, where and when the first vehicle leaves, and the changes. A tap opens the journey: when to leave, each walk and each line with its stops and their times, and a map of each line. With real time, it shows how late each vehicle is and moves what comes after it; if a train is cancelled or a connection is missed, it says so and offers to search again.
- **How to verify:** run `./gradlew :core:common:test :core:data:testDebugUnitTest`; the tests are in `JourneySearchTest`, which also compares 300 random networks with a slow and simple search, and in `PlannerTimetableTest`. With a phone connected, `RealJourneysTest` (`:core:data`) downloads the real timetables, looks for five trips across Madrid, and writes each leg and the times in the log, with the tag `RealJourneys`. The screens have `PlannerFormTest`, `PlannerViewModelTest`, `PlannerContentTest` and `JourneysContentTest` (`:feature:planner`). For the journey there are `LiveItineraryTest` and `PathSectionTest` (`:core:common`), `LiveJourneysTest` (`:core:data`), and `JourneyContentTest`, `JourneyViewModelTest` and `LeaveHintTest` (`:feature:planner`). By hand: tap Planner, choose Sol and Aeropuerto T4, tap "Buscar rutas", tap a journey, and tap "Ver en el mapa". Then choose the Metro station Quevedo as the start and turn on "Solo paradas accesibles": no journey gets on there.
- **Notes:**
  - The engine, its measurements and its limits are in [D17](DECISIONS.md).
  - **Not needed:** a planner on a server (F14-T5). It was only for the case that the phone was not enough.
  - **Where it is:** the search is in `:core:common`, package `planner`, and knows nothing of Android or of the database. `PlannerTimetable` (`:core:data`, package `planner`) gives it the trips.
  - A change needs 2 minutes. One more change has to save 3 minutes to be worth it.
  - Trips with impossible times are left out (`StopPattern.isPossible`). They were found by looking at the legs of Atocha – El Escorial.
  - **Contract:** `JourneyPlanner` (`:core:common`) receives a `JourneyQuery` and gives a list of `Itinerary`. `TimetableJourneyPlanner` (`:core:data`) is the one of the app; another engine only has to replace it in `DataModule`.
  - **Location:** the form says only "my location". The coordinates are read when the journeys are looked for, and they are never in the saved state or in a route.
  - The screens of the tab share one `PlannerViewModel`, which belongs to `PlannerGraph`. The form survives the death of the process; the journeys are looked for again.
  - The screens say that the times of Metro and the walks are approximate, and so does each card with Metro.
  - If a journey has an interurban bus, the list and the journey warn that its timetable mixes the types of day (F13), so the bus may not exist.
  - **Cards:** the duration is the one between the two clocks, without the seconds. A walk of less than 5 m, between two platforms, is not shown. TalkBack reads a card at once.
  - Checked on an Android 16 emulator with the real timetables, on a Sunday at 10:10: Plaza de Chamberí – Alcalá takes 1 h 2 min with the bus 37 and the C7, and Atocha – El Escorial 1 h 16 min with two trains. The last one also in the dark theme and with the text at 200 %.
  - **Real time of a journey:** `Itinerary.withUpdates` (`:core:common`) moves the legs, and `LiveJourneys` (`:core:data`) asks for it every 30 seconds while the screen is visible, only for the rides of the next 2 hours. Only Cercanías has it, and EMT if its proxy runs (F02-T8).
  - A delay moves the walks and Metro, which has no timetable. It cannot move another train or bus: if the user is late for it, the connection is missed. After a problem, the other legs stay as planned.
  - The app does not look for another journey by itself. The button does it.
  - **Paths:** Renfe publishes the paths of some lines, such as the C2, from the end of the trip to its start. `sectionBetween` turns them around. Without a path, the map has only the stops, and says why.
  - The routes have only the positions of the journey and of the leg. After the death of the process, the app returns to the list, which looks for the journeys again.
  - The delay, the cancelled train and the missed connection were checked only with tests, because there were no trains at that hour. The stops, the map and the death of the process were checked on the emulator, with the C2 from Chamartín to Guadalajara.
  - **Accessible stops:** with the option, people get on, change and get off only at stops that their operator says that are accessible in a wheelchair. If it says nothing, it is not a yes. If there is no journey, the app says so, and never offers another one, unlike with the preferences.
  - With the feeds of 2026-12-27, 160 stations of Metro and 58 of Cercanías are accessible. EMT says nothing, and the interurban feed never says yes, so the journeys do not use their buses. If one day they say it, they are used without changing the code. Without any mode that says it, the option is hidden.
  - The app does not know if there are stairs on the walks, or if a lift is broken, and the screens say it.
  - Checked on the emulator from Quevedo to Guadalajara: with the option, the journeys start at Bilbao or Iglesia.
  - **Known limit:** late at night, a journey can be a night bus and then hours of waiting for the first train, without the ones that leave later and wait less. It was seen at 1:55 from Quevedo to Guadalajara: it leaves at 2:23 and takes 4 h 21 min.

---

## F15 · Home-screen widgets (Glance)
- **Level:** 5
- **Done:** 2026-12-27 (tasks: F15-T1..T5)
- **What it does:** a widget on the home screen shows the next departures from a stop: each line with its sign, where it goes and its next times, and the cancelled ones struck through. It says from when the times are, and if they are real or only those of the timetable. A tap opens the stop in the app, and a button refreshes the widget. There is one for each mode: Metro, Cercanías, EMT and the interurban buses. The one of Metro shows a station and its lines, and says that no times are published. When a widget is added, the app asks for its stop with the search of that mode, and the stop can be changed later.
- **How to verify:** run `./gradlew :feature:widgets:testDebugUnitTest`; the tests are `WidgetContentTest`, `StopWidgetLayoutTest`, `WidgetTypesTest`, `WidgetRefresherTest` and `WidgetConfigurationActivityTest`; `NavigationShellTest` (on a device) has the link that a widget opens. By hand: open the app once so that it downloads the timetables, and add the widget "Metro" to the home screen: it opens the search of stations. Choose Sol: the widget has the lines 1, 2 and 3. Hold it and make it smaller and bigger, or tap its pencil to change the station. Do the same with "Cercanías" and Atocha, "EMT bus" and the stop 2711, and "Interurban bus" and the stop 12242.
- **Notes:**
  - **Where it is:** `:feature:widgets`. `WidgetContentLoader` reads the departures, `WidgetUpdater` saves them in the state that Glance keeps for each widget, and `StopWidget` only draws them, without the network or the database.
  - **When it is refreshed:** every 15 minutes, which is the shortest that WorkManager allows, if the battery is not low; also when a widget is added, after the phone starts, after an update of the app, and with the button. Android can delay it while the phone sleeps. One worker refreshes all the widgets, and without widgets it does not run.
  - **Clock times:** the widget shows "12:40" and not "3 min", because it can be some minutes old. Each line has 12 saved times, and those that have passed are left out when it is drawn. If all of them have passed, it asks for a refresh and does not say that nothing leaves.
  - It says "real time" only if the operator said something about that stop. Renfe sometimes answers without a word about it.
  - If the user chose a direction at the stop, the widget shows only that one.
  - The number of lines depends on the height and on the size of the text of the phone.
  - **The tap:** `StopIntents` is what the app gives to the module, because the features do not know its screens. It is a deep link to the stop, `transportemadrid://app/stop/…`, with an explicit intent. Other apps still cannot open it by link.
  - Glance cannot use the font of the app, so the widgets have the one of the phone.
  - **Metro has no departures:** the plan asked for them, but nobody publishes its times ([D16](DECISIONS.md)), and the widget does not invent them. The interval between trains of D17 is an estimate for the planner, so it is not shown either.
  - **Which stop:** `WidgetConfigurationActivity` shows the search of F03 for the mode of the widget, and saves the stop in the state of that widget, so two widgets of the same mode can have different stops. If the user goes back without choosing, the launcher does not add the widget. A widget without a stop asks for one, and a tap opens the search.
  - From Android 12, the launcher can open the search again to change the stop. The times of the old stop are removed at once, and a refresh that was already reading them does not write them back.
  - **Known limits:** the list of widgets of the launcher shows the icon of the app and not a preview. After a change of the text size of the phone, the number of lines is right from the next refresh.
  - EMT uses the times of its timetable until its proxy runs (F02-T8). Its widget needs no change for the real time.
  - A new widget needs its receiver in `WidgetTypes.kt` and in the manifest; `WidgetTypesTest` checks that both have the same ones.
  - The interurban one says that its timetable is not confirmed, as its stops do (F06-T3).
  - **Sizes:** 2×1, 4×1 and 4×2, and it can be resized. The narrow one has no destinations, no refresh button and no hour of the data. If the cells of the launcher are lower than 64 dp, there is no room for the source of the data either; it is on the screen that the tap opens.
  - The launcher uses the same views again after a refresh, and Glance does not clear their descriptions. So each time always has one: without it, TalkBack said "cancelled" for trains that were not.

---

## F16 · Service alerts
- **Level:** 5
- **Done:** 2026-12-27 (tasks: F16-T1..T3)
- **What it does:** "Service alerts" in Home opens the alerts of Cercanías that are active now, under the title of their network, with Madrid first (until 2026-12-28 there were only those of Madrid). Each one has the text of Renfe, when it started, and its lines and stations, which open their screens. The newest go first in each network (until 2026-12-29, those of the lines went before those of the stations, which are mostly lifts). In the rest of the app, a badge with their number marks the lines, the stops, the departures and the rides of the planner that have alerts. The screens of a line, a stop and a journey have the texts.
- **How to verify:** run `./gradlew :core:common:test :core:network:test testDebugUnitTest`. The tests are `MatchedAlertTest`, `AlertsTest`, `AlertRepositoryTest`, `AlertsContentTest`, `JourneysContentTest` and `AlertBadgesTest`, which goes from the answer of a fake server to the badges on the screen; the fixture is `src/test/resources/gtfsrt/alerts.json` of `:core:network`, with alerts of Renfe and others that Renfe does not make, such as a strike. By hand: tap "Service alerts" in Home, and then the sign of a line, or a station. The same lines have a badge in the list of Cercanías.
- **Notes:**
  - **Only Cercanías has alerts.** EMT gives them only with a key, and nobody publishes those of Metro or the interurban buses. `AlertSource` (`:core:network`) is where another operator goes.
  - **Model:** `ServiceAlert` (`:core:common`, package `alerts`), with the causes and the effects of GTFS-RT. A code that the app does not know is "unknown". Renfe gives neither.
  - **Matcher:** `matchedWith` leaves out what is not active, and what is not in the timetable of the app. An alert of a route is about its whole line, since Renfe has several routes for each one.
  - An alert about only one trip is left out: it would look like a problem of the whole line.
  - The lift of a station matters to the station, and to who gets on or off there, but not to its lines.
  - **Refresh:** `AlertRepository` (`:core:data`) asks each minute while the app is open, because any screen can have badges, and all of them share the same request. Without a connection, the last alerts stay for 30 minutes; then the screen says that they are not available, and not that there are none.
  - The alerts need the timetable, to know their lines, their stations and their network. One of several networks goes first, under "Several areas"; so does one of a station of two networks, such as the 17 that Bilbao and León share. Without it, the screen offers to download it.
  - **Filter by city** (2026-12-29): chips with the networks that have alerts now, if there are at least two. A city keeps the alerts that it shares with others and those of the whole country. `SettingsRepository` remembers the last choice, also after the app restarts. Its chip is there even without alerts, but the row does not scroll to it.
  - The texts are only in Spanish, and the app does not change them. The screen says so in English. Some are not clear: "ASC 3 con acceso a vestíbulo" is a lift that does not work.
  - **Badges:** `ProvideActiveAlerts` (`:transit:kit`, package `alerts`) gives the alerts to all the screens through `LocalActiveAlerts`, and each row asks for its own. Without a connection there are no badges, and only the screen of the alerts says why.
  - The badge of a stop counts what is about the stop itself, such as a lift, and not the alerts of its lines, which are in their departures.
  - A journey for another day has the alerts of now, except those that will have ended. Renfe never says when they end.
  - The widgets do not show alerts.
  - Checked on an Android 16 emulator with the real alerts, in the light theme and in English: the screen of the alerts, the list of lines and C5. The badges of the planner are checked only with tests.

---

## F17 · Bike sharing: BiciMAD, Bibo, BiciBinRivas
- **Level:** 6
- **Done:** 2026-12-27 (tasks: F17-T1..T4)
- **What it does:** "Bikes" in Home opens the stations of BiciMAD, Bibo and BiciBinRivas, with the bikes and the free docks that each one has now. They are on a map, with a colour for many, few or no bikes, or in a list, with the nearest ones first if the user gives their location. The stations of all the operators are always together. A tap on a station opens its details, with a star. The starred ones are in the Favourites tab, with what they have now. If a station is out of service, or does not take bikes back, it says so. The data is refreshed every two minutes while the screen is open, and with a button.
- **How to verify:** run `./gradlew :core:common:test :core:network:test testDebugUnitTest`. The tests are `BikeLevelTest`, `GbfsBikeSourceTest`, `BikeRepositoryTest`, `BikeFeaturesTest`, `BikesContentTest`, `FavouriteBikesTest`, `BikesLayerTest` and `FavouriteTest`. By hand: tap "Bikes" in Home, tap the location button and a station near you, and compare some stations with the app of BiciMAD. Star one, and open the Favourites tab.
- **Notes:**
  - **Model:** `GenericBikeStation` (`:core:common`, package `bikes`) is a station of any operator, and `BikeSystem` lists the operators. `BikeSource` (`:core:network`, package `gbfs`) reads each one.
  - **Refresh:** `BikeRepository` (`:core:data`) asks for the bikes while a screen shows them, and all the screens share the same request. The list of stations is read only once a day, or when the app starts again.
  - Without a connection, the last data stays for 10 minutes; then the app says that it does not know. Nothing is saved on the phone, because old numbers of bikes are no use.
  - The bikes are those that can be taken: the broken ones do not count, nor those left next to a full station.
  - **BiciBinRivas has no licence.** The owner of the app decided on 2026-12-29 to add it anyway. Nobody has asked for permission yet: it is still pending in the README, to do before the app is published. Its credit names no licence. To take it out, remove `RIVAS` from `BikeSystem`, and what the compiler then asks for.
  - **Operators:** the stations of Bibo have a ring, dark or light like the text, and those of BiciBinRivas one of the tertiary colour of the theme, on the map and in the list, because the colour already says how many bikes there are. The ring is in the legend. The list also has the name of each one. There is no filter by operator: it was removed on 2026-12-29.
  - If only one operator does not answer, the app shows the others and says which one is missing.
  - Many stations of Bibo are areas without docks, and the app says so instead of "0 free docks".
  - **Map:** `BikesMap` (`:core:map`) and `StopsMap` share `MapFrame`, which has the background, the credits and the taps. From zoom 14 on, each circle also has its number of bikes, so the colour is not the only sign. `rememberFollowing` (`:transit:kit`) is the location button of both maps.
  - "Few" is from one to three bikes: `MAX_FEW_BIKES`.
  - **Colours:** many, few and no bikes are green, yellow and red, as in a traffic light: `manyBikes`, `fewBikes` and `noBikes` in `ModeColors`. They are the same in both themes. White alone cannot be read on them, so the numbers are dark in the list, and white and bold with a dark outline on the map.
  - The location stays on the phone: the app downloads all the stations and sorts them itself.
  - **Favourites:** `rememberFavouriteBikes` (`:feature:bikes`) is a section of the Favourites tab, like that of the stops. Without favourite stations it is not there, and the tab does not ask the operators for anything. A tap opens the map over that station.
  - The favourite bikes are in the order in which the user starred them, and they cannot be dragged like the stops.
  - The names of the stations are not saved on the phone. So, without a connection, the Favourites tab only says which operator does not answer.
  - If an operator takes a station away, the Favourites tab says that it no longer exists, and the user can remove its star.
  - The map, the list and the favourites were checked on an Android 16 emulator, in English and in the light theme, and the map of Bibo also in the dark one.
  - Checked on an Android 16 emulator against the feed, at the same minute: the first ten stations had the same numbers, except one that had just lent a bike. They were not compared with the official app.

---

## F18 · Parking
- **Level:** 6
- **Done:** 2026-12-27 (tasks: F18-T1..T3)
- **What it does:** "Car parks" in Home opens the 73 public car parks of the city of Madrid, on a map or in a list by district. Each one has its price for one hour, or the most that it can cost, and the free spaces of those that publish them. With the location of the user, the nearest districts and car parks go first. A tap opens the address, the hours, what half an hour, one, two and four hours and a day cost, the table of rates, and a button for the directions.
- **How to verify:** run `./gradlew :core:common:test :core:network:test :tools:feeds:test testDebugUnitTest`. The tests are `MoneyTest`, `ParkingRateTest`, `ParkingClientTest`, `CarParkCopyTest`, `ParkingRepositoryTest`, `CarParkFeaturesTest`, `ParkingLayerTest` and `ParkingContentTest`. `./gradlew :tools:feeds:run` checks the service. By hand: tap "Car parks" in Home, see Plaza Mayor, Jacinto Benavente and Olavide in the list with their prices, and open one from the map.
- **Notes:**
  - **Source:** the service of the city council has 75 car parks. All of them were read on 2026-12-27: 26 had free spaces and 43 had rates.
  - **Fallback:** the service refused this computer after some 100 requests, and the last run of the script says that it is broken for that reason. So the app has a copy of the car parks and their rates, `car_parks.json` in `:core:network`, and it always says the date of the copy.
  - **To renew the copy**, run `./gradlew :tools:feeds:carParks`. It takes some minutes, because it waits between requests, and it can be stopped and run again. It corrects the mistakes of the service with `CarParkCorrections.kt`, and a new car park needs its district there.
  - The app asks the service only for the free spaces, in one request each 2 minutes while the screen is open, and once a day for the rates of a car park that the user opens. If a number is more than 15 minutes old, the app does not show it. Without new rates, those of the copy stay, with their date.
  - **Rates:** the service gives the same ones for every day and hour, so the table goes by the length of the stay. What a stay costs is a sum of its ranges, up to the maximum of the day (`costOf`, in `ParkingRate.kt`).
  - The service sometimes confuses the price of a minute with that of the whole stay. `ParkingClient` corrects both mistakes by the size of the price: one euro or more is never that of a minute, and less than 10 cents is never that of a stay. The rate of Plaza de las Cortes in the copy was corrected by hand on 2026-12-29.
  - **Not checked:** nobody has compared the rates with the sign of a car park. The app has the numbers of the service, and the ranges of Jacinto Benavente add up to its maximum of a day.
  - The directions open in Google Maps, or in the browser. Only the place of the car park goes there.
  - **Not known is never zero.** Without a connection, or if the service refuses the phone, the app says that it does not know the free spaces, and the car parks and the rates are still there.
  - The map, the list and the rates were checked on an Android 17 phone, in Spanish and in the light theme. The service was refusing the script, but it answered the phone, with the free spaces of that moment.
  - Two of the 75 car parks are repeated, and the app leaves them out. 42 of the other 73 have rates. When a car park gives two prices for the same minutes, the app says that its rates are not clear.
  - `Money` (`:core:common`) keeps the prices as whole numbers, not in floating point.
  - The script asks only for the list and for four car parks, with pauses, so that it is not refused.
  - The regulated zones of the streets (SER) are left out: no feed gives them with their rates.

---

## F19 · Fares and tariffs
- **Level:** 6
- **Done:** 2026-12-27 (tasks: F19-T1 to F19-T3)
- **What it does:** "Tarifas" in Home has the fares of the four transport modes, also without a connection: single tickets, tickets of ten trips, passes, tourist tickets and the airport supplement. In Metro the user can choose two stations, and the app says which tickets are for that trip. The screens of a stop and of a line have a button, "¿Cuánto cuesta el viaje?", that opens the fares of their mode. From a station of Metro, the trip already starts there. At the end there are links to the official pages, with the day when somebody compared them with the app.
- **How to verify:**
  - Open "Tarifas" and choose Sol and La Granja: the app suggests the "Sencillo Combinado" and its ten trips. With Sol and Cuatro Vientos it suggests the ones of zone A, and with the airport it adds the supplement.
  - Run `./gradlew :core:network:test`. `FareFileTest` has the prices typed a second time from the official pages, and `MetroTripFaresTest` has the trips.
- **Notes:**
  - **Model:** `FareBook` (`:core:common`, package `fares`) has the tickets, and each one has its kind, its modes, its prices and the page that it comes from. The data is `fares.json`, in `:core:network`, and [DATA_SOURCES.md](DATA_SOURCES.md) (F19) says how to review it.
  - A price can start or end on a day. So the app has the single ticket of Metro in zone A of 2026 and of 2027, and changes by itself on January 1.
  - The prices are `Money`, not floating point.
  - **Trips of Metro:** `MetroFares` knows the networks out of zone A (MetroNorte, MetroEste, MetroSur and TFM) by the stations in `fares.json`; every other station is in zone A. A new station out of zone A has to be added there. Puerta de Arganda is in zone A and in TFM. La Fortuna is of MetroSur, but the trains from there to the rest of MetroSur go through zone A, so the app suggests the combined ticket. The pages do not explain that case.
  - In 2026 the single ticket of zone A depends on the number of stations. The app says the lowest and the highest price, not the exact one. From 2027 there is only one price.
  - The other modes have no suggestion: no feed gives the fare zone of each station of Cercanías, and the zones of a bus trip depend on where it goes.
  - The fares are only those of Madrid, so the stations and the lines of the other networks of Cercanías do not have the button (since 2026-12-29). A station has it if one of its lines is of Madrid (`hasFares`, in `StopUiState`).
  - After the last day of the prices of a page, the app says that they can be old.
  - **Links:** all were opened on 2026-12-27. Metro blocks the automatic readers, so check its page with a browser. In English, the pages of CRTM and the ones of the passes of Renfe open in Spanish, and the text of the link says it: CRTM has no page in English, and the English page of Bonotren still talked about 2026.
  - Left out: the bus trips to Castilla-La Mancha and Castilla y León, the light rail ML4 (the tram of Parla), and the discounts for large families and for people with disabilities.

---

## F20 · Weather
- **Level:** 6
- **Done:** 2026-12-27 (tasks: F20-T1 and F20-T2)
- **What it does:** the Weather tab has the weather of the town where the user is, or of Madrid without their location: now, the next 24 hours in a list with their chance of rain, and tomorrow. It updates by itself while it is open. Without a connection it says that the weather is not available, with a button to try again.
- **How to verify:** run `./gradlew :core:network:test :core:data:testDebugUnitTest :feature:city:testDebugUnitTest`. The tests are `OpenMeteoClientTest`, which reads an answer that was recorded on 2026-12-27, `TownFileTest`, `WeatherRepositoryTest` and `WeatherScreenTest`; those of the list of towns are in `:tools:feeds:test`. By hand: open the Weather tab, tap "Use my location", and on an emulator put it in Toledo (`adb emu geo fix -4.0273 39.8628`). Then stop the app, turn on the airplane mode and open it again.
- **Notes:**
  - **Source:** Open-Meteo, without a key. Its free service is only for non-commercial use, with fewer than 10,000 requests a day: see [DATA_SOURCES.md](DATA_SOURCES.md) (F20). The app has no advertising and no subscriptions.
  - **Privacy:** `OpenMeteoClient` asks for the centre of the town, so the service knows the town and never the place of the user ([D19](DECISIONS.md)). Until 2026-12-28 it was always Madrid.
  - **Town:** `Towns` (`:core:common`) finds the nearest one in a list that is inside the app, made with `./gradlew :tools:feeds:towns`. It is the nearest centre and not the real border, so near a border it can be the next town. The districts of the cities count as their city. GeoNames writes some names with the article at the end ("Eliana, l'", "Pinós, el/Pinoso"), and the program puts it first.
  - While the location is unknown the app waits 5 seconds, and then has the weather of Madrid until it is known.
  - The temperatures are in degrees Celsius. The times are instants, and the hours and the days are those of the town, which matters in the Canary Islands.
  - **Requests:** at most one each 30 minutes for each town, and only while the Weather tab is visible. A failed one is repeated after 5 minutes, or with the button. Without a connection, the last forecast stays for two hours, with its time. It is not saved on the phone, so the app starts without it.
  - **Tab:** `WeatherScreen` (`:feature:city`, package `weather`) is the fifth tab, with the link `transportemadrid://app/weather` and the flag `WEATHER_TAB`. Until 2026-12-28 it was a card in Home.
  - The card, before it was a tab, was checked on an Android 17 phone, in Spanish and in the light theme, with a connection and without it.

---

## F21 · Onboarding and settings
- **Level:** 7
- **Done:** 2026-12-27 (tasks: F21-T1, F21-T2 and F21-T3)
- **What it does:** the first time, the app explains in four pages what it covers, where its data comes from, what the location is for, and that it sends no notifications. The user can skip it. The Settings tab has the settings: the theme, the preferred transport, the downloads with mobile data, a button to delete the downloaded data, and the sources and licences. In a debug build they also open a screen that hides and shows parts of the app.
- **How to verify:** clear the data of the app and open it. Press "Siguiente" to the end, or "Saltar". Close the app and open it again: it starts in Home. In the settings, choose the dark theme and a transport: the colours, the list of Home, the layers of the map and the fares change at once, and stay after closing the app. Run `./gradlew :app:testDebugUnitTest :core:data:testDebugUnitTest`; the tests are `OnboardingTest`, `SettingsTest`, `LicencesTest`, `SettingsRepositoryTest`, `StartWindowTest`, `FeedRefresherTest`, `FeedUpdaterTest` and `FlagsTest`. On an emulator, run also `NavigationShellTest` and `SettingsInTheAppTest`, which change the settings of the app.
- **Notes:**
  - **Shown once:** `SettingsRepository` (`:core:data`, package `settings`) remembers it, in its own file of preferences. Those who already had the app see it once too, after they update it.
  - A link that opens the app for the first time, such as that of a widget, waits until the introduction ends.
  - It does not ask for any permission. Android asks for the location when a screen needs it (F09).
  - `DataCredits` (`:app`) has the sources of all the data, with their links. Since 2026-12-28 the other screens and the widgets do not credit them; only the maps keep the credits of their background. A new source has to be added there too.
  - If the app gets notifications one day, change the last page and ask for their permission when the user turns them on.
  - **Settings:** a new one goes in `Settings`, which `SettingsRepository` saves. A screen reads it from there; `SettingsEffects` (`:app`) applies those that are not of a screen.
  - **Theme:** every activity must use `AppTheme` (`:transit:kit`). From Android 12 the system knows the choice too, so the window that it shows at the start has the right colour; in older versions that window follows the phone. Its colour must be a resource (`window_background`): the system ignores one written in the theme, and uses white or black, by the mode of the phone. Checked on 2026-12-29 on a phone with API 37, with the app dark and the phone light, and the opposite. The widgets always follow the phone, because the launcher draws them.
  - **Mobile data:** the choice is only for the updates of the timetables that the app does by itself. The button to update a transport, and the small data, such as the real time, use any network.
  - **Delete the downloaded data:** it deletes the timetables and the map that MapLibre keeps, and then schedules the downloads from zero. It waits for the download that is running, if there is one, also if the user leaves the screen. The favourites are in another file ([D12](DECISIONS.md)).
  - **Licences:** the texts are in `assets/licenses`. A new library with another licence has to be added to `LicencesScreen`; those of Apache 2.0 share one row.
  - **Flags:** add one to `FeatureFlag` (`:app`, package `flags`), with what the release build must have, and read it from `FeatureFlags`. A tab names its flag in `TopLevelDestination`. The screen and its texts are only in `src/debug`; `src/release` has an empty version, where the flags cannot change. A hidden tab still opens from a link.

---

## F22 · Localisation (ES/EN)
- **Level:** 7
- **Done:** 2026-12-27 (tasks: F22-T1 and F22-T2)
- **What it does:** the app is in Spanish, and in English on a phone in English. All the dates and times are those of Madrid, with 24 hours, wherever the phone is. The build fails if a text is written in the code or is only in one language.
- **How to verify:**
  - Run `./gradlew detekt :tools:detekt-rules:test :app:lintDebug`. Then write `Text("Hola")` in a screen, or delete a text of a `values-en`, and run it again: it fails.
  - Run `./gradlew :transit:kit:testDebugUnitTest`. `DateUiTest` has the dates in both languages, on a phone in New Zealand, and the two clock changes.
- **Notes:**
  - **Texts in the code:** the lint of Android looks only at XML, so `HardcodedText` (`:tools:detekt-rules`) looks at Compose: the text of `Text` and `BasicText`, and arguments such as `contentDescription` or `label`. It ignores the previews and the tests. It does not see a text that reaches the screen through a variable.
  - **Missing translations:** the lint of `:app` checks all the modules (`checkDependencies`). `MissingTranslation` and `ExtraTranslation` are errors.
  - The names of stops and lines, and the texts of the alerts, come from the operators in Spanish, and the app does not translate them.
  - **Dates and times:** use only `toClock()`, `formatDateAndTime()`, `formatDay()` and `formatDate()` of `DateUi.kt` (`:transit:kit`). The language decides the order of a date ("Dec 27, 22:06" or "27 Dec, 22:06"), but the hours are always 24, as in the timetables, also if the phone uses 12.
  - On a phone in another language, such as French, the texts are in Spanish. The dates too: they follow `kit_language`, which is a text of the app.

---

## F23 · Offline resilience
- **Level:** 7
- **Done:** 2026-12-28 (tasks: F23-T1, F23-T2 and F23-T3)
- **What it does:** when the introduction ends, the app downloads the timetables of the four transport modes with Wi-Fi. A card at the top of Home has the progress, with a button to download them now with any network, and disappears at the end. Then, without a connection, each screen works with the downloaded data, or says what is missing with a button to try again. If the stops are not downloaded yet, it says that they will be when there is a connection, and they arrive by themselves. A downloaded timetable can also be written to a file with a version, and read again, even when the tables of the app have changed.
- **How to verify:**
  - Run `./gradlew :core:data:testDebugUnitTest --tests "*SnapshotFileTest"`. It takes a timetable from one database to another, and brings a file with old tables to the current ones.
  - Run `./gradlew :app:testDebugUnitTest --tests "*PreloadTest" --tests "*SettingsEffectsTest"`. They have each state of the card, and that nothing is downloaded before the introduction ends.
  - On an emulator, follow the cases of F23 in the [test plan](testing/TEST_PLAN.md) with `OfflineTest`. The last results are those of [2026-12-28](testing/results/2026-12-28-emulator-api30.md).
- **Notes:**
  - **To change the tables of the timetables**, follow [D18](DECISIONS.md).
  - `FeedImporter.exportSnapshot` has no screen yet. It copies everything in one transaction, so an update that runs meanwhile waits until the file is complete.
  - **First download:** `SettingsEffects` (`:app`) schedules it when the introduction ends. It is the periodic update of `FeedRefresher`, so WorkManager continues it after the app or the phone restarts: about 10 minutes later, or in some seconds if the user asked for it. Meanwhile "Download now" is there. `preloadOf` turns the state of the four modes into the card. The card also appears after the user deletes the data.
  - The progress counts transport modes and not megabytes, because the size is not known before. It is less than 10 MB with the copies of the daily job, and about 110 MB if they fail and the app has to use the files of the operators.
  - "Download now" does not ask for free storage first, unlike the download that starts by itself. If there is not enough, it fails and the card says it.
  - **Without data:** a screen gives the `RefreshState` of the download to `NoStops` (`:transit:kit`), which has the text of each state.
  - **Without an answer:** a request for data of the moment goes through `answerInTime` (`:core:data`), which ends after 15 seconds. The limit of a connection is not enough, because it is for each address of the server.
  - The background of the map is only there for the places that were already seen with a connection.

---

## F24 · Accessibility pass
- **Level:** 7
- **Done:** 2026-12-28 (tasks: F24-T1..T3)
- **What it does:** a TalkBack user can search for a stop, open it, star it and change the order of the favourites. While they type, TalkBack says how many stops there are. In a stop, it says by itself when the first line leaves in five minutes, and when it leaves now, and nothing else. The screen of a journey does the same with the time to leave. With the text at 200 %, every screen can be read, in the light and the dark theme. The favourites can be put in order without dragging, and the search, a stop and the favourites can be used with only a keyboard, which moves like Switch Access.
- **How to verify:**
  - Run `./gradlew :core:common:test :transit:kit:testDebugUnitTest :feature:planner:testDebugUnitTest`. The tests with "TalkBack" in their names are in `StopContentTest`, `SearchContentTest`, `FavouriteStopsTest` and `JourneyContentTest`.
  - On an emulator with Android 14 or later and the text at 200 %, run `AccessibilityTest` as the test plan says. It checks the contrast, the size of the targets, the names and the cut texts of every screen.
  - Star two stops and tap the handle of one in Home: a menu moves it up or down.
  - With TalkBack, follow the cases of F24 in the [test plan](testing/TEST_PLAN.md). The last results are those of [2026-12-28](testing/results/2026-12-28-emulator-api36.md).
- **Notes:**
  - **When it talks:** `Countdown.isMilestone` (`:core:common`) decides it, for a stop and for a journey. The favourites never talk by themselves, because there are several stops.
  - `DepartureAnnouncement` (`:transit:kit`) is a view without a drawing, only for TalkBack. The row of the line cannot do it: it is long to hear, says "now" at the end, and each update of the real time would repeat it.
  - The buttons of a search result say the name and the number of the stop, because the two sides of a street have the same name.
  - **What `AccessibilityTest` leaves out:** the contrast of what is disabled, as the WCAG does, and what a list cuts at its edge.
  - Material's row makes the buttons inside it of 40 dp, so `ListCell` gives them the 48 dp back.
  - **Dragging:** the favourites were the only thing that needed it. A sheet also closes with back. The map is moved and zoomed only with the fingers: the search, the nearby stops and the lists open the same stops without it, so it has no zoom buttons.
