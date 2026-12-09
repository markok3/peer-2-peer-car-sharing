package com.carsharing.hosts.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** One host in a staff search (support v6). */
public record HostSummaryResponse(UUID id, String firstName, String lastName, String email, String status,
                                    LocalDateTime createdAt) {
}
