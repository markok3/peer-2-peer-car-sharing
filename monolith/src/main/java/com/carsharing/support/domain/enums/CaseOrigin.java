package com.carsharing.support.domain.enums;

/** Who opened a case: the requester, an agent for them (after a call), or the system (staff only). */
public enum CaseOrigin {
    REQUESTER,
    STAFF,
    SYSTEM
}
