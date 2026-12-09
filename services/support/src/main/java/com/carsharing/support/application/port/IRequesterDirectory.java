package com.carsharing.support.application.port;

import com.carsharing.support.domain.enums.RequesterKind;
import java.util.Optional;
import java.util.UUID;

/**
 * Support's own port to the account modules: the name of a renter or host, for cases staff or the system open for
 * them (a requester who opens a case themselves is named by their login). Implemented by the anticorruption layer
 * {@code infrastructure.directory.AccountModulesRequesterDirectory} over Renters' and Hosts' open host services.
 */
public interface IRequesterDirectory {

    /** The account's full name; empty when there is no such account. */
    Optional<String> nameOf(RequesterKind kind, UUID accountId);
}
