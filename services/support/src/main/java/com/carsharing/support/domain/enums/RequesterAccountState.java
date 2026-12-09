package com.carsharing.support.domain.enums;

/**
 * What Support last heard about the requester's account from its owner (Renters or Hosts). {@code null} on a case:
 * nothing reported, or the account was reinstated (support v6).
 */
public enum RequesterAccountState {

    /** Suspended by staff: may still write to support and appeal. */
    SUSPENDED,

    /** Closed by its owner. Final: nobody reads replies any more. */
    CLOSED,

    /** Terminated by staff (support v6): may only appeal, and reads replies to the appeal. */
    TERMINATED
}
