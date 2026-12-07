# Delivery v2: airport handover (after v1)

v1 (`delivery-v1-research-and-plan.md`) brings the car to an address within a radius of the car. Marko asked to also
let hosts offer the car at an airport ("but where should the default location show for the car then?"). This
iteration adds named airport spots, which v1 had left for later, and was built together with v1 in one branch.

## 1. Where the car shows

- The car's **home pin stays its location**: the map, search distance and the car page's approximate circle are the
  host's own spot, as before. An airport is an extra handover place, not a second home (Turo: "airports are separate
  locations with their own rules and fees").
- The car page lists the airports with their fee and handover; checkout offers each airport next to pick-up and
  address delivery.
- **Searching for an airport** also shows cars from elsewhere that are handed over there. Their pin sits at the
  airport, their place reads as the airport and the card says "Airport delivery · €25". Cars whose home is in view
  show the airport badge too when the host hands over at an airport in view.

## 2. Decisions

1. **A fixed list of airports** (`listing.Airport`): Skopje (SKP) and Ohrid (OHD), with the terminal's point. Hosts
   pick from it; nobody types an airport. More airports are a code change.
2. **Per airport the host sets:** a fee (0 or more, in the car's currency), the handover (meet at arrivals, or the
   airport car park with a spot, photo and lockbox) and instructions (up to 500 characters, shown to the renter only
   once the trip is confirmed).
3. **The airport fee is never free by trip length.** It pays for TAV's car park and the host's time, which a longer
   trip doesn't change. Macedonia's airports charge no platform fee for this; hosts should check with TAV whether
   handovers in the car parks are allowed.
4. **No radius for airports.** The host chose the airport, so any trip may be delivered there, wherever the car lives.
5. **Pricing and money as v1:** Booking quotes the airport like an address (`DeliveryPoint` with an airport code), the
   fee is part of the price and the hold, and the same refund rules apply (a cancelled trip gets the fee back).
6. **Return at an airport:** the check-out's "Where did you leave the car?" step needs a photo of the spot at an
   airport (level and space number); at an address the photo is optional.

## 3. Design

### Listing

- `Airport` enum (code, name, city, terminal point), `AirportHandover` (`MEET_AT_ARRIVALS`, `AIRPORT_CAR_PARK`),
  record `AirportDelivery` (airport, fee, handover, instructions) kept as JSONB `listings.airport_deliveries`; the
  codes also go into `listings.delivery_airport_codes` (",SKP,OHD,") so search can filter with `LIKE`.
- `Listing.changeDelivery(DeliveryOffer, List<AirportDelivery>)` replaces v1's offer/stop: one call sets both (each
  airport once, fees in the car's currency, address delivery needs the car's location). An active listing publishes
  `ListingDeliveryChanged` with `DeliveryOptions` (address terms and `AirportDeliveryOption`s); `CarListed` carries
  the same.
- API: `PUT /api/v1/listings/{id}/delivery` with `ChangeDeliveryRequest { address: DeliveryOfferDto | null,
  airports: AirportDeliveryDto[] }`; public `GET /api/v1/listings/airports`; `ListingResponse.delivery` and
  `PublicListingResponse.delivery` (`address` and `airports`, never the car's spot).
- Search: each `ListingSearchResultResponse` has `airport` (the airport in the searched area the car is handed over
  at, with its fee and point, or `null`). The search adds cars from outside the area that hand over at an airport
  inside it (distance measured to the airport). `delivery=true` keeps cars with an airport in the area or whose
  radius reaches the centre.
- Flyway `listing/V112__listing_delivery_offer.sql` holds both the v1 and the airport columns.

### Booking

- `CarCalendar.airportDeliveries` (JSONB, `AirportTerms`) next to v1's `deliveryTerms`.
  `CarCalendar.quoteDelivery(DeliveryPoint, period)`: an airport code is priced from `AirportTerms`, otherwise the
  v1 radius check.
- `Delivery` on the booking has `airportCode`, `handover` and `instructions` too; `BookingResponse.delivery.type` is
  `ADDRESS` or `AIRPORT`; the instructions only once confirmed. `TripSnapshot.delivery` is `ADDRESS`, `AIRPORT` or
  `null`, so Inspections knows when the photo is required.
- The delivery quote takes `airport=SKP` instead of the address and point.
- Flyway `booking/V113__booking_delivery.sql`.

### Payments

- `DeliveryPlaceDto` (airport, or address with its point) on the hold; the hold checks the booking is for the same
  place ("This payment is for another delivery place. Start again."). Flyway `payments/V114__payments_delivery_fee.sql`.

### Inspections

- `PUT /api/v1/trip-inspections/{bookingId}/check-out/parking-spot` (`latitude`, `longitude`, `note`, `imageId`), the
  photo stored as the `PARKING` photo. `TripInspectionResponse.parkingSpotRequired`, `parkingPhotoRequired`,
  `parkingSpot`; `missing` names what is still needed. Flyway `inspections/V115__inspections_parking_spot.sql`.

### Frontend

- Host: `/host/vehicles/[carId]/delivery`: a card for address delivery (switch, radius slider, base fee, per km, free
  from, an example fee) and a card for airports (a switch per airport, fee, handover radio, instructions).
- Car page: a "Delivery" section and a "Delivery available" line in the booking box.
- Search: airport cars pinned at the airport with the "Airport delivery · €X" line; "Deliver to me" asks the backend.
- Checkout: "Where do you want the car?" with pick-up, deliver to an address (suggestions, pin, quote) and one option
  per airport with its fee; the price box adds the delivery line.
- Trip page: "Airport handover and return" or "Delivery and return" with the map, the handover, the host's
  instructions and directions; the price box shows the delivery fee.
- Check-out: step "Where you left it" (pin from the phone's position or starting at the delivery place, note, photo;
  required at airports); the review and the host's trip page show it.

## 4. Later

Stations and other named spots, a different return place, opening hours per airport, and a per-market cap on fees.
