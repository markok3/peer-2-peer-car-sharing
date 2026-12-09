-- Damage claims v2 (docs/claims/damage-claims-v2-resolution-centre-and-payment.md, section 3): every damage claim is
-- followed by one staff-only case, and each line the claim's events add keeps the event's id so a redelivered event
-- adds nothing.

ALTER TABLE support.cases
    ADD COLUMN claim_id UUID;

ALTER TABLE support.cases_aud
    ADD COLUMN claim_id UUID;

CREATE UNIQUE INDEX cases_claim_unique ON support.cases (claim_id) WHERE claim_id IS NOT NULL;

ALTER TABLE support.case_entries
    ADD COLUMN source_event_id UUID;

ALTER TABLE support.case_entries_aud
    ADD COLUMN source_event_id UUID;

CREATE UNIQUE INDEX case_entries_source_event_unique ON support.case_entries (source_event_id)
    WHERE source_event_id IS NOT NULL;
