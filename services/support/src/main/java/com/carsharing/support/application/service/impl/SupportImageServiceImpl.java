package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.service.ISupportImageService;
import com.carsharing.support.domain.enums.ImageUploaderKind;
import com.carsharing.support.domain.model.ImageUrls;
import com.carsharing.support.domain.model.SupportImage;
import com.carsharing.support.domain.model.SupportImageId;
import com.carsharing.support.domain.repository.SupportImageRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps the copy of Media's answers about public images. Nothing else changes: case entries keep only image ids and
 * the thread works out how a photo shows when it is read (the frontends read it again every few seconds).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SupportImageServiceImpl implements ISupportImageService {

    private final SupportImageRepository images;

    @Override
    public void imageProcessed(SupportImageId imageId, ImageUploaderKind uploaderKind, UUID uploaderId,
                               int specVersion, ImageUrls urls) {
        SupportImage image = images.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, urls);
                    return known;
                })
                .orElseGet(() -> SupportImage.processed(imageId, uploaderKind, uploaderId, specVersion, urls));
        images.save(image);
    }

    @Override
    public void imageRejected(SupportImageId imageId, ImageUploaderKind uploaderKind, UUID uploaderId) {
        if (images.findById(imageId).isEmpty()) {
            images.save(SupportImage.rejected(imageId, uploaderKind, uploaderId));
        }
    }
}
