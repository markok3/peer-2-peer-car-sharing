package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.service.IParticipantPhotoService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.ParticipantPhoto;
import com.carsharing.messaging.domain.model.ParticipantPhotoId;
import com.carsharing.messaging.domain.repository.ParticipantPhotoRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Messaging's copies of participants' profile photos (see {@link IParticipantPhotoService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class ParticipantPhotoServiceImpl implements IParticipantPhotoService {

    private final ParticipantPhotoRepository photos;

    @Override
    public void hostPhotoChanged(UUID hostId, String thumbnailUrl, Instant changedAt) {
        ParticipantPhotoId id = new ParticipantPhotoId(hostId);
        ParticipantPhoto photo = photos.findById(id)
                .map(known -> {
                    known.changed(thumbnailUrl, changedAt);
                    return known;
                })
                .orElseGet(() -> ParticipantPhoto.of(ParticipantRole.HOST, id, thumbnailUrl, changedAt));
        photos.save(photo);
    }
}
