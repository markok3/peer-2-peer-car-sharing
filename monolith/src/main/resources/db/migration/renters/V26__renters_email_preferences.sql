-- Settings: which optional emails a renter wants. Account and security emails are always sent.
ALTER TABLE renters.renter_accounts
    ADD COLUMN email_trip_updates    BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN email_tips_and_offers BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE renters.renter_accounts_aud
    ADD COLUMN email_trip_updates    BOOLEAN,
    ADD COLUMN email_tips_and_offers BOOLEAN;
