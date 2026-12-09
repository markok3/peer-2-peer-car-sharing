package com.carsharing.media.application.service;

import com.carsharing.media.application.dto.ImageResponse;
import com.carsharing.media.application.dto.RequestUploadsRequest;
import com.carsharing.media.application.dto.UploadTicketResponse;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Use cases of uploading and viewing images. Takes request records, returns response records; the rules live in
 * {@code Image}.
 */
public interface IImageService {

    /** One upload ticket per announced file, in the same order. All files are accepted, or none. */
    List<UploadTicketResponse> requestUploads(AuthenticatedUser uploader, RequestUploadsRequest request);

    /** The file is in storage; processing starts asynchronously. Idempotent. */
    ImageResponse completeUpload(AuthenticatedUser uploader, UUID imageId);

    ImageResponse getImage(Optional<AuthenticatedUser> viewer, UUID imageId);

    /** The images the viewer may see, in the requested order; unknown and private ones are left out. */
    List<ImageResponse> getImages(Optional<AuthenticatedUser> viewer, List<UUID> imageIds);
}
