# Delivery v1: the host brings the car to the renter (research and plan)

Status: v1, implemented on `feature/delivery` (backend and frontend). Follows
`docs/listing/map-location-v1-research-and-plan.md` (scenarios S5 to S8 there), which stays as it is. Later iterations
go in new files (`delivery-v2-...`).

## 1. Question

Hosts should be able to deliver the car to the renter: within a distance they choose, for a fee they choose (or for
free), all configurable per car. The renter picks the address (autocomplete and a pin), sees the fee before paying,
and the fee must flow correctly through the price, the card payment, the host's earnings and refunds. At the end of a
delivered trip the renter leaves the car where it was delivered and marks where they parked it.

## 2. What others do

| | Turo | Getaround / GoMore |
|---|---|---|
| Where | Earlier a custom radius ("as the crow flies") plus up to 10 points of interest; now zones of map tiles, each with its own fee. Airports are separate locations with their own rules and fees. Home and delivery locations may not be on airport property. ([Offering delivery](https://help.turo.com/en_us/offering-delivery-B1HUH4eVq.md), [Turo Delivered](https://turo.com/us/en/car-rental/united-states/host-hub/resources/turo-host-delivered)) | The host sets a delivery fee or offers it free, possibly only for longer rentals. ([GoMore: car delivery](https://gomore.fi/blog/car-delivery)) |
| Fee | One fee per location that covers both drop-off and pick-up; free, or up to a maximum. Free delivery can start from a minimum trip length (2, 3, 4, 5, 6 days, 1 week, 2 weeks). The host keeps 90% of the fee whatever their plan. ([Vehicle delivery](https://help.turo.com/en_us/vehicle-delivery-hosts-B1HUH4eVq.md)) | Host's own fee, or free. |
| Renter | Searches by their exact address and sees only cars that deliver there; pick-up and return are the same place when booking; a different return place is a change request inside the host's area, at half the fee of each place. ([Selecting pickup and return](https://help.turo.com/en_us/selecting-pickup-and-return-guests-SJRZ4Eg45.md), [Changing pickup or return](https://help.turo.com/en_us/changing-delivery-location-ryKBEVl49.md)) | |
| Return | At airports the guest drops a pin where the car is parked, with a photo. ([Airport pickup location](https://turo.com/blog/news/add-a-pickup-location-for-seamless-airport-trips/)) | |

## 3. Decisions for v1

1. **A radius, not zones.** One circle around the car's pick-up spot (1 to 50 km, straight line), like Turo's
   custom radius. Zones and named spots (airports, stations) are v2.
2. **The fee is configurable three ways, combinable:** a base fee (0 means free), an optional amount per kilometre
   (whole kilometres of straight-line distance, rounded up), and an optional "free for trips of N days or more"
   (2, 3, 5, 7 or 14 days, Turo's steps). Fee = base + per km × ⌈distance⌉, or 0 when the trip is long enough. One
   fee covers delivery and collection at the same address (Turo).
3. **Booking prices delivery**, as it prices the trip: it keeps a copy of the car's delivery terms (from Listing's
   events), quotes it, and stores the delivery (address, pin, distance, fee) on the booking. The price of a booking is
   trip price + delivery fee; the trip price alone is kept for what depends on days (early return).
4. **The payment hold is for the delivered trip.** Payments asks Booking's quote with the delivery point, holds the
   total and keeps the delivery fee and point; Booking places a booking only with a hold for the same delivery point.
5. **Refunds:** a cancelled trip was never delivered, so the delivery fee is always paid back; a renter's late
   cancellation keeps only the first day of the trip price (refund policy v1 already says "everything except the first
   day's price"; the delivery fee is no day's price). An early return's refund is per unused day of the trip price;
   the delivery happened, so its fee stays.
6. **Host earnings:** the delivery fee is part of what was charged, so it goes through the ledger like the rest, with
   the same platform fee (Balances is unchanged). Turo keeps 10% of delivery fees whatever the host's plan; ours is
   the general platform fee, which can be revisited.
7. **Return:** the car is collected at the delivery address. At check-out of a delivered trip the renter marks where
   they left the car (a pin from the phone's position, adjustable, and a note); the host sees it on the trip page.
   Returning somewhere else (a change request with a blended fee) is v2.
8. **Privacy:** the radius check uses the exact spot on the server; the browser only gets "deliverable or not", the
   distance in whole kilometres and the fee, never the spot. Whole kilometres and the 600 m public area keep the spot
   from being pinned down by repeated quotes.

## 4. Design

### Listing (owns the offer)

- Value object `DeliveryOffer` (embedded in `listing.listings`, `NULL` when the car is not delivered):
  `radiusKm` 1 to 50, `baseFee` (Money, at least 0), `feePerKm` (Money, at least 0, `NULL` for none),
  `freeFromDays` (2, 3, 5, 7, 14 or `NULL`). Same currency as the daily price. `covers(distanceKm)`.
- `Listing.offerDelivery(offer)` / `stopDelivery()`, owner only; an active listing publishes
  `ListingDeliveryChanged` (radius, fees, free-from days, or "not offered"). `CarListed` carries the same, so a car
  that is listed again opens its calendar with them.
- API: `PUT /api/v1/listings/{id}/delivery` (`DeliveryOfferDto`, or `{"offered": false}`); `ListingResponse.delivery`;
  public `PublicListingResponse.delivery` (radius and fees, no spot).
- Search: `ListingSearchRequest.delivery=true` ("Deliver to me") keeps cars whose radius reaches the searched centre.
- Flyway `listing/V112__listing_delivery_offer.sql`.

### Booking (prices it, keeps it)

- `CarCalendar.deliveryTerms` (`DeliveryTerms`: radius, base fee, per km, free-from days; `NULL` = no delivery), from
  `CarListed` and `ListingDeliveryChanged`. `CarCalendar.quoteDelivery(point, period)` checks the car delivers and the
  point is inside the radius (from the pick-up pin Booking already copies), and returns a `Delivery`.
- Value object `Delivery` (embedded in `booking.bookings`): `address`, `latitude`, `longitude`, `distanceKm`, `fee`.
  `Booking.tripPrice()` = total − delivery fee; `pricePerChargedDay()` uses the trip price.
- `CreateBookingRequest.delivery` (`DeliveryAddressDto`: address, latitude, longitude); the booking is placed with
  the quoted delivery and the hold must be for the same point and cover the total.
- `TripQuotes.quote(..., deliveryPoint)` returns the trip price, the delivery fee and the total;
  `TripSnapshot.delivered` tells Inspections. `BookingResponse.delivery` (address, pin, distance, fee) for both sides;
  for a delivered trip the pick-up spot is the delivery address.
- Public `GET /api/v1/car-calendars/{listingId}/delivery-quote?latitude&longitude&startDate&endDate`:
  `{deliverable, reason, distanceKm, fee, currency, freeFromDays}`.
- Flyway `booking/V113__booking_delivery.sql`.

### Payments

- `TripAuthorizationRequest.delivery` (address and point); the hold is quoted with it. `TripPayment` keeps
  `deliveryFee` (minor units) and the delivery point; `PaymentAuthorization` passes them to Booking.
- `RefundPolicy.refundFor(..., deliveryFee, ...)`: the late-cancellation deduction is the first day of the trip price,
  `(charged − deliveryFee) / days`. With no delivery it is the same as before.
- Flyway `payments/V114__payments_delivery_fee.sql`.

### Inspections

- Value object `ParkingSpot` (latitude, longitude, note) on a check-out `TripInspection`;
  `TripInspection.markParkingSpot`; completing the check-out of a delivered trip needs it.
  `PUT /api/v1/trip-inspections/{id}/parking-spot`. Flyway `inspections/V115__inspections_parking_spot.sql`.

### Frontend

- Host: `/host/vehicles/[carId]/delivery` (`DeliverySettings`, RHF + zod: switch, radius, base fee, per km, free
  from), linked from My cars and the car's menu.
- Car page booking box: "Delivery up to 15 km, from €10" (and "free for trips of 7 days or more").
- Checkout: "Pick-up" / "Delivery" (`RadioGroup`); delivery = `PlaceAutocomplete` (addresses) + `LocationPinPicker`,
  then the quote (`DeliveryQuote`); the summary adds a "Delivery" line and the total; paying and booking send the
  delivery.
- Search: the existing "Deliver to me" filter sends `delivery=true`.
- Trip page: delivered trips show "Delivery to" with the address, map and fee in the price box; the host gets
  directions to the address. Check-out of a delivered trip has a "Where did you leave the car?" step
  (`LocationPinPicker` starting at the phone's position, note); the trip page shows it to the host.

## 5. v2

Airports were built next, as `delivery-v2-airport-handover.md`. Still open: zones (map tiles with their own fee),
other named delivery spots (stations) with their own fees and rules,
a different return place (change request, blended fee), delivery time windows, a delivery-only share for the host
(Turo's 90%), and a maximum fee per market.
