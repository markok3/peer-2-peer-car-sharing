-- Support v6: staff suspend or terminate a host account with a statement of reasons (EU DSA Article 17) that the host
-- may appeal until restriction_appeal_until; reinstating returns to status_before_restriction (ONBOARDING or ACTIVE).
-- Status TERMINATED is new (status is VARCHAR(20), no constraint).
ALTER TABLE hosts.host_accounts
    ADD COLUMN restriction_kind          VARCHAR(20),
    ADD COLUMN restriction_reason        VARCHAR(30),
    ADD COLUMN restriction_statement     VARCHAR(2000),
    ADD COLUMN restriction_decided_by    UUID,
    ADD COLUMN restriction_decided_at    TIMESTAMP(6),
    ADD COLUMN restriction_appeal_until  TIMESTAMP(6),
    ADD COLUMN status_before_restriction VARCHAR(20);

ALTER TABLE hosts.host_accounts_aud
    ADD COLUMN restriction_kind          VARCHAR(20),
    ADD COLUMN restriction_reason        VARCHAR(30),
    ADD COLUMN restriction_statement     VARCHAR(2000),
    ADD COLUMN restriction_decided_by    UUID,
    ADD COLUMN restriction_decided_at    TIMESTAMP(6),
    ADD COLUMN restriction_appeal_until  TIMESTAMP(6),
    ADD COLUMN status_before_restriction VARCHAR(20);

-- Accounts suspended before v6 go back to ACTIVE when reinstated.
UPDATE hosts.host_accounts SET status_before_restriction = 'ACTIVE' WHERE status = 'SUSPENDED';

-- Staff searches accounts by name and email.
CREATE INDEX host_accounts_email_lower_idx ON hosts.host_accounts (lower(email));
