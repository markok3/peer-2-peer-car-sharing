-- Map location v1, local development only (not a Flyway migration: no migration reads another module's schema).
-- Copies the pick-up pin and instructions once from Listing's table into Booking's calendars, then onto bookings
-- whose pick-up address is still the calendar's. Without it, they arrive the next time a car's summary changes.
-- Run: docker exec -i <postgres container> psql -U <user> -d <db> < scripts/backfill-pickup-points.sql
UPDATE booking.car_calendars c
SET pickup_latitude     = l.latitude,
    pickup_longitude    = l.longitude,
    pickup_instructions = l.pickup_instructions
FROM listing.listings l
WHERE l.id = c.listing_id
  AND l.latitude IS NOT NULL
  AND c.pickup_latitude IS NULL;

UPDATE booking.bookings b
SET car_pickup_latitude     = c.pickup_latitude,
    car_pickup_longitude    = c.pickup_longitude,
    car_pickup_instructions = c.pickup_instructions
FROM booking.car_calendars c
WHERE c.listing_id = b.listing_id
  AND b.car_pickup_latitude IS NULL
  AND c.pickup_latitude IS NOT NULL
  AND b.car_pickup_address IS NOT DISTINCT FROM c.pickup_address;
