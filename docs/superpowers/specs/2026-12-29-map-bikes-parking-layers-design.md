# Layers of bikes and car parks in the Map tab

Approved on 2026-12-29.

## Intent

See all the options around a place, also the bikes and the car parks, without going back to Home.

## Behaviour

- The sheet "Capas del mapa" has two more rows after the modes: "Bicicletas" and "Aparcamientos".
- Both are off at first. The choice is kept as that of the modes, and the live data is only asked for while its layer is on.
- They look as in their own maps: the colour of the level, and from near the number of bikes or of free spaces. They go
  over the stops, under the dot of the user, and are not grouped.
- A tap opens the sheet that they already have: bikes, docks and the star, or free spaces and prices. If several things
  are under the finger, the nearest one opens.
- If the live data fails, a notice goes over the map. The car parks are still there, without their free spaces.
- They work without any timetable, and with every mode off.
- They are only offered while the map shows a part of the region of Madrid. As with the modes, one that is on is on
  again when the map comes back. Meanwhile it asks for nothing and says nothing (added on 2026-12-29 after using it: its
  notices were over the map of Valencia, without a way to turn it off).
- Only in the Map tab. The maps to choose a place, and that of one stop, do not have them.

## Non-goals

- Bike lanes, and the zones of regulated parking: the app has no data of them.
- To get the permission of BiciBinRivas. The owner decided on 2026-12-29 to add its stations, although its data still
  has no licence and nobody has asked for permission. They are in this layer, and also in the screen of the bikes and in
  the favourites, which share the data. To ask is still pending in the README, and its credit names no licence.
- Legends of the colours in this map. They are in the screens of the bikes and the car parks.

## Constraints

- `:transit:kit` cannot depend on `:feature:bikes` or `:feature:city`, which depend on it.
- To turn a layer on or off does not load the background of the map again.

## Approaches

1. **Marks over the map of stops (chosen).** Each feature gives its layer to the map, and reuses its colours and sheets.
2. The button changes to the maps that exist: less work, but the stops disappear.
3. Two more values of `TransportMode`: they would reach the search, the timetables and the fares, where they mean nothing.

## Left to the builder

The names in the code, and how the notices are laid out.
