package com.carsharing.shared.api;

import com.carsharing.shared.audit.IStaffAuditLog;
import com.carsharing.shared.audit.StaffActionPageResponse;
import com.carsharing.shared.audit.StaffActionSearch;
import com.carsharing.shared.audit.enums.StaffActionKind;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The staff audit log (support v6). Supervisors only ({@code SecurityConfig}). */
@RestController
@RequestMapping("/api/v1/admin/audit-log")
@RequiredArgsConstructor
public class StaffAuditLogController {

    private final IStaffAuditLog auditLog;

    @GetMapping
    public StaffActionPageResponse search(@RequestParam(required = false) UUID staffId,
                                          @RequestParam(required = false) String targetKind,
                                          @RequestParam(required = false) String targetId,
                                          @RequestParam(required = false) UUID caseId,
                                          @RequestParam(required = false) StaffActionKind kind,
                                          @RequestParam(required = false) Instant from,
                                          @RequestParam(required = false) Instant to,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        return auditLog.search(new StaffActionSearch(staffId, targetKind, targetId, caseId, kind, from, to), page,
                size);
    }
}
