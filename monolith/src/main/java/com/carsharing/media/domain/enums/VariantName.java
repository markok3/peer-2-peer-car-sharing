package com.carsharing.media.domain.enums;

import java.util.Locale;

/**
 * The resized copies made of every image. The sizes are set by {@code VariantSpec}.
 */
public enum VariantName {
    THUMBNAIL,
    SMALL,
    MEDIUM,
    LARGE;

    /** Name used in storage keys and in the API, for example {@code thumbnail}. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }
}
