-- Settings: which optional text messages (SMS) a host wants on their verified mobile number. Codes are always sent.
-- Notifications / SMS migrations use versions V60-V69 (spring.flyway.out-of-order: true, parallel branches).
ALTER TABLE hosts.host_accounts
    ADD COLUMN sms_trip_updates BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE hosts.host_accounts_aud
    ADD COLUMN sms_trip_updates BOOLEAN;
