-- Settings: a renter changes their email in the app. The new address waits here until the renter confirms it with the
-- link sent to it; only the SHA-256 hash of the link's token is stored. All three are NULL when nothing is pending.
ALTER TABLE renters.renter_accounts
    ADD COLUMN pending_email            VARCHAR(254),
    ADD COLUMN pending_email_token_hash VARCHAR(64),
    ADD COLUMN pending_email_expires_at TIMESTAMP(6);

ALTER TABLE renters.renter_accounts_aud
    ADD COLUMN pending_email            VARCHAR(254),
    ADD COLUMN pending_email_token_hash VARCHAR(64),
    ADD COLUMN pending_email_expires_at TIMESTAMP(6);
