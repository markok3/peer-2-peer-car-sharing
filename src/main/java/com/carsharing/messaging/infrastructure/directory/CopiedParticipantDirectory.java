package com.carsharing.messaging.infrastructure.directory;

import com.carsharing.messaging.application.port.IParticipantDirectory;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.ParticipantName;
import com.carsharing.messaging.domain.model.ParticipantNameId;
import com.carsharing.messaging.domain.repository.ParticipantNameRepository;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IParticipantDirectory} from Messaging's own copy of renters' and hosts' names
 * ({@link ParticipantName}, filled from the owners' snapshot events, migration step 0b) and turns it into what the
 * chat shows ("Ana P."). Messaging no longer asks Renters or Hosts.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedParticipantDirectory implements IParticipantDirectory {

    private final ParticipantNameRepository names;

    @Override
    public Optional<String> renterName(UUID renterId) {
        return nameOf(ParticipantRole.RENTER, renterId);
    }

    @Override
    public Optional<String> hostName(UUID hostId) {
        return nameOf(ParticipantRole.HOST, hostId);
    }

    private Optional<String> nameOf(ParticipantRole role, UUID accountId) {
        return names.findById(ParticipantNameId.of(role, accountId))
                .flatMap(name -> displayName(name.getFirstName(), name.getLastName()));
    }

    /** "Ana P.": the first name and the last name's initial, as peer-to-peer marketplaces show people. */
    private static Optional<String> displayName(String firstName, String lastName) {
        if (Objects.isNull(firstName) || firstName.isBlank()) {
            return Optional.empty();
        }
        String initial = Objects.isNull(lastName) || lastName.isBlank()
                ? ""
                : " " + lastName.strip().substring(0, 1).toUpperCase() + ".";
        return Optional.of(firstName.strip() + initial);
    }
}
