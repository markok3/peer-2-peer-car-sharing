-- Extra mileage v1 (docs/payments/extra-mileage-v1-charge-and-dispute.md): Booking keeps each car's mileage terms
-- (from Listing's events), each booking copies them when placed, and a completed trip keeps what the odometer read at
-- pick-up and return, the kilometres driven over the allowance and their charge.
ALTER TABLE booking.car_calendars
    ADD COLUMN mileage_daily_limit_km           integer,
    ADD COLUMN mileage_extra_km_fee_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_km_fee_currency    character varying(3);

ALTER TABLE booking.car_calendars_aud
    ADD COLUMN mileage_daily_limit_km           integer,
    ADD COLUMN mileage_extra_km_fee_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_km_fee_currency    character varying(3);

ALTER TABLE booking.bookings
    ADD COLUMN mileage_daily_limit_km           integer,
    ADD COLUMN mileage_extra_km_fee_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_km_fee_currency    character varying(3),
    ADD COLUMN mileage_pick_up_odometer_km      integer,
    ADD COLUMN mileage_return_odometer_km       integer,
    ADD COLUMN mileage_driven_km                integer,
    ADD COLUMN mileage_included_km              integer,
    ADD COLUMN mileage_extra_km                 integer,
    ADD COLUMN mileage_extra_charge_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_charge_currency    character varying(3);

ALTER TABLE booking.bookings_aud
    ADD COLUMN mileage_daily_limit_km           integer,
    ADD COLUMN mileage_extra_km_fee_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_km_fee_currency    character varying(3),
    ADD COLUMN mileage_pick_up_odometer_km      integer,
    ADD COLUMN mileage_return_odometer_km       integer,
    ADD COLUMN mileage_driven_km                integer,
    ADD COLUMN mileage_included_km              integer,
    ADD COLUMN mileage_extra_km                 integer,
    ADD COLUMN mileage_extra_charge_amount      numeric(10, 2),
    ADD COLUMN mileage_extra_charge_currency    character varying(3);
