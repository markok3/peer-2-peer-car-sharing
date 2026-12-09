package com.carsharing.shared.infrastructure.audit;

import com.carsharing.shared.audit.StaffAction;
import com.carsharing.shared.audit.StaffActionRepository;
import com.carsharing.shared.audit.events.StaffActionRecorded;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * The deployable that keeps the staff audit log (JPA sink) stores the staff actions extracted services send over
 * Kafka (D10). They arrive through the inbound relay, whose inbox drops a record delivered twice; the deployable must
 * read {@code carsharing.audit.staff-actions} ({@code app.events.inbound.topics}) once a service sends there.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.audit.staff-actions.sink", havingValue = "jpa", matchIfMissing = true)
public class StaffActionsFromServices {

    private final StaffActionRepository actions;

    @ApplicationModuleListener
    public void on(StaffActionRecorded recorded) {
        actions.save(StaffAction.recorded(recorded.staffId(), recorded.staffName(), recorded.kind(),
                recorded.action(), recorded.httpMethod(), recorded.route(), recorded.path(), recorded.targetKind(),
                recorded.targetId(), recorded.caseId(), recorded.status(), recorded.details(), recorded.clientIp(),
                recorded.occurredAt()));
    }
}
