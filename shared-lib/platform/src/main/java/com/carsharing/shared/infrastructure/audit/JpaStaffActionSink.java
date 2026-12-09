package com.carsharing.shared.infrastructure.audit;

import com.carsharing.shared.audit.IStaffActionSink;
import com.carsharing.shared.audit.RecordedStaffAction;
import com.carsharing.shared.audit.StaffAction;
import com.carsharing.shared.audit.StaffActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** The deployable keeps the staff audit log itself, in {@code audit.staff_actions} (the monolith). */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.audit.staff-actions.sink", havingValue = "jpa", matchIfMissing = true)
public class JpaStaffActionSink implements IStaffActionSink {

    private final StaffActionRepository actions;

    @Override
    public void record(RecordedStaffAction action) {
        actions.save(StaffAction.recorded(action.staffId(), action.staffName(), action.kind(), action.action(),
                action.httpMethod(), action.route(), action.path(), action.targetKind(), action.targetId(),
                action.caseId(), action.status(), action.details(), action.clientIp(), action.occurredAt()));
    }
}
