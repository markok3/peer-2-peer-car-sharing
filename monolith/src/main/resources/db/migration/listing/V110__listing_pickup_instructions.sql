-- Map location v1 (docs/listing/map-location-v1-research-and-plan.md): the host's pin is the pick-up spot (the
-- existing latitude/longitude), and the host may add how to find the car there. Shown to renters once a trip is
-- confirmed; existing listings have none.
ALTER TABLE listing.listings
    ADD COLUMN pickup_instructions VARCHAR(500);

ALTER TABLE listing.listings_aud
    ADD COLUMN pickup_instructions VARCHAR(500);
