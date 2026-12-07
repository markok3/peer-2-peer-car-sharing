package com.carsharing.support.domain.enums;

/**
 * What Support last heard about the requester's account from its owner (Renters or Hosts). {@code null} on a case:
 * nothing reported, the account is usable. Suspended accounts may be reinstated by their owner, but no event says so
 * yet, so the state stays until then.
 */
public enum RequesterAccountState {
    SUSPENDED,
    CLOSED
}
