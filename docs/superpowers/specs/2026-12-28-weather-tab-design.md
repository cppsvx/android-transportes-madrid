# Weather tab

Approved on 2026-12-28.

- **Intent:** the weather leaves Home and gets its own tab. Assumed reason: a shorter Home, and the weather one tap away.
- **Tab:** "Tiempo" / "Weather", the fifth and last one, after Favourites, with its own icon and deep link (`transportemadrid://app/weather`).
- **Screen:** the title "El tiempo en Madrid" and the same content as the card, as a full page that scrolls: now, the next twelve hours and tomorrow. Loading and "Retry" do not change.
- **Home:** the card goes away completely.
- **Flag:** the debug flag that hid the weather in Home hides the tab instead.
- **Non-goals:** new weather data (more days, wind), and changes in the download or the cache.
- **Constraint:** five tabs is the most that Material recommends for a bottom bar.

## Approaches

1. **A tab, and nothing in Home** (chosen): it is what was asked for.
2. A tab, and a summary in Home: a copy, not a move.
3. A screen that opens from a button of Home: it is not a tab.
