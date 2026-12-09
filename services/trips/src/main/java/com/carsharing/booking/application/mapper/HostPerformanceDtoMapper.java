package com.carsharing.booking.application.mapper;

import com.carsharing.booking.application.dto.HostPerformanceResponse;
import com.carsharing.booking.domain.model.HostTrackRecord;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.time.YearMonth;
import org.mapstruct.Mapper;

/** The host's track record (domain) to the Performance tab's response. */
@Mapper(config = SharedMappingConfig.class)
public interface HostPerformanceDtoMapper {

    HostPerformanceResponse toResponse(HostTrackRecord record);

    HostPerformanceResponse.Month toResponse(HostTrackRecord.MonthRecord month);

    HostPerformanceResponse.Car toResponse(HostTrackRecord.CarRecord car);

    HostPerformanceResponse.Utilization toResponse(HostTrackRecord.Utilization utilization);

    HostPerformanceResponse.Trips toResponse(HostTrackRecord.TripCounts trips);

    HostPerformanceResponse.Reliability toResponse(HostTrackRecord.Reliability reliability);

    default String toMonth(YearMonth month) {
        return month.toString();
    }
}
