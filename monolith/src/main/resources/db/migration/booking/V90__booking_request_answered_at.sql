-- Host dashboard v1 (docs/host-portal/host-dashboard-v1-research-and-plan.md): when the host answered a request
-- (accepted it or declined it themselves), for the host's response time on the Performance tab. NULL for instant
-- bookings, unanswered requests, requests declined because the dates were taken, and answers given before V90.
ALTER TABLE booking.bookings
    ADD COLUMN answered_at TIMESTAMP(6);

ALTER TABLE booking.bookings_aud
    ADD COLUMN answered_at TIMESTAMP(6);
