-- Renter accounts leave the old accounts module for their own module and schema.
-- The table moves with its rows; its Envers history (audit.renter_accounts_aud) keeps its name.
-- From now on a renter's id is the Keycloak user id (sub) of the realm "renters". Rows created before Keycloak
-- keep their old random ids, so nobody can log in as them; they stay as history (no hard deletes).
CREATE SCHEMA IF NOT EXISTS renters;

ALTER TABLE accounts.renter_accounts SET SCHEMA renters;

-- Keycloak keeps emails unique per realm and the name/email are copied from it on every login.
ALTER TABLE renters.renter_accounts DROP CONSTRAINT renter_accounts_email_key;

-- Statuses are now ACTIVE | SUSPENDED (by staff) | CLOSED (by the renter); the old DEACTIVATED meant closed.
UPDATE renters.renter_accounts SET status = 'CLOSED' WHERE status = 'DEACTIVATED';
UPDATE audit.renter_accounts_aud SET status = 'CLOSED' WHERE status = 'DEACTIVATED';
