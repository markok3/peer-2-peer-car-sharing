package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.service.IReviewerNameService;
import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.model.ReviewerName;
import com.carsharing.reviews.domain.model.ReviewerNameId;
import com.carsharing.reviews.domain.repository.ReviewerNameRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the local name copies (see {@link IReviewerNameService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class ReviewerNameServiceImpl implements IReviewerNameService {

    private final ReviewerNameRepository names;

    @Override
    public void nameChanged(Party party, UUID accountId, String firstName, String lastName, Instant changedAt) {
        ReviewerName name = names.findById(ReviewerNameId.of(party, accountId))
                .map(known -> {
                    known.changed(firstName, lastName, changedAt);
                    return known;
                })
                .orElseGet(() -> ReviewerName.copied(party, accountId, firstName, lastName, changedAt));
        names.save(name);
    }
}
