package com.carsharing.accounts.application.service;

import com.carsharing.accounts.application.dto.HostAccountResponse;
import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import java.util.UUID;

/**
 * Use cases of host accounts: registration and deactivation.
 */
public interface IHostAccountService {

    HostAccountResponse register(RegisterAccountRequest request);

    HostAccountResponse getHost(UUID hostId);

    HostAccountResponse rename(UUID actor, UUID hostId, RenameAccountRequest request);

    HostAccountResponse deactivate(UUID actor, UUID hostId);
}
