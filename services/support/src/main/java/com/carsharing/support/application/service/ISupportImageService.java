package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.ImageUploaderKind;
import com.carsharing.support.domain.model.ImageUrls;
import com.carsharing.support.domain.model.SupportImageId;
import java.util.UUID;

/** Keeps Support's copy of Media's answers about public images (support photos). */
public interface ISupportImageService {

    void imageProcessed(SupportImageId imageId, ImageUploaderKind uploaderKind, UUID uploaderId, int specVersion,
                        ImageUrls urls);

    void imageRejected(SupportImageId imageId, ImageUploaderKind uploaderKind, UUID uploaderId);
}
