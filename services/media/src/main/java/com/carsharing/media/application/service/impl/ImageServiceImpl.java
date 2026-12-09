package com.carsharing.media.application.service.impl;

import com.carsharing.media.application.dto.ImageResponse;
import com.carsharing.media.application.dto.ImageVariantResponse;
import com.carsharing.media.application.dto.RequestUploadsRequest;
import com.carsharing.media.application.dto.UploadTicketResponse;
import com.carsharing.media.application.mapper.ImageDtoMapper;
import com.carsharing.media.application.port.IObjectStorage;
import com.carsharing.media.application.port.PresignedUpload;
import com.carsharing.media.application.service.IImageService;
import com.carsharing.media.domain.exception.ImageNotFoundException;
import com.carsharing.media.domain.model.Image;
import com.carsharing.media.domain.model.ImageId;
import com.carsharing.media.domain.model.ImageVariant;
import com.carsharing.media.domain.model.PublicImageUrls;
import com.carsharing.media.domain.model.Uploader;
import com.carsharing.media.domain.repository.ImageRepository;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of uploading and viewing images. Orchestrates; the rules live in {@link Image}.
 * <p>
 * {@link #requestUploads} creates several images in one transaction. That is a deliberate exception to "one
 * aggregate per transaction": the images are new and independent (no rule spans them), and all-or-nothing gives
 * the client either a ticket for every file or one clear error.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ImageServiceImpl implements IImageService {

    static final int MAX_IMAGES_PER_LOOKUP = 100;

    private final ImageRepository images;
    private final IObjectStorage storage;
    private final PublicImageUrls publicUrls;
    private final ImageDtoMapper mapper;

    @Override
    public List<UploadTicketResponse> requestUploads(AuthenticatedUser user, RequestUploadsRequest request) {
        Uploader uploader = mapper.toUploader(user);
        List<Image> requested = request.files().stream()
                .map(file -> Image.requestUpload(uploader, request.access(), file.contentType(), file.sizeBytes()))
                .toList();
        return requested.stream()
                .map(images::save)
                .map(this::ticketFor)
                .toList();
    }

    @Override
    public ImageResponse completeUpload(AuthenticatedUser user, UUID imageId) {
        Image image = load(mapper.toImageId(imageId));
        image.ensureOwnedBy(mapper.toUploader(user));
        image.completeUpload(storage.sizeOf(image.getUploadKey()));
        return toResponse(images.save(image));
    }

    @Transactional(readOnly = true)
    @Override
    public ImageResponse getImage(Optional<AuthenticatedUser> viewer, UUID imageId) {
        Image image = load(mapper.toImageId(imageId));
        image.ensureViewableBy(viewer.map(mapper::toUploader));
        return toResponse(image);
    }

    @Transactional(readOnly = true)
    @Override
    public List<ImageResponse> getImages(Optional<AuthenticatedUser> viewer, List<UUID> imageIds) {
        Guard.isTrue(imageIds.size() <= MAX_IMAGES_PER_LOOKUP,
                "Ask for at most %d images at once".formatted(MAX_IMAGES_PER_LOOKUP));
        Optional<Uploader> viewerAsUploader = viewer.map(mapper::toUploader);
        Map<ImageId, Image> found = images.findByIdIn(imageIds.stream().map(mapper::toImageId).toList()).stream()
                .filter(image -> image.isViewableBy(viewerAsUploader))
                .collect(Collectors.toMap(Image::getId, Function.identity()));
        return imageIds.stream()
                .map(mapper::toImageId)
                .distinct()
                .map(found::get)
                .filter(Objects::nonNull)
                .map(this::toResponse)
                .toList();
    }

    private UploadTicketResponse ticketFor(Image image) {
        PresignedUpload upload = storage.presignUpload(image.getUploadKey(), image.getDeclaredFormat().mediaType(),
                image.getDeclaredSizeBytes());
        return mapper.toTicket(image.getId(), upload);
    }

    /**
     * Public images get their permanent URLs; private ones short-lived presigned URLs (the caller was checked).
     */
    private ImageResponse toResponse(Image image) {
        List<ImageVariantResponse> variants = image.isReady()
                ? image.getVariants().stream()
                .map(variant -> mapper.toVariantResponse(variant, urlOf(image, variant)))
                .toList()
                : List.of();
        return mapper.toResponse(image, variants);
    }

    private String urlOf(Image image, ImageVariant variant) {
        return (image.isPublic() ? publicUrls.urlOf(variant.key()) : storage.presignedDownloadUrl(variant.key()))
                .toString();
    }

    private Image load(ImageId id) {
        return images.findById(id).orElseThrow(() -> new ImageNotFoundException(id));
    }
}
