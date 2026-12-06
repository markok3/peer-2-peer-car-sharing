package com.carsharing.media.application.service.impl;

import com.carsharing.media.application.dto.ReprocessingResponse;
import com.carsharing.media.application.port.IImageProcessor;
import com.carsharing.media.application.port.IObjectStorage;
import com.carsharing.media.application.port.IObjectStorage.CachePolicy;
import com.carsharing.media.application.port.ProcessedImage;
import com.carsharing.media.application.port.ProcessedImage.Rendition;
import com.carsharing.media.application.port.UnsupportedImageException;
import com.carsharing.media.application.service.IImageProcessingService;
import com.carsharing.media.domain.enums.ImageStatus;
import com.carsharing.media.domain.exception.ImageNotFoundException;
import com.carsharing.media.domain.model.Image;
import com.carsharing.media.domain.model.ImageDimensions;
import com.carsharing.media.domain.model.ImageId;
import com.carsharing.media.domain.model.ImageVariant;
import com.carsharing.media.domain.model.PublicImageUrls;
import com.carsharing.media.domain.model.StorageKeys;
import com.carsharing.media.domain.model.VariantSpec;
import com.carsharing.media.domain.repository.ImageRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Processing of uploaded images: read the file, let {@link IImageProcessor} check and resize it, write the results
 * under deterministic keys, record them on the {@link Image}.
 * <p>
 * Idempotent: an image that is already done is skipped, and a repeated run writes the same keys again.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ImageProcessingServiceImpl implements IImageProcessingService {

    private static final String WEBP = "image/webp";
    private static final int REPROCESSING_BATCH = 500;

    private final ImageRepository images;
    private final IObjectStorage storage;
    private final IImageProcessor processor;
    private final PublicImageUrls publicUrls;

    @Override
    public void process(ImageId imageId) {
        Image image = images.findById(imageId).orElseThrow(() -> new ImageNotFoundException(imageId));
        VariantSpec spec = VariantSpec.CURRENT;
        if (!image.needsProcessing(spec)) {
            return;
        }
        boolean firstTime = !image.isReady();
        byte[] source = storage.read(image.processingSourceKey());

        ProcessedImage result;
        try {
            result = processor.process(source, spec, Image.MAX_PIXELS);
        } catch (UnsupportedImageException e) {
            log.info("Image {} rejected: {}", imageId, e.getMessage());
            image.reject(e.getMessage());
            images.save(image);
            return;
        }

        // The master is written once, from the upload; reprocessing reads it and never re-encodes it again.
        if (firstTime) {
            storage.write(StorageKeys.master(imageId), result.master().webp(), WEBP, CachePolicy.NO_CACHE);
        }
        CachePolicy variantCaching = image.isPublic() ? CachePolicy.PUBLIC_IMMUTABLE : CachePolicy.PRIVATE_IMMUTABLE;
        List<ImageVariant> variants = result.variants().entrySet().stream()
                .map(entry -> {
                    String key = StorageKeys.variant(imageId, image.getAccess(), spec.version(), entry.getKey());
                    Rendition rendition = entry.getValue();
                    storage.write(key, rendition.webp(), WEBP, variantCaching);
                    return new ImageVariant(entry.getKey(), key, rendition.width(), rendition.height(),
                            rendition.webp().length);
                })
                .toList();
        image.markProcessed(result.sourceFormat(),
                new ImageDimensions(result.master().width(), result.master().height()), variants, spec, publicUrls);
        images.save(image);
    }

    @Override
    public ReprocessingResponse requestReprocessing() {
        VariantSpec spec = VariantSpec.CURRENT;
        List<Image> outdated = images.findByStatusAndSpecVersionLessThanOrderByCreatedAtAsc(ImageStatus.READY,
                spec.version(), PageRequest.of(0, REPROCESSING_BATCH));
        int requested = 0;
        for (Image image : outdated) {
            if (image.requestReprocessing(spec)) {
                images.save(image);
                requested++;
            }
        }
        return new ReprocessingResponse(spec.version(), requested);
    }
}
