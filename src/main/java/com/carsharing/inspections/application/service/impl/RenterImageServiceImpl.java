package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.service.IRenterImageService;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.ImageUrls;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.inspections.domain.model.RenterImage;
import com.carsharing.inspections.domain.model.TripInspection;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import com.carsharing.inspections.domain.repository.RenterImageRepository;
import com.carsharing.inspections.domain.repository.TripInspectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Copies Media's facts into Trip inspections' own data. Saves the {@link RenterImage} and every
 * {@link TripInspection} and {@link CarDamage} of that renter that shows the photo in one transaction: a documented exception to "one
 * aggregate per transaction" (like Listing's host images): it decides no business rule and is idempotent.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class RenterImageServiceImpl implements IRenterImageService {

    private final RenterImageRepository renterImages;
    private final TripInspectionRepository inspections;
    private final CarDamageRepository carDamages;

    @Override
    public void imageProcessed(ImageId imageId, RenterId uploadedBy, int specVersion, ImageUrls urls) {
        RenterImage image = renterImages.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, urls);
                    return known;
                })
                .orElseGet(() -> RenterImage.processed(imageId, uploadedBy, specVersion, urls));
        renterImages.save(image);
        for (TripInspection inspection : inspections.findByRenterId(uploadedBy)) {
            if (inspection.hasPhoto(imageId)) {
                inspection.imageProcessed(image);
                inspections.save(inspection);
            }
        }
        for (CarDamage damage : carDamages.findByReportedBy(uploadedBy)) {
            if (damage.hasPhoto(imageId)) {
                damage.imageProcessed(image);
                carDamages.save(damage);
            }
        }
    }

    @Override
    public void imageRejected(ImageId imageId, RenterId uploadedBy) {
        for (TripInspection inspection : inspections.findByRenterId(uploadedBy)) {
            if (inspection.hasPhoto(imageId)) {
                inspection.imageRejected(imageId);
                inspections.save(inspection);
            }
        }
        for (CarDamage damage : carDamages.findByReportedBy(uploadedBy)) {
            if (damage.hasPhoto(imageId)) {
                damage.imageRejected(imageId);
                carDamages.save(damage);
            }
        }
    }
}
