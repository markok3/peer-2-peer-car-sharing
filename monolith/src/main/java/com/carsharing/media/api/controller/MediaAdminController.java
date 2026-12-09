package com.carsharing.media.api.controller;

import com.carsharing.media.application.dto.ReprocessingResponse;
import com.carsharing.media.application.service.IImageProcessingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for images. HTTP only; Spring Security lets only staff tokens in ({@code /api/v1/admin/**}).
 */
@RestController
@RequestMapping("/api/v1/admin/media")
@RequiredArgsConstructor
public class MediaAdminController {

    private final IImageProcessingService processingService;

    /**
     * Regenerates the variants of ready images made with an older variant specification ("resize the existing
     * images"), in the background, one batch per call. Call again until {@code requested} is 0.
     */
    @PostMapping("/reprocessing")
    public ResponseEntity<ReprocessingResponse> reprocess() {
        return ResponseEntity.accepted().body(processingService.requestReprocessing());
    }
}
