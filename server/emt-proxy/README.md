# EMT real-time proxy

A small service that gives the app the next buses at an EMT stop. It exists because EMT's real time needs a personal key that must stay secret, and an APK cannot keep one ([D14](../../docs/DECISIONS.md)).

| Request | Answer |
|---|---|
| `GET /v1/stops/{number}/arrivals` | The expected buses: line, destination and time, with the time of the data and the attribution |
| `GET /health` | `{"status":"ok"}`, without asking EMT |

- An answer is kept for 15 seconds, and a failure for 5. Simultaneous requests for a stop make one call to EMT.
- Each address can make 60 requests a minute; then it gets a 429.
- After `EMT_DAILY_LIMIT` calls to EMT in a day it answers 503, and the app shows the timetable.
- It logs only the problems of EMT. It never logs who asks, nor for which stop. The hosting platform can have its own log of requests, with addresses: turn it off.

## Settings

They are environment variables. **Never write the key in a file of the repository, nor in the command line.**

| Variable | Meaning |
|---|---|
| `EMT_CLIENT_ID`, `EMT_PASS_KEY` | The key of an app registered in [MobilityLabs](https://mobilitylabs.emtmadrid.es) |
| `EMT_EMAIL`, `EMT_PASSWORD` | Instead of the key, an account without a registered app |
| `EMT_DAILY_LIMIT` | 20,000 if it is missing. EMT gives 25,000 a day to an account, and 250,000 to a registered app |
| `CLIENT_ADDRESS_HEADER` | The header where the platform writes the address of the caller, such as `X-Forwarded-For` in Cloud Run. Without it, all the callers behind a platform count as one. Do not set it if there is no platform in front |
| `PORT` | 8080 if it is missing |
| `EMT_URL` | Only for tests: another server instead of EMT |

## Run it on a computer

Set the variables of the key in the terminal, and then:

```
./gradlew :server:emt-proxy:installDist
server/emt-proxy/build/install/emt-proxy/bin/emt-proxy
```

To read it from a phone that is connected by USB, run `adb reverse tcp:8080 tcp:8080` and then:

```
./gradlew :core:data:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.vxmad.transport.core.data.realtime.RealTimeEmtTest" "-Pandroid.testInstrumentationRunnerArguments.emtProxyUrl=http://127.0.0.1:8080"
```

The Logcat tag `RealTimeEmt` has the buses.

## Publish it

Any platform that runs a container and gives it HTTPS is enough.

1. `./gradlew :server:emt-proxy:installDist`, and then `docker build -t emt-proxy server/emt-proxy`.
2. Give the key to the container with the secrets of the platform.
3. Run **only one instance**: the cache and the limits are in its memory.
4. Write its address in `emtProxyUrl`, in `gradle.properties`, without a `/` at the end. It is public, not a secret. Without it, the app shows only the timetable of EMT.
