package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.UUID;

/**
 * Staff-only cases the system opens from other modules' events (used by listeners only). Idempotent: an event opens
 * at most one case.
 */
public interface IInternalCaseService {

    void openForEvent(UUID sourceEventId, RequesterKind kind, UUID accountId, CaseTopic topic, String subject,
                      UUID bookingId, String description);
}
