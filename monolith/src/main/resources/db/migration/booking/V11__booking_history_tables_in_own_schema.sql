-- Booking keeps its own change history: its Envers tables move from the shared audit schema into booking,
-- next to the tables they track, so the module (data and history) can be extracted on its own.
-- The rows move with the tables. audit.revisions (when and who) stays shared, like the event publication registry.

ALTER TABLE audit.bookings_aud SET SCHEMA booking;
ALTER TABLE audit.calendar_reservations_aud SET SCHEMA booking;
ALTER TABLE audit.car_calendars_aud SET SCHEMA booking;
ALTER TABLE audit.renters_aud SET SCHEMA booking;
