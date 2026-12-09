package com.carsharing.claims.infrastructure.directory;

import com.carsharing.claims.application.port.IPartyDirectory;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.domain.model.PartyName;
import com.carsharing.claims.domain.model.PartyNameId;
import com.carsharing.claims.domain.repository.PartyNameRepository;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IPartyDirectory} from this module's own copy of renters' and hosts' names ({@link PartyName}, filled from the
 * owners' snapshot events, migration step 0b) and turns it into what a claim shows: "Ana P." for a renter, the first
 * name for a host. Last names never leave it. Damage claims no longer asks Renters or Hosts.
 */
@Component("claimsPartyDirectory")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedPartyDirectory implements IPartyDirectory {

    private final PartyNameRepository names;

    @Override
    public Optional<String> renterName(UUID renterId) {
        return names.findById(PartyNameId.of(Party.RENTER, renterId)).flatMap(name -> {
            if (isBlank(name.getFirstName())) {
                return Optional.empty();
            }
            String initial = isBlank(name.getLastName())
                    ? ""
                    : " " + name.getLastName().strip().substring(0, 1).toUpperCase() + ".";
            return Optional.of(name.getFirstName().strip() + initial);
        });
    }

    @Override
    public Optional<String> hostName(UUID hostId) {
        return names.findById(PartyNameId.of(Party.HOST, hostId))
                .map(PartyName::getFirstName)
                .filter(name -> !isBlank(name))
                .map(String::strip);
    }

    private static boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
