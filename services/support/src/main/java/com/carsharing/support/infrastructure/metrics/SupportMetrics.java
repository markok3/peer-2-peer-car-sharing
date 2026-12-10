package com.carsharing.support.infrastructure.metrics;

import com.carsharing.support.events.SupportCaseOpened;
import com.carsharing.support.events.SupportCaseSolved;
import com.carsharing.support.events.SupportReplyOverdue;
import com.carsharing.support.events.SupportReplyPosted;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Business metrics of Support (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.support.cases{event, origin}}: cases opened (requester, staff or system), solved, and replies
 * that came too late (overdue); {@code carsharing.support.replies}: replies posted.
 */
@Component
@RequiredArgsConstructor
class SupportMetrics {

    static final String CASES = "carsharing.support.cases";
    static final String REPLIES = "carsharing.support.replies";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("requester", "staff", "system").forEach(origin -> metrics.start(CASES, "event", "opened", "origin", origin));
        metrics.start(CASES, "event", "solved", "origin", BusinessMetrics.NONE);
        metrics.start(CASES, "event", "overdue", "origin", BusinessMetrics.NONE);
        metrics.start(REPLIES);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SupportCaseOpened event) {
        metrics.count(CASES, "event", "opened", "origin", BusinessMetrics.tag(event.origin()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SupportCaseSolved event) {
        metrics.count(CASES, "event", "solved", "origin", BusinessMetrics.NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SupportReplyOverdue event) {
        metrics.count(CASES, "event", "overdue", "origin", BusinessMetrics.NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SupportReplyPosted event) {
        metrics.count(REPLIES);
    }
}
