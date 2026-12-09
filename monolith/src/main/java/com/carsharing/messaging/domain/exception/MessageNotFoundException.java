package com.carsharing.messaging.domain.exception;

import com.carsharing.messaging.domain.model.MessageId;
import com.carsharing.shared.domain.NotFoundException;

/** No such message in this conversation. */
public class MessageNotFoundException extends NotFoundException {

    public MessageNotFoundException(MessageId id) {
        super("Message", id);
    }
}
