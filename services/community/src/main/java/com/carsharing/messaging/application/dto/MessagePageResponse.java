package com.carsharing.messaging.application.dto;

import java.util.List;

/**
 * One page of history, oldest to newest.
 *
 * @param hasMore        older messages exist
 * @param oldestSequence the first message's sequence: pass it as {@code before} for the next page up; {@code null}
 *                       when the page is empty
 */
public record MessagePageResponse(List<MessageResponse> messages, boolean hasMore, Long oldestSequence) {
}
