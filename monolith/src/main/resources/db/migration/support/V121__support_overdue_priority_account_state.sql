-- Support v5 (docs/support/support-system-v5-overdue-escalation-accounts.md): the reply due time already reported as
-- overdue, whether staff chose the priority (the trip-day rule then leaves it alone), and what the account's owner
-- reported about the requester's account.

ALTER TABLE support.cases
    ADD COLUMN overdue_reported_for    TIMESTAMP(6),
    ADD COLUMN priority_set_by_staff   BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN requester_account_state VARCHAR(20)
        CONSTRAINT cases_requester_account_state_check CHECK (requester_account_state IN ('SUSPENDED', 'CLOSED'));

ALTER TABLE support.cases_aud
    ADD COLUMN overdue_reported_for    TIMESTAMP(6),
    ADD COLUMN priority_set_by_staff   BOOLEAN,
    ADD COLUMN requester_account_state VARCHAR(20);

-- The late-reply check uses cases_status_due_idx (V120).
