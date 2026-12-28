# City filter in "Avisos del servicio"

Approved on 2026-12-29.

## Intent

See only the alerts of one city, without scrolling past those of the others.

## Behaviour

- A row of chips that scrolls sideways, under the header: "Todas" and then the cities. One is chosen at a time.
- The cities are the networks of Cercanías (`CercaniasArea`), with their names and their order: Madrid first.
- Only the cities that have alerts now are there. With fewer than two, there is no row.
- A city keeps the alerts that include it, also those of several cities, and those of the whole country.
- If the alerts of the chosen city end, its chip stays, also when it is the only one. The list has the alerts of the
  whole country, or "No hay avisos ahora".
- The last choice is remembered, also after the app restarts (changed on 2026-12-29 after using it; the first design
  went back to "Todas"). The row does not scroll to its chip.

## Non-goals

- Towns: some networks are regions, such as "Rodalies de Catalunya".
- Filtering the badges of alerts in other screens.

## Constraints

- Only Cercanías publishes alerts. Those of a mode without areas are never filtered out.
- An alert whose area is not known stays visible with any filter.

## Approaches

1. **Chips (chosen).** All the cities are one tap away, and the app already uses `ChipRow` for its filters.
2. A dropdown: less space, but it hides the options behind another tap.
3. Sections that collapse: the user still scrolls past all the other cities.

## Left to the builder

Where the choice is kept, and the names in the code.
