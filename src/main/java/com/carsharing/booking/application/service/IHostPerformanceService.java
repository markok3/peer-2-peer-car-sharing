package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.HostPerformanceResponse;
import java.util.UUID;

/** How a host's car sharing went over the last months: trips, utilization, reliability (host dashboard v1). */
public interface IHostPerformanceService {

    /**
     * @param host   the logged-in host
     * @param months 1 to 24 calendar months, the current one included
     */
    HostPerformanceResponse performanceOf(UUID host, int months);
}
