package com.carsharing.notifications.application.port;

import com.carsharing.notifications.domain.model.Recipient;
import com.carsharing.notifications.domain.enums.RecipientKind;
import java.util.Optional;
import java.util.UUID;

/**
 * Where Notifications looks up how to reach an account, at the moment it sends. Nothing is copied or stored.
 * Implemented by an anticorruption layer over the Renters and Hosts modules
 * ({@code infrastructure.directory.AccountModulesRecipientDirectory}); when those become services, a REST client
 * implements it instead and nothing else changes.
 */
public interface IRecipientDirectory {

    /** Empty when the account does not exist. */
    Optional<Recipient> find(RecipientKind kind, UUID accountId);
}
