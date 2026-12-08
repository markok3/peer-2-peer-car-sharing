package com.carsharing.claims.infrastructure.inspections;

import com.carsharing.claims.application.port.ITripDamageDirectory;
import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.ReportedDamage;
import com.carsharing.inspections.TripDamageSnapshot;
import com.carsharing.inspections.TripDamages;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Trip inspections' open host service {@link TripDamages} (a synchronous query, one hop)
 * and translates its published language into Damage claims' own {@link ReportedDamage}.
 */
@Component
@RequiredArgsConstructor
public class InspectionsTripDamageDirectory implements ITripDamageDirectory {

    private final TripDamages tripDamages;

    @Override
    public List<ReportedDamage> damageReportedIn(BookingId bookingId) {
        return tripDamages.damageReportedIn(bookingId.value()).stream().map(this::toDamage).toList();
    }

    private ReportedDamage toDamage(TripDamageSnapshot snapshot) {
        return new ReportedDamage(snapshot.damageId(), snapshot.stage(), snapshot.description(),
                snapshot.photos().stream()
                        .map(photo -> new ReportedDamage.Photo(photo.thumbnailUrl(), photo.largeUrl()))
                        .toList(),
                snapshot.reportedAt());
    }
}
