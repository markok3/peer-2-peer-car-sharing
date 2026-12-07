package com.carsharing.messaging.infrastructure.realtime;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import java.security.Principal;
import java.util.Locale;
import java.util.UUID;

/**
 * Who a WebSocket session belongs to, set when its ticket is redeemed at CONNECT. Its name is
 * {@code <role>:<account id>} ({@code renter:6f1c...}, the same name auditing uses), which is the user Spring's
 * {@code /user/queue/...} destinations resolve.
 */
public record RealtimePrincipal(ParticipantRole role, UUID accountId) implements Principal {

    public static String nameOf(ParticipantRole role, UUID accountId) {
        return role.name().toLowerCase(Locale.ROOT) + ":" + accountId;
    }

    @Override
    public String getName() {
        return nameOf(role, accountId);
    }
}
