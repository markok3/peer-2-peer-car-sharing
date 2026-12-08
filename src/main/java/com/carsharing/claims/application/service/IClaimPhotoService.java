package com.carsharing.claims.application.service;

import com.carsharing.claims.domain.enums.UploaderKind;
import com.carsharing.claims.domain.model.ImageId;
import com.carsharing.claims.domain.model.ImageUrls;
import java.util.UUID;

/** Keeps Damage claims' copy of Media's answers about public images. Idempotent. */
public interface IClaimPhotoService {

    void imageProcessed(ImageId imageId, UploaderKind uploaderKind, UUID uploaderId, int specVersion, ImageUrls urls);

    void imageRejected(ImageId imageId, UploaderKind uploaderKind, UUID uploaderId);
}
