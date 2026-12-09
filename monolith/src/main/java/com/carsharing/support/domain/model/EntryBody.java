package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * What someone writes in a case's thread: text (up to {@link CaseEntry#MAX_TEXT} characters), photos (Media image
 * ids, at most {@link CaseEntry#MAX_PHOTOS}, each once), or both; never neither. Photos must be the author's own
 * images: that is checked when the thread is read, against Support's copy of Media's answers ({@link SupportImage}).
 *
 * @param text     the stripped text, {@code null} for photos only
 * @param photoIds the photos in the order they were attached
 */
public record EntryBody(String text, List<UUID> photoIds) {

    public EntryBody {
        String stripped = Objects.isNull(text) || text.isBlank() ? null : text.strip();
        List<UUID> photos = List.copyOf(new LinkedHashSet<>(Objects.requireNonNullElse(photoIds, List.<UUID>of())
                .stream().filter(Objects::nonNull).toList()));
        if (Objects.isNull(stripped) && photos.isEmpty()) {
            throw new BusinessRuleViolationException("Write a message or add a photo");
        }
        if (Objects.nonNull(stripped) && stripped.length() > CaseEntry.MAX_TEXT) {
            throw new BusinessRuleViolationException("A message is at most %d characters".formatted(CaseEntry.MAX_TEXT));
        }
        if (photos.size() > CaseEntry.MAX_PHOTOS) {
            throw new BusinessRuleViolationException("Add at most %d photos to a message".formatted(CaseEntry.MAX_PHOTOS));
        }
        text = stripped;
        photoIds = photos;
    }

    /** Text only: system lines, notes and messages written before photos existed. */
    public static EntryBody text(String text) {
        return new EntryBody(text, List.of());
    }

    /** What the inbox shows of it: the text, or "📷 Photo" / "📷 3 photos" for photos only. */
    public String previewSource() {
        if (Objects.nonNull(text)) {
            return text;
        }
        return photoIds.size() == 1 ? "📷 Photo" : "📷 %d photos".formatted(photoIds.size());
    }
}
