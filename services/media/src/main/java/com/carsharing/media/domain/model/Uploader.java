package com.carsharing.media.domain.model;

import com.carsharing.media.domain.enums.UploaderKind;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;

/**
 * The account that uploaded an image: only its kind and id. Media knows nothing else about accounts.
 */
@Embeddable
public record Uploader(
        @Enumerated(EnumType.STRING) @Column(name = "uploader_kind") UploaderKind kind,
        @Column(name = "uploader_id") UUID accountId
) {

    public Uploader {
        Guard.notNull(kind, "uploader kind");
        Guard.notNull(accountId, "uploader id");
    }

    public boolean isStaff() {
        return kind == UploaderKind.STAFF;
    }
}
