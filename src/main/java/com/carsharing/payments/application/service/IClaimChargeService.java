package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.application.dto.PayClaimRequest;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Renters pay what they owe for damage claims (claims v2). */
public interface IClaimChargeService {

    /**
     * Claims said the renter owes {@code amount} for the claim (listeners only), of which the trip's security deposit
     * paid {@code depositMinor} (security deposit v1). Idempotent by the claim.
     */
    void claimOwed(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName, BigDecimal amount,
                   String currency, long depositMinor);

    List<ClaimChargeResponse> listMine(UUID actor);

    ClaimChargeResponse mine(UUID actor, UUID claimId);

    /** Charges the renter's saved card; may answer {@code ACTION_REQUIRED} with a client token for 3-D Secure. */
    ClaimChargeResponse pay(UUID actor, UUID claimId, PayClaimRequest request);

    /** After 3-D Secure: reads the charge back from the provider. */
    ClaimChargeResponse confirm(UUID actor, UUID claimId);

    /**
     * A webhook about a charge request at the provider: updates the claim charge it belongs to.
     *
     * @return whether a claim charge has it
     */
    boolean refreshFromProvider(String intentReference);

    /** How the claims stand (for Claims' port), by claim id; claims nobody owes anything for are left out. */
    Map<UUID, ClaimChargeResponse> chargesOf(Collection<UUID> claimIds);

    /** Claims v3: the claims still to be paid, for the collection job. */
    List<UUID> unpaidClaimIds();

    /** Claims v3: takes the collection steps due for this claim now (reminder, overdue, automatic charge, ...). */
    void collect(UUID claimId);
}
