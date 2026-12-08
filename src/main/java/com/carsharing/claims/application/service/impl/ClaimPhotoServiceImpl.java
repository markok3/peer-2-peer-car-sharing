package com.carsharing.claims.application.service.impl;

import com.carsharing.claims.application.service.IClaimPhotoService;
import com.carsharing.claims.domain.enums.UploaderKind;
import com.carsharing.claims.domain.model.ClaimPhoto;
import com.carsharing.claims.domain.model.ImageId;
import com.carsharing.claims.domain.model.ImageUrls;
import com.carsharing.claims.domain.repository.ClaimPhotoRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the copy of Media's answers about public images. Nothing else changes: claims keep only image ids and work
 * out how a photo shows when they are read.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ClaimPhotoServiceImpl implements IClaimPhotoService {

    private final ClaimPhotoRepository photos;

    @Override
    public void imageProcessed(ImageId imageId, UploaderKind uploaderKind, UUID uploaderId, int specVersion,
                               ImageUrls urls) {
        ClaimPhoto photo = photos.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, urls);
                    return known;
                })
                .orElseGet(() -> ClaimPhoto.processed(imageId, uploaderKind, uploaderId, specVersion, urls));
        photos.save(photo);
    }

    @Override
    public void imageRejected(ImageId imageId, UploaderKind uploaderKind, UUID uploaderId) {
        if (photos.findById(imageId).isEmpty()) {
            photos.save(ClaimPhoto.rejected(imageId, uploaderKind, uploaderId));
        }
    }
}
