-- Delivery v1 (docs/booking/delivery-v1-research-and-plan.md): an inspection knows whether the host delivered the
-- car (ADDRESS or AIRPORT, from Booking), and the check-out of a delivered trip keeps where the renter left the car.
-- Its photo is a photo with slot PARKING in the photos JSON. NULL: not delivered (every inspection from before).
ALTER TABLE inspections.trip_inspections
    ADD COLUMN trip_delivery     VARCHAR(10),
    ADD COLUMN parking_latitude  DOUBLE PRECISION,
    ADD COLUMN parking_longitude DOUBLE PRECISION,
    ADD COLUMN parking_note      VARCHAR(500);

ALTER TABLE inspections.trip_inspections_aud
    ADD COLUMN trip_delivery     VARCHAR(10),
    ADD COLUMN parking_latitude  DOUBLE PRECISION,
    ADD COLUMN parking_longitude DOUBLE PRECISION,
    ADD COLUMN parking_note      VARCHAR(500);
