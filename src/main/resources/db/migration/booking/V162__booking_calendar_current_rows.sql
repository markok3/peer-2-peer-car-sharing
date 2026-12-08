-- Context map decisions v1 (review v3, D5): a car's calendar loads only reservations that have not ended and blocks
-- of the last 25 months (CarCalendar, @SQLRestriction on its collections). Past rows stay; these indexes keep the
-- bounded load cheap however many trips a car has had.
CREATE INDEX calendar_reservations_listing_end_idx ON booking.calendar_reservations (listing_id, end_date);
CREATE INDEX calendar_blocks_listing_end_idx ON booking.calendar_blocks (listing_id, end_date);
