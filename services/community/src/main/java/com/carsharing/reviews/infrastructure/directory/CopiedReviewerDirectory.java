package com.carsharing.reviews.infrastructure.directory;

import com.carsharing.reviews.application.port.IReviewerDirectory;
import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.model.ReviewerName;
import com.carsharing.reviews.domain.model.ReviewerNameId;
import com.carsharing.reviews.domain.repository.ReviewerNameRepository;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IReviewerDirectory} from this module's own copy of renters' and hosts' names ({@link ReviewerName}, filled from the
 * owners' snapshot events, migration step 0b) and turns it into what a review shows: "Ana P." for a renter, the first
 * name for a host. Last names never leave it. Reviews no longer asks Renters or Hosts.
 */
@Component("reviewsReviewerDirectory")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedReviewerDirectory implements IReviewerDirectory {

    private final ReviewerNameRepository names;

    @Override
    public Optional<String> renterName(UUID renterId) {
        return names.findById(ReviewerNameId.of(Party.RENTER, renterId)).flatMap(name -> {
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
        return names.findById(ReviewerNameId.of(Party.HOST, hostId))
                .map(ReviewerName::getFirstName)
                .filter(name -> !isBlank(name))
                .map(String::strip);
    }

    private static boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
