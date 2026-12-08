package com.carsharing.shared.infrastructure.audit;

import static com.carsharing.shared.audit.StaffActionSpecifications.aboutTarget;
import static com.carsharing.shared.audit.StaffActionSpecifications.before;
import static com.carsharing.shared.audit.StaffActionSpecifications.byStaff;
import static com.carsharing.shared.audit.StaffActionSpecifications.fromCase;
import static com.carsharing.shared.audit.StaffActionSpecifications.notBefore;
import static com.carsharing.shared.audit.StaffActionSpecifications.ofKind;
import static com.carsharing.shared.audit.StaffActionSpecifications.ofTargetKind;

import com.carsharing.shared.audit.IStaffAuditLog;
import com.carsharing.shared.audit.StaffAction;
import com.carsharing.shared.audit.StaffActionPageResponse;
import com.carsharing.shared.audit.StaffActionRepository;
import com.carsharing.shared.audit.StaffActionResponse;
import com.carsharing.shared.audit.StaffActionSearch;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StaffAuditLogImpl implements IStaffAuditLog {

    private static final int MAX_PAGE_SIZE = 100;

    private final StaffActionRepository actions;

    @Override
    public StaffActionPageResponse search(StaffActionSearch search, int page, int size) {
        int pageSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Specification<StaffAction> filter = Specification.allOf(byStaff(search.staffId()),
                ofTargetKind(search.targetKind()), aboutTarget(search.targetId()), fromCase(search.caseId()),
                ofKind(search.kind()), notBefore(search.from()), before(search.to()));
        Page<StaffAction> found = actions.findAll(filter,
                PageRequest.of(Math.max(page, 0), pageSize, Sort.by(Sort.Direction.DESC, "occurredAt")));
        return new StaffActionPageResponse(found.map(StaffActionResponse::of).getContent(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }
}
