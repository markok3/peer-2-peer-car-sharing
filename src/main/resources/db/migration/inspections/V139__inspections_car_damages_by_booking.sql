-- Support v6, slice 3: Damage claims asks for the damage reported in one trip (open host service TripDamages).
CREATE INDEX car_damages_booking_idx ON inspections.car_damages (booking_id);
