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
- [ ] The operator's attribution is on every screen with its data, with the wording in [DATA_SOURCES.md](../DATA_SOURCES.md).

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

- **Files:** [TopLevelDestination.kt](../../app/src/main/java/com/vxmad/transport/navigation/TopLevelDestination.kt), [TransportNavHost.kt](../../app/src/main/java/com/vxmad/transport/navigation/TransportNavHost.kt), [TransportApp.kt](../../app/src/main/java/com/vxmad/transport/ui/TransportApp.kt), [HomeScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/HomeScreen.kt), [PlaceholderScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/PlaceholderScreen.kt), [MainActivity.kt](../../app/src/main/java/com/vxmad/transport/MainActivity.kt)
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
- **Prove it:** star a result, force-stop the app, and it is in Home; the map button opens the map over the stop.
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
- **Prove it:** choose a direction in EMT 72, force-stop, and it is still chosen, also in its card in Home.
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
- **Prove it:** star a stop, force-stop the app, and it is in Home and in the search.
- **Look at:** `user.db` never falls back to deleting its tables; each change of schema has a migration.

**F05-T2 · Home favourites** — `2480443`

- **Files:** the [favourites](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/favourites) package of the kit, [HomeScreen.kt](../../app/src/main/java/com/vxmad/transport/ui/HomeScreen.kt)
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

---

## Known issues

Problems that already exist, so a review can tell old from new. Each one has a code, `KI-01`, `KI-02` and so on, to refer to it in requests, commits and reports.

- **New issue:** every finding of a review takes the next free code, whatever its severity, and gets a row here if it stays open. Then update the next free code below.
- **Fixed issue:** remove its row and write its code in the [Review log](#review-log), in the row of the review that found it. Start the commit message with the task ID and include the code: `F00-T4 · Fix KI-01: …`.
- Codes never change and are never used again.

**Next free code: KI-08**

| Code | Found | Where | Issue | Severity |
|---|---|---|---|---|
| KI-05 | 2026-12-28 | F04-T1, [DepartureBoard.kt](../../core/common/src/main/kotlin/com/vxmad/transport/core/common/departures/DepartureBoard.kt#L56) | `toBoard` groups by line and destination, not by direction. If a line goes to the same destination in both directions, all its departures go to the direction of the first one, and are missing from the other. Seen at interurban stop 08316, line 455. Also affects the favourite cards and the map sheet, which use the same choice | Medium |
| KI-06 | 2026-12-28 | F06-T2, [RouteUiState.kt](../../transit/kit/src/main/kotlin/com/vxmad/transport/transit/kit/route/RouteUiState.kt#L67) | Some interurban lines have two directions (154, 252) or two ways (155 and others) with exactly the same name, so the user cannot tell which one to choose | Medium |
| KI-07 | 2026-12-28 | F04, [FEATURES_DONE.md](../FEATURES_DONE.md#f04--stop-detail-live-departures) | The card says that the dates of "Timetable updated" are in the time zone of the phone. The code uses that of Madrid | Low |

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
| 2026-12-28 | F07 (T0–T3) | `9a548bb` | Incomplete | 0/0/0/0 | The trace of T2 was not repeated, because it needs a phone. The rest of "Done when" was checked on an emulator with API 30, also without a network |
| 2026-12-28 | F06 (T1, T2) | `9a548bb` | Approved with follow-ups | 0/0/1/0 | KI-06 (medium, T2) is open. T3 was only looked at: it is still not done, as its card says |
| 2026-12-28 | F05 (T1–T2) | `9a548bb` | Approved | 0/0/0/0 | Star, order and restart checked on an emulator with API 30. TalkBack was not tried |
| 2026-12-28 | F04 (T1–T4) | `9a548bb` | Approved with follow-ups | 0/0/1/1 | KI-05 (medium, T1) and KI-07 (low, document) are open. Checked at night: the real time of Renfe answered, but no train was late or cancelled |
| 2026-12-28 | F03 (T1–T3) | `9a548bb` | Approved | 0/0/0/0 | Every "Done when" was checked on an emulator with API 30 and the real timetables |
| 2026-12-25 | F01 (T1–T3) | `85131bb` | Approved with follow-ups | 0/0/1/1 | Every "Done when" was checked, with previews and on a phone with API 37. KI-03 (medium, T1: white window at a cold start in the dark theme) and KI-04 (low, T3: selected chip hard to tell apart) were fixed the same day. The release build was built but not opened |
| 2026-12-24 | F00 (T1–T4) | `a351fa9` | Approved with follow-ups | 0/0/1/1 | Second review, after the fixes. Every "Done when" was checked again, on a phone with API 37; the release build opens its four tabs. KI-01 (medium, T4: secrets in UTF-16 files were not found) was fixed on 2026-12-25. KI-02 (low, T3: the tab label "Favoritos" broke mid-word at 200 % text) was fixed the same day |
| 2026-12-24 | F00 (T1–T4) | `93c5fd5` | Changes needed | 1/0/2/1 | Release build crashed at startup because of `packageScope` (T4). All fixed the same day, and also the lint error and warnings that were already known, which are not counted. Checked on a phone with API 37 |
