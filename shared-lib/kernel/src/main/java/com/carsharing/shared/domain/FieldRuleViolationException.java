package com.carsharing.shared.domain;

/**
 * A business rule about one field of the request was broken, for example a wrong current password or an email that
 * is already taken. The client gets 422 with the message under {@code fieldErrors.<field>}, so a form can show it
 * next to the field.
 */
public class FieldRuleViolationException extends BusinessRuleViolationException {

    private final String field;

    public FieldRuleViolationException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** The request field the message belongs to, as the client named it (for example {@code currentPassword}). */
    public String getField() {
        return field;
    }
}
