package com.carsharing.support.domain.model;

import com.carsharing.support.domain.enums.RequesterKind;
import java.util.UUID;

/**
 * A car as Listing reports it now (not persisted; Support's translation of Listing's open host service, support v6).
 * Decides whose car it is.
 *
 * @param status Listing's status, for example {@code ACTIVE} or {@code REMOVED}
 */
public record ListedCar(UUID listingId, String carName, UUID hostId, String status) {

    /** The requester is the host who lists this car. */
    public boolean isListedBy(Requester requester) {
        return requester.kind() == RequesterKind.HOST && requester.accountId().equals(hostId);
    }
}
