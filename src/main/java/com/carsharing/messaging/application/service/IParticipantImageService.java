package com.carsharing.messaging.application.service;

import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.ImageUrls;

/**
 * Keeps Messaging's copy of the participants' images up to date from Media's events, and tells both sides of a
 * conversation again when a photo already in a message gets Media's answer. Used by event listeners only.
 */
public interface IParticipantImageService {

    void imageProcessed(ImageId imageId, Actor uploadedBy, int specVersion, int width, int height, ImageUrls urls);

    void imageRejected(ImageId imageId, Actor uploadedBy);

    /**
     * Messaging's copy of an image changed (committed): every message of its uploader that was sent before Messaging
     * knew the image is pushed again, so open chats replace the placeholder.
     */
    void imageKnown(ImageId imageId, Actor uploadedBy);
}
