package com.carsharing.shared.infrastructure.audit;

import com.carsharing.shared.audit.IStaffActionSink;
import com.carsharing.shared.audit.RecordedStaffAction;
import com.carsharing.shared.audit.events.StaffActionRecorded;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * An extracted service hands its staff actions to the deployable that keeps the log: {@link StaffActionRecorded},
 * stored in the event publication registry in its own transaction and sent to {@code carsharing.audit.staff-actions}
 * from there (resent until Kafka takes it).
 */
@Component
@ConditionalOnProperty(name = "app.audit.staff-actions.sink", havingValue = "kafka")
public class OutboxStaffActionSink implements IStaffActionSink {

    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate transaction;

    public OutboxStaffActionSink(ApplicationEventPublisher publisher, PlatformTransactionManager transactionManager) {
        this.publisher = publisher;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public void record(RecordedStaffAction action) {
        transaction.executeWithoutResult(status -> publisher.publishEvent(StaffActionRecorded.of(action)));
    }
}
