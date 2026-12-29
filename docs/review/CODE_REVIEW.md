# TransporteMadrid — Code review guide

How to review a finished task or feature. It is written for the person who asks for the review and for the model that does it, which may start with no memory of the project.

What to build is in [ROADMAP.md](../ROADMAP.md), what was built is in [FEATURES_DONE.md](../FEATURES_DONE.md), and why is in [DECISIONS.md](../DECISIONS.md). This guide does not repeat them; it says how to check the code against them.

**Contents**

1. [Asking for a review](#asking-for-a-review)
2. [Review steps](#review-steps)
3. [Commands](#commands)
4. [Checklist for every task](#checklist-for-every-task)
5. [Checklists by type of code](#checklists-by-type-of-code)
6. [What to look for in each feature](#what-to-look-for-in-each-feature)
7. [Implemented tasks](#implemented-tasks): commits, files and checks
8. [Known issues](#known-issues)
9. [Report format](#report-format)
10. [Review log](#review-log)

---

## Asking for a review

Name a task or a feature:

| You write | What gets reviewed |
|---|---|
| `Review F00-T2 following docs/review/CODE_REVIEW.md` | One task |
| `Review F00 following docs/review/CODE_REVIEW.md` | Every finished task of the feature, and how they work together |
| `Review F00-T2 and fix what you find` | The same, then the fixes |
| `Review the uncommitted changes as F01-T1` | A task before its commit |
| `Fix KI-01 from docs/review/CODE_REVIEW.md` | Nothing: it fixes that [known issue](#known-issues) |

Good to know:

- **A review does not change code unless you ask for fixes.** It only updates the tables at the end of this guide.
- **Connect a phone or start an emulator** for tasks with the `Phone` surface. Without one, the parts that need a device are reported as "not checked".
- **Some checks need you:** how a real launcher shows a widget, whether times match the operator's official app, or whether a licence is acceptable. The report lists them with the steps.

---

## Review steps

1. **Read the claim.** In [ROADMAP.md](../ROADMAP.md), read the feature block and the task's "Do" and "Done when". In [FEATURES_DONE.md](../FEATURES_DONE.md), read the feature's card, notes included: a documented deviation is not a finding by itself, but check that the reason still holds.
2. **Read the constraints.** Read the [decisions](../DECISIONS.md) that apply. For F02, F10–F14, F17, F18 and F20, also read the row in [DATA_SOURCES.md](../DATA_SOURCES.md).
3. **Find the code.** Start with [Implemented tasks](#implemented-tasks). If the task is not there, find its commits by ID (see [Commands](#commands)).
4. **Read the diff, then the current files.** Later tasks may have changed the code. Judge what is on `main` now, and read the callers of anything the task exposes.
5. **Run the checks.** Run the standard check, then the "Done when" steps. Do not take "Done" notes as proof.
6. **Go through the checklists:** [every task](#checklist-for-every-task), [the types of code involved](#checklists-by-type-of-code) and [the feature](#what-to-look-for-in-each-feature).
7. **Confirm each finding.** Name the input or state that makes it fail. Reproduce it if you can; if not, mark it as "not reproduced". Compare with [Known issues](#known-issues) so nothing is reported twice: an issue that is already there keeps its code. Give each new finding the next free code.
8. **Report** in the [format below](#report-format), then update [Implemented tasks](#implemented-tasks), [Known issues](#known-issues) and the [Review log](#review-log).

For a whole feature, do steps 3–7 for each task, then check the feature's goal from start to finish and look for duplication or leftovers between tasks.

---

## Commands

For PowerShell, from the root folder. In a POSIX shell, use `./gradlew`.

**Find the code of a task**

```powershell
git log --no-merges --oneline -E --grep='^F00-T2 '           # commits of a task
git log --no-merges --oneline -E --grep='^F00-T[0-9]+ '      # commits of a feature
git show <commit>                                            # what the task changed
git log --oneline <commit>..HEAD -- <path>                   # what changed there later
git diff HEAD                                                # uncommitted work (new files: git status)
```

The search depends on commit messages that start with the task ID. The first tasks also have merge commits from pull requests; `--no-merges` skips them.

**Check it**

| Command | What it proves |
|---|---|
| `.\gradlew.bat detekt testDebugUnitTest assembleDebug` | **Standard check.** Style, all unit tests (JVM modules and `build-logic` included) and the debug APK |
| `.\gradlew.bat :app:testDebugUnitTest --rerun` | Runs the tests of one module again even if Gradle thinks nothing changed |
| `.\gradlew.bat :app:lintDebug` | Android problems detekt does not see, such as missing translations or restricted APIs. Not part of the standard check; compare with [Known issues](#known-issues) |
| `.\gradlew.bat assembleRelease` | R8 and the secret check. Run it when a task touches the build, serialization, reflection, Room or keys. The APK is unsigned until F25-T3 |
| `.\gradlew.bat :app:connectedDebugAndroidTest` | Navigation tests. Needs a device |
| `adb logcat -d -s DiHealth` | After opening a debug build: shows `DI health check passed` |
| `adb shell am start -n com.vxmad.transport/.MainActivity -d transportemadrid://app/planner` | A deep link opens its tab |

**Conditions to try by hand** (note the original values first, and restore them)

| Condition | How |
|---|---|
| Text at 200 % | `adb shell settings put system font_scale 2.0`; back with `1.0` |
| Dark theme | `adb shell cmd uimode night yes`; back with `no` |
| No network | `adb shell cmd connectivity airplane-mode enable`; back with `disable` (Android 11 or later) |
| App killed in the background | Press Home, `adb shell am kill com.vxmad.transport`, then open it from recents |
| Other language | Change the phone's language, or the app's from Android 13 |

---

## Checklist for every task

The first block is the project's [definition of done](../ROADMAP.md#definition-of-done), as review questions.

**Does it do what the task says?**

- [ ] The "Done when" result was observed in this review, not copied from the notes.
- [ ] Everything in "Do" is there, or the card in FEATURES_DONE.md explains why not.
- [ ] Nothing beyond the task was added.
- [ ] What worked before still works.
- [ ] Unfinished parts are unreachable or behind a flag. No dead buttons.
- [ ] No network, no permission, empty data and errors each show a message with a retry.
- [ ] Every visible text, content descriptions included, is in `values` (Spanish) **and** `values-en` (English), and the translations mean the same.

**Is it correct?**

- [ ] Edge cases: empty, one, very many, duplicated and malformed data.
- [ ] No swallowed exceptions. `CancellationException` is not caught by a broad `catch` or `runCatching` in suspending code.
- [ ] Shared state is safe when used from several coroutines.

**Does it respect the architecture?**

- [ ] Module dependencies follow [D3](../DECISIONS.md): `:feature:*` uses `:transit:kit` and `:core:*`, the kit uses only `:core:*`, and **no feature depends on another feature**.
- [ ] `:core:common`, `:core:feeds` and `:core:network` have no Android imports ([D1](../DECISIONS.md)). Pure logic can be tested without a device.
- [ ] Code shared by several modes is in `:transit:kit`; the mode modules stay thin.
- [ ] New Koin modules are included in `appModule`; new JVM modules are added to the root `testDebugUnitTest` task.
- [ ] New dependencies are in `libs.versions.toml`, are needed, and collect no data ([D6](../DECISIONS.md)).
- [ ] The app works without any server of ours ([D11](../DECISIONS.md), [D13](../DECISIONS.md), [D14](../DECISIONS.md)). A changed decision has a new entry that supersedes the old one.

**Is it safe and private?**

- [ ] No key or secret in the code, resources, `BuildConfig`, logs or Git. Anything in the APK can be extracted.
- [ ] Each new permission is needed, and is asked for only when it is used.
- [ ] Location does not leave the phone and is not logged.
- [ ] New exported components and intent filters are intended, and validate what they receive.
- [ ] No foreground services; periodic work uses WorkManager.

**Will it last?**

- [ ] Tests fail if the behaviour breaks. They check results, not implementation details, and do not depend on the clock, the network or the time zone of the machine.
- [ ] Names, structure and comments match the code around them. No dead code or leftovers from the template.
- [ ] A new suppression or detekt exception has a reason.
- [ ] ROADMAP.md (task and catalogue), FEATURES_DONE.md and README.md say what the code does now.

---

## Checklists by type of code

Use the ones that apply.

**Compose UI**

- [ ] State survives rotation and process death, not only recomposition.
- [ ] Flows are collected with the lifecycle; no work or side effects run directly in composition.
- [ ] Composables take state and callbacks; only the screen level gets the ViewModel. They accept a `modifier`.
- [ ] Long lists are lazy, with stable keys.
- [ ] Content is not hidden behind the system bars, the bottom bar or the keyboard. Insets are not applied twice.
- [ ] From F01 on, colours, type and spacing come from `:core:designsystem`, not from literals.
- [ ] Touch targets are at least 48dp, TalkBack reads something useful, colour is not the only signal, and text at 200 % is not cut.
- [ ] Previews exist for light and dark, and for the empty and error states.

**Navigation**

- [ ] Routes are type-safe and carry IDs, not whole objects.
- [ ] Back, tab changes and deep links lead where the user expects. The tab stays highlighted inside its detail screens (needs a nested graph per tab).

**Dependency injection**

- [ ] `single`, `factory` and `viewModel` match the real lifetime. Singletons hold no Activity, View or screen state.
- [ ] The DI health check still covers every binding. It creates each one at startup in debug builds, so constructors must not do heavy work, and bindings with runtime parameters need the check to be extended.

**Network and feeds**

- [ ] Timeouts, HTTP errors, redirects, cut-off responses and wrong content are handled.
- [ ] Large files are streamed, never held whole in memory.
- [ ] Requests respect the feed's update cadence, and stop when the screen is not visible.
- [ ] Only HTTPS is used, and the User-Agent or parameters contain nothing personal.
- [ ] The operator's attribution is in Settings → Sources and licences (`DataCredits`), with the wording in [DATA_SOURCES.md](../DATA_SOURCES.md).

**GTFS and time**

- [ ] Times beyond 24:00 belong to the previous service day. "Next departure" is right just before and after midnight.
- [ ] Times are in the agency's zone (`Europe/Madrid`), not the phone's, and are right on the two days the clock changes.
- [ ] `calendar_dates` exceptions apply, and services that exist only there are not lost.
- [ ] `frequencies.txt` trips are expanded, except in feeds that already list every departure (EMT).
- [ ] The parser copes with a BOM, quoted commas, columns in another order, missing optional files and blank fields.
- [ ] Real time: cancelled, added and skipped trips are handled; an old feed is shown as stale, not as live; "scheduled" is never presented as live.

**Room and storage**

- [ ] Every schema change has a migration with a test, and schemas are exported. Favourites and settings are never dropped.
- [ ] A failed or interrupted import leaves the previous data intact.
- [ ] Queries on large tables use an index and do not run on the main thread.

**Coroutines and WorkManager**

- [ ] Work belongs to the right scope and is cancelled with it. Dispatchers are injected where tests need it.
- [ ] Periodic work is unique, survives a restart, has constraints and backoff, and is safe to run twice.

**Build**

- [ ] Versions are only in `libs.versions.toml`, except the Android settings plugin in `settings.gradle.kts`, which must match `agp`.
- [ ] Build logic works with the configuration cache and has tests.
- [ ] What must work in release was tried in release: R8 can break serialization and reflection.

---

## What to look for in each feature

The risks specific to each feature, in addition to its "Done when" lines.

| Feature | Look closely at |
|---|---|
| F00 Skeleton | Module direction; health check absent from release; secret check really blocks; back and tab state |
| F01 Design system | Font licence file is included; contrast of the accents in both themes (metro's is white); dynamic colour does not hide the mode accents; template theme in `:app` removed |
| F02 Data pipeline | Memory and time with the real feeds, not fixtures; Renfe filtered to Madrid; atomic swap of data; live trips matched by `trip_id`; stale state reaches the UI |
| F03 Search | Accents, "ñ", abbreviations; same name in several modes; speed with all stops loaded; cancelled queries do not overwrite newer results |
| F04 Stop detail | Midnight, clock changes, cancellations; countdown updates without new requests; no polling in the background; one screen for all modes |
| F05 Favourites | IDs still valid after a feed refresh; what happens when a stop disappears; order kept; not deleted with the cache |
| F06 Route detail | Branches, circular lines, short trips; first and last times by day type |
| F07 Map | [D4](../DECISIONS.md) recorded with evidence; smooth with every stop; attribution visible; a map key, if any, is restricted; offline behaviour |
| F08 Shapes | Point order; missing shapes; simplification keeps the ends; memory (interurban `shapes.txt` is 195 MB) |
| F09 Location | Approximate-only, denied and "don't ask again"; location disabled; updates stop when the screen is not visible |
| F10 Metro | The network comes from F10b, without times (D16); no invented times, incidents or real time; attribution to CRTM |
| F11 Cercanías | Madrid filter has no missing or foreign stations; stations on several lines; attribution to Renfe, CC BY 4.0 |
| F12 EMT | Labelled as scheduled; frequencies; night buses across midnight; "Powered by EMT de Madrid"; no key in the APK |
| F13 Interurban | Size of the feed on the phone; CRTM attribution with link and "raw or processed" note |
| F14 Planner | Results compared with a known trip; transfer and walking times; no route found; memory and cancellation of long searches |
| F15 Widgets | No network while composing; states without data or configuration; several widgets at once; refresh limits; tap opens the right stop |
| F16 Alerts | Active periods and time zone; alerts for several lines; text language; expired alerts disappear |
| F17 Bikes | Licence checked (it was not on 2026-12-24); stations closed or out of service; age of the data shown |
| F18 Parking | Source verified first; "unknown" is not shown as "0 free"; rates dated |
| F19 Fares | Every price compared with the official page; money not held in floating point; "checked on" date |
| F20 Weather | No key; terms allow our use; units and time zone; offline state |
| F21 Onboarding, settings | Shown once; can be skipped; settings apply at once; the debug screen is not in release |
| F22 Localisation | No hardcoded text; plurals; dates and numbers by language; long texts fit |
| F23 Offline | Every screen in airplane mode, also on a cold start; download interrupted or on mobile data; full storage |
| F24 Accessibility | Tried with TalkBack on, not only read in code; countdowns do not talk constantly; alternative to dragging |
| F25 Release | CI fetches tags; Data safety answers match the release APK; no key in Git history; restore tested; budgets measured |

---

## Implemented tasks

Where the code of each finished task is, and how to prove it works. When a review covers a task that is missing here, it adds the entry.

### F00 — Project skeleton: modules, DI, navigation

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f00--project-skeleton-modules-di-navigation). Decisions: D1, D2, D3, D6, D7. Review fixes, whose messages do not start with a task ID: `136ec82` (T4), `a351fa9` (T1–T4).

**F00-T1 · Module scaffold** — `4a32d1e`

- **Files:** [settings.gradle.kts](../../settings.gradle.kts), [libs.versions.toml](../../gradle/libs.versions.toml), the `build.gradle.kts` of every module, [TransportMode.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/TransportMode.kt), [MetroFeature.kt](../../feature/metro/src/main/kotlin/com/vxmad/transport/feature/metro/MetroFeature.kt)
- **Tests:** `TransportModeTest`, `MetroFeatureTest` (both added in T4)
- **Prove it:** the standard check passes; `TransportMode` is used in `:app` and `:feature:metro`; the app opens.
- **Look at:** the `project(...)` dependencies of each module against D3; `agp` equal in the catalog and in the settings file; `minSdk` 26.

**F00-T2 · DI wiring with Koin** — `40dda7c`

- **Files:** [AppModule.kt](../../app/src/main/java/com/vxmad/transport/di/AppModule.kt), [TransportApplication.kt](../../app/src/main/java/com/vxmad/transport/TransportApplication.kt), `DiHealthCheck.kt` for [debug](../../app/src/debug/java/com/vxmad/transport/di/DiHealthCheck.kt) and [release](../../app/src/release/java/com/vxmad/transport/di/DiHealthCheck.kt), [DataModule.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/di/DataModule.kt), [TransportModeRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/TransportModeRepository.kt), [TransportModesViewModel.kt](../../app/src/main/java/com/vxmad/transport/TransportModesViewModel.kt), the `di/` package of each feature
- **Tests:** `DiHealthCheckTest`, `DataModuleTest` (added in T4)
- **Prove it:** open a debug build and look for `DI health check passed` in Logcat. To see it fail, remove a binding for a moment and restore it.
- **Look at:** all feature modules included in `appModule`; both versions of the check with the same signature; use of Koin's internal API when Koin is updated.

**F00-T3 · Navigation shell** — `97ef6aa`

- **Files:** [TopLevelDestination.kt](../../app/src/main/java/com/vxmad/transport/navigation/TopLevelDestination.kt), [TransportNavHost.kt](../../app/src/main/java/com/vxmad/transport/navigation/TransportNavHost.kt), [TransportApp.kt](../../app/src/main/java/com/vxmad/transport/ui/TransportApp.kt), [HomeScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/HomeScreen.kt), [MainActivity.kt](../../app/src/main/java/com/vxmad/transport/MainActivity.kt)
- **Tests:** [NavigationShellTest](../../app/src/androidTest/java/com/vxmad/transport/NavigationShellTest.kt): tabs, recreation, back and deep links. Needs a device
- **Prove it:** run the navigation tests, then rotate and press back by hand.
- **Look at:** `navigateToTab` (back stack and saved state); deep links with the app closed, open and killed in the background (always one `MainActivity`); insets; no intent filter for the deep links in the manifest; the placeholders are what the task asked for, not dead ends.

**F00-T4 · Build hygiene** — `5749f45`

- **Files:** [build-logic](../../build-logic/src/main/kotlin/com/vxmad/transport/buildlogic) (`BuildHygienePlugin`, `GitVersionSource`, `AppVersion`, `BuildKeys`, `CheckCommittedSecretsTask`, `SecretScanner`), [build.gradle.kts](../../build.gradle.kts), [app/build.gradle.kts](../../app/build.gradle.kts), [detekt.yml](../../config/detekt/detekt.yml), [secrets.properties.example](../../secrets.properties.example)
- **Tests:** `AppVersionTest`, `BuildKeysTest`, `SecretScannerTest`
- **Prove it:** the standard check passes, and `assembleRelease` fails when a tracked file holds a value from `secrets.properties` (steps in the F00 card). If `secrets.properties` already exists, keep its content; undo the test file and the `git add` afterwards.
- **Look at:** secrets never printed in messages; the secret check hooked to every release build; version codes always growing; detekt exceptions still needed; the release APK opens on a phone, not only builds (sign a copy with the debug key).

### F01 — Design system and theme

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f01--design-system-and-theme). Decisions: D3.

**F01-T1 · Theme tokens** — `dd949e3`

- **Files:** the [theme](../../core/designsystem/src/main/kotlin/com/vxmad/transport/core/designsystem/theme) package (`Theme`, `ColorSchemes`, `ModeColors`, `ModeSurface`, `Shapes`, `Spacing`, `ThemePreviews`), the `*ThemePreview.kt` file in `src/debug` of each feature module, [themes.xml](../../app/src/main/res/values/themes.xml)
- **Tests:** `ModeColorsTest`: contrast of the accents in both themes
- **Prove it:** render the preview of each feature module in light and dark; open the app with the dark theme on.
- **Look at:** Metro's border on light surfaces; new accents added to `ModeColorsTest`; the window background at a cold start, which comes from `themes.xml` and not from Compose.

**F01-T2 · Typography** — `4612ead`

- **Files:** [Typography.kt](../../core/designsystem/src/main/kotlin/com/vxmad/transport/core/designsystem/theme/Typography.kt), `res/font/jost.ttf`, [jost-OFL.txt](../../core/designsystem/src/main/assets/licenses/jost-OFL.txt)
- **Tests:** none; previews only
- **Prove it:** render the 200 % preview of `Typography.kt`; the release APK contains `assets/licenses/jost-OFL.txt`.
- **Look at:** accents and "ñ" not cut; every weight in use is declared in the font family.

**F01-T3 · Component kit** — `85131bb`

- **Files:** the [component](../../core/designsystem/src/main/kotlin/com/vxmad/transport/core/designsystem/component) package, `strings.xml` in `values` and `values-en` of `:core:designsystem`
- **Tests:** none; previews only
- **Prove it:** render every preview in light and dark; open them on a phone at 200 % text with `PreviewActivity` (command in the F01 card).
- **Look at:** the first screen that uses each component: states inside something that scrolls, and a way to refresh without pulling.

### F03 — Stop and station search

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f03--stop-and-station-search). The manual cases F03-01 to F03-20 are in the [test plan](../testing/TEST_PLAN.md).

**F03-T1 · Local search index** — `eb373e7`

- **Files:** the [search](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/search) package (`StopSearchIndex`, `SearchWord`)
- **Tests:** `StopSearchIndexTest`
- **Prove it:** search "atocha", "72" and "juan de la cierva san sebastian": without accents, by number and with words left out.
- **Look at:** the table of abbreviations when a new feed is added; the order of the results.

**F03-T2 · Search screen** — `9b6a85b`

- **Files:** the [search](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/search) package of the kit, [StopSearchRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/StopSearchRepository.kt), [RecentSearches.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/RecentSearches.kt)
- **Tests:** `SearchContentTest`, `SearchStatesTest`, `SearchTest`
- **Prove it:** "atocha" shows Metro, Cercanías and EMT, each with its badge.
- **Look at:** a new letter cancels the previous search; the state without data offers the download.

**F03-T3 · Result actions** — `ec22975`

- **Files:** [StopRow.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/search/StopRow.kt), [FavouriteButton.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/FavouriteButton.kt), [TransportNavHost.kt](../../app/src/main/java/com/vxmad/transport/navigation/TransportNavHost.kt)
- **Tests:** `SearchContentTest`, `SearchStatesTest`, `NavigationShellTest` (needs a device)
- **Prove it:** star a result, force-stop the app, and it is in Favourites; the map button opens the map over the stop.
- **Look at:** back returns to the search with its text.

### F04 — Stop detail: live departures

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f04--stop-detail-live-departures). Decisions: D14, D16. Later change, whose message does not start with a task ID: `61c62a4` (warning about mixed days).

**F04-T1 · Departures use case** — `e27c134`

- **Files:** the [departures](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/departures) package (`DepartureBoard`, `Countdown`)
- **Tests:** `DepartureBoardTest`, `CountdownTest`
- **Prove it:** the tests, and EMT 72 with the clock just before and after midnight in Madrid.
- **Look at:** what `toBoard` groups by; trips that real time adds without a direction.

**F04-T2 · Departures list UI** — `aa79fd5`

- **Files:** the [departures](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/departures) and [stop](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/stop) packages of the kit, [LiveDepartureRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/LiveDepartureRepository.kt), the [realtime](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/realtime) package
- **Tests:** `DeparturesStatesTest`, `StopContentTest`, `LiveDepartureRepositoryTest`
- **Prove it:** Madrid-Atocha says "Real time from…". In airplane mode, a banner within 3 minutes, and the timetable stays.
- **Look at:** no requests with the screen hidden; `maxLiveAge` against the answer timeout and the refresh interval.

**F04-T3 · Direction switching** — `7ee33c1`

- **Files:** [StopDirections.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/StopDirections.kt), [DirectionChips.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/departures/DirectionChips.kt)
- **Tests:** `StopDirectionsTest`, `StopContentTest`
- **Prove it:** choose a direction in EMT 72, force-stop, and it is still chosen, also in its card in Favourites.
- **Look at:** interurban lines that go to the same place in both directions, such as 455 at stop 08316.

**F04-T4 · Stop info header** — `561c030`

- **Files:** [StopInfo.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/stop/StopInfo.kt), [RouteBadge.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/RouteBadge.kt), [TransitRepositories.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/TransitRepositories.kt)
- **Tests:** `StopContentTest`, `TransitRepositoriesTest`
- **Prove it:** Atocha is accessible with 9 lines, and EMT 72 has 14 lines and says nothing about accessibility.
- **Look at:** nothing is said when the feed says nothing.

### F05 — Favourites

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f05--favourites). Decisions: D12. Later change, whose message does not start with a task ID: `2e1cc27` (warning in the cards).

**F05-T1 · Favourites store** — `1fe9a10`

- **Files:** [Favourite.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/Favourite.kt), [FavouriteRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/FavouriteRepository.kt), [UserDatabase.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/user/UserDatabase.kt)
- **Tests:** `FavouriteRepositoryTest`, `FavouriteTest`
- **Prove it:** star a stop, force-stop the app, and it is in Favourites and in the search.
- **Look at:** `user.db` never falls back to deleting its tables; each change of schema has a migration.

**F05-T2 · Home favourites** — `2480443`

- **Files:** the [favourites](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/favourites) package of the kit, [FavouritesScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/FavouritesScreen.kt)
- **Tests:** `FavouriteStopsTest`
- **Prove it:** drag the first favourite down, force-stop the app, and the order is the same.
- **Look at:** a stop that is no longer in the timetable; favourites that are not stops keep their places.

### F06 — Route (line) detail

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f06--route-line-detail). Decisions: D16. F06-T3 is built but **not done**.

**F06-T1 · Route model and stop sequence** — `5af9ebf`

- **Files:** the [lines](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/lines) package (`LineDirection`, `LineTrip`, `DayTimetable`)
- **Tests:** `LineDirectionTest`, `DayTimetableTest`
- **Prove it:** the tests, which have C5, C8a and the interurban 632.
- **Look at:** `findBranches` with the real interurban feed; directions that Renfe does not give.

**F06-T2 · Route detail screen** — `725d377`

- **Files:** the [route](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/route) package of the kit, [LineRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/LineRepository.kt), [LineDao.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/cache/LineDao.kt)
- **Tests:** `RouteContentTest`, `LineRepositoryTest`
- **Prove it:** EMT 27 has 28 stops, C8a has two ways to choose from, and Metro 6 is a circle with two directions.
- **Look at:** the names of the directions and of the ways can be told apart, also in lines 155 and 252.

**F06-T3 · Timetable views** — `58f9cc8` (not done)

- **Files:** the [timetable](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/timetable) package of the kit
- **Tests:** `TimetableContentTest`
- **Prove it:** compare one stop per mode with the timetable of the operator. Many interurban lines do not match, and Metro has no timetable.
- **Look at:** the warning about mixed days is on every screen with interurban times.

### F07 — Stops map

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f07--stops-map). Decisions: D4. Measurements on a phone: `7b7838d`.

**F07-T0 · Map provider spike** — `81e9417`

- **Files:** [DECISIONS.md](../DECISIONS.md) (D4) and its screenshot. The program was thrown away
- **Tests:** none
- **Prove it:** D4 has the choice, the measurements and the screenshot of 1,000 markers.
- **Look at:** the conditions of OpenFreeMap are still the same. There is no map key.

**F07-T1 · Map screen** — `7feadd7`

- **Files:** [StopsMap.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/StopsMap.kt), [MapViewLifecycle.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/MapViewLifecycle.kt), the [map](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map) package of the kit
- **Tests:** `MapContentTest`, `StopFeaturesTest`, `NavigationShellTest` (needs a device)
- **Prove it:** choose Metro, tap a station, open its line and go back: the sheet is still there. Change tab and return: the same place.
- **Look at:** the map view is released with its screen.

**F07-T2 · Clustering and density** — `a91b276`

- **Files:** [StopLayers.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/StopLayers.kt), [StopFeatures.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/StopFeatures.kt), [Tapped.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/Tapped.kt)
- **Tests:** `StopFeaturesTest`, `MapContentTest`
- **Prove it:** repeat the Perfetto trace of the F07 card on a phone, at zoom 12 with every mode.
- **Look at:** the speed after adding layers, such as those of F08 and F09.

**F07-T3 · Map attribution and style** — `a019fdb`

- **Files:** [MapCredits.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/MapCredits.kt), [MapStyle.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/MapStyle.kt)
- **Tests:** `MapCreditsTest`
- **Prove it:** the credits are over the map in both themes. Without network or saved map, a message and a button within 10 seconds.
- **Look at:** the text that the provider asks for; the names of the dark map can be read.

### F08 — Route shapes on the map

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f08--route-shapes-on-the-map). Decisions: D4.

**F08-T1 · Shape decoder** — `4f0e53e`

- **Files:** [PolylineEncoder.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/PolylineEncoder.kt) (`decodePolyline`), [PathSimplifier.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/PathSimplifier.kt)
- **Tests:** `PolylineDecoderTest`, `PathSimplifierTest`, with the real path of EMT 27
- **Prove it:** the tests: the simplified path keeps its two ends.
- **Look at:** a path that starts and ends in the same place, such as Metro 6.

**F08-T2 · Polyline rendering** — `e96ee88`

- **Files:** [LineLayers.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/LineLayers.kt), [LineMapScreen.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map/LineMapScreen.kt), [LineMapViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map/LineMapViewModel.kt), `path` in [LineRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/LineRepository.kt)
- **Tests:** `LineDirectionTest`, `LineRepositoryTest`, `LineFeaturesTest`, `LineMapContentTest`
- **Prove it:** the maps of Metro 6 and EMT 27 follow the real way, and change with the direction.
- **Look at:** both themes, because Metro is white; paths of Renfe that are longer than the line (C8a, C8b).

**F08-T3 · Camera fit** — `ee90132`

- **Files:** [LineFrame.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/LineFrame.kt), [StopsMap.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/StopsMap.kt)
- **Tests:** `LineFrameTest`
- **Prove it:** open the map of a line: all of it is on the screen. Drag it and tap the button: it is again.
- **Look at:** the camera does not move when a stop is tapped or the theme changes.

### F09 — My location and nearby stops

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f09--my-location-and-nearby-stops). Decisions: D15.

**F09-T1 · Location permission flow** — `28ce848`

- **Files:** [LocationRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/location/LocationRepository.kt), [LocationAccess.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/location/LocationAccess.kt), [LocationProblem.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/location/LocationProblem.kt)
- **Tests:** `LocationRepositoryTest`, `LocationAccessTest`
- **Prove it:** refuse twice: a message offers the settings and the map still works. Turn the location of the phone off and on.
- **Look at:** `dumpsys location` has no request of the app when it is hidden; no coordinates in Logcat.

**F09-T2 · Follow mode** — `6798c0a`

- **Files:** [MyLocation.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/MyLocation.kt), [FollowButton.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map/FollowButton.kt), [Following.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map/Following.kt)
- **Tests:** `MapContentTest`
- **Prove it:** with `adb emu geo fix`, the map goes with the user; after a drag, it stays.
- **Look at:** the state of the button after a drag, a zoom and a tap on a group.

**F09-T3 · Nearby list** — `319fc2c`

- **Files:** [NearbyStops.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/NearbyStops.kt), the [nearby](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/nearby) package of the kit, [PlacePicker.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/PlacePicker.kt), [Moves.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/location/Moves.kt)
- **Tests:** `NearbyStopsTest`, `NearbyStatesTest`, `NearbyContentTest`, `NavigationShellTest` (needs a device)
- **Prove it:** at Sol, Atocha and Chamartín, the first of Metro and of Cercanías is the station of that place.
- **Look at:** choosing a place on the map without permission.

### F10 — Metro

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f10--metro). Decisions: D16. F10-T3 and F10-T4 are **blocked**: `7ee3cc6` only writes it down.

**F10-T1 · Metro feed ingest** — `060e14f`

- **Files:** the [crtm](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/crtm) package (`CrtmMetroClient`, `MetroNetwork`, `StationName`), [MetroImport.kt](../../core/feeds/src/main/kotlin/com/vxmad/transport/core/feeds/MetroImport.kt), [FeedImporter.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/feed/FeedImporter.kt)
- **Tests:** `CrtmMetroClientTest`, `StationNameTest`, `MetroImportTest`, `FeedUpdaterTest`
- **Prove it:** in the app, 13 lines with their stations. Metro 6 and 12 are closed circles.
- **Look at:** the service of CRTM has no contract: compare its answer with the code. New stations with the same name in different places.

**F10-T2 · Metro screen** — `0bd8848`

- **Files:** [MetroScreen.kt](../../feature/metro/src/main/kotlin/com/vxmad/transport/feature/metro/MetroScreen.kt), [LinesScreen.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/lines/LinesScreen.kt), [LinesViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/lines/LinesViewModel.kt)
- **Tests:** `LinesContentTest`, `SearchContentTest`, `NavigationShellTest` (needs a device)
- **Prove it:** open the 13 lines, one by one.
- **Look at:** every screen of Metro says that there is no timetable, and none shows a time.

### F11 — Cercanías

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f11--cercanías).

**F11-T1 · Cercanías feed ingest** — `c183191`

- **Files:** [RealSnapshotsImportTest.kt](../../core/data/src/androidTest/kotlin/com/vxmad/transport/core/data/feed/RealSnapshotsImportTest.kt). The code is that of F02
- **Tests:** the same one (needs a device and network)
- **Prove it:** run it: Chamartín, Atocha, Aranjuez, Cercedilla and Guadalajara have trains in the next 24 hours.
- **Look at:** nothing of other cities is loaded.

**F11-T2 · Cercanías screen** — `ec02dcb`

- **Files:** [CercaniasScreen.kt](../../feature/cercanias/src/main/kotlin/com/vxmad/transport/feature/cercanias/CercaniasScreen.kt), [LineNameOrder.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/lines/LineNameOrder.kt), [RouteBadge.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/RouteBadge.kt)
- **Tests:** `LineNameOrderTest`
- **Prove it:** open the 13 lines, from C1 to C10: each one has its stations and its hours.
- **Look at:** C2c, which can say "No service": look in the feed for the days when it runs.

**F11-T3 · Line and zone grouping** — `b4a5168`

- **Files:** [StationGroups.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/lines/StationGroups.kt), `stopsOfRoutes` in [TransitRepositories.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/TransitRepositories.kt)
- **Tests:** `StationGroupsTest`, `TransitRepositoriesTest`, `RealSnapshotsImportTest` (needs a device)
- **Prove it:** in "Stations", Atocha is under C3 and its other lines.
- **Look at:** whether the feed has fare zones one day.

### F12 — EMT bus

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f12--emt-bus). Decisions: D14.

**F12-T1 · EMT feed ingest** — `f488202`

- **Files:** [RealSnapshotsImportTest.kt](../../core/data/src/androidTest/kotlin/com/vxmad/transport/core/data/feed/RealSnapshotsImportTest.kt). The code is that of F02
- **Tests:** the same one (needs a device and network)
- **Prove it:** the stop 72 has 14 lines and says that its times are those of the timetable.
- **Look at:** no trip leaves twice on the same day.

**F12-T2 · Bus stop detail polish** — `bc31bbc`

- **Files:** the [search](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/search) package of `:core:common`, [DistanceOrder.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/search/DistanceOrder.kt)
- **Tests:** `StopSearchIndexTest`, `SearchStatesTest`, `SearchContentTest`
- **Prove it:** at Sol, "calle alcala" goes from near to far, and the first EMT stop of "72" is Cibeles.
- **Look at:** the location is used only while there are results.

**F12-T3 · Night buses (Nm)** — `b9ecfcf`

- **Files:** [NightLine.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/lines/NightLine.kt), [NightLines.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/NightLines.kt), [CalendarWriter.kt](../../core/feeds/src/main/kotlin/com/vxmad/transport/core/feeds/CalendarWriter.kt) (`addedServicesReplaceOthers`), [TimetableTable.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/timetable/TimetableTable.kt)
- **Tests:** `NightLineTest`, `NightBusTest`
- **Prove it:** the tests with the clock at 00:30, and the moon in the N lines of the stop 72.
- **Look at:** the holidays in the calendar of EMT: they must still only add the service of Sundays.

**F12-T4 · Real-time health (all modes)** — `8e5ee9a`

- **Files:** [LiveDepartureRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/LiveDepartureRepository.kt) (`maxLiveAge`), [GtfsRealTimeSource.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/realtime/GtfsRealTimeSource.kt)
- **Tests:** `LiveDepartureRepositoryTest`; `RealTimeRenfeTest` with the real trains (needs a device, network and the daytime)
- **Prove it:** open Madrid-Atocha and turn on the airplane mode: a banner within 3 minutes. Turn it off: the real time comes back.
- **Look at:** each mode with real time goes through the same limit.

### F13 — CRTM interurban buses

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f13--crtm-interurban-buses). F13-T3 is **not done**: `01fe818` only wrote down why it was blocked then.

**F13-T1 · CRTM feed ingest** — `a0844fe`

- **Files:** [RealSnapshotsImportTest.kt](../../core/data/src/androidTest/kotlin/com/vxmad/transport/core/data/feed/RealSnapshotsImportTest.kt). The code is that of F02
- **Tests:** the same one (needs a device and network)
- **Prove it:** run it: 191, 423, 551, 664 and 824 stop in Madrid and in their towns, and leave in the next 24 hours.
- **Look at:** the lines without trips (223, 227, 229 and others): whether CRTM publishes them one day.

**F13-T2 · CRTM screen** — `137a35c`

- **Files:** [InterurbanScreen.kt](../../feature/bus/src/main/kotlin/com/vxmad/transport/feature/bus/InterurbanScreen.kt), [LinesScreen.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/lines/LinesScreen.kt), [LinesViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/lines/LinesViewModel.kt)
- **Tests:** `LinesContentTest`, `RouteContentTest`, `NavigationShellTest` (needs a device)
- **Prove it:** search "12242", open the stop and the line 824: it has its hours and the warning about mixed days.
- **Look at:** the warning is on every screen with interurban times, also outside this feature. A line without trips says so.

### F14 — Multi-modal journey planner

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f14--multi-modal-journey-planner). Decisions: D16, D17. F14-T5 is not needed: `f0dfc6d` only writes it down.

**F14-T1 · Routing engine decision** — `3bdcc32`

- **Files:** the [planner](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/planner) package of `:core:common` (`JourneySearch`, `Raptor`, `WalkGraph`, `StopPattern`), [PlannerTimetable.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/PlannerTimetable.kt), [PlannerTimetableLoader.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/PlannerTimetableLoader.kt)
- **Tests:** `JourneySearchTest` (also against a slow search, with 300 random networks), `PlannerTimetableTest`, `RealJourneysTest` (needs a device and network)
- **Prove it:** run `RealJourneysTest` and read the tag `RealJourneys`: compare the time and the memory with D17.
- **Look at:** trips after midnight, circular lines, and the search by arrival time.

**F14-T2 · Planner screens** — `cfad2f2`

- **Files:** [PlannerScreen.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/PlannerScreen.kt), [PlannerForm.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/PlannerForm.kt), [PlannerViewModel.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/PlannerViewModel.kt), [ChoosePlaceScreen.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/ChoosePlaceScreen.kt)
- **Tests:** `PlannerFormTest`, `PlannerViewModelTest`, `PlannerContentTest`
- **Prove it:** the button is off without the two ends. Kill the app in the background: the form is still there.
- **Look at:** the location of the user is never in a route or in the saved state.

**F14-T3 · Results across modes** — `4e376b3`

- **Files:** [TimetableJourneyPlanner.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/TimetableJourneyPlanner.kt), [ItineraryBuilder.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/ItineraryBuilder.kt), [JourneyList.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/JourneyList.kt), [JourneyCard.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/JourneyCard.kt)
- **Tests:** `TimetableJourneyPlannerTest`, `JourneysContentTest`, `RealJourneysTest` (needs a device and network)
- **Prove it:** Sol – Barajas, Chamberí – Alcalá and Atocha – El Escorial give journeys that a person would take.
- **Look at:** what is not certain (Metro, walks, interurban buses) is said on the list and on the journey.

**F14-T4 · Journey detail with real time** — `cac57fa`

- **Files:** [LiveItinerary.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/planner/LiveItinerary.kt), [LiveJourneys.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/LiveJourneys.kt), the [journey](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/journey) package of `:feature:planner`
- **Tests:** `LiveItineraryTest`, `PathSectionTest`, `LiveJourneysTest`, `JourneyContentTest`, `JourneyViewModelTest`, `LeaveHintTest`
- **Prove it:** in the daytime, look in the feed of Renfe for a late train and open a journey with it: its delay moves what comes after, and a missed connection offers another search.
- **Look at:** a cancelled train; the map of each ride has only its part of the line.

**F14-T6 · Accessibility-aware routing** — `62ac43d`

- **Files:** [StepFreeOption.kt](../../feature/planner/src/main/kotlin/com/vxmad/transport/feature/planner/StepFreeOption.kt), [PlannerTimetable.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/planner/PlannerTimetable.kt)
- **Tests:** `JourneySearchTest`, `TimetableJourneyPlannerTest`, `PlannerContentTest`, `JourneysContentTest`
- **Prove it:** from Quevedo, with the option, nobody gets on there: the journeys start at Bilbao, Iglesia or Canal.
- **Look at:** a stop whose operator says nothing is never taken for accessible.

### F15 — Home-screen widgets

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f15--home-screen-widgets-glance). Decisions: D16.

**F15-T1 · Glance foundation** — `b5a330f`

- **Files:** [WidgetContentLoader.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/WidgetContentLoader.kt), [WidgetContent.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/WidgetContent.kt), the [refresh](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/refresh) package
- **Tests:** `WidgetContentTest`, `WidgetRefresherTest`
- **Prove it:** tap the refresh button: the hour of the data changes. In airplane mode, it goes back to the timetable and says so.
- **Look at:** without widgets there is no periodic work.

**F15-T2 · Metro widget** — `0e99e75`

- **Files:** [StopWidgetLayout.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/StopWidgetLayout.kt), [StopWidget.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/StopWidget.kt)
- **Tests:** `StopWidgetLayoutTest`, `NavigationShellTest` (the link of the tap; needs a device)
- **Prove it:** Sol has the lines 1, 2 and 3 and no times. A tap opens the station.
- **Look at:** the sizes 2×1, 4×1 and 4×2, and big text.

**F15-T3 · EMT widget** — `0b34ade`

- **Files:** [WidgetTypes.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/WidgetTypes.kt), [DepartureLine.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/DepartureLine.kt)
- **Tests:** `StopWidgetLayoutTest`, `WidgetTypesTest`
- **Prove it:** the stop 2711 beside a Metro widget.
- **Look at:** it never says "real time" while the proxy of EMT is not running.

**F15-T4 · Cercanías and CRTM widgets** — `6a576e5`

- **Files:** those of F15-T3
- **Tests:** `StopWidgetLayoutTest`, `WidgetTypesTest`
- **Prove it:** Atocha has real time; the stop 12242 says "unconfirmed timetable".
- **Look at:** a cancelled train is struck through, and TalkBack says it.

**F15-T5 · Widget configuration** — `5679a82`

- **Files:** [WidgetConfigurationActivity.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/WidgetConfigurationActivity.kt), [WidgetState.kt](../../feature/widgets/src/main/kotlin/com/vxmad/transport/feature/widgets/WidgetState.kt)
- **Tests:** `WidgetConfigurationActivityTest`
- **Prove it:** add a widget: the search opens, only for its mode, and the stop stays.
- **Look at:** the activity is exported: without extras it must close. From Android 12, the stop can be changed from the launcher.

### F16 — Service alerts

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f16--service-alerts).

**F16-T1 · Alert model and matcher** — `e5c9aa0`

- **Files:** the [alerts](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/alerts) package of `:core:common`, [AlertJson.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/gtfsrt/AlertJson.kt), [AlertFeed.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/gtfsrt/AlertFeed.kt)
- **Tests:** `MatchedAlertTest`, `AlertsTest`
- **Prove it:** the tests: causes and effects, periods, and alerts of several routes.
- **Look at:** only what is in the timetable passes, which since 2026-12-28 has the 15 networks of Cercanías.

**F16-T2 · Alerts screen** — `c1d5401`

- **Files:** [AlertRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/AlertRepository.kt), [AlertsScreen.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/alerts/AlertsScreen.kt), [AlertsViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/alerts/AlertsViewModel.kt)
- **Tests:** `AlertRepositoryTest`, `AlertsContentTest`
- **Prove it:** compare the screen with `alerts.json` of Renfe. In airplane mode from the start, it says that they are not available, and not that there are none.
- **Look at:** it says which modes have no alerts.

**F16-T3 · Alert badges** — `71c02ca`

- **Files:** [ActiveAlerts.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/alerts/ActiveAlerts.kt)
- **Tests:** `AlertBadgesTest` (from the answer of a fake server to the screen), `JourneysContentTest`
- **Prove it:** a line with an alert has its badge in the list of Cercanías.
- **Look at:** the badge goes when the alert goes.

### F17 — Bike sharing

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f17--bike-sharing-bicimad-bibo-bicibinrivas).

**F17-T1 · BiciMAD stations** — `613b520`

- **Files:** [BikeStations.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/bikes/BikeStations.kt), [BikeSource.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/gbfs/BikeSource.kt), [BikeRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/BikeRepository.kt)
- **Tests:** `GbfsBikeSourceTest`, `BikeRepositoryTest`, `BikeLevelTest`
- **Prove it:** compare some stations with the feed, and with the official app if you have it.
- **Look at:** a station out of service has no numbers; without a connection there are no zeros.

**F17-T2 · Bike map and list** — `1f2af67`

- **Files:** [BikesMap.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/BikesMap.kt), [BikeLayers.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/BikeLayers.kt), [BikesScreen.kt](../../feature/bikes/src/main/kotlin/com/vxmad/transport/feature/bikes/BikesScreen.kt), [BikesList.kt](../../feature/bikes/src/main/kotlin/com/vxmad/transport/feature/bikes/BikesList.kt)
- **Tests:** `BikeFeaturesTest`, `BikesContentTest`
- **Prove it:** the map and the list have the same numbers.
- **Look at:** the colour is not the only sign of how many bikes there are.

**F17-T3 · Other operators** — `798ab40`

- **Files:** [BikeSystemUi.kt](../../feature/bikes/src/main/kotlin/com/vxmad/transport/feature/bikes/BikeSystemUi.kt), the sources in [DataModule.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/di/DataModule.kt)
- **Tests:** `GbfsBikeSourceTest`, `BikeRepositoryTest`, `BikesContentTest`
- **Prove it:** move the map to Boadilla and tap a station of Bibo: its areas say "without docks" and not "0 free docks".
- **Look at:** BiciBinRivas must not be in the app without its permission.

**F17-T4 · Favourite stations** — `9f2fab8`

- **Files:** [FavouriteBikes.kt](../../feature/bikes/src/main/kotlin/com/vxmad/transport/feature/bikes/FavouriteBikes.kt), [FavouriteBikesViewModel.kt](../../feature/bikes/src/main/kotlin/com/vxmad/transport/feature/bikes/FavouriteBikesViewModel.kt)
- **Tests:** `FavouriteBikesTest`, `FavouriteTest`
- **Prove it:** star a station of each operator: both are in Favourites with their numbers.
- **Look at:** without favourites, the Favourites tab does not ask the operators for anything.

### F18 — Parking

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f18--parking).

**F18-T1 · Parking data verification** — `ea16661`

- **Files:** [CarParks.kt](../../tools/feeds/src/main/kotlin/com/vxmad/transport/tools/feeds/CarParks.kt), [CarParkCorrections.kt](../../tools/feeds/src/main/kotlin/com/vxmad/transport/tools/feeds/CarParkCorrections.kt), the row F18 of [DATA_SOURCES.md](../DATA_SOURCES.md)
- **Tests:** `CarParkCorrectionsTest`
- **Prove it:** the row says which source was chosen, its licence and its fallback.
- **Look at:** the service refuses who asks too much. Do not run the script again and again.

**F18-T2 · Parking map and list** — `cf524bb`

- **Files:** [ParkingClient.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/parking/ParkingClient.kt), [CarParkCopy.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/parking/CarParkCopy.kt), [ParkingRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/ParkingRepository.kt), [CarParksMap.kt](../../core/map/src/main/kotlin/com/vxmad/transport/core/map/CarParksMap.kt), [ParkingScreen.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/parking/ParkingScreen.kt)
- **Tests:** `ParkingClientTest`, `HttpSoapSenderTest`, `CarParkCopyTest`, `ParkingRepositoryTest`, `CarParkFeaturesTest`, `ParkingContentTest`
- **Prove it:** Plaza Mayor, Jacinto Benavente and Olavide are in the list with their prices.
- **Look at:** free spaces that are not known are never "0" or "Full".

**F18-T3 · Parking detail** — `f290167`

- **Files:** [Money.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/Money.kt), [ParkingRate.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/parking/ParkingRate.kt), [CarParkSheet.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/parking/CarParkSheet.kt), [RatesTable.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/parking/RatesTable.kt)
- **Tests:** `MoneyTest`, `ParkingRateTest`, `ParkingSummaryTest`, `ParkingContentTest`
- **Prove it:** compare the rates of one car park with its sign, in the street.
- **Look at:** a longer stay never costs less, and no price is in floating point.

### F19 — Fares and tariffs

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f19--fares-and-tariffs).

**F19-T1 · Fare content model** — `c3bf4ad`

- **Files:** [Fares.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/fares/Fares.kt), [FareFile.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/fares/FareFile.kt), [fares.json](../../core/network/src/main/resources/fares/fares.json)
- **Tests:** `FareFileTest`
- **Prove it:** compare the prices with the official pages. That of Metro has to be opened in a browser.
- **Look at:** the prices that start or end on a day, such as those of 2027.

**F19-T2 · Fares screens** — `1bd7f67`

- **Files:** [MetroFares.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/fares/MetroFares.kt), [FareRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/FareRepository.kt), [FaresScreen.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/fares/FaresScreen.kt), [FareTrip.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/fares/FareTrip.kt), [FaresButton.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/FaresButton.kt)
- **Tests:** `MetroTripFaresTest`, `FareRepositoryTest`, `FaresContentTest`
- **Prove it:** Sol – La Granja suggests the combined ticket and its ten trips.
- **Look at:** the button of a stop opens the fares of its mode, and a station of Metro is already the start.

**F19-T3 · Official-source links** — `d827418`

- **Files:** [OfficialPage.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/fares/OfficialPage.kt)
- **Tests:** `FaresContentTest`
- **Prove it:** open each link; each one has "Checked on" with its day.
- **Look at:** the day is that of the last comparison, and not that of today.

### F20 — Weather

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f20--weather).

**F20-T1 · Weather client** — `d988de9`

- **Files:** [Weather.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/weather/Weather.kt), [OpenMeteoClient.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/weather/OpenMeteoClient.kt)
- **Tests:** `OpenMeteoClientTest`
- **Prove it:** the test reads an answer that was recorded.
- **Look at:** it asks for the centre of a town, and never for the place of the user (D19).

**F20-T2 · Home weather card** — `d98e9a8`

- **Files:** [WeatherRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/WeatherRepository.kt), [WeatherScreen.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/weather/WeatherScreen.kt), [WeatherViewModel.kt](../../feature/city/src/main/kotlin/com/vxmad/transport/feature/city/weather/WeatherViewModel.kt)
- **Tests:** `WeatherRepositoryTest`, `WeatherScreenTest`
- **Prove it:** compare the Weather tab, which was a card in Home until 2026-12-28, with the answer of Open-Meteo. In airplane mode from the start, it says that it is not available.
- **Look at:** no more than one request each 30 minutes, and the credit with its link.

### F21 — Onboarding and settings

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f21--onboarding-and-settings).

**F21-T1 · First-run onboarding** — `3333c19`

- **Files:** [OnboardingScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/onboarding/OnboardingScreen.kt), [DataCredits.kt](../../app/src/main/java/com/vxmad/transport/ui/DataCredits.kt)
- **Tests:** `OnboardingTest`
- **Prove it:** clear the data and open the app: four pages, once.
- **Look at:** the second page has every source, with its link.

**F21-T2 · Settings** — `1f0e316`

- **Files:** [SettingsRepository.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/settings/SettingsRepository.kt), [SettingsScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/settings/SettingsScreen.kt), [LicencesScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/settings/LicencesScreen.kt), [SettingsEffects.kt](../../app/src/main/java/com/vxmad/transport/SettingsEffects.kt), [CacheCleaner.kt](../../app/src/main/java/com/vxmad/transport/CacheCleaner.kt)
- **Tests:** `SettingsTest`, `LicencesTest`, `SettingsRepositoryTest`, `FeedRefresherTest`, `FeedUpdaterTest`; on an emulator, `SettingsInTheAppTest`
- **Prove it:** change the theme, the transport and the mobile data, stop the app and open it: all of them stay.
- **Look at:** `SettingsInTheAppTest` deletes the downloaded data. A new library needs its licence in the screen.

**F21-T3 · Feature flags screen (debug)** — `c34196d`

- **Files:** [FeatureFlags.kt](../../app/src/main/java/com/vxmad/transport/flags/FeatureFlags.kt), [SavedFeatureFlags.kt](../../app/src/debug/java/com/vxmad/transport/flags/SavedFeatureFlags.kt), [FlagsScreen.kt](../../app/src/debug/java/com/vxmad/transport/flags/FlagsScreen.kt)
- **Tests:** `FlagsTest`; on an emulator, `SettingsInTheAppTest`
- **Prove it:** hide the tab of the favourites: it goes at once.
- **Look at:** the release build has no "Features (debug)".

### F22 — Localisation (ES/EN)

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f22--localisation-esen).

**F22-T1 · String resources ES/EN** — `51cb72a`

- **Files:** [HardcodedText.kt](../../tools/detekt-rules/src/main/kotlin/com/vxmad/transport/tools/detekt/HardcodedText.kt), the `values` and `values-en` of each module
- **Tests:** `HardcodedTextTest`, and `:app:lintDebug` for the missing translations
- **Prove it:** use the app in both languages.
- **Look at:** the rule does not see a text that reaches the screen through a variable.

**F22-T2 · Locale-aware times** — `d32a841`

- **Files:** [DateUi.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/DateUi.kt)
- **Tests:** `DateUiTest`
- **Prove it:** the tests: both languages, a phone in New Zealand and the two clock changes.
- **Look at:** every screen uses these functions, and none formats a date by itself.

### F23 — Offline resilience

Card: [FEATURES_DONE.md](../FEATURES_DONE.md#f23--offline-resilience).

**F23-T1 · Static snapshot export/import** — `fc3548b`

- **Files:** [SnapshotFormat.kt](../../core/feeds/src/main/kotlin/com/vxmad/transport/core/feeds/SnapshotFormat.kt), [SnapshotFile.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/feed/SnapshotFile.kt), [SnapshotExport.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/feed/SnapshotExport.kt), [FeedImporter.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/feed/FeedImporter.kt)
- **Tests:** `SnapshotFileTest`
- **Prove it:** the tests: a file with old tables gets the new ones and keeps its rows.
- **Look at:** a change of the tables needs a new version and a migration ([D18](../DECISIONS.md)).

**F23-T2 · Offline states audit** — `c7d23ae`

- **Files:** [AnswerInTime.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/AnswerInTime.kt), [NoStops.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/NoStops.kt)
- **Tests:** `AnswerInTimeTest`; on an emulator, `OfflineTest`
- **Prove it:** `OfflineTest` in airplane mode, once with the data and once without it.
- **Look at:** it skips what does not match the state of the device, so read which tests really ran.

**F23-T3 · Preload on first run** — `9a548bb`

- **Files:** [Preload.kt](../../app/src/main/java/com/vxmad/transport/Preload.kt), [PreloadCard.kt](../../app/src/main/java/com/vxmad/transport/ui/PreloadCard.kt), [FeedRefresher.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/refresh/FeedRefresher.kt)
- **Tests:** `PreloadTest`, `SettingsEffectsTest`
- **Prove it:** clear the data and end the introduction: the four modes arrive, and then the app works in airplane mode.
- **Look at:** nothing is downloaded before the introduction ends.

---

## Known issues

Problems that already exist, so a review can tell old from new. Each one has a code, `KI-01`, `KI-02` and so on, to refer to it in requests, commits and reports.

- **New issue:** every finding of a review takes the next free code, whatever its severity, and gets a row here if it stays open. Then update the next free code below.
- **Fixed issue:** remove its row and write its code in the [Review log](#review-log), in the row of the review that found it. Start the commit message with the task ID and include the code: `F00-T4 · Fix KI-01: …`.
- Codes never change and are never used again.

**Next free code: KI-20**

| Code | Found | Where | Issue | Severity |
|---|---|---|---|---|
| KI-10 | 2026-12-28 | F15-T5, and the search of each mode, [SearchViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/search/SearchViewModel.kt#L133) | The search of one mode offers the recent searches of all of them. A tap on one of another mode only says that no stop matches | Low |
| KI-11 | 2026-12-28 | F13, [FEATURES_DONE.md](../FEATURES_DONE.md#f13--crtm-interurban-buses) | The card says that F13-T3 is blocked by F19-T1 and F19-T2. Both are done since 2026-12-27, and the roadmap already says that it is not blocked | Low |
| KI-12 | 2026-12-28 | F18-T3, `toRate` in [ParkingClient.kt](../../core/network/src/main/kotlin/com/vxmad/transport/core/network/parking/ParkingClient.kt#L127) | Plaza de las Cortes says "From 1 h 31 min to 11 h — €0.05 in total". The service gives a price per minute (0.0498) as if it was a total, and the app corrects only the opposite mistake | Medium |
| KI-13 | 2026-12-28 | F23-T1, `exportSnapshot` in [FeedImporter.kt](../../core/data/src/main/kotlin/com/vxmad/transport/core/data/feed/FeedImporter.kt#L79) | It copies the rows without the lock of `FeedUpdater` and without one transaction. If an update replaces the timetable meanwhile, the file can be incomplete without an error. Seen in the code, not reproduced; no screen uses it yet | Low |
| KI-14 | 2026-12-28 | F21, F22, F23 and F10, [ROADMAP.md](../ROADMAP.md#feature-catalogue) | In the catalogue, F21, F22 and F23 have a number and not ✓, although all their tasks are done. F10 has nothing, although two of its four are done | Low |
| KI-15 | 2026-12-28 | F21-T2, `tellSystem` in [SettingsEffects.kt](../../app/src/main/java/com/vxmad/transport/SettingsEffects.kt#L35) | With the theme "Dark" in the app and the phone in light mode, a cold start shows a white window for about 1 s. The card in FEATURES_DONE.md says that from Android 12 it has the right colour. Seen 3 of 3 times on a Motorola with API 37: the system has the choice of the app, but the window follows the mode of the phone. Not tried on other phones | Medium |
| KI-16 | 2026-12-29 | F11 and F19, `stopsAndLines` in [TransportNavHost.kt](../../app/src/main/java/com/vxmad/transport/navigation/TransportNavHost.kt#L226) | The stations and the lines of Cercanías of the other 14 networks have the button "¿Cuánto cuesta el viaje?", which opens the fares of Madrid (zones, C-9, passes of CRTM) without saying that they are only of Madrid. Seen in the code and in `fares.json`, not in the app | High |
| KI-17 | 2026-12-29 | F16, `areasOfStops` in [AlertsViewModel.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/alerts/AlertsViewModel.kt#L98) | It keeps one network for each station, but 17 stations of the feed of Renfe (such as 05776) are of Bilbao and also of León. An alert that names only one of them has no chip for the other network, and its filter hides it. Seen in the code and in the feed, not in the app | Medium |
| KI-18 | 2026-12-29 | F20, `articleAtTheEnd` in [Towns.kt](../../tools/feeds/src/main/kotlin/com/vxmad/transport/tools/feeds/Towns.kt#L32) | It only knows articles with a capital letter, so 32 towns of `towns.tsv` keep theirs at the end: "El tiempo en Eliana, l'". Some also have a second name ("Pinós, el/Pinoso") | Low |
| KI-19 | 2026-12-29 | F05, F20 and F07, [README.md](../../README.md), [MapLayers.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/map/MapLayers.kt#L57), [TransportApp.kt](../../app/src/main/java/com/vxmad/transport/ui/TransportApp.kt#L122) | The README says that Favourites is a placeholder, that Home shows the starred stops, that there are five tabs, and 26 features with 93 tasks (the roadmap has 27 and 99). A comment says that the credits move the button of the layers, and another one that there are five tabs: there are no credits there now, and there are six tabs | Low |

Not issues, because they are planned or documented: empty feature modules, placeholder tabs, backup rules (F25-T4), no CI (F25-T1), no signing (F25-T3), alpha version of detekt.

**Baseline on 2026-12-24**, after the fixes of the F00 review: the standard check passes, `:app:lintDebug` finds nothing, and on a phone with API 37 the navigation tests pass and the release build opens its four tabs. Any lint result is therefore new, except newer versions published since then.

---

## Report format

**Severity**

| Level | Meaning |
|---|---|
| **Critical** | Crash, data loss, leaked secret or personal data, breach of a licence |
| **High** | "Done when" is not met, a user sees wrong information, or something that worked is broken |
| **Medium** | Fails in less common cases, breaks a project rule or decision, or important logic has no test |
| **Low** | Clarity, small duplication, outdated document |

Personal taste is not a finding. If detekt accepts it and it matches the code around it, leave it.

**Verdict**

| Verdict | When |
|---|---|
| **Approved** | No critical, high or medium findings, and "Done when" was checked |
| **Approved with follow-ups** | Only medium or low findings, each one listed |
| **Changes needed** | Any critical or high finding |
| **Incomplete** | "Done when" could not be checked, for example without a device, and nothing critical or high was found |

**Template**

```
# Review of Fxx-Ty · Title
Verdict: … · Commits: … · Reviewed at: <HEAD> · Date: YYYY-MM-DD

One or two sentences: does it do what the task says, and what matters most.

## Findings (most serious first)
1. KI-nn [High] Short title — path/File.kt:42
   Problem: what is wrong.
   Fails when: input or state → wrong result. (Reproduced / Not reproduced)
   Fix: suggested change.

## Done when
| Condition | Result | Evidence |

## Checks run
| Command or manual step | Result |

## Not checked
What, why, and how you can check it.
```

If there are no findings, say so. Do not fill the list with minor remarks.

---

## Review log

One row per review, newest first. Findings that stay open go to [Known issues](#known-issues). The notes name the codes of the findings and say which are fixed; reviews before the codes existed have none.

| Date | Task or feature | Reviewed at | Verdict | Findings (C/H/M/L) | Notes |
|---|---|---|---|---|---|
| 2026-12-29 | Commits `3016639` to `5d89e65` (F05, F07, F11, F16, F17, F20, F21) | `5d89e65` | Changes needed | 0/1/1/2 | KI-16 (high), KI-17 (medium), KI-18 and KI-19 (low) are open. The standard check passes. No phone or emulator was connected, so nothing was tried in the app, and the device tests were not run. The entries of "Implemented tasks" that said that the favourites are in Home were corrected |
| 2026-12-28 | F23 (T1–T3) | `5d79759` | Approved with follow-ups | 0/0/0/1 | KI-13 (low, T1) is open. On an emulator with API 30, `OfflineTest` passed in airplane mode after a real first download, and also without data. A network that does not answer was checked only with unit tests |
| 2026-12-28 | F22 (T1, T2) | `5d79759` | Approved | 0/0/0/0 | Used in English and in Spanish on an emulator with API 30. On a phone with API 37, the main screens were read in both languages, without a text in the wrong one; the results of the planner were not. Lint and detekt cover the rest. No text was written in the code to see detekt fail: its own tests do it |
| 2026-12-28 | F21 (T1–T3) | `5d79759` | Approved with follow-ups | 0/0/1/1 | KI-15 (medium, T2: white window at a cold start) and KI-14 (low, document, also of F10, F22 and F23) are open. On a phone with API 37, the introduction was read with the text at 200 %. `NavigationShellTest` and `SettingsInTheAppTest` passed on an emulator with API 30. The release build was opened, signed with the debug key: it has no "Features (debug)" |
| 2026-12-28 | F20 (T1, T2) | `5d79759` | Approved | 0/0/0/0 | The card was compared with the answer of Open-Meteo, on an emulator with API 30, also without a connection. On a phone with API 37, nothing is cut with the text at 200 % in the dark theme |
| 2026-12-28 | F19 (T1–T3) | `5d79759` | Approved | 0/0/0/0 | The prices were compared with the pages of CRTM, Renfe and Metro, the last one on a phone, with the tourist tickets. The six official links of the app in Spanish were opened from it. Those that are different in English only answer |
| 2026-12-28 | F18 (T1–T3) | `5d79759` | Incomplete | 0/0/1/0 | KI-12 (medium, T3) is open. The rates were not compared with the sign of a car park, which T3 asks for. The rest was checked on an emulator with API 30 |
| 2026-12-28 | F17 (T1–T4) | `5d79759` | Incomplete | 0/0/0/0 | The numbers of BiciMAD were compared with its feed and not with the official app, which T1 asks for. T3 has two operators and not three, as its card says. The rest was checked on an emulator with API 30, also without a connection |
| 2026-12-28 | F16 (T1–T3) | `5d79759` | Approved | 0/0/0/0 | The alert of C9 and its badge were compared with the feed of Renfe, on an emulator with API 30. That a badge goes away was checked only with a test |
| 2026-12-28 | F15 (T1–T5) | `5d79759` | Approved with follow-ups | 0/0/0/1 | KI-10 (low, T5) is open. The four widgets were placed on the launcher of an emulator with API 30. One refresh of Atocha, at 12:51, had only the timetable while a train was late; there was no error in the log, the next ones had real time, and the cause was not found. Changing the stop from the launcher (Android 12 and later) and removing the widgets were not tried |
| 2026-12-28 | F14 (T1–T4, T6) | `5d79759` | Approved with follow-ups | 0/0/1/0 | KI-09 (medium, T3 and T4: the planner did not warn that the interurban timetables mix types of day) was fixed on 2026-12-29. For the first time, a real late train was seen in a journey: a C4a, 9 minutes late, with its missed connection. A cancelled train in a journey was checked only with tests. `RealJourneysTest` passed on an emulator with API 30 |
| 2026-12-28 | F13 (T1, T2) | `5d79759` | Approved with follow-ups | 0/0/0/1 | KI-11 (low, document) is open. Checked on an emulator with API 30 and the real timetable. T3 is not done |
| 2026-12-28 | F12 (T1–T4) | `5d79759` | Approved with follow-ups | 0/0/0/1 | KI-08 (low, in a device test of F02-T5 that F12-T4 uses: it failed when a train of Madrid was cancelled) was fixed on 2026-12-29. Every "Done when" was checked, on an emulator with API 30 and with tests. The real time of EMT was not tried, because its proxy is not running |
| 2026-12-28 | F11 (T1–T3) | `5d79759` | Approved | 0/0/0/0 | The 13 lines were opened on an emulator with API 30. C2c says "No service" because its trips start on 2027-01-11 |
| 2026-12-28 | F10 (T1, T2) | `5d79759` | Approved | 0/0/0/0 | The 13 lines were opened, and the code was compared with the real service of CRTM. T3 and T4 are blocked, as their cards say |
| 2026-12-28 | F09 (T1–T3) | `5d79759` | Approved | 0/0/0/0 | Checked on an emulator with API 30, with simulated places. The approximate permission (Android 12 and later) and a walk in the street were not tried |
| 2026-12-28 | F08 (T1–T3) | `5d79759` | Approved | 0/0/0/0 | Metro 6, EMT 27 and C8a checked on an emulator with API 30; Metro 6 also in the dark theme. No interurban line was opened |
| 2026-12-28 | F07 (T0–T3) | `9a548bb` | Incomplete | 0/0/0/0 | The trace of T2 was not repeated, because it needs a phone. The rest of "Done when" was checked on an emulator with API 30, also without a network |
| 2026-12-28 | F06 (T1, T2) | `9a548bb` | Approved with follow-ups | 0/0/1/0 | KI-06 (medium, T2: two directions or two ways of an interurban line had the same name) was fixed on 2026-12-29. T3 was only looked at: it is still not done, as its card says |
| 2026-12-28 | F05 (T1–T2) | `9a548bb` | Approved | 0/0/0/0 | Star, order and restart checked on an emulator with API 30. TalkBack was not tried |
| 2026-12-28 | F04 (T1–T4) | `9a548bb` | Approved with follow-ups | 0/0/1/1 | KI-05 (medium, T1: a line with the same destination in both directions was only in one) was fixed the same day. KI-07 (low, document: the card gave the wrong time zone for the dates of "Timetable updated") was fixed on 2026-12-29. Checked at night: the real time of Renfe answered, but no train was late or cancelled |
| 2026-12-28 | F03 (T1–T3) | `9a548bb` | Approved | 0/0/0/0 | Every "Done when" was checked on an emulator with API 30 and the real timetables |
| 2026-12-25 | F01 (T1–T3) | `85131bb` | Approved with follow-ups | 0/0/1/1 | Every "Done when" was checked, with previews and on a phone with API 37. KI-03 (medium, T1: white window at a cold start in the dark theme) and KI-04 (low, T3: selected chip hard to tell apart) were fixed the same day. The release build was built but not opened |
| 2026-12-24 | F00 (T1–T4) | `a351fa9` | Approved with follow-ups | 0/0/1/1 | Second review, after the fixes. Every "Done when" was checked again, on a phone with API 37; the release build opens its four tabs. KI-01 (medium, T4: secrets in UTF-16 files were not found) was fixed on 2026-12-25. KI-02 (low, T3: the tab label "Favoritos" broke mid-word at 200 % text) was fixed the same day |
| 2026-12-24 | F00 (T1–T4) | `93c5fd5` | Changes needed | 1/0/2/1 | Release build crashed at startup because of `packageScope` (T4). All fixed the same day, and also the lint error and warnings that were already known, which are not counted. Checked on a phone with API 37 |
