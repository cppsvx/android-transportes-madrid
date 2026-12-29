# TransporteMadrid — Device test plan

How to test every finished feature of the app by hand (or by an agent through `adb`), on the connected phone and on the emulators of this computer. It is written for a tester with no memory of the project.

The goal is **to find errors**, not to confirm that the app works. The expected results come from [FEATURES_DONE.md](../FEATURES_DONE.md), the string resources and the existing tests, as of commit `d98e9a8` (2026-12-27). None of the cases below has been run as part of writing this plan.

**Contents**

1. [Rules for the tester](#1-rules-for-the-tester)
2. [Devices](#2-devices)
3. [Setup](#3-setup)
4. [Command toolbox](#4-command-toolbox)
5. [What the app is](#5-what-the-app-is)
6. [Not bugs](#6-not-bugs)
7. [Order of execution](#7-order-of-execution)
8. [Test cases](#8-test-cases): F00 to F24, and cross-cutting
9. [Reporting](#9-reporting)

---

## 1. Rules for the tester

1. **Do not change the code.** Test and report. Fix only if the user asks.
2. **The phone is personal.** On it, never clear the data of the app, uninstall it, wipe, reset permissions of other apps, or change the clock. Do destructive cases only on an emulator.
3. **Never run `connectedDebugAndroidTest` with the phone connected.** Gradle runs it on every connected device and normally uninstalls the app at the end, which deletes the user's favourites. Unplug the phone, or set `$env:ANDROID_SERIAL` to the emulator.
4. If installing on the phone fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, **stop and ask**. Do not uninstall.
5. Always pass `-s <serial>` to `adb`.
6. Write down each setting before you change it, and restore it ([4.4](#44-restore-everything)).
7. A case passes only if you **saw** the expected result. Otherwise it is `FAIL`, `BLOCKED` (with the reason) or `NOT RUN`. A timetable without trains at night is `BLOCKED`, not `PASS`.
8. After each case, look for crashes in Logcat ([4.3](#43-observe)). A crash is a failure even if the expected result appeared.
9. Do not hammer the servers. The one of the car parks refuses who asks too much: do not tap its refresh button in a loop.
10. Screenshots of the phone can contain personal data (notifications, location). Keep them out of Git.

---

## 2. Devices

Found on this computer on 2026-12-27. Check again with `adb devices -l` and `emulator -list-avds`.

| Code | Device | Android | Screen | Root | Use it for |
|---|---|---|---|---|---|
| **P** | Phone moto g86 5G, serial `ZY32MBQKQ8` | 17 (API 37), according to the project's notes | — | No | Real launcher, GPS, performance, TalkBack, real network |
| **E** | AVD `AT_motorola_edge_2026` | 16 (API 36) | 1216×2640, 440 dpi | Yes | Main emulator: destructive cases, blocked network, clock |
| **O** | AVD `MiGasolina_API30` | 11 (API 30) | 1080×2340, 440 dpi | Yes | Oldest Android available. It belongs to another project: do not wipe it |
| **L** | AVD `AT_samsung_galaxy_s26_ultra` | 16 (API 36) | 1440×3120, 480 dpi | Yes | Widest phone screen |
| **N** | AVD `AT_motorola_razr_2026` | 16 (API 36) | 1080×2640, 420 dpi | Yes | Narrow and tall. It has no hinge configured, so it does **not** fold |

**A** in the tables means any device; prefer E. `AT_motorola_razr_ultra_2026` and `AT_dhu_playstore_api36` (no root) are spares.

- The phone appeared and then dropped off `adb` while this plan was written. If it is missing, check the cable and the USB debugging prompt, and mark its cases `BLOCKED`.
- `Medium_Phone_API_37.0` **cannot start**: its system image (`android-37.0`) is not installed.
- `AT_aaos` is a car. The app does not support cars, so it is out of scope.
- **Gap:** the app supports Android 8.0 (API 26) and later, but there is no image older than API 30. Testing API 26 needs a download with the SDK manager: ask the user first, and otherwise report the gap.
- The AVDs named after Samsung and Motorola run plain Android. They reproduce the screen, not the launcher or the system of the brand.

---

## 3. Setup

PowerShell, from the root folder of the project. The SDK is in `C:\Util\Android\Sdk`.

```powershell
$emu = "C:\Util\Android\Sdk\emulator\emulator.exe"
$pkg = "com.vxmad.transport"

adb devices -l
Start-Process $emu -ArgumentList "-avd","AT_motorola_edge_2026"   # one emulator at a time
adb devices -l                                                    # note its serial
$D = "emulator-5554"                                              # the device under test
adb -s $D wait-for-device
adb -s $D shell getprop sys.boot_completed                        # repeat until it prints 1

git log -1 --oneline                                              # write it in the report
.\gradlew.bat detekt testDebugUnitTest assembleDebug              # must pass before testing by hand
adb -s $D install -r app\build\outputs\apk\debug\app-debug.apk
adb -s $D logcat -c
adb -s $D shell am start -n $pkg/.MainActivity
```

**Then wait for the data.** The first start needs Wi-Fi (an unmetered network). Home, at the bottom, must go from "Updating the data…" to "Timetable updated: …" in Cercanías, EMT and Interurban bus, and to "Lines and stations, without a timetable" in Metro. Most cases need this. If it does not end, run the F02 cases first.

If the automatic job waits because the emulator's network is metered, use the button "Update …" of each mode: it works on any network.

**Automatic UI tests, only on an emulator:**

```powershell
$env:ANDROID_SERIAL = $D          # an emulator, never the phone
.\gradlew.bat :app:connectedDebugAndroidTest
Remove-Item Env:ANDROID_SERIAL
```

Reinstall the app afterwards. `:core:data:connectedDebugAndroidTest` also exists: it imports the real feeds and downloads about 110 MB.

---

## 4. Command toolbox

### 4.1 Drive the app

| What | Command |
|---|---|
| See the screen as text | `adb -s $D shell uiautomator dump /sdcard/ui.xml` then `adb -s $D pull /sdcard/ui.xml $env:TEMP\ui.xml` |
| Screenshot | `adb -s $D shell screencap -p /sdcard/s.png` then `adb -s $D pull /sdcard/s.png $env:TEMP\s.png` |
| Tap, swipe, long press | `adb -s $D shell input tap X Y`; `input swipe X1 Y1 X2 Y2 300`; `input swipe X Y X Y 1000` |
| Type | `adb -s $D shell input text "plaza%sde"` (`%s` is a space; it cannot write accents or ñ) |
| Keys | `adb -s $D shell input keyevent KEYCODE_BACK` (also `KEYCODE_HOME`, `KEYCODE_SEARCH`, `KEYCODE_ENTER`) |
| Open a tab by link | `adb -s $D shell am start -n $pkg/.MainActivity -d transportemadrid://app/planner` (`home`, `map`, `planner`, `favourites`, `weather`) |
| Open a stop by link | `… -d transportemadrid://app/stop/CERCANIAS/18000` (modes: `METRO`, `CERCANIAS`, `EMT_BUS`, `INTERURBAN_BUS`) |

Get tap coordinates from the `bounds` in the dump. The stops drawn on a map are not in it: use a screenshot for them. Refresh the dump after each action, because Weather moves when the forecast loads, and Favourites when the departures do.

With Android Studio's tools, `ui_state`, `take_screenshot`, `adb_shell_input` and `read_logcat` do the same.

### 4.2 Change the conditions

| Condition | On | Off |
|---|---|---|
| No network (API 30+) | `shell cmd connectivity airplane-mode enable` | `… disable` |
| Network that fails instead of missing (root) | `root`, then `shell iptables -I OUTPUT -p tcp --dport 443 -j REJECT` and the same with `ip6tables` | the same with `-D` instead of `-I` |
| Network that does not answer (root) | As the previous one, with `DROP` instead of `REJECT` | the same with `-D` instead of `-I` |
| Dark theme | `shell cmd uimode night yes` | `… no` |
| Text at 200 % | `shell settings put system font_scale 2.0` | the original value, usually `1.0` |
| App in English (API 33+) | `shell cmd locale set-app-locales com.vxmad.transport --user 0 --locales en-GB` (Spanish: `es-ES`) | `--locales ""` |
| Landscape | `shell settings put system accelerometer_rotation 0`, then `shell settings put system user_rotation 1` | `user_rotation 0`, and the original `accelerometer_rotation` |
| Place, only on an emulator | `emu geo fix -3.7038 40.4168` (**longitude first**) | — |
| Location of the device off | `shell cmd location set-location-enabled false` | `… true` |
| Stop the app | `shell am force-stop com.vxmad.transport` | — |
| Process death | Go to the launcher, `shell am kill com.vxmad.transport`, and return from recents | — |
| Clock (root) | `root`, `shell settings put global auto_time 0`, `shell date 122723502026.00` (MMDDhhmmYYYY.ss) | `shell settings put global auto_time 1` |
| Time zone (root) | `shell setprop persist.sys.timezone America/New_York`, then restart the app | the original value, from `shell getprop persist.sys.timezone` |

All of them go after `adb -s $D`. Moving the clock by more than 3 minutes turns off the real time by design, and moving it a lot can break HTTPS certificates.

Ask for the location permission again as if it were the first time:

```powershell
adb -s $D shell pm revoke $pkg android.permission.ACCESS_FINE_LOCATION
adb -s $D shell pm revoke $pkg android.permission.ACCESS_COARSE_LOCATION
adb -s $D shell pm clear-permission-flags $pkg android.permission.ACCESS_FINE_LOCATION user-set user-fixed
adb -s $D shell pm clear-permission-flags $pkg android.permission.ACCESS_COARSE_LOCATION user-set user-fixed
```

Never use `pm reset-permissions`: it resets every app.

A clean installation, **only on an emulator**: `adb -s $D shell pm clear $pkg`.

Useful places: Sol `-3.7038 40.4168`, Atocha `-3.6883 40.4065`, Chamartín `-3.6824 40.4722`.

### 4.3 Observe

| What | Command |
|---|---|
| Crashes | `adb -s $D logcat -d -b crash` |
| Errors of the app | `adb -s $D logcat -d AndroidRuntime:E ActivityManager:W *:S` |
| Logs of the app | `adb -s $D logcat -d -s DiHealth FeedRefresh FeedUpdater LiveDepartures LiveJourneys Alerts Bikes Parking Weather` |
| Scheduled jobs | `adb -s $D shell dumpsys jobscheduler com.vxmad.transport` |
| Who uses the location | `adb -s $D shell dumpsys location` |
| Memory, frames | `adb -s $D shell dumpsys meminfo com.vxmad.transport`; `… dumpsys gfxinfo com.vxmad.transport` |
| Start time | `adb -s $D shell am start -W -n com.vxmad.transport/.MainActivity` after a force-stop |

### 4.4 Restore everything

At the end, and if you stop halfway: airplane mode off, theme, text size, rotation, app language, location, automatic clock, time zone, `iptables` rules and TalkBack as they were. On the phone, also remove the favourites, widgets and searches that you added, and only those.

---

## 5. What the app is

An offline-first app for public transport in Madrid. Its timetables are on the phone; real time, alerts, bikes, free parking spaces, weather and the map background need a connection.

**Screens**

- **Home** → Search · Nearby stops · Service alerts · Bikes · Car parks · Fares; then the row of each mode. Metro, Cercanías and Interurban bus open their lines. **The row of EMT does not open anything.**
- **Map** → stops of all modes → sheet of a stop → line.
- **Planner** → form → journeys → journey → map of a ride.
- **Favourites** → favourite stops, with their next departures, and favourite bikes. They are not in Home.
- **Weather** → the weather of the town of the user, or of Madrid: now, the next hours and tomorrow. It is not in Home.
- Shared: stop → line → timetable of a stop, map of the line, fares.
- Launcher: four widgets, one for each mode.

**What each mode has**

| Mode | Timetable | Real time | Alerts |
|---|---|---|---|
| Metro | No: lines and stations only | No | No |
| Cercanías | Yes | **Yes** | **Yes** |
| EMT bus | Yes | No, until its proxy runs (`emtProxyUrl` is empty) | No |
| Interurban bus | Yes, with an "unconfirmed" warning | No | No |

**Labels.** The cases use the English texts. The app is in Spanish on any phone that is not in English:

| English | Spanish | English | Spanish |
|---|---|---|---|
| Home / Map / Planner / Favourites | Inicio / Mapa / Rutas / Favoritos | Search for a stop or station | Buscar parada o estación |
| Nearby stops | Paradas cercanas | Service alerts | Avisos del servicio |
| Bikes | Bicicletas | Car parks | Aparcamientos |
| Fares | Tarifas | Transport | Transportes |
| Plan your journey | Planifica tu viaje | Find journeys | Buscar rutas |
| Leave now / at a time / Arrive by | Salir ahora / a una hora / Llegar a una hora | Only accessible stops | Solo paradas accesibles |
| Choose a place on the map | Elegir un sitio en el mapa | Follow my location | Seguir mi ubicación |
| How much is this trip? | ¿Cuánto cuesta el viaje? | Out of date | Desactualizado |
| Weather in … | El tiempo en … | Retry | Reintentar |

**The numbers in the cases** (lines, stations, stops) are those of the feeds of 2026-12-26 and 27. If one differs a little, check whether the operator changed its data before you report it.

---

## 6. Not bugs

Known and documented. Do not report them, unless the app behaves worse than described.

- The widgets follow the theme of the phone, not the one of the settings.
- The release tasks (F25) are not built.
- After the actions "Move up" or "Move down" of TalkBack, it goes back to the top of Favourites. After the menu of the handle it does not.
- The map has no zoom buttons.
- With no free storage at all, the app closes when it starts, because it cannot create its database.
- Metro has no departures, and its times in the planner are approximate. EMT has no real time.
- Interurban timetables can show departures that do not exist, with a warning. 19 of its lines, such as 223, have no stops or times.
- C2c can say "No service" for every type of day. There is no line C6.
- The alerts are in Spanish also in the English app.
- Without a connection, old data stays for a while: real time up to 3 min, bikes 10 min, free parking spaces 15 min, alerts 30 min, weather 2 h.
- The map in landscape is only a strip. With a plain background the groups have no number.
- The path of C8a goes on to Guadalajara, where the line has no stops.
- Late at night the planner can suggest a night bus and then hours of waiting.
- With approximate location, an emulator can search for ever, because it has no network location.
- Widgets: the launcher shows the app icon instead of a preview; refreshes can be late; the font is that of the phone.
- Favourite bikes cannot be reordered.

---

## 7. Order of execution

1. **Smoke, on E:** all the P1 cases. If the app does not start or does not download its data, stop and report.
2. **Everything else on E**, feature by feature. Leave the cases that clear data, block the network or move the clock for the end of each feature.
3. **On P:** the cases marked P, and the P1 cases again.
4. **On O:** the P1 cases, the location permission (F09) and the widgets (F15).
5. **On L and N:** the cases about layout (F01, X).

**Cercanías needs trains.** Run its real-time cases (F04, F14, F16) between 7:00 and 22:00, Madrid time. The project has never checked a late or cancelled train on a device, so those cases are especially valuable.

---

## 8. Test cases

Columns: **Pr** is the priority (1 = essential, 2 = important, 3 = less common). **Dev** is the device, with the codes of [Devices](#2-devices).

### F00 — Navigation and start

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F00-01 | 1 | A | Clean start of the debug build | Opens in Home without a crash. `DiHealth` logs "DI health check passed" |
| F00-02 | 1 | A | Tap each of the six tabs | Each opens its screen and is highlighted |
| F00-03 | 1 | A | From Map, go to Favourites and press back twice | First Home, then the app closes |
| F00-04 | 1 | A | Home → Search → Map tab → Home tab | The search is still open. Another tap on Home returns to its first screen |
| F00-05 | 2 | A | Open a stop in Home and another in Map; switch between tabs | Each tab keeps its own screen, and is highlighted inside it |
| F00-06 | 1 | A | Rotate in each tab, and in a stop, a line and the planner form | Same screen and content; no crash |
| F00-07 | 1 | A | Process death ([4.2](#42-change-the-conditions)) in a stop, a line, a timetable and the map | Returns to the same screen with its data |
| F00-08 | 2 | A | Open the five tab links with the app closed | Each one opens its tab |
| F00-09 | 2 | A | The same links with the app open in another tab | The tab changes in place; only one `MainActivity` in `dumpsys activity activities` |
| F00-10 | 1 | A | Link `stop/CERCANIAS/18000`, then back | Opens the stop inside Home; back goes to Home |
| F00-11 | 2 | A | Links `stop/TRAM/1`, `stop/METRO/does-not-exist`, `stop/METRO`, `nothing` | No crash. Unknown mode: Home. Unknown stop: says that it is no longer in the timetable |
| F00-12 | 3 | A | Link with odd characters: `stop/METRO/%2F..%2F%00`, and an ID of 2,000 letters | No crash |
| F00-13 | 2 | A | Open the planner by link, go to the launcher and tap the app icon | Returns to the planner |
| F00-14 | 2 | A | Double-tap quickly on a line, a stop and each Home button | Only one screen opens; one back returns |
| F00-15 | 3 | A | Tap a tab repeatedly while a screen is loading | No crash and no blank screen |
| F00-16 | 3 | A | Open 15 screens in a chain (stop → line → stop → …) and go back all the way | Every back works; no crash or slow-down |
| F00-17 | 2 | P | Back gesture from the edge, slowly, and cancel it halfway | The gesture animates or does nothing; cancelling stays on the screen |
| F00-18 | 3 | A | Open the same link without the component: `am start -a android.intent.action.VIEW -d transportemadrid://app/map` | No app can open it: links are only for explicit intents |

### F01 — Theme, type and components

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F01-01 | 1 | A | Open every main screen in the light theme | All text is readable; the badges contrast with their background |
| F01-02 | 1 | A | The same in the dark theme | The same, with no white areas |
| F01-03 | 2 | A | Change the theme with a stop, the map and a sheet open | Changes at once; the screen and its state stay |
| F01-04 | 2 | A | Cold start in the dark theme, recorded with `screenrecord` | No white flash before the first screen |
| F01-05 | 1 | E, N | Text at 200 % in Home, search, stop, line, timetable, planner, journey, bikes, car parks and fares | Nothing cut or overlapped; every button can be reached; tab labels do not break inside a word |
| F01-06 | 2 | A | Metro badges in the light theme | White with a visible border |
| F01-07 | 2 | A | Compare the accent of each mode in Home, search, map and planner | The same colour for the same mode everywhere |
| F01-08 | 2 | A | Look for "España", "Núñez de Balboa", "Alcalá" | Accents and ñ in the same typeface, not cut |
| F01-09 | 2 | P | Selected chips in the bikes, the planner and the directions, in both themes | The selected one is easy to tell apart, and not only by colour |
| F01-10 | 2 | A | Error states: map, weather and data without a network | A message and a way to try again, in every one |
| F01-11 | 2 | A | Pull down to refresh in a stop, bikes and alerts, where there is that gesture | The indicator appears and goes away, also when it fails |
| F01-12 | 3 | P | Change the wallpaper colours | The colours of the app do not change |
| F01-13 | 2 | L | Open the main screens on the widest device | No stretched, cut or badly aligned element |
| F01-14 | 2 | A | Landscape in Home, a stop, the planner and the fares | Everything can be reached by scrolling; nothing is under the system bars or the camera |
| F01-15 | 2 | P | With gestures and with three buttons, scroll to the end of the long lists | The last element is not hidden behind the bars |

### F02 — Data download and update

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F02-01 | 1 | E | Clear data, open on Wi-Fi | The four rows go from "Updating the data…" to a date. `FeedRefresh` has a line for each feed |
| F02-02 | 1 | E | Clear data, airplane mode, open | Home says that the data is missing or waiting; the app can be used; no crash |
| F02-03 | 1 | E | After F02-02, turn the network on | The data downloads by itself, or with the button |
| F02-04 | 2 | E | Clear data, open, and turn on airplane mode while it downloads | No partial data. It ends well when the network returns |
| F02-05 | 2 | E | Force-stop during the first download, and open again | It continues or starts again, and ends well |
| F02-06 | 2 | E | Tap "Update …" of a mode several times quickly | Only one download; the state changes to "Updating the data…" |
| F02-07 | 2 | E | Block port 443, clock one day forward, stop and open the app | "Out of date", the date of the old data and the button. The old data still works |
| F02-08 | 2 | E | From F02-07, restore the network and the clock and tap the button | The badge goes away and the date changes |
| F02-09 | 1 | A | With the data ready, airplane mode, restart the app | Search, stops, lines and timetables work |
| F02-10 | 2 | A | `dumpsys jobscheduler`; force-stop; open; look again | One job for each feed, both times, with no duplicates |
| F02-11 | 2 | E | During the download, use the search, the map and the planner | No freeze or crash. What is missing is said, not shown as empty |
| F02-12 | 3 | E | Clear data with the network marked as metered (network settings) | It waits for Wi-Fi, says so, and the button does download |
| F02-13 | 3 | E | Fill the storage (`shell fallocate -l <size> /data/local/tmp/fill`), clear data, open. Delete the file after | An error that can be tried again; no crash |
| F02-14 | 2 | A | Compare the hour of the update with the clock, and repeat with the zone of New York (E) | The date of the update and the departures stay in Madrid time, with 24 hours |
| F02-15 | 2 | E | Star some stops, then update the data | The favourites are still there |
| F02-16 | 3 | P | First start with the screen off for some minutes | The data is there when you return, or it goes on |
| F02-17 | 3 | E | Install an older commit, open it, and install the current one with `-r` | Opens without a crash, with its favourites and data |

### F03 — Search

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F03-01 | 1 | A | Type "atocha" | Results by mode, each with its badge |
| F03-02 | 1 | A | "ATOCHA", "opera", "nunez", "plaza espana" | The same as with accents, ñ and small letters |
| F03-03 | 2 | A | Words in another order: "casa cibeles" and "cibeles casa" | The same stops |
| F03-04 | 2 | A | Abbreviations: "plaza" and "pza", "paseo" | Finds the stops written in either way |
| F03-05 | 1 | A | "72" | The first one of EMT is Cibeles, the stop with that number |
| F03-06 | 2 | A | "zzzzz" | "No stop matches “zzzzz”" |
| F03-07 | 2 | A | Only spaces; "%"; "'"; "\"; an emoji; 500 letters | No crash and no strange results |
| F03-08 | 2 | A | Type and delete quickly | The results are always those of the last text |
| F03-09 | 1 | A | Tap a result, then back | Opens the stop; back returns to the search with its text |
| F03-10 | 2 | A | Press the search key, clear the text | The search is in "Recent searches"; a tap repeats it |
| F03-11 | 2 | A | Ten different searches, one repeated | At most 8, the newest first, without duplicates; still there after a restart |
| F03-12 | 1 | A | Star a result, force-stop, search again | The star is still on, and the stop is in Favourites |
| F03-13 | 2 | A | Button "See … on the map" of a result | The map opens over that stop, with a ring; back returns to the search |
| F03-14 | 2 | A | Search from the screens of Metro, Cercanías and Interurban bus | Only stops of that mode |
| F03-15 | 2 | E | Location at Sol, permission given, "calle alcala" | From near to far, with distances |
| F03-16 | 2 | E | Without permission: "Show the nearest ones first", and refuse | A message with the settings; the results stay |
| F03-17 | 2 | E | Without data and without a network | Says that the stops are not downloaded, with a button |
| F03-18 | 3 | A | Rotate and process death with a text written | The text and the results are still there |
| F03-19 | 2 | A | Scroll with the keyboard open | The last result is not behind the keyboard |
| F03-20 | 3 | P | Write "a" on the phone | Results at once, up to 20 of each mode, without a freeze |
| F03-21 | 2 | A | Open an EMT stop from the search of Home, then open the search of Metro, and that of a widget | The recent searches are only those that find a stop of that mode; Home has them all |

### F04 — Stop and departures

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F04-01 | 1 | A | Open Cercanías Atocha in the daytime | Departures with line, destination, minutes and next three times; "Real time from …" |
| F04-02 | 1 | A | Compare 5 trains with Renfe's own page or app | Same line, destination and time; the real time differs by 2 min at most |
| F04-03 | 1 | A | Find a late train | Old time struck through and the new one next to it; the minutes use the new one |
| F04-04 | 2 | A | Find a cancelled train | Struck through, "Cancelled", and it does not take the place of others |
| F04-05 | 1 | A | Look at a stop for 3 min without touching it | The minutes go down, the vehicles that leave go away, and none has negative minutes |
| F04-06 | 1 | A | Airplane mode in Atocha; wait 4 min | A banner: no real time. The timetable is still there |
| F04-07 | 1 | A | Turn the network on and refresh | The banner goes away and the real time returns |
| F04-08 | 1 | A | EMT stop 72 | "These are the timetable times, without real time" |
| F04-09 | 2 | A | In 72, choose a direction; force-stop; open it again | The direction is remembered. "All" shows the two |
| F04-10 | 2 | A | Interurban stop 12242 | Departures, with the warning about mixed days |
| F04-11 | 1 | A | Metro Sol | Address, accessibility and lines 1, 2 and 3; says that there is no timetable; no invented times |
| F04-12 | 2 | A | Header of Atocha, 72 and 17480 | Accessible; no mention of accessibility; "Not wheelchair accessible" |
| F04-13 | 2 | E | Clock at 23:50, stop 72; wait until after midnight | Departures of both days in order, without gaps or duplicates |
| F04-14 | 2 | E | Clock at 03:00 in a station of Cercanías | Says that nothing leaves in the next hours, or shows the first ones; not an error |
| F04-15 | 2 | E | Zone of New York, stop 72 | Madrid times; the minutes are right |
| F04-16 | 2 | A | Leave the app in the background for 5 min; watch the traffic or the log | No requests in the background; it updates on return |
| F04-17 | 2 | A | Tap a line in the header, and one in the departures | Each opens its line |
| F04-18 | 2 | A | Star and unstar from the stop; look in Favourites and in the search | It changes in all of them at once |
| F04-19 | 3 | A | Pull and tap refresh many times | No duplicated rows, no jumps, no endless indicator |
| F04-20 | 3 | A | A stop with many lines, such as 17480 (32 lines) | Smooth, everything can be reached, nothing overlaps |

### F05 — Favourites

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F05-01 | 1 | E | Without favourites, open the Favourites tab | An explanation of how to add one |
| F05-02 | 1 | A | Star a stop of each mode | The four are in Favourites, the newest last, each with its next departures |
| F05-03 | 1 | A | Look at the Metro one | Says that there is no published timetable |
| F05-04 | 2 | A | Look at the interurban one | "Unconfirmed timetable" |
| F05-05 | 1 | A | Drag the first one to the end; force-stop; open | The new order is kept |
| F05-06 | 2 | A | With 10 favourites, hold one at the bottom edge | The list scrolls and the card does not get lost |
| F05-07 | 2 | A | Start a drag and rotate, or press Home, halfway | No crash; no favourite lost or repeated |
| F05-08 | 1 | A | Tap a card | Opens its stop; back returns to the same place in Favourites |
| F05-09 | 2 | A | Remove the star from the stop | It is no longer in Favourites |
| F05-10 | 2 | A | Star and unstar 10 times quickly | The final state is right in every screen |
| F05-11 | 2 | A | Airplane mode with a Cercanías favourite; wait 4 min | A banner says that there is no real time; the timetable stays |
| F05-12 | 2 | A | Choose a direction in EMT 72 and look at its card | Only that direction |
| F05-13 | 3 | E | 30 favourites | The Favourites tab opens and scrolls without freezing |
| F05-14 | 2 | E | Restart the device | The favourites and their order are still there |
| F05-15 | 2 | P | With TalkBack, use "Move up" and "Move down" | The order changes |
| F05-16 | 3 | A | Leave Favourites open for 5 min | The cards update by themselves, without moving the list |

### F06 — Line and timetable

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F06-01 | 1 | A | Stop 72 → line 27 | 28 stops, Embajadores to Plaza Castilla; hours and frequency for each type of day |
| F06-02 | 1 | A | Change the direction | The order of the stops and the hours change |
| F06-03 | 2 | A | C8a from "el escorial" | Two branches to choose from; each has its own stops |
| F06-04 | 2 | A | Metro 6 and 12 (circular) | Two directions, each with the name of its next station; the stops are in order |
| F06-05 | 2 | A | Metro 7, 9 and 10 | Two parts each, as in the real trains |
| F06-06 | 1 | A | Clock of a stop of EMT 27 | A table of hours and minutes, on the type of day of today |
| F06-07 | 1 | A | Change to Saturdays and Sundays | The table changes and says which day it is from |
| F06-08 | 2 | A | C5 at Embajadores, weekdays, against horarios.renfe.com | The same departures |
| F06-09 | 2 | A | EMT 27 at Embajadores: first and last, against the official PDF | They match |
| F06-10 | 2 | A | A line with trips that end before the last stop | A letter for each, with its explanation |
| F06-11 | 2 | A | Night line N1 | A moon, and a note about the times after midnight, in order |
| F06-12 | 2 | A | Last stop of a direction | It has no clock |
| F06-13 | 2 | A | A Metro line | No hours or clocks, and it says why |
| F06-14 | 2 | A | Interurban 223 | Says that the operator publishes no stops or times; no map button |
| F06-15 | 2 | A | Interurban 191 or 197 (many branches) | All can be chosen; nothing overlaps |
| F06-16 | 1 | A | Tap a stop of the line | Opens that stop; back returns to the same place and direction |
| F06-17 | 3 | A | Rotate and process death in the second direction and with a type of day chosen | Both choices are kept |
| F06-18 | 2 | A | In airplane mode, open a line and a timetable | They work |
| F06-19 | 3 | A | Timetable at 200 % text and in landscape | The minutes are not cut or mixed between hours |
| F06-20 | 2 | A | Interurban 154 and 155 | The directions of 154, also on its map, say where they start. The ways of 155 from Plaza Castilla say the number of the stop. No two names are the same |

### F07 — Map

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F07-01 | 1 | A | Open Map | Streets of Madrid, groups with numbers, and credits on the map |
| F07-02 | 1 | A | Tap a group several times | It zooms in until there are single stops |
| F07-03 | 1 | A | Tap a stop | A sheet with its lines and next departures |
| F07-04 | 2 | A | Tap a line in the sheet, then back | Opens the line; back returns to the map with the sheet |
| F07-05 | 1 | A | Button of the layers: remove and add each mode, and remove them all | Only the stops of the checked modes; the sheet stays open and does not move; without any, the map is empty |
| F07-06 | 2 | A | Close the sheet by dragging, with back and by tapping outside | The three work; the map does not move |
| F07-07 | 2 | A | Compare five stops with a real map | They are in their place |
| F07-08 | 2 | A | Change the theme with the map open | The map changes too; its names can be read |
| F07-09 | 2 | E | Force-stop, `run-as com.vxmad.transport rm files/mbgl-offline.db`, airplane mode, open Map | Within 10 s, a message and a button; the stops are there |
| F07-10 | 2 | E | From F07-09, turn the network on and tap the button | The background loads |
| F07-11 | 2 | A | Rotate, change tab and return | The same place, zoom and layers |
| F07-12 | 2 | P | Drag and zoom for a minute; look at `gfxinfo` | Smooth; no long pauses |
| F07-13 | 2 | A | Try to turn and to tilt with two fingers | The north stays up |
| F07-14 | 2 | A | Tap where two stops are very close | Opens the nearest one, never two sheets |
| F07-15 | 3 | A | Zoom out to the whole world, and move to another country | No crash; it is possible to return |
| F07-16 | 2 | A | Tap the credits | They open their pages |
| F07-17 | 3 | A | Star a stop in its sheet | It appears in Favourites |
| F07-18 | 3 | A | Change between Map and Home 30 times; compare `meminfo` | The memory does not grow without end |
| F07-19 | 2 | A | Open the layers in Madrid, in Valencia and in the sea; return to Madrid | The four modes, the bikes and the car parks; only Cercanías; a message that there is nothing; all again, as they were |
| F07-20 | 1 | A | Turn on the bikes and the car parks, and zoom in | They were off. They go over the stops, with their numbers |
| F07-21 | 1 | A | With both on, tap a bike station, a car park, a stop and a group | The sheet of each one; the group zooms in |
| F07-22 | 2 | A | With both on, change the theme, rotate, and change tab and return | They are still there |
| F07-23 | 2 | E | With both on, in airplane mode from the start, go to Valencia and return | Two messages over the map of Madrid, and the car parks without numbers; no message in Valencia |
| F07-24 | 2 | A | Remove every mode, with the bikes on | Only the bikes |
| F07-25 | 2 | E | Clean install in airplane mode; turn both on, in landscape and with the text at 200 % | The message to download the stops, with its button. The messages scroll, and the button of the layers works |

### F08 — Line on the map

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F08-01 | 1 | A | C8a → map button | The whole line is on the screen, with its path and stops |
| F08-02 | 1 | A | EMT 27 → map | The path follows the streets, without straight jumps |
| F08-03 | 2 | A | Metro 6 → map | A closed loop, with an outline that can be seen in both themes |
| F08-04 | 2 | A | An interurban line, such as 824 | Path and stops. These lines had not been opened in the project's checks |
| F08-05 | 1 | A | Change the direction | The path changes, and the map does not move |
| F08-06 | 2 | A | Move away and tap "See the whole line" | The whole line again |
| F08-07 | 1 | A | Tap a stop, close the sheet | Its departures; the path is still there |
| F08-08 | 2 | A | Open the map from the second direction of the line | It opens in that direction |
| F08-09 | 2 | A | Rotate after moving the map | It stays where it was |
| F08-10 | 2 | A | Airplane mode | The path and the stops are there, with or without background |
| F08-11 | 2 | A | A line with branches, C8a or 191 | All the branches of the direction are drawn |
| F08-12 | 3 | P | The longest interurban lines; zoom and drag | Smooth, no crash |
| F08-13 | 3 | A | Process death with the map open | The same line and direction |

### F09 — Location and nearby stops

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F09-01 | 1 | E, O | Permission as new; Map → location button | Android asks only now, not before |
| F09-02 | 1 | E, O | Give the precise location, at Sol | A blue dot at Sol, and the map goes there |
| F09-03 | 1 | E, O | Refuse once; tap again | The app explains why, and then Android asks |
| F09-04 | 1 | E, O | Refuse twice; tap again | A message that leads to the settings, and "Go on without location" |
| F09-05 | 2 | E | From there, give it in the settings and return | It works without restarting |
| F09-06 | 2 | E | Give only the approximate location | Nearby stops warns that it can be wrong by more than a kilometre |
| F09-07 | 1 | E | Turn off the location of the device; tap the button | Says that it is off, with a button to turn it on |
| F09-08 | 2 | E | Follow, and send `geo fix` along a street | The map follows; dragging stops it; the button starts it again |
| F09-09 | 1 | E | Nearby stops at Sol, Atocha and Chamartín | The first of Cercanías is that station each time |
| F09-10 | 2 | E | Look at the list | At most five of each mode, from near to far, with "straight line" |
| F09-11 | 2 | A | Nearby stops → choose a place on the map → use it | The list of that place; back works step by step |
| F09-12 | 2 | E | Place far away: `0 0`, and Barcelona `2.17 41.38` | No crash; the distances make sense |
| F09-13 | 2 | E | Leave the screen; `dumpsys location` | The app no longer asks for the location |
| F09-14 | 1 | E | Search the Logcat for the coordinates used | They are not there |
| F09-15 | 2 | E | Remove the permission in the settings with the app in the background; return | No crash; it asks again or explains |
| F09-16 | 2 | P | Walk or move in the street with the map following | The dot is where you are |
| F09-17 | 3 | E | Rotate while the explanation is open | It stays open |
| F09-18 | 3 | E | "Only this time"; close the app for some minutes; return | No crash; it can ask again |

### F10 — Metro

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F10-01 | 1 | A | Home → Metro | 16 lines: 1 to 12, R, and ML1 to ML3 |
| F10-02 | 1 | A | Open the 16 | Each one has directions and stations |
| F10-03 | 1 | A | Look for times in Home, station, line and map | None; the app says that they are not published |
| F10-04 | 2 | A | Search for "plaza de españa" | The first result has the lines 3 and 10 |
| F10-05 | 2 | A | Search for "atocha" inside Metro | Only stations of Metro |
| F10-06 | 2 | A | Compare lines 1, 6 and 10 with the official plan | The same stations and order |
| F10-07 | 2 | A | Compare the accessibility of 5 stations with the official page | It matches |
| F10-08 | 2 | A | A station with several lines, such as Avenida de América | One stop only, with all its lines |
| F10-09 | 2 | A | Line R | It opens, with its two stations |
| F10-10 | 2 | A | Attribution in Settings → Sources and licences | "Powered by CRTM"; not in the lines, a line or a station |
| F10-11 | 2 | A | "How much is this trip?" in a station | Fares of Metro, with that station as the start |
| F10-12 | 2 | E | Metro without its data and without a network | It says so and offers to download it |

### F11 — Cercanías

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F11-01 | 1 | A | Home → Cercanías | Under "Madrid", C1, C2, C2c, C3, C4, C4a, C4b, C5, C7, C8a, C8b, C9, C10, in that order. Then the other networks by name, each under its title |
| F11-02 | 1 | A | Open every line | Each has its stations, and its hours or "No service" |
| F11-03 | 1 | A | Tap "Stations" and open C1 and C3 | Their stations by name; Atocha is in both |
| F11-04 | 2 | A | Open and close all the lines of that list | No jumps, and the scroll stays |
| F11-05 | 1 | A | Search for "sants", "valencia nord"; open their C1 or R1 | The stations of those cities, and only the stations and alerts of their own line |
| F11-06 | 2 | A | Search for Aranjuez, Cercedilla, Guadalajara, Chamartín | All are there, with trains in the daytime |
| F11-07 | 2 | A | Tap a station in the list, then back | Returns to the list with the same line open |
| F11-08 | 2 | A | Change between Lines and Stations, and rotate | The choice is kept |
| F11-09 | 2 | A | Compare the badges of alerts with the alerts screen | The same lines have them |
| F11-10 | 2 | A | Look at the badge of C5 in both themes | The number can be read on its yellow |
| F11-11 | 2 | A | Attribution in Settings → Sources and licences | Renfe, CC BY 4.0 |
| F11-12 | 2 | A | C9 (Cercedilla – Cotos) | Its stations and hours, or "No service"; no error |

### F12 — EMT bus

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F12-01 | 1 | A | Look for 5 stops by the number on their sign | The right stop is the first of EMT |
| F12-02 | 1 | A | Compare 3 stops with the official timetables | The times match |
| F12-03 | 1 | A | Look for signs of real time in any EMT stop | None; it says that they are timetable times |
| F12-04 | 2 | A | Stop 72 with night lines | A moon only in the lines N |
| F12-05 | 2 | E | Clock at 00:30, stop 72 | Night buses in order, each one only once |
| F12-06 | 2 | E | The same in the early morning of 1 January | No duplicated night buses (they were, once, on holidays) |
| F12-07 | 2 | E | At Sol, "calle alcala" | Starts near Sevilla and ends near Canillejas |
| F12-08 | 3 | E | At Sol, "sol" | Whole words before "Solano" |
| F12-09 | 2 | A | A circular line | Its directions have a name, and its stops an order |
| F12-10 | 2 | A | Airport line, 203 | It opens with its stops and times |
| F12-11 | 2 | A | Attribution in Settings → Sources and licences | "Powered by EMT de Madrid" |
| F12-12 | 1 | A | Home → EMT bus | The lines of EMT. One opens with its stops, and the magnifying glass searches only the stops of EMT |

### F13 — Interurban buses

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F13-01 | 1 | A | Home → Interurban bus | Lines by number, from 151 to 913, then the others |
| F13-02 | 2 | P | Scroll the whole list quickly | Smooth; no blank rows |
| F13-03 | 1 | A | Lines 191, 423, 551, 664 and 824 | Each one stops in Madrid and in its town |
| F13-04 | 1 | A | Search "complutense brihuega", stop 12242, line 824 | It has its hours and 32 stops |
| F13-05 | 1 | A | Warning about mixed days in the stop, the line and the timetable | It is in the three |
| F13-06 | 2 | A | 223, 227, 229 and 721 | They say that nothing is published |
| F13-07 | 2 | A | A night line | It has a moon |
| F13-08 | 2 | A | Different lines that share a number or a name | It is possible to tell them apart |
| F13-09 | 2 | A | A stop with two directions | The chips have understandable destinations |
| F13-10 | 2 | E | Clock at 23:55 and then 00:05 | No gap and no duplicates at midnight |
| F13-11 | 2 | A | Attribution in Settings → Sources and licences | "Powered by CRTM" |
| F13-12 | 3 | A | Very long names of stops and destinations | Cut with care, without covering the times |

### F14 — Planner

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F14-01 | 1 | A | Sol → Aeropuerto T4, leave now | Journeys with times, lines, walks and changes |
| F14-02 | 1 | A | Open one of them | Legs in order; the end of each one matches the start of the next |
| F14-03 | 1 | A | Compare 3 trips with Google Maps or the CRTM planner | Reasonable: no much better option is missing |
| F14-04 | 1 | A | Form empty, with one end, and with the same stop twice | The button is off; with the same stop it says why |
| F14-05 | 2 | A | Swap with both ends, and with only one | They change places |
| F14-06 | 2 | E | "My location" as the start, with and without permission | It works, or explains what is missing |
| F14-07 | 2 | A | A place on the map; a favourite; a stop from the search | The three return to the form with the choice |
| F14-08 | 1 | A | Leave tomorrow at 8:00, and arrive by 9:00 tomorrow | None leaves before 8:00; none arrives after 9:00 |
| F14-09 | 2 | A | A day in the past, and one a year from now | No crash; journeys or a clear message |
| F14-10 | 2 | A | Compare the three preferences for the same trip | "Fewer changes" does not have more changes, nor "Less walking" more walking |
| F14-11 | 1 | A | Quevedo → Guadalajara, "Only accessible stops" | Nobody gets on at Quevedo; no EMT or interurban buses |
| F14-12 | 2 | A | Two places 200 m apart | "All on foot", or something as sensible |
| F14-13 | 2 | A | A place outside the region, such as Toledo | A clear message, without hanging |
| F14-14 | 1 | P | In the daytime, a journey with a late Cercanías train | The delay is that of its station, and it moves what comes after |
| F14-15 | 2 | A | A journey with a cancelled train or a missed connection | It says so and offers to search again |
| F14-16 | 2 | A | "Show on the map" in each leg, also in C2 | Only that part of the line, between its two stops |
| F14-17 | 2 | A | Search and go back at once, 5 times | No crash, and no old results |
| F14-18 | 2 | A | Process death in the form, and in a journey | The form is kept; from the journey it returns to the list, which searches again |
| F14-19 | 2 | E | Airplane mode; then without the data of one mode | It works offline; it says which mode is missing |
| F14-20 | 3 | E | Trips at 23:55, and on 28 March 2027 at 02:30, an hour that does not exist | No crash; the hours make sense |
| F14-21 | 2 | A | Atocha → El Escorial, a journey with the 661 or the 664, and one only by train | The list and the journey with the bus warn about mixed days; the journey by train does not |

### F15 — Widgets

Add them by hand from the launcher: long press on the background → Widgets.

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F15-01 | 1 | P, E | Look at the list of widgets | Four of the app, with their names |
| F15-02 | 1 | P, E, O | Add Cercanías and choose Atocha | The search has only its stations; then the widget has departures |
| F15-03 | 1 | P, E | Add Metro with Sol | Lines 1, 2 and 3, and that no times are published |
| F15-04 | 1 | P, E | EMT with 2711, and Interurban with 12242 | Departures; the interurban one says "unconfirmed" |
| F15-05 | 1 | P, E | Tap a widget with the app closed, and with it open in another tab | Opens that stop inside Home |
| F15-06 | 2 | P, E | Leave the search without choosing | The widget is not added |
| F15-07 | 1 | P, E | Refresh button | The hour of the data changes |
| F15-08 | 2 | P, E | Resize to 2×1, 4×1 and 4×2 | It adapts; nothing is cut |
| F15-09 | 2 | P, E | Two of the same mode with different stops | Each one keeps its own, also after a refresh |
| F15-10 | 2 | P, E | Change the stop of a widget | The times of the old one go away at once |
| F15-11 | 1 | P, E | Compare the widget with the screen of its stop | The same departures, in clock time |
| F15-12 | 2 | E | Airplane mode and refresh | Times of the timetable, not marked as real time; no error |
| F15-13 | 2 | E | Restart the device | The widgets are still there, with data |
| F15-14 | 2 | P | Leave it for 30 min and look at it | No departure that has already left |
| F15-15 | 2 | P, E | Dark theme and text at 200 % | It can be read (the lines fit after the next refresh) |
| F15-16 | 2 | E | Clear the data of the app with a widget placed | It asks to choose a stop, without breaking |
| F15-17 | 2 | E | Remove all the widgets; `dumpsys jobscheduler` | The job of the widgets is no longer there |
| F15-18 | 2 | P, E | A stop with a direction chosen in the app | The widget has only that direction |
| F15-19 | 3 | E | `am start -n com.vxmad.transport/com.vxmad.transport.feature.widgets.WidgetConfigurationActivity`, without extras | It closes or can be left; no crash. It is exported, so any app can do this |
| F15-20 | 3 | E | Install the app again with `-r` | The widgets still work |

### F16 — Service alerts

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F16-01 | 1 | A | Home → Service alerts | Alerts of Cercanías under the title of each network, Madrid first, or "There are no alerts now" |
| F16-02 | 1 | A | Compare with Renfe's page | None of Madrid is missing, and there are none of other cities |
| F16-03 | 2 | A | Tap a line and a station of an alert | Each one opens |
| F16-04 | 2 | A | Order | In each network, the newest first |
| F16-05 | 1 | A | Badge of a line with alerts in: list of Cercanías, stop, line | The same number, and the text in the screen of the line |
| F16-06 | 2 | A | An alert of a lift | It marks the station, not its lines |
| F16-07 | 1 | E | Clear data, download, airplane mode, restart, open alerts | "Not available now", and **not** "There are no alerts" |
| F16-08 | 2 | A | Airplane mode with alerts loaded | They stay, with their hour |
| F16-09 | 2 | A | Refresh button | The hour changes |
| F16-10 | 2 | A | Look for the note about the other modes | It says of which modes there are no alerts |
| F16-11 | 2 | A | App in English | It says that the texts are in Spanish |
| F16-12 | 2 | A | "More information", if there is any | It opens the page |
| F16-13 | 2 | A | A journey of the planner on a line with alerts | The badge in the card, and the text in the journey |
| F16-14 | 3 | A | Very long texts at 200 % | They can be read whole |
| F16-15 | 2 | A | Choose a city, rotate, close the app and open the alerts again. Repeat with "All" | The last choice stays: only the alerts of the city and those of several areas, or all of them |

### F17 — Bikes

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F17-01 | 1 | A | Home → Bikes | Stations with colours, a legend and an hour |
| F17-02 | 1 | P | Compare 5 stations with the app of BiciMAD | The same numbers, or one or two of difference |
| F17-03 | 1 | A | Change between Map and List | The same data |
| F17-04 | 2 | A | Move the map from Madrid to Boadilla | The stations of BiciMAD and Bibo, with no filter by operator |
| F17-05 | 2 | A | Zoom in | Each circle has its number of bikes |
| F17-06 | 1 | A | Tap a station | Its bikes, docks and star |
| F17-07 | 2 | A | An area of Bibo without docks | "area without docks", not "0 free docks" |
| F17-08 | 2 | A | A station out of service | It says so, and not only "0 bikes" |
| F17-09 | 2 | E | List with location at Sol | The nearest ones first, with distances |
| F17-10 | 2 | E | The same without permission, and refusing it | A message; the list stays |
| F17-11 | 1 | A | Star two and open the Favourites tab | "Favourite bikes" with their numbers; a tap opens the map there |
| F17-12 | 1 | A | Airplane mode from the start | It says that it cannot know; no numbers and no zeros |
| F17-13 | 2 | A | Airplane mode with the data loaded; wait 11 min | The old numbers go away |
| F17-14 | 2 | A | Leave the screen open for 3 min | The hour changes by itself |
| F17-15 | 2 | A | Background for 5 min | No requests; it updates on return |
| F17-16 | 2 | A | Dark theme, over the stations of Bibo | The rings and the numbers can be seen |
| F17-18 | 2 | A | Move the map to Rivas, and tap a station | The stations of BicinRivas, with a ring that is not that of Bibo |
| F17-17 | 3 | A | Rotate and process death with the list and a station open | They are kept, and there is no crash |

### F18 — Car parks

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F18-01 | 1 | A | Home → Car parks | 73 car parks, on the map and in the list by district |
| F18-02 | 1 | A | Plaza Mayor, Jacinto Benavente and Olavide | They are there, with their prices |
| F18-03 | 1 | A | Open one with rates | Address, hours, cost of ½, 1, 2 and 4 h and a day, table of rates and their date |
| F18-04 | 1 | A | Check by hand the cost of 1, 2 and 4 h with the table | It is right, and never more than the maximum of the day. A longer stay never costs less |
| F18-05 | 1 | A | One that does not publish its free spaces | "Free spaces not known", never "0" or "Full" |
| F18-06 | 2 | A | One without rates | "Rates not known", never "0 €" |
| F18-07 | 2 | E | Location at Sol | The nearest districts and car parks first |
| F18-08 | 1 | A | "Directions" | It opens Google Maps or the browser, at the right place |
| F18-09 | 3 | E | "Directions" with Maps and the browser turned off. Turn them on after | A message; no crash |
| F18-10 | 1 | A | Airplane mode | The car parks and rates are there; it says that it does not know the free spaces |
| F18-11 | 2 | A | One tap on refresh | The hour changes, or it says that it is not possible |
| F18-12 | 2 | A | Compare 3 free spaces with the page of the city council | Similar |
| F18-13 | 2 | A | Colours and legend | They match the spaces of each one, and "Not known" has its own |
| F18-14 | 2 | A | App in English and in Spanish | Prices and decimals in the format of the language |
| F18-15 | 3 | A | Change Map/List, rotate, process death with a sheet open | No crash; the view is kept |
| F18-16 | 2 | A | Plaza de las Cortes, with and without a connection | From 1 h 31 min to 11 h, 0.0498 € per minute, and not in total |

### F19 — Fares

Prices change on 1 January 2027. Write down the date of the device.

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F19-01 | 1 | A | Fares, the four modes, in airplane mode | Each one has at least a single ticket |
| F19-02 | 1 | A | Compare every price with its official page | They match |
| F19-03 | 1 | A | Sol → La Granja | "Sencillo Combinado" and its ten trips |
| F19-04 | 1 | A | Sol → Cuatro Vientos | Single of zone A, and Metrobús |
| F19-05 | 1 | A | Sol → Aeropuerto T4 | Also the airport supplement |
| F19-06 | 2 | A | Getafe Central → La Granja; Rivas Futura → Arganda del Rey | Combined; the one of TFM |
| F19-07 | 2 | A | Puerta de Arganda → Sol, and → Arganda del Rey | Zone A; TFM |
| F19-08 | 2 | A | La Fortuna → Getafe Central | Combined |
| F19-09 | 2 | A | Repeat F19-03 to 08 the other way round | The same tickets |
| F19-10 | 2 | A | The same station twice | "Choose two different stations" |
| F19-11 | 1 | E | Clock on 31 December 2026 and on 1 January 2027 | Single of zone A: €1.50 to €2.00, and then only €1.50 |
| F19-12 | 2 | E | Clock on 1 January 2028 | It warns that the fares may be out of date |
| F19-13 | 1 | A | "How much is this trip?" from a stop and a line of each mode, and then in Cercanías of Valencia | Opens the fares of that mode. In Valencia there is no button, because the fares are of Madrid |
| F19-14 | 2 | A | From a Metro station | That station is already the start |
| F19-15 | 1 | A | Tap every official link | Each opens a page that works, in the language it says |
| F19-16 | 2 | A | Choose stations | The search has only stations of Metro; back does not lose the other one |
| F19-17 | 2 | A | App in Spanish and in English | Nothing is left in the other language; "1,50 €" and "€1.50" as it corresponds |
| F19-18 | 3 | A | Process death with the two stations chosen | They are kept |

### F20 — Weather

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F20-01 | 1 | A | Weather tab without the permission | "Weather in Madrid" and "Use my location"; now, the next 24 hours with rain, one below the other, and tomorrow |
| F20-02 | 1 | A | Compare with open-meteo.com for Madrid | Same temperatures, with 1° of difference at most |
| F20-03 | 1 | A | Force-stop, airplane mode, open the Weather tab | It is not possible to know the weather, with a button; no "0°" |
| F20-04 | 2 | A | Turn the network on and tap the button | The weather loads |
| F20-05 | 2 | A | Airplane mode with the weather loaded | It stays, with its hour |
| F20-06 | 2 | E | Clock at 22:30 | The hours go through midnight in order; "Tomorrow" is the right day |
| F20-07 | 2 | E | Zone of New York on the phone | The hours are those of the town |
| F20-08 | 2 | A | Swipe up | It scrolls down to tomorrow |
| F20-09 | 1 | E | "Use my location", with the location in Toledo and then in Tenerife | The name and the weather of each one; in Tenerife the hours are one less than in Madrid |
| F20-10 | 2 | A | 200 % text, dark theme | Nothing cut; the icons can be seen |
| F20-11 | 2 | A | Leave the Weather tab and return ten times | No more than one request each 30 min, except after a failure |
| F20-12 | 2 | A | Attribution in Settings → Sources and licences | Open-Meteo and GeoNames, with links that open |
| F20-13 | 1 | E | Refuse the permission; turn off the location of the phone; put the location in Paris | The weather of Madrid. In the first two, a message with a button to solve it |

### F21 — Onboarding and settings

After clearing the data, every case starts with the introduction. Tap "Skip" ("Saltar") to go to Home.

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F21-01 | 1 | E | Clear data, open, "Next" to the end | Four pages, and then Home |
| F21-02 | 1 | E | Clear data, open, "Skip"; force-stop; open | Home both times: the introduction does not return |
| F21-03 | 2 | E | In the second page, tap each source | Its page opens |
| F21-04 | 2 | E | Rotate and press back in the third page | It stays in the page; back goes to the second one |
| F21-05 | 2 | E | Clear data, open the link of a stop, "Skip" | The stop opens after the introduction |
| F21-06 | 2 | E | Text at 200 % and landscape in the four pages | All the text can be reached, and the buttons can be seen |
| F21-07 | 1 | A | Settings, each theme; force-stop; open | The colours and the icons of the system bars change at once, and stay. On Android 12 or later the start has no flash of the other theme |
| F21-08 | 1 | A | Settings, preferred transport | It is the first one in Home, and the map and the fares open with it, without closing the app |
| F21-09 | 1 | E | Mobile data on and off; `dumpsys jobscheduler com.vxmad.transport` | The downloads ask for any network, or for one without limits |
| F21-10 | 1 | E | With favourites, delete the downloaded data; cancel; repeat and accept | Nothing the first time. The second, there are no stops until they are downloaded again; the favourites stay |
| F21-11 | 2 | E | The same during a download, leaving the screen | It is deleted when the download ends |
| F21-12 | 2 | A | Sources and licences: open each licence and each source | The text or the page opens |
| F21-13 | 2 | A | Settings, "Features (debug)"; hide the favourites tab and the weather tab; restart; restore them | Each one disappears at once, stays hidden, and returns |
| F21-14 | 1 | E | Release build: open the settings | There is no "Features (debug)" |

### F23 — Offline resilience

`OfflineTest` goes through every screen. It never changes the connection or the data of the device, so prepare them first; otherwise its tests are skipped. It sets the settings of the app to their defaults. Install the two APKs with `adb -s $D install -r` and run it with:

```powershell
adb -s $D shell am instrument -w -e class com.vxmad.transport.OfflineTest com.vxmad.transport.test/androidx.test.runner.AndroidJUnitRunner
```

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F23-01 | 1 | E | With the data of the four modes and the map already seen, airplane mode; `OfflineTest` | It passes. The test without data is skipped |
| F23-02 | 1 | E | Clear data, airplane mode; `OfflineTest` | It passes. The tests that need data are skipped |
| F23-03 | 2 | E | With data, a network that does not answer; `OfflineTest` with `-e network broken` | It passes: each screen says that there is no answer in less than 30 s |
| F23-04 | 1 | E | Clear data, airplane mode, tap "Retry" in the search; airplane mode off | It says that the download waits for a connection. Then the stops arrive by themselves |
| F23-05 | 1 | A | Airplane mode, force-stop, and open by hand each screen of the [results of 2026-12-28](results/2026-12-28-emulator-api30.md) | The same as there |
| F23-06 | 1 | E | With Wi-Fi, clear data and open. Finish the introduction | The downloads start then, not before. A card at the top of Home counts the transport modes, and disappears at the end |
| F23-07 | 1 | E | After F23-06, airplane mode, force-stop; `OfflineTest` | It passes, except perhaps the map, whose background was never seen |
| F23-08 | 1 | E | `shell cmd netpolicy set metered-network <SSID> true` (back with `false`), clear data, open, "Skip" | The card says that it waits for Wi-Fi. "Download now" downloads the four modes |
| F23-09 | 2 | E | Clear data, airplane mode, open, "Skip", "Download now"; airplane mode off | The card says that it waits for a connection. Then it downloads by itself |
| F23-10 | 2 | E | Force-stop in the middle of the first download; open | It continues, and all the modes end with data |
| F23-11 | 2 | E | Clear data, open, leave about 12 MB for the apps (`shell fallocate -l <size> /data/local/tmp/fill`; the system keeps some more for itself), "Download now" | It says that it could not, with "Retry". No crash. After deleting the file, "Retry" downloads the rest |

### F24 — Accessibility pass

An emulator with Google's images has TalkBack too. Turn it on with `shell settings put secure enabled_accessibility_services com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService`, and off with `shell settings delete secure enabled_accessibility_services`. In its developer settings, "Display speech output" shows on the screen what it says.

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| F24-01 | 1 | A | With TalkBack: from Home, search for "recoletos", open the station and star it | Each thing has a name, in the order of the screen. The star says "checked" |
| F24-02 | 1 | A | With TalkBack, type in the search, letter by letter | It says how many stops there are, or that no stop matches |
| F24-03 | 1 | A | With TalkBack, a stop with few lines, from more than 5 min before a departure until it leaves | It says the first line, its destination and "In 5 minutes", and later "Now". Nothing at the other minutes |
| F24-04 | 2 | A | With TalkBack, search for a bus stop with the same name on both sides of the street | The buttons of each one say its number |
| F24-05 | 2 | A | With TalkBack, a journey that starts in more than 5 min, until its time | It says "Leave in 5 min" and that it is time to leave |
| F24-06 | 1 | E | With the data of the four modes and a connection, `shell settings put system font_scale 2.0` (back with `1.0`); `AccessibilityTest`, in both languages | It passes |
| F24-07 | 2 | A | Text at 200 %: look at Home, search, stop, planner and map | No word is broken and nothing is over something else |
| F24-08 | 1 | A | With two or three favourites, tap the handle of each one and move it with the menu; force-stop; open | The first one cannot go up, nor the last one down. The new order is kept. Dragging still works, and does not open the menu |
| F24-09 | 2 | A | Only with the keyboard (`shell input keyevent TAB` and `ENTER`): search, a stop, and the menu of a favourite | The focus reaches every button, in the order of the screen |

`AccessibilityTest` goes through every screen in the two themes, with the checks of Google's Accessibility Scanner: contrast, size of the targets and names. It also looks for cut texts. It needs Android 14, it keeps the settings of the app, and it runs like `OfflineTest`:

```powershell
adb -s $D shell am instrument -w -e class com.vxmad.transport.AccessibilityTest com.vxmad.transport.test/androidx.test.runner.AndroidJUnitRunner
```

### X — Cross-cutting

| ID | Pr | Dev | Steps | Expected |
|---|---|---|---|---|
| X-01 | 1 | A | The whole app in English | No Spanish texts, except names and alerts |
| X-02 | 1 | A | The whole app in Spanish | No English texts, and no `%s` or `%d` in sight |
| X-03 | 2 | E | Phone in a third language, such as French | Spanish everywhere, not a mix |
| X-04 | 2 | A | Look for counts of 1: "1 line", "1 bike", "1 change" | Right singular in both languages |
| X-05 | 1 | P | TalkBack in Home, search, stop, planner and a widget | Everything has a name and an order that makes sense; cancelled and late trains are said |
| X-06 | 2 | P | TalkBack in a stop for 2 min | It does not talk by itself each time the minutes change, only as in F24-03 |
| X-07 | 2 | A | Size of the buttons, from the `bounds` of the dump | At least 48 dp |
| X-08 | 1 | A | Airplane mode from a cold start, through every screen | No crash; each one works or explains why not |
| X-09 | 2 | A | Turn the network on and off 5 times in a stop, bikes and alerts | It recovers by itself; no endless loading |
| X-10 | 2 | E | Block port 443 (the network is there, but it fails) and repeat X-08 | The same: errors, not endless waits |
| X-11 | 2 | E | Slow network: `emu network speed edge` and `emu network delay gprs`; back with `full` and `none` | The screens open and say that they are loading |
| X-12 | 2 | E | `shell settings put global always_finish_activities 1`; use every tab; back to `0` | No crash and no lost state |
| X-13 | 2 | E | `shell monkey -p com.vxmad.transport --pct-syskeys 0 --throttle 100 -s 42 5000` | No crash or ANR. Write down the seed |
| X-14 | 2 | P | Cold start, 5 times, with `am start -W` | Write down the times. The project has no limit yet |
| X-15 | 2 | P | 15 min of normal use; `meminfo` before and after | The memory does not grow without end |
| X-16 | 1 | A | `logcat` of a whole session | No location, no personal data, no keys |
| X-17 | 2 | A | `dumpsys package com.vxmad.transport` | Only the permissions for internet, location and what WorkManager needs |
| X-18 | 2 | P | Split screen, with another app | It can be used; no crash when it is resized |
| X-19 | 2 | E | Release build: `.\gradlew.bat assembleRelease`, sign **a copy** with the debug key, install it on a clean emulator and repeat the P1 cases | The same as in debug: R8 can break reading the data |
| X-20 | 3 | E | Clock on 28 March 2027 and 31 October 2027 (clock changes), at 01:30; look at a stop and a timetable | No repeated or lost departures, and no crash |

---

## 9. Reporting

Write the results in `docs/testing/results/YYYY-MM-DD-<device>.md`. Do not edit this plan with results.

**Severity**, as in the [review guide](../review/CODE_REVIEW.md#report-format): **Critical** (crash, data loss, personal data leaked), **High** (wrong information, or a feature that does not work), **Medium** (fails in less common cases), **Low** (visual or text details).

Before you write a failure:

1. Check that it is not in [Not bugs](#6-not-bugs) or in the [known issues](../review/CODE_REVIEW.md#known-issues).
2. Repeat it at least twice, and say how many times it happened: "3 of 3".
3. Try it on another device, to know if it depends on it.
4. If the data is wrong, check the source of the operator: the error can be theirs.

```
# Test results · YYYY-MM-DD
Commit: … · Build: debug/release · Device: model, Android, serial · Language and theme: …
Feeds: dates that Home shows for each mode

## Summary
| Feature | Pass | Fail | Blocked | Not run |

## Failures (most serious first)
### [High] Short title — F04-06
- Device and conditions: network, theme, text size, hour
- Steps: 1… 2… 3…
- Expected: …
- Actual: … (n of m times)
- Evidence: screenshot, lines of the Logcat
- Suspected file: only if you looked at the code

## Blocked and not run
| ID | Reason | What it needs |

## Other observations
Things that no case covers.

## Settings restored
Confirm the list of section 4.4.
```

The known issues use codes `KI-nn`. Do not take one by yourself: propose the failures, and let the user decide which ones become known issues.
