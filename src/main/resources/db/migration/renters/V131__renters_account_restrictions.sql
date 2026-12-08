-- Support v6: staff suspend or terminate a renter account with a statement of reasons (EU DSA Article 17) that the
-- renter may appeal until restriction_appeal_until. Status TERMINATED is new (status is VARCHAR(20), no constraint).
ALTER TABLE renters.renter_accounts
    ADD COLUMN restriction_kind         VARCHAR(20),
    ADD COLUMN restriction_reason       VARCHAR(30),
    ADD COLUMN restriction_statement    VARCHAR(2000),
    ADD COLUMN restriction_decided_by   UUID,
    ADD COLUMN restriction_decided_at   TIMESTAMP(6),
    ADD COLUMN restriction_appeal_until TIMESTAMP(6);

ALTER TABLE renters.renter_accounts_aud
    ADD COLUMN restriction_kind         VARCHAR(20),
    ADD COLUMN restriction_reason       VARCHAR(30),
    ADD COLUMN restriction_statement    VARCHAR(2000),
    ADD COLUMN restriction_decided_by   UUID,
    ADD COLUMN restriction_decided_at   TIMESTAMP(6),
    ADD COLUMN restriction_appeal_until TIMESTAMP(6);

-- Staff searches accounts by name and email.
CREATE INDEX renter_accounts_email_lower_idx ON renters.renter_accounts (lower(email));
