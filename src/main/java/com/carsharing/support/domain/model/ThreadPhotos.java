package com.carsharing.support.domain.model;

import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.ImageUploaderKind;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The photos of a page of a case's thread as they show right now (not persisted): each entry's image ids against
 * Support's copy of Media's answers. A photo shows only when it is its author's own image: the requester's (as a
 * renter or host) or the agent's (as staff).
 */
public final class ThreadPhotos {

    private final Map<UUID, SupportImage> images;
    private final ImageUploaderKind requesterUploads;

    private ThreadPhotos(Map<UUID, SupportImage> images, ImageUploaderKind requesterUploads) {
        this.images = images;
        this.requesterUploads = requesterUploads;
    }

    /** {@code images}: Support's copies of the page's images, those it knows. */
    public static ThreadPhotos of(Collection<SupportImage> images, RequesterKind requesterKind) {
        return new ThreadPhotos(images.stream().collect(Collectors.toMap(image -> image.getId().value(),
                Function.identity(), (first, second) -> first)),
                requesterKind == RequesterKind.RENTER ? ImageUploaderKind.RENTER : ImageUploaderKind.HOST);
    }

    /** The image ids a page of entries refers to, to load their copies. */
    public static List<SupportImageId> idsOf(Collection<CaseEntry> entries) {
        return entries.stream().flatMap(entry -> entry.getPhotoIds().stream()).distinct().map(SupportImageId::new)
                .toList();
    }

    public List<ShownPhoto> of(CaseEntry entry) {
        ImageUploaderKind author = entry.getAuthorRole() == EntryAuthor.REQUESTER ? requesterUploads
                : ImageUploaderKind.STAFF;
        return entry.getPhotoIds().stream()
                .map(imageId -> Optional.ofNullable(images.get(imageId))
                        .map(image -> image.shownFor(author, entry.getAuthorId()))
                        .orElseGet(() -> ShownPhoto.processing(imageId)))
                .toList();
    }
}
