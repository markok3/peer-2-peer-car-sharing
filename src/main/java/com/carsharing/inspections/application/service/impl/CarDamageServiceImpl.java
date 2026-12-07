package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.RepairDamageRequest;
import com.carsharing.inspections.application.mapper.CarDamageDtoMapper;
import com.carsharing.inspections.application.service.ICarDamageService;
import com.carsharing.inspections.domain.exception.CarDamageNotFoundException;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.HostId;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use cases of the damage register (see {@link ICarDamageService}); the rules live in {@link CarDamage}. */
@Service
@Transactional
@RequiredArgsConstructor
public class CarDamageServiceImpl implements ICarDamageService {

    private final CarDamageRepository carDamages;
    private final CarDamageDtoMapper mapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CarDamageResponse> knownDamageOf(UUID listingId) {
        return mapper.toResponses(carDamages.activeOf(mapper.toListingId(listingId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarDamageResponse> historyOf(UUID actor, UUID listingId) {
        List<CarDamage> register = carDamages.findByListingIdOrderByReportedAtDesc(mapper.toListingId(listingId));
        HostId host = mapper.toHostId(actor);
        register.forEach(damage -> damage.ensureOwnedBy(host));
        return mapper.toResponses(register);
    }

    @Override
    public CarDamageResponse repair(UUID actor, UUID damageId, RepairDamageRequest request) {
        CarDamageId id = mapper.toDamageId(damageId);
        CarDamage damage = carDamages.findById(id).orElseThrow(() -> new CarDamageNotFoundException(id));
        damage.markRepaired(mapper.toHostId(actor), request.note(), clock.instant());
        return mapper.toResponse(carDamages.save(damage));
    }
}
