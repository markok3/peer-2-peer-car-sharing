package com.carsharing.support.application.dto;

import java.util.UUID;

/** The agent to give the case to; {@code null} unassigns it. */
public record AssignRequest(UUID agentId) {
}
