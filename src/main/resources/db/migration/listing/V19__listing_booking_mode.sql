-- How renters book a car (booking plan v5): INSTANT (confirmed at once) or REQUEST (the host accepts or declines).
-- Part of the availability step, so it is NULL while that step is not done; existing listings are booked instantly.
ALTER TABLE listing.listings ADD COLUMN booking_mode VARCHAR(20);
UPDATE listing.listings SET booking_mode = 'INSTANT' WHERE advance_notice IS NOT NULL;

ALTER TABLE listing.listings_aud ADD COLUMN booking_mode VARCHAR(20);
UPDATE listing.listings_aud SET booking_mode = 'INSTANT' WHERE advance_notice IS NOT NULL;
