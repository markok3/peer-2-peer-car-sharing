-- Ending a trip early v1 (docs/booking/early-return-v1-research-and-plan.md): the host may give back part of the
-- unused days' price once per trip payment, like a cancellation refund.
CREATE UNIQUE INDEX refunds_one_early_return_uq ON payments.refunds (trip_payment_id)
    WHERE reason = 'EARLY_RETURN' AND deleted = FALSE;
