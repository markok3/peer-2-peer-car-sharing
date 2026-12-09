package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.model.ImageUrls;
import java.time.Instant;

/**
 * Keeps Listing's view of hosts (and of their ready images) in step with the Hosts and Media modules.
 * Called only by event listeners; every operation is idempotent.
 */
public interface IHostService {

    /** The host account was activated: the host may list cars, and listings it submitted go live. */
    void enroll(HostId hostId);

    /**
     * A suspended or closed host account can no longer list cars: their active listings are delisted.
     */
    void deactivate(HostId hostId);

    /**
     * Staff reinstated a host account (support v6): a host Listing knew may list again. Cars delisted when the host
     * was suspended stay delisted until the host lists them again.
     */
    void reinstated(HostId hostId);

    /**
     * Media processed (or reprocessed) a public image a host uploaded: Listing keeps its URLs, and photos of that
     * host's listings showing it are filled in.
     */
    void imageProcessed(ImageId imageId, HostId uploadedBy, int specVersion, ImageUrls urls);

    /**
     * Hosts published what renters may see of a host (first name, photo thumbnail): Listing keeps a copy for the car
     * page. Later values replace earlier ones; an older event changes nothing.
     */
    void publicProfileChanged(HostId hostId, String firstName, String photoThumbnailUrl, Instant changedAt);

    /** Media rejected an image a host uploaded: it is taken off that host's listings in progress. */
    void imageRejected(ImageId imageId, HostId uploadedBy);
}
