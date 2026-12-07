package com.carsharing.inspections.application.service;

import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.ImageUrls;
import com.carsharing.inspections.domain.model.RenterId;

/** Keeps Trip inspections' copies of renters' processed images up to date, from Media's events. */
public interface IRenterImageService {

    /** Media processed (or reprocessed) a renter's public image. Idempotent. */
    void imageProcessed(ImageId imageId, RenterId uploadedBy, int specVersion, ImageUrls urls);

    /** Media rejected a renter's image: the inspections showing it lose that photo. */
    void imageRejected(ImageId imageId, RenterId uploadedBy);
}
