package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.TripDamageSnapshot;
import com.carsharing.inspections.TripDamages;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.DamagePhoto;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link TripDamages} from the car damage register: every damage whose report came from the booking's
 * inspections, with its processed photos only.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TripDamagesImpl implements TripDamages {

    private final CarDamageRepository damages;

    @Override
    public List<TripDamageSnapshot> damageReportedIn(UUID bookingId) {
        return damages.findByBookingIdOrderByReportedAtAsc(new BookingId(bookingId)).stream()
                .map(TripDamagesImpl::toSnapshot)
                .toList();
    }

    private static TripDamageSnapshot toSnapshot(CarDamage damage) {
        return new TripDamageSnapshot(damage.getId().value(), damage.getBookingId().value(),
                damage.getListingId().value(), damage.getReportedAtStage().name(), damage.getDescription(),
                damage.getPhotos().stream()
                        .filter(DamagePhoto::processed)
                        .map(photo -> new TripDamageSnapshot.Photo(photo.urls().thumbnailUrl(),
                                photo.urls().largeUrl()))
                        .toList(),
                damage.getReportedAt(), damage.getStatus().name());
    }
}
