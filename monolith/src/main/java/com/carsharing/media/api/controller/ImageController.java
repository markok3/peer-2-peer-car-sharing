package com.carsharing.media.api.controller;

import com.carsharing.media.application.dto.ImageResponse;
import com.carsharing.media.application.dto.RequestUploadsRequest;
import com.carsharing.media.application.dto.UploadTicketResponse;
import com.carsharing.media.application.service.IImageService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. Uploading needs a login of any kind (renter, host, staff); reading is open, and the service hides
 * private images from everyone but their uploader and staff.
 * <p>
 * Upload, for one file or many: {@code POST /images} with the files' types and sizes → one ticket per file →
 * the browser PUTs each file straight to S3 (in parallel) → {@code POST /images/{id}/completion} for each →
 * processing runs in the background; poll {@code GET /images/{id}} (or {@code GET /images?ids=...}) until
 * {@code READY}.
 */
@RestController
@RequestMapping("/api/v1/media/images")
@RequiredArgsConstructor
public class ImageController {

    private final IImageService imageService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<UploadTicketResponse> requestUploads(AuthenticatedUser user,
                                                     @Valid @RequestBody RequestUploadsRequest request) {
        return imageService.requestUploads(user, request);
    }

    @PostMapping("/{imageId}/completion")
    public ResponseEntity<ImageResponse> completeUpload(AuthenticatedUser user, @PathVariable UUID imageId) {
        return ResponseEntity.accepted().body(imageService.completeUpload(user, imageId));
    }

    @GetMapping("/{imageId}")
    public ImageResponse get(@PathVariable UUID imageId) {
        return imageService.getImage(CurrentUser.find(), imageId);
    }

    @GetMapping(params = "ids")
    public List<ImageResponse> getMany(@RequestParam List<UUID> ids) {
        return imageService.getImages(CurrentUser.find(), ids);
    }
}
