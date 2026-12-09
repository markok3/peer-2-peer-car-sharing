package com.carsharing.shared.audit;

/**
 * Where the staff audit log's entries go (migration step 3, D10), chosen by {@code app.audit.staff-actions.sink}:
 * <ul>
 *   <li>{@code jpa} (default): the deployable keeps the log itself in {@code audit.staff_actions}, as the monolith
 *       does;</li>
 *   <li>{@code kafka}: an extracted service hands its staff actions to the deployable that keeps the log, as the event
 *       {@code StaffActionRecorded} on {@code carsharing.audit.staff-actions}, through the outbox, so an entry is not
 *       lost while Kafka is down.</li>
 * </ul>
 * Called after the staff member's response; a failure is logged by the recorder and never fails the request.
 */
public interface IStaffActionSink {

    void record(RecordedStaffAction action);
}
