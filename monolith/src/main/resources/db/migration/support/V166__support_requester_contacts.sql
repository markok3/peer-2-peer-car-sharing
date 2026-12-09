-- Migration step 0b (docs/architecture/migration-step-0b-contact-copies-v1.md): Support keeps each requester's name
-- and email next to its standing, from RenterContactDetailsChanged and HostContactDetailsChanged, instead of asking
-- Renters and Hosts. contact_changed_at is the contact's own "later wins" clock (changed_at stays the standing's).
ALTER TABLE support.requester_standings
    ADD COLUMN first_name         VARCHAR(100),
    ADD COLUMN last_name          VARCHAR(100),
    ADD COLUMN email              VARCHAR(320),
    ADD COLUMN contact_changed_at TIMESTAMP(6);

ALTER TABLE support.requester_standings_aud
    ADD COLUMN first_name         VARCHAR(100),
    ADD COLUMN last_name          VARCHAR(100),
    ADD COLUMN email              VARCHAR(320),
    ADD COLUMN contact_changed_at TIMESTAMP(6);
