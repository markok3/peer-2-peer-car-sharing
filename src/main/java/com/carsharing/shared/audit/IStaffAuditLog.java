package com.carsharing.shared.audit;

/** Reads the staff audit log (support v6). Supervisors only; the endpoint's own reads are recorded too. */
public interface IStaffAuditLog {

    StaffActionPageResponse search(StaffActionSearch search, int page, int size);
}
