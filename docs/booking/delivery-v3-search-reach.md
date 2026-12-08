# Delivery v3: cars that come to you show up in search

Follows `delivery-v1-research-and-plan.md` (address delivery within a radius) and `delivery-v2-airport-handover.md`
(airports). Those let renters choose delivery at checkout, but search mostly listed cars by where they are parked:
a car whose host delivers across Skopje did not show for an area it would come to, and an airport car outside the
map was moved onto the airport.

## Goal (Marko, 2026-12-08)

> If someone allows airport pickup or delivery they should show up when the user searches for that area.

- Searching "Skopje Airport", or a map area that contains it, lists cars the host hands over at that airport.
- Searching an address or area lists cars whose delivery radius covers the searched point.
- The map pin stays at the car's own (approximate) spot. Results show the delivery or airport fee and a badge.

## Backend (module `listing`)

`ListingServiceImpl.search` collects three kinds of match for one `SearchArea` (centre + radius, at most 200 km):

1. **Cars in the area**, as before (bounding box, then the circle).
2. **Cars delivered to the centre:** a second query over a wider box (`radius + 50 km`, capped at 200 km; no delivery
   radius is over 50 km) that only returns listings with address delivery (`ListingSearchCriteria.offersAddressDelivery`
   adds `delivery.radiusKm IS NOT NULL`). Each is kept only if `Listing.deliveryEstimateTo(centre)` is present, i.e. the
   searched point is within the host's radius of the car's exact spot.
3. **Cars handed over at an airport in the area**, as in v2.

Every match carries the car's own distance, the nearest airport in the area it is handed over at (or none), and the
`DeliveryEstimate` to the centre (or none). A car found in more than one way is listed once.

- **Order:** by reach, how far the renter goes to get the car (`ListingMatch.reachKm`): 0 when delivered to them, else
  the nearer of the car and the airport.
- **"Deliver to me"** (`delivery=true`) keeps the matches with an airport or an address delivery.
- **The estimate** (`DeliveryEstimate`, built by `Listing.deliveryEstimateTo` with `DeliveryOffer.feeFor` and
  `chargedKm`) is the same rule Booking quotes: base fee + per-km fee × started kilometres from the car's exact spot.
  It ignores trip length: `freeFromDays` is sent along, and Booking's quote at checkout stays the price.

`ListingSearchResultResponse` gains `delivery: PublicDeliveryEstimateResponse(distanceKm, fee, freeFromDays)`, null when
the host does not deliver to the searched point. `listing` is always the car's own public area (v2 described the
airport as where the car "shows"; that is now the frontend's choice and it keeps the pin at home).

## Frontend (features `listing`, `search`)

- `ListingSearchResult.delivery` → `CarSummary.addressDelivery` (fee, currency, freeFromDays); `airportDelivery` now
  also has the airport's coordinates.
- `useCarSearch` no longer moves a car's pin to the airport. A result stays listed when it is in the map's bounds, is
  delivered to the searched point, or is handed over at an airport inside the bounds, so cars from outside the map stay
  in the list with their pin off screen. `reachKm` drives the "Distance" sort.
- `CarCard` (search variant): photo badges "Delivers to you" and "At SKP", and lines "Delivery here · €46 (free from
  2 days)" and "Skopje International Airport · €5" under the car's own "Skopje · 19.2 km away".

## Checked

On a copy of the local database (one active car in Skopje, delivery radius 26 km, base €10 + €2/km, free from 2 days,
SKP at €5):

| Searched | Result |
|---|---|
| 5 km around Skopje Airport | the car, airport SKP €5 and delivery 20 km €50 |
| 5 km around a point 17 km south of the car | the car, delivery 18 km €46 (Booking's checkout quote for the same point: 18 km, €46) |
| the same with `delivery=true` | the same |
| Veles, 45 km away | nothing |
| Skopje centre | the car, delivery 4 km €18 |
