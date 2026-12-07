# Map locations v1: address autocomplete and pin drop (research and plan)

Status: v1, implemented on `feature/map-location` (backend and frontend). Later iterations go in new files
(`map-location-v2-...`), this one stays as it is.

## 1. Question

The frontend already shows a Google map on `/search`. Where should people type an address with Google Places
autocomplete, and where should they drop (or adjust) a pin on a map instead? Which of those make sense for this app
now, and which wait for features we don't have yet (delivery, a different return spot)?

## 2. What the big apps do

| App | Autocomplete | Pin drop / pin adjust | Privacy |
|---|---|---|---|
| **Airbnb** (listing a home) | The host types the address with autocomplete. | Then "Is the pin in the right spot?": the host drags the map under a fixed pin until it points at the door. | Guests see an area (about 0.5 mi / under 1 km around the address) or, if the host allows, the nearest cross streets. The exact address only after the booking is confirmed. ([Airbnb: add your location](https://www.airbnb.com/resources/hosting-homes/a/how-to-add-your-location-358), [Airbnb: how the location is shown](https://www.airbnb.com/help/article/2141)) |
| **Turo** (host) | The car's home location is an address. | Delivery is drawn on a map: zones of connected hexagon tiles with a fee each (earlier a radius, up to 10 points of interest). At airports the host drops a pin where the car is parked, with a photo, at check-in. Home or custom delivery locations may not be on airport property. ([Turo: offering delivery](https://help.turo.com/en_us/offering-delivery-B1HUH4eVq.md), [Turo: airport pickup location](https://turo.com/blog/news/add-a-pickup-location-for-seamless-airport-trips/), [Turo: location misrepresentation](https://help.turo.com/en_us/vehicle-location-misrepresentation-rytBLNxN5.md)) |
| **Turo** (guest) | The guest searches by address, city or airport; delivery to "your exact address" is an autocompleted address, and only cars whose zones cover it are shown. | A return spot different from pick-up is a change request after booking, only inside the host's delivery area, with half the fee of each place. ([Turo: selecting pickup and return](https://help.turo.com/en_us/selecting-pickup-and-return-guests-SJRZ4Eg45.md), [Turo: changing pickup or return](https://help.turo.com/en_us/changing-delivery-location-ryKBEVl49.md)) |
| **Getaround** | Search by address or place. | Cars are found on the map; renters say the current app only shows a general location before the trip. No public docs for the host pin. | Approximate before the trip. |
| **Uber** | Pick-up and destination are typed with autocomplete. | The pick-up is a pin the rider moves (before the request, or once after it, only inside a grey circle); the app suggests nearby pick-up spots and blocks red zones. ([Uber: edit pickup points](https://www.uber.com/ride/how-uber-works/adjust-location/), [Uber: pickup spots](https://www.uber.com/in/en/ride/how-it-works/pickup-spots/)) |

Patterns that repeat:

1. **Autocomplete finds the place, a pin fixes the exact spot.** Typing gets you close; a fixed centre pin over a
   draggable map (Airbnb, Uber) is how people correct it. The address text stays what was typed and chosen; moving
   the pin changes the coordinates only.
2. **Search takes anything**: city, airport, hotel, street address (Turo, Getaround). No pin there; the map follows.
3. **Exact location is private until booked.** Public pages show an area; the confirmed trip shows the address and
   the pin, with directions.
4. **Areas (delivery) are drawn on a map, not typed** (Turo's tiles/radius), and a delivery address is autocomplete
   plus a coverage check.

## 3. Scenarios for this app

| # | Scenario | Who | Input | v1? |
|---|---|---|---|---|
| S1 | Search "Where" | everyone | Places autocomplete (cities, airports, addresses, places); the map fits the chosen place's viewport | **yes** |
| S2 | The car's pick-up spot ("Where is your car?", listing wizard step Car) | host | Places address autocomplete fills street and city, then a pin-adjust map; "Use my location"; optional pick-up instructions | **yes** |
| S3 | The car page's area | everyone | read-only map with an approximate circle, "exact spot after booking" | **yes** |
| S4 | The trip's pick-up and return spot | renter and host, once confirmed | read-only map with the exact pin, address, instructions and a "Directions" link | **yes** |
| S5 | Delivery zones / radius and fees | host | map drawing (radius, then zones) | v2: there is no delivery yet (Booking has no delivery, Payments no delivery fee) |
| S6 | Delivery address at checkout | renter | address autocomplete + pin adjust + coverage check | v2, with S5 |
| S7 | Different return spot, changed during the trip | renter asks, host answers | autocomplete + pin, inside the host's area | v2, with S5 (today pick-up and return are the same spot) |
| S8 | "Where did you park?" at check-out (airport style) | renter | pin from GPS, adjustable, plus a photo | v2, in Inspections' check-out once returns away from the home spot exist (S7) |
| S9 | Account addresses (profile, billing) | renter, host | autocomplete | not needed: accounts have no address; payments' billing details stay in the payment provider's form |

## 4. Design (v1)

### 4.1 Backend (DDD, events, no CQRS)

**Listing** owns the car's pick-up spot.

- Value object `Location` (embedded in `listing.listings`) keeps `latitude`, `longitude`, `address`, `city` and gets
  **`pickupInstructions`** (optional, up to 500 characters: "Level -2, spot 14, the key box is by the lift"). The
  coordinates are the host's pin, not a geocoder's guess. Flyway `listing/V110__listing_pickup_instructions.sql`
  (table and `_aud`).
- New value object **`ApproximateLocation`** (not persisted) and `Listing.approximateLocation()`: the pin moved by a
  fixed, per-listing offset of 200 to 500 m in a direction derived from the listing id (so it never jumps between
  visits and cannot be averaged out), with a 600 m radius that always contains the real spot. Every public response
  (`PublicLocationResponse`: car page, search, home rows) shows this, with `radiusMeters`; search's `distanceKm` is
  measured to it as well, so repeated searches can't triangulate the car. The host's own `ListingResponse` still
  returns the exact `LocationDto`.
- Events `CarListed` and `ListingSummaryChanged` carry `pickupLatitude`, `pickupLongitude` and `pickupInstructions`
  next to `pickupAddress` (added fields; older stored events read them as `null`). The summary changes, and the event
  goes out, when the host moves the pin or edits the instructions of an active car.

**Booking** keeps its own copy, like the pick-up address today.

- `CarSummary` (calendar's copy, then copied onto each booking when placed) gets the three fields. Flyway
  `booking/V111__booking_pickup_point.sql` (`car_calendars`, `bookings` and both `_aud`).
- `Booking.visiblePickupSpot()`: like `visiblePickupAddress()`, only once the trip was confirmed.
  `BookingResponse.pickupSpot` (`PickupSpotResponse`: latitude, longitude, instructions) is `null` before that, and
  for trips booked before v1 or calendars that have not heard the coordinates yet (the trip page then shows the
  address only, as before).
- Calendars opened before v1 get the coordinates the next time Listing publishes the car's summary or lists it.
  Locally, `scripts/backfill-pickup-points.sql` copies them once from Listing's table (a one-off dev script, not a
  migration, so no migration reads another module's schema).

No new module, no synchronous call between modules, no read model.

### 4.2 Frontend

Google Maps Platform, the key in `NEXT_PUBLIC_GOOGLE_MAPS_API_KEY` (env only; a Maps Demo Key covers Maps JavaScript
API and Places API (New) for development).

- **`PlaceAutocomplete`** (`components/location/`): shadcn `Command` + `Popover` anchored to the input (no Google
  widget, so it looks like the rest of the app). `usePlaceAutocomplete` (`hooks/`) calls Places API (New)
  `AutocompleteSuggestion.fetchAutocompleteSuggestions` with a session token, debounced, and on choice
  `Place.fetchFields` (location, viewport, address components), which closes the session (one billed session per
  pick). Options: `types` (`"address"` for the car, anything for search), a location bias. Without an API key it is a
  plain input and the old OpenStreetMap lookup stays the fallback.
- **`LocationPinPicker`** (`components/location/`): a map with a fixed pin in the centre; the host drags the map
  (Airbnb/Uber), zoom buttons, "Use my location", and a warning when the pin is more than 1 km from the address
  that was chosen.
- **`ApproximateAreaMap`** and **`PickupSpotMap`** (`components/location/`): read-only maps for S3 and S4.
- S1, `SearchBar`: choosing a suggestion puts `location`, `lat`, `lng` and the viewport (`bounds`) in the `/search`
  URL, so the results map fits it without another lookup; typed text without a choice is geocoded as before.
- S2, `CarStep` / `useCarStep`: autocomplete fills street and city; the pin map appears as soon as there is a point
  (suggestion, "Check address", "Use my location" or the saved one) and the host must have a pin to continue;
  editing the street or city by hand drops the pin until it is checked again. New field "Pick-up instructions"
  (`Textarea`, zod max 500).
- S3, car page: "Where you'll pick it up" under Rules of the road, the area circle and "The exact spot is shared once
  your trip is confirmed".
- S4, trip page (`TripView`, both sides): the "Pick-up and return" row shows the map, the instructions and a
  "Directions" link (`https://www.google.com/maps/dir/?api=1&destination=lat,lng`).

## 5. v2 (not built)

- Delivery: Listing gets `DeliveryOffer` (radius first, Turo-style tiles later) with fees; search filters by "can
  deliver to"; checkout takes a delivery address (autocomplete + pin) and Booking keeps it on the trip; Payments adds
  the fee. Then a return spot different from pick-up (change request, host answers) and "Where did you park?" at
  check-out in Inspections.
- Optionally "show cross streets instead of an area" (Airbnb's precise setting) per listing.
