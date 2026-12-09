package com.carsharing.messaging.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

/** No such conversation, or none between the caller and the account they asked about. */
public class ConversationNotFoundException extends NotFoundException {

    public ConversationNotFoundException(Object id) {
        super("Conversation", id);
    }
}
