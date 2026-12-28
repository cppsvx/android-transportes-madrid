# Weather of the user's town

Approved on 2026-12-28. It changes what [the Weather tab](2026-12-28-weather-tab-design.md) shows.

- **Intent:** in Toledo, the weather of Toledo; and a vertical list that uses the whole screen.
- **Town:** the nearest one of a list inside the app, found on the phone. Open-Meteo receives only the centre of that town. The privacy texts say so. See D19 in [DECISIONS.md](../../DECISIONS.md).
- **Hours:** the next 24, one row each: time, icon, sky, temperature and chance of rain.
- **Without location, or out of Spain:** Madrid. Without the permission there is a button, and nothing is asked for until the user taps it.
- **Canary Islands:** their own time.
- **Requests:** one when the town changes, and otherwise at most one each 30 minutes.
- **Non-goals:** choosing a town by hand, and more days.

## Approaches

1. **The nearest town of a list inside the app** (chosen): it reveals the least, and gives the name.
2. Rounded coordinates: simpler, but they reveal more and have no name.
3. The geocoder of Android: it can send the exact place to Google.
