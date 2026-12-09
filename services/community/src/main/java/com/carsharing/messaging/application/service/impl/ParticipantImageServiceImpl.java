package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.service.IParticipantImageService;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.ImageUrls;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.ParticipantImage;
import com.carsharing.messaging.domain.repository.MessageRepository;
import com.carsharing.messaging.domain.repository.ParticipantImageRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Copies Media's answers into Messaging's {@link ParticipantImage}s (idempotent: an older or repeated version changes
 * nothing, a rejection is final). A message never stores what a photo shows; it is worked out when the message is
 * read, so the message and Media's answer may arrive in either order.
 * <p>
 * {@link #imageKnown} runs after the image is committed ({@code ParticipantImageChanged}) and saves every message of
 * the uploader still waiting for that image in one transaction: a documented exception to "one aggregate per
 * transaction" (like Listing's host images): it only refreshes the waiting hint and asks for a push, decides no
 * business rule, and a redelivered event repeats it safely. A message committed after it ran is pushed with the image
 * already known by its own {@code MessageSent}, so no photo stays on "processing".
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ParticipantImageServiceImpl implements IParticipantImageService {

    private final ParticipantImageRepository participantImages;
    private final MessageRepository messages;
    private final Clock clock;

    @Override
    public void imageProcessed(ImageId imageId, Actor uploadedBy, int specVersion, int width, int height,
                               ImageUrls urls) {
        Instant now = clock.instant();
        ParticipantImage image = participantImages.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, width, height, urls, now);
                    return known;
                })
                .orElseGet(() -> ParticipantImage.processed(imageId, uploadedBy, specVersion, width, height, urls, now));
        participantImages.save(image);
    }

    @Override
    public void imageRejected(ImageId imageId, Actor uploadedBy) {
        if (participantImages.findById(imageId).isEmpty()) {
            participantImages.save(ParticipantImage.rejected(imageId, uploadedBy, clock.instant()));
        }
    }

    @Override
    public void imageKnown(ImageId imageId, Actor uploadedBy) {
        Instant now = clock.instant();
        for (Message message : messages.findBySenderIdAndAwaitingPhotosTrue(uploadedBy.accountId())) {
            if (message.hasPhoto(imageId)) {
                message.photosKnown(participantImages.findAllById(message.getPhotoIds()), now);
                messages.save(message);
            }
        }
    }
}
