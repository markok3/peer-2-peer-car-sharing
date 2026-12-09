package com.carsharing.support.application.enums;

/**
 * The staff console's queues. MINE: active cases assigned to the caller. UNASSIGNED: active cases nobody took.
 * OPEN: new and open cases (support has to act). WAITING: pending and on hold. SOLVED, CLOSED. INTERNAL: active
 * cases the system opened.
 */
public enum CaseQueue {
    MINE,
    UNASSIGNED,
    OPEN,
    WAITING,
    SOLVED,
    CLOSED,
    INTERNAL
}
