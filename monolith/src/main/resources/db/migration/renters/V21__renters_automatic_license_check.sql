-- Driver's licenses are checked automatically by an ID verification provider (booking plan v4/v5): renters no longer
-- type their license and no staff member verifies it. The renter's latest check at the provider is kept here.
-- Licenses submitted before (license_verified = false) stay as history; the renter checks again to book.
ALTER TABLE renters.renter_accounts
    ADD COLUMN license_check_id         VARCHAR(100),
    ADD COLUMN license_check_status     VARCHAR(20),
    ADD COLUMN license_check_retry_hint VARCHAR(500),
    ADD COLUMN license_check_started_at TIMESTAMP(6),
    ADD COLUMN license_check_decided_at TIMESTAMP(6);

ALTER TABLE renters.renter_accounts_aud
    ADD COLUMN license_check_id         VARCHAR(100),
    ADD COLUMN license_check_status     VARCHAR(20),
    ADD COLUMN license_check_retry_hint VARCHAR(500),
    ADD COLUMN license_check_started_at TIMESTAMP(6),
    ADD COLUMN license_check_decided_at TIMESTAMP(6);
