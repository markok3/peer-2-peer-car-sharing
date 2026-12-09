package com.carsharing.support.infrastructure.directory;

import com.carsharing.support.application.port.IRequesterDirectory;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.RequesterStanding;
import com.carsharing.support.domain.model.StandingId;
import com.carsharing.support.domain.repository.RequesterStandingRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IRequesterDirectory} from Support's own copy of each account ({@link RequesterStanding}: standing,
 * name and email, filled from the owners' events, migration step 0b). Support no longer asks Renters or Hosts.
 */
@Component("supportRequesterDirectory")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedRequesterDirectory implements IRequesterDirectory {

    private final RequesterStandingRepository standings;

    @Override
    public Optional<String> nameOf(RequesterKind kind, UUID accountId) {
        return standings.findById(StandingId.of(kind, accountId)).flatMap(RequesterStanding::displayName);
    }
}
