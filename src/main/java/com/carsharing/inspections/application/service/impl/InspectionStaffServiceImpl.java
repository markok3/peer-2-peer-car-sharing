package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import com.carsharing.inspections.application.mapper.CarDamageDtoMapper;
import com.carsharing.inspections.application.mapper.TripInspectionDtoMapper;
import com.carsharing.inspections.application.service.IInspectionStaffService;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import com.carsharing.inspections.domain.repository.TripInspectionRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff reads of inspections and the damage register (support v6). */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class InspectionStaffServiceImpl implements IInspectionStaffService {

    private final TripInspectionRepository inspections;
    private final CarDamageRepository carDamages;
    private final TripInspectionDtoMapper inspectionMapper;
    private final CarDamageDtoMapper damageMapper;

    @Override
    public List<TripInspectionResponse> inspectionsOf(UUID bookingId) {
        return inspectionMapper.toResponses(inspections.findByBookingId(inspectionMapper.toBookingId(bookingId)));
    }

    @Override
    public List<CarDamageResponse> damageHistoryOf(UUID listingId) {
        return damageMapper.toResponses(carDamages.findByListingIdOrderByReportedAtDesc(
                damageMapper.toListingId(listingId)));
    }
}
