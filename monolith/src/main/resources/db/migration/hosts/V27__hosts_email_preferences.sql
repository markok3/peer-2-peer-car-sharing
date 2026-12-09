-- Settings: which optional emails a host wants. Account and security emails are always sent.
ALTER TABLE hosts.host_accounts
    ADD COLUMN email_trip_updates    BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN email_tips_and_offers BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE hosts.host_accounts_aud
    ADD COLUMN email_trip_updates    BOOLEAN,
    ADD COLUMN email_tips_and_offers BOOLEAN;
