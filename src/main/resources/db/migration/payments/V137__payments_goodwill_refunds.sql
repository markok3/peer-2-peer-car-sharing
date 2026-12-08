-- Support v6, slice 2: our support team gives money back as a gesture (refund reason GOODWILL), borne by the platform.
-- A goodwill refund keeps who gave it, why and the support case it belongs to (other refunds leave them NULL).
ALTER TABLE payments.refunds
    ADD COLUMN requested_by UUID,
    ADD COLUMN note         VARCHAR(500),
    ADD COLUMN case_id      UUID,
    ADD CONSTRAINT refunds_goodwill_check CHECK (reason <> 'GOODWILL' OR (requested_by IS NOT NULL AND note IS NOT NULL));

ALTER TABLE payments.refunds_aud
    ADD COLUMN requested_by UUID,
    ADD COLUMN note         VARCHAR(500),
    ADD COLUMN case_id      UUID;
