package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.application.service.IHostService;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.HostImage;
import com.carsharing.listing.domain.model.HostProfile;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.model.ImageUrls;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.repository.HostImageRepository;
import com.carsharing.listing.domain.repository.HostProfileRepository;
import com.carsharing.listing.domain.repository.HostRepository;
import com.carsharing.listing.domain.repository.ListingRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps Listing's view of hosts (and of their ready images) in step with the Hosts and Media modules.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class HostServiceImpl implements IHostService {

    private final HostRepository hosts;
    private final ListingRepository listings;
    private final HostImageRepository hostImages;
    private final HostProfileRepository hostProfiles;

    /**
     * Idempotent: an event delivered twice changes nothing the second time. Listings the host submitted while
     * onboarding go live now.
     */
    @Override
    public void enroll(HostId hostId) {
        Host host = hosts.findById(hostId).orElseGet(() -> Host.enroll(hostId));
        host.reactivate();
        hosts.save(host);
        for (Listing listing : listings.findByHostIdAndStatus(hostId, ListingStatus.SUBMITTED)) {
            listing.hostActivated(host);
            listings.save(listing);
        }
    }

    /**
     * A suspended or closed host account can no longer list cars: their active listings are delisted.
     */
    @Override
    public void deactivate(HostId hostId) {
        hosts.findById(hostId).ifPresent(host -> {
            host.deactivate();
            hosts.save(host);
            for (Listing listing : listings.findByHostId(hostId)) {
                listing.delistBecauseHostLeft();
                listings.save(listing);
            }
        });
    }

    @Override
    public void reinstated(HostId hostId) {
        hosts.findById(hostId).ifPresent(host -> {
            host.reactivate();
            hosts.save(host);
        });
    }

    /** Idempotent: a version already known (or an older one) changes nothing. */
    @Override
    public void imageProcessed(ImageId imageId, HostId uploadedBy, int specVersion, ImageUrls urls) {
        HostImage image = hostImages.findById(imageId)
                .map(known -> {
                    known.reprocessed(specVersion, urls);
                    return known;
                })
                .orElseGet(() -> HostImage.processed(imageId, uploadedBy, specVersion, urls));
        hostImages.save(image);
        for (Listing listing : listings.findByHostId(uploadedBy)) {
            if (listing.hasPhoto(imageId)) {
                listing.imageProcessed(image);
                listings.save(listing);
            }
        }
    }

    @Override
    public void publicProfileChanged(HostId hostId, String firstName, String photoThumbnailUrl, Instant changedAt) {
        HostProfile profile = hostProfiles.findById(hostId)
                .map(known -> {
                    known.changed(firstName, photoThumbnailUrl, changedAt);
                    return known;
                })
                .orElseGet(() -> HostProfile.shared(hostId, firstName, photoThumbnailUrl, changedAt));
        hostProfiles.save(profile);
    }

    @Override
    public void imageRejected(ImageId imageId, HostId uploadedBy) {
        for (Listing listing : listings.findByHostId(uploadedBy)) {
            if (listing.hasPhoto(imageId)) {
                listing.imageRejected(imageId);
                listings.save(listing);
            }
        }
    }
}
